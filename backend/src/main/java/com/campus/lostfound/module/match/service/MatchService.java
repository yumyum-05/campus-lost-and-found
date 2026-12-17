package com.campus.lostfound.module.match.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.lostfound.module.item.entity.LostFoundItem;
import com.campus.lostfound.module.item.mapper.LostFoundItemMapper;
import com.campus.lostfound.module.match.entity.MatchRecord;
import com.campus.lostfound.module.match.mapper.MatchRecordMapper;
import com.campus.lostfound.module.notify.service.NotificationService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能寻物-招领撮合引擎
 * 综合评分模型 (满分100):
 *  1. 物品分类一致: +35
 *  2. 校园建筑邻近矩阵: 同建筑 +25，相邻建筑 +15
 *  3. 时间窗口衰减: <=24h +15，<=72h +10，<=7天 +5
 *  4. 标题与描述分词 Jaccard 相似度: 最高 +25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MatchService {

    // 湖南工学院五大空间片区（同片区内建筑互为邻近区域，智能撮合自动加权 +15）
    private static final List<Set<String>> CAMPUS_CLUSTERS = List.of(
            Set.of("教学大楼", "社科楼", "数理楼", "外语楼", "经管楼", "安工楼(5)", "建工楼(6)", "电信楼(3)", "机械楼(4)", "材化楼(1)", "信息楼"),
            Set.of("图书馆", "雁鸣湖", "信息楼", "材化楼(1)", "南大门"),
            Set.of("体育馆", "北运动场", "游泳馆", "网球场", "北大门", "汽车工程实验室", "现代工程实训部"),
            Set.of("顺枫食堂", "顺枫公寓", "网球场", "大学生创业园", "南运动场", "灯光球场"),
            Set.of("润泽食堂", "润泽公寓", "润泽公寓南区", "校医院", "信息楼", "建工楼(6)")
    );

    private boolean isAdjacentZone(String z1, String z2) {
        if (z1 == null || z2 == null) return false;
        return CAMPUS_CLUSTERS.stream().anyMatch(c -> c.contains(z1) && c.contains(z2));
    }

    private final LostFoundItemMapper itemMapper;
    private final MatchRecordMapper matchMapper;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public int matchForItem(Long itemId) {
        LostFoundItem source = itemMapper.selectById(itemId);
        if (source == null || !"OPEN".equals(source.getStatus())) return 0;
        String oppositeType = "LOST".equals(source.getType()) ? "FOUND" : "LOST";
        List<LostFoundItem> candidates = itemMapper.selectList(
                new LambdaQueryWrapper<LostFoundItem>()
                        .eq(LostFoundItem::getType, oppositeType)
                        .eq(LostFoundItem::getAuditStatus, "APPROVED")
                        .ne(LostFoundItem::getStatus, "RESOLVED"));

        int created = 0;
        for (LostFoundItem target : candidates) {
            if (Objects.equals(source.getUserId(), target.getUserId())) continue;
            LostFoundItem lost = "LOST".equals(source.getType()) ? source : target;
            LostFoundItem found = "FOUND".equals(source.getType()) ? source : target;
            if (evaluateAndSave(lost, found)) created++;
        }
        return created;
    }

    public int scanAll() {
        List<LostFoundItem> losts = itemMapper.selectList(new LambdaQueryWrapper<LostFoundItem>()
                .eq(LostFoundItem::getType, "LOST")
                .eq(LostFoundItem::getAuditStatus, "APPROVED")
                .ne(LostFoundItem::getStatus, "RESOLVED"));
        List<LostFoundItem> founds = itemMapper.selectList(new LambdaQueryWrapper<LostFoundItem>()
                .eq(LostFoundItem::getType, "FOUND")
                .eq(LostFoundItem::getAuditStatus, "APPROVED")
                .ne(LostFoundItem::getStatus, "RESOLVED"));

        int created = 0;
        for (LostFoundItem lost : losts) {
            for (LostFoundItem found : founds) {
                if (Objects.equals(lost.getUserId(), found.getUserId())) continue;
                if (evaluateAndSave(lost, found)) created++;
            }
        }
        return created;
    }

    private boolean evaluateAndSave(LostFoundItem lost, LostFoundItem found) {
        int score = 0;
        List<String> reasons = new ArrayList<>();

        if (Objects.equals(lost.getCategory(), found.getCategory())) {
            score += 35;
            reasons.add("同属「" + lost.getCategory() + "」分类");
        }

        if (Objects.equals(lost.getCampusZone(), found.getCampusZone())) {
            score += 25;
            reasons.add("地点高度重合：" + lost.getCampusZone());
        } else if (isAdjacentZone(lost.getCampusZone(), found.getCampusZone())) {
            score += 15;
            reasons.add("校园相邻动线：" + lost.getCampusZone() + " ↔ " + found.getCampusZone());
        }

        if (lost.getHappenTime() != null && found.getHappenTime() != null) {
            long hours = Math.abs(Duration.between(lost.getHappenTime(), found.getHappenTime()).toHours());
            if (hours <= 24) {
                score += 15;
                reasons.add("时间窗口高度接近（" + (hours == 0 ? "1小时内" : hours + "小时内") + "）");
            } else if (hours <= 72) {
                score += 10;
                reasons.add("时间窗口在 3 天内");
            } else if (hours <= 168) {
                score += 5;
            }
        }

        double sim = textSimilarity(lost.getTitle() + " " + lost.getDescription(),
                found.getTitle() + " " + found.getDescription());
        int textScore = (int) Math.round(Math.min(1.0, sim * 2.5) * 25);
        if (textScore >= 6) {
            score += textScore;
            reasons.add("标题/特征关键词高度相似");
        }

        if (score < 50) return false;

        MatchRecord exists = matchMapper.selectOne(new LambdaQueryWrapper<MatchRecord>()
                .eq(MatchRecord::getLostItemId, lost.getId())
                .eq(MatchRecord::getFoundItemId, found.getId()));
        if (exists != null) return false;

        try {
            MatchRecord mr = new MatchRecord();
            mr.setLostItemId(lost.getId());
            mr.setFoundItemId(found.getId());
            mr.setScore(Math.min(score, 99));
            mr.setReasons(objectMapper.writeValueAsString(reasons));
            mr.setStatus("ACTIVE");
            mr.setCreatedAt(LocalDateTime.now());
            matchMapper.insert(mr);

            notificationService.send(
                    lost.getUserId(),
                    "MATCH",
                    found.getId(),
                    "智能匹配命中 " + mr.getScore() + "%！",
                    "你寻找的「" + lost.getTitle() + "」与「" + found.getTitle() + "」高度相似，快去核验认领！"
            );
            return true;
        } catch (Exception e) {
            log.warn("Save match failed: {}", e.getMessage());
            return false;
        }
    }

    private double textSimilarity(String a, String b) {
        Set<String> sa = tokenize(a);
        Set<String> sb = tokenize(b);
        if (sa.isEmpty() || sb.isEmpty()) return 0;
        long inter = sa.stream().filter(sb::contains).count();
        long union = sa.size() + sb.size() - inter;
        return union == 0 ? 0 : (double) inter / union;
    }

    private Set<String> tokenize(String s) {
        if (s == null) return Set.of();
        String norm = s.toLowerCase().replaceAll("[\\p{Punct}\\s，。！？（）【】、：；“”‘’]+", " ");
        Set<String> tokens = new HashSet<>();
        for (String part : norm.split(" ")) {
            if (part.isEmpty()) continue;
            if (part.matches("[a-z0-9]+")) {
                if (part.length() >= 2) tokens.add(part);
            } else {
                for (int i = 0; i < part.length() - 1; i++) {
                    tokens.add(part.substring(i, i + 2));
                }
            }
        }
        return tokens;
    }

    public List<Map<String, Object>> listActive(Long userId, boolean allCampus) {
        List<MatchRecord> records = matchMapper.selectList(
                new LambdaQueryWrapper<MatchRecord>()
                        .eq(MatchRecord::getStatus, "ACTIVE")
                        .orderByDesc(MatchRecord::getScore)
                        .orderByDesc(MatchRecord::getCreatedAt)
                        .last("LIMIT 30"));
        if (records.isEmpty()) return List.of();

        Set<Long> itemIds = new HashSet<>();
        for (MatchRecord r : records) {
            itemIds.add(r.getLostItemId());
            itemIds.add(r.getFoundItemId());
        }
        Map<Long, LostFoundItem> itemMap = itemMapper.selectBatchIds(itemIds).stream()
                .collect(Collectors.toMap(LostFoundItem::getId, i -> i));

        List<Map<String, Object>> result = new ArrayList<>();
        for (MatchRecord r : records) {
            LostFoundItem lost = itemMap.get(r.getLostItemId());
            LostFoundItem found = itemMap.get(r.getFoundItemId());
            if (lost == null || found == null) continue;
            if (!allCampus && userId != null
                    && !Objects.equals(lost.getUserId(), userId)
                    && !Objects.equals(found.getUserId(), userId)) {
                continue;
            }
            Map<String, Object> vo = new LinkedHashMap<>();
            vo.put("id", r.getId());
            vo.put("score", r.getScore());
            vo.put("status", r.getStatus());
            vo.put("createdAt", r.getCreatedAt());
            vo.put("lostItem", lost);
            vo.put("foundItem", found);
            try {
                vo.put("reasons", objectMapper.readValue(r.getReasons(), new TypeReference<List<String>>() {}));
            } catch (Exception e) {
                vo.put("reasons", List.of());
            }
            result.add(vo);
        }
        return result;
    }

    public void dismiss(Long id) {
        MatchRecord r = matchMapper.selectById(id);
        if (r != null) {
            r.setStatus("DISMISSED");
            matchMapper.updateById(r);
        }
    }
}
