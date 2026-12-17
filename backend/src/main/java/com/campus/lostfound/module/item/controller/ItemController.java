package com.campus.lostfound.module.item.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.Result;
import com.campus.lostfound.common.event.ItemPublishedEvent;
import com.campus.lostfound.module.admin.entity.AuditRecord;
import com.campus.lostfound.module.admin.mapper.AuditRecordMapper;
import com.campus.lostfound.module.item.entity.LostFoundItem;
import com.campus.lostfound.module.item.mapper.LostFoundItemMapper;
import com.campus.lostfound.module.user.entity.SysUser;
import com.campus.lostfound.module.user.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "失物广场与校园地图")
@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {

    private final LostFoundItemMapper itemMapper;
    private final SysUserMapper userMapper;
    private final AuditRecordMapper auditRecordMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Operation(summary = "分页多维检索失物招领列表")
    @GetMapping
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String campusZone,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {

        LambdaQueryWrapper<LostFoundItem> qw = new LambdaQueryWrapper<LostFoundItem>()
                .eq(LostFoundItem::getAuditStatus, "APPROVED")
                .eq(StringUtils.hasText(type), LostFoundItem::getType, type)
                .eq(StringUtils.hasText(category), LostFoundItem::getCategory, category)
                .eq(StringUtils.hasText(campusZone), LostFoundItem::getCampusZone, campusZone)
                .eq(StringUtils.hasText(status), LostFoundItem::getStatus, status)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(LostFoundItem::getTitle, keyword)
                        .or().like(LostFoundItem::getDescription, keyword)
                        .or().like(LostFoundItem::getExactLocation, keyword)
                        .or().like(LostFoundItem::getCampusZone, keyword))
                .orderByDesc(LostFoundItem::getIsUrgent)
                .orderByDesc(LostFoundItem::getCreatedAt);

        Page<LostFoundItem> p = itemMapper.selectPage(new Page<>(page, size), qw);
        List<Map<String, Object>> enriched = enrichWithAuthors(p.getRecords());
        return Result.ok(Map.of(
                "records", enriched,
                "total", p.getTotal(),
                "current", p.getCurrent(),
                "size", p.getSize()
        ));
    }

    @Operation(summary = "获取我发布的帖子列表")
    @GetMapping("/mine")
    public Result<List<LostFoundItem>> mine(Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        return Result.ok(itemMapper.selectList(
                new LambdaQueryWrapper<LostFoundItem>()
                        .eq(LostFoundItem::getUserId, userId)
                        .orderByDesc(LostFoundItem::getCreatedAt)));
    }

    @Operation(summary = "获取单个失物详情（浏览量+1，隐藏核验答案）")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        LostFoundItem item = itemMapper.selectById(id);
        if (item == null) throw new BizException(404, "帖子不存在或已删除");
        item.setViewCount((item.getViewCount() == null ? 0 : item.getViewCount()) + 1);
        itemMapper.updateById(item);
        return Result.ok(enrichWithAuthors(List.of(item)).get(0));
    }

    @Operation(summary = "发布寻物启事或失物招领（自动触发异步匹配与敏感审核）")
    @PostMapping
    public Result<LostFoundItem> publish(@RequestBody LostFoundItem item, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        if (!StringUtils.hasText(item.getTitle()) || !StringUtils.hasText(item.getDescription())) {
            throw new BizException("标题和描述不能为空");
        }
        item.setUserId(userId);
        item.setStatus("OPEN");
        item.setAuditStatus("APPROVED");
        item.setViewCount(0);
        if (item.getIsUrgent() == null) item.setIsUrgent(0);
        if (item.getHappenTime() == null) item.setHappenTime(LocalDateTime.now());
        item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        itemMapper.insert(item);

        // 敏感证件或急寻高价值物品自动进入管理员复核队列
        if ("校园卡/证件".equals(item.getCategory()) || Integer.valueOf(1).equals(item.getIsUrgent())) {
            AuditRecord audit = new AuditRecord();
            audit.setItemId(item.getId());
            audit.setTriggerType("校园卡/证件".equals(item.getCategory()) ? "SENSITIVE_CARD" : "HIGH_VALUE");
            audit.setReason("校园卡/证件".equals(item.getCategory())
                    ? "系统自动识别证件类信息，请管理员复核隐私脱敏"
                    : "高价值/急寻物品申请置顶，请管理员复核");
            audit.setStatus("PENDING");
            audit.setCreatedAt(LocalDateTime.now());
            auditRecordMapper.insert(audit);
        }

        eventPublisher.publishEvent(new ItemPublishedEvent(
                item.getId(), userId, item.getType(), item.getCategory(), item.getCampusZone(), item.getTitle()
        ));
        return Result.ok(item);
    }

    @Operation(summary = "编辑自己发布的帖子")
    @PutMapping("/{id}")
    public Result<LostFoundItem> update(@PathVariable Long id, @RequestBody LostFoundItem req, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        LostFoundItem db = itemMapper.selectById(id);
        if (db == null) throw new BizException(404, "帖子不存在");
        if (!Objects.equals(db.getUserId(), userId)) throw new BizException(403, "只能编辑自己发布的帖子");
        if (StringUtils.hasText(req.getTitle())) db.setTitle(req.getTitle());
        if (StringUtils.hasText(req.getDescription())) db.setDescription(req.getDescription());
        if (StringUtils.hasText(req.getExactLocation())) db.setExactLocation(req.getExactLocation());
        if (StringUtils.hasText(req.getCampusZone())) db.setCampusZone(req.getCampusZone());
        if (StringUtils.hasText(req.getCategory())) db.setCategory(req.getCategory());
        itemMapper.updateById(db);
        return Result.ok(db);
    }

    @Operation(summary = "标记帖子为已找回")
    @PatchMapping("/{id}/resolve")
    public Result<Void> resolve(@PathVariable Long id, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        LostFoundItem db = itemMapper.selectById(id);
        if (db == null) throw new BizException(404, "帖子不存在");
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!Objects.equals(db.getUserId(), userId) && !isAdmin) throw new BizException(403, "无权操作");
        db.setStatus("RESOLVED");
        itemMapper.updateById(db);
        return Result.ok();
    }

    @Operation(summary = "删除自己的帖子")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        LostFoundItem db = itemMapper.selectById(id);
        if (db == null) return Result.ok();
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!Objects.equals(db.getUserId(), userId) && !isAdmin) throw new BizException(403, "无权删除");
        itemMapper.deleteById(id);
        return Result.ok();
    }

    @Operation(summary = "校园各建筑未找回失物热力统计")
    @GetMapping("/map-stats")
    public Result<Map<String, Long>> mapStats() {
        List<LostFoundItem> openItems = itemMapper.selectList(
                new LambdaQueryWrapper<LostFoundItem>()
                        .eq(LostFoundItem::getAuditStatus, "APPROVED")
                        .ne(LostFoundItem::getStatus, "RESOLVED"));
        Map<String, Long> counts = openItems.stream()
                .collect(Collectors.groupingBy(LostFoundItem::getCampusZone, Collectors.counting()));
        return Result.ok(counts);
    }

    private List<Map<String, Object>> enrichWithAuthors(List<LostFoundItem> items) {
        if (items.isEmpty()) return List.of();
        Set<Long> uids = items.stream().map(LostFoundItem::getUserId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = userMapper.selectBatchIds(uids).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        List<Map<String, Object>> res = new ArrayList<>();
        for (LostFoundItem it : items) {
            SysUser u = userMap.get(it.getUserId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", it.getId());
            m.put("userId", it.getUserId());
            m.put("type", it.getType());
            m.put("title", it.getTitle());
            m.put("category", it.getCategory());
            m.put("campusZone", it.getCampusZone());
            m.put("exactLocation", it.getExactLocation());
            m.put("happenTime", it.getHappenTime());
            m.put("description", it.getDescription());
            m.put("images", it.getImages());
            m.put("verifyQuestion", it.getVerifyQuestion());
            m.put("isUrgent", it.getIsUrgent());
            m.put("auditStatus", it.getAuditStatus());
            m.put("status", it.getStatus());
            m.put("viewCount", it.getViewCount());
            m.put("createdAt", it.getCreatedAt());
            m.put("authorName", u != null ? u.getUsername() : "校园用户");
            m.put("authorCollege", u != null ? u.getCollege() : "");
            m.put("authorCredit", u != null ? u.getCreditScore() : 100);
            res.add(m);
        }
        return res;
    }
}
