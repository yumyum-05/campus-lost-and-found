package com.campus.lostfound.module.claim.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.lostfound.common.BizException;
import com.campus.lostfound.module.claim.entity.ClaimRecord;
import com.campus.lostfound.module.claim.mapper.ClaimRecordMapper;
import com.campus.lostfound.module.item.entity.LostFoundItem;
import com.campus.lostfound.module.item.mapper.LostFoundItemMapper;
import com.campus.lostfound.module.notify.service.NotificationService;
import com.campus.lostfound.module.user.entity.SysUser;
import com.campus.lostfound.module.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 防冒领认领核验状态机服务（@Transactional + 乐观锁防止并发抢领）
 */
@Service
@RequiredArgsConstructor
public class ClaimService {

    private final ClaimRecordMapper claimMapper;
    private final LostFoundItemMapper itemMapper;
    private final SysUserMapper userMapper;
    private final NotificationService notificationService;

    @Transactional(rollbackFor = Exception.class)
    public ClaimRecord submitClaim(Long itemId, Long claimerId, String answerText) {
        LostFoundItem item = itemMapper.selectById(itemId);
        if (item == null) throw new BizException(404, "物品不存在");
        if ("RESOLVED".equals(item.getStatus())) throw new BizException(409, "该物品已被成功认领");
        if (Objects.equals(item.getUserId(), claimerId)) throw new BizException("不能认领自己发布的物品");

        Long dup = claimMapper.selectCount(new LambdaQueryWrapper<ClaimRecord>()
                .eq(ClaimRecord::getItemId, itemId)
                .eq(ClaimRecord::getClaimerId, claimerId)
                .eq(ClaimRecord::getStatus, "PENDING"));
        if (dup > 0) throw new BizException(409, "你已提交过认领申请，请等待拾主核验");

        ClaimRecord record = new ClaimRecord();
        record.setItemId(itemId);
        record.setClaimerId(claimerId);
        record.setAnswerText(answerText.trim());
        record.setStatus("PENDING");
        record.setCreatedAt(LocalDateTime.now());
        claimMapper.insert(record);

        if ("OPEN".equals(item.getStatus())) {
            item.setStatus("CLAIMING");
            itemMapper.updateById(item);
        }

        SysUser claimer = userMapper.selectById(claimerId);
        String name = claimer != null ? claimer.getUsername() : "有同学";
        notificationService.send(
                item.getUserId(),
                "CLAIM",
                item.getId(),
                "收到新的认领核验申请",
                name + " 对「" + item.getTitle() + "」提交了核验答案，请前往个人中心审核。"
        );
        return record;
    }

    @Transactional(rollbackFor = Exception.class)
    public void reviewClaim(Long claimId, Long reviewerId, boolean approve, String remark) {
        ClaimRecord claim = claimMapper.selectById(claimId);
        if (claim == null) throw new BizException(404, "认领记录不存在");
        if (!"PENDING".equals(claim.getStatus())) throw new BizException(409, "该认领申请已处理，请勿重复操作");

        LostFoundItem item = itemMapper.selectById(claim.getItemId());
        if (item == null) throw new BizException(404, "关联物品不存在");
        if (!Objects.equals(item.getUserId(), reviewerId)) throw new BizException(403, "仅拾主本人可审核认领申请");

        if (approve) {
            if ("RESOLVED".equals(item.getStatus())) {
                throw new BizException(409, "该物品已被其他认领单抢先确认归还");
            }
            // 使用 MyBatis-Plus 乐观锁 (@Version) 更新主表，防止并发双通过
            item.setStatus("RESOLVED");
            int affected = itemMapper.updateById(item);
            if (affected == 0) {
                throw new BizException(409, "并发核验冲突，请刷新后重试");
            }

            claim.setStatus("APPROVED");
            claim.setReviewRemark(remark != null && !remark.isBlank() ? remark : "核验通过，请尽快联系线下交接");
            claimMapper.updateById(claim);

            // 自动驳回同一物品下其余待审认领申请
            claimMapper.update(null, new LambdaUpdateWrapper<ClaimRecord>()
                    .eq(ClaimRecord::getItemId, item.getId())
                    .ne(ClaimRecord::getId, claimId)
                    .eq(ClaimRecord::getStatus, "PENDING")
                    .set(ClaimRecord::getStatus, "REJECTED")
                    .set(ClaimRecord::getReviewRemark, "物品已被其他核验通过的失主认领"));

            // 拾主完成归还，校园信用分 +2
            SysUser finder = userMapper.selectById(reviewerId);
            if (finder != null) {
                finder.setCreditScore((finder.getCreditScore() == null ? 100 : finder.getCreditScore()) + 2);
                userMapper.updateById(finder);
                notificationService.send(
                        reviewerId, "CREDIT", item.getId(),
                        "校园信用分 +2 奖励",
                        "感谢你归还「" + item.getTitle() + "」，当前信用分：" + finder.getCreditScore()
                );
            }

            // 通知认领人联系方式已解锁
            notificationService.send(
                    claim.getClaimerId(), "CLAIM", item.getId(),
                    "认领核验通过！联系方式已解锁",
                    "你对「" + item.getTitle() + "」的认领申请已通过，请到个人中心查看拾主联系方式完成交接。"
            );
        } else {
            claim.setStatus("REJECTED");
            claim.setReviewRemark(remark != null && !remark.isBlank() ? remark : "特征核验未匹配，已驳回");
            claimMapper.updateById(claim);

            // 如果没有其他 PENDING 申请，将物品恢复为 OPEN
            Long remain = claimMapper.selectCount(new LambdaQueryWrapper<ClaimRecord>()
                    .eq(ClaimRecord::getItemId, item.getId())
                    .eq(ClaimRecord::getStatus, "PENDING"));
            if (remain == 0 && "CLAIMING".equals(item.getStatus())) {
                item.setStatus("OPEN");
                itemMapper.updateById(item);
            }

            notificationService.send(
                    claim.getClaimerId(), "CLAIM", item.getId(),
                    "认领核验未通过",
                    "你对「" + item.getTitle() + "」的核验未通过：" + claim.getReviewRemark()
            );
        }
    }

    public List<Map<String, Object>> myClaims(Long claimerId) {
        List<ClaimRecord> list = claimMapper.selectList(
                new LambdaQueryWrapper<ClaimRecord>()
                        .eq(ClaimRecord::getClaimerId, claimerId)
                        .orderByDesc(ClaimRecord::getCreatedAt));
        if (list.isEmpty()) return List.of();

        Set<Long> itemIds = list.stream().map(ClaimRecord::getItemId).collect(Collectors.toSet());
        Map<Long, LostFoundItem> itemMap = itemMapper.selectBatchIds(itemIds).stream()
                .collect(Collectors.toMap(LostFoundItem::getId, i -> i));

        Set<Long> ownerIds = itemMap.values().stream().map(LostFoundItem::getUserId).collect(Collectors.toSet());
        Map<Long, SysUser> ownerMap = ownerIds.isEmpty() ? Map.of() :
                userMapper.selectBatchIds(ownerIds).stream().collect(Collectors.toMap(SysUser::getId, u -> u));

        List<Map<String, Object>> res = new ArrayList<>();
        for (ClaimRecord c : list) {
            LostFoundItem it = itemMap.get(c.getItemId());
            SysUser owner = it != null ? ownerMap.get(it.getUserId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("itemId", c.getItemId());
            m.put("itemTitle", it != null ? it.getTitle() : "已删除物品");
            m.put("campusZone", it != null ? it.getCampusZone() : "");
            m.put("answerText", c.getAnswerText());
            m.put("status", c.getStatus());
            m.put("reviewRemark", c.getReviewRemark());
            m.put("createdAt", c.getCreatedAt());
            // 只有审核通过后才解锁拾主真实联系方式！
            if ("APPROVED".equals(c.getStatus()) && owner != null) {
                m.put("finderName", owner.getUsername());
                m.put("finderPhone", owner.getPhone());
                m.put("finderWechat", owner.getWechat());
            }
            res.add(m);
        }
        return res;
    }

    public List<Map<String, Object>> receivedClaims(Long ownerId) {
        List<LostFoundItem> myItems = itemMapper.selectList(
                new LambdaQueryWrapper<LostFoundItem>().eq(LostFoundItem::getUserId, ownerId));
        if (myItems.isEmpty()) return List.of();

        Map<Long, LostFoundItem> itemMap = myItems.stream().collect(Collectors.toMap(LostFoundItem::getId, i -> i));
        List<ClaimRecord> list = claimMapper.selectList(
                new LambdaQueryWrapper<ClaimRecord>()
                        .in(ClaimRecord::getItemId, itemMap.keySet())
                        .orderByDesc(ClaimRecord::getCreatedAt));
        if (list.isEmpty()) return List.of();

        Set<Long> claimerIds = list.stream().map(ClaimRecord::getClaimerId).collect(Collectors.toSet());
        Map<Long, SysUser> claimerMap = userMapper.selectBatchIds(claimerIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        List<Map<String, Object>> res = new ArrayList<>();
        for (ClaimRecord c : list) {
            LostFoundItem it = itemMap.get(c.getItemId());
            SysUser claimer = claimerMap.get(c.getClaimerId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("itemId", c.getItemId());
            m.put("itemTitle", it.getTitle());
            m.put("verifyQuestion", it.getVerifyQuestion());
            m.put("verifyAnswer", it.getVerifyAnswer()); // 仅拾主本人核对用
            m.put("claimerName", claimer != null ? claimer.getUsername() : "同学");
            m.put("claimerCollege", claimer != null ? claimer.getCollege() : "");
            m.put("claimerCredit", claimer != null ? claimer.getCreditScore() : 100);
            m.put("answerText", c.getAnswerText());
            m.put("status", c.getStatus());
            m.put("reviewRemark", c.getReviewRemark());
            m.put("createdAt", c.getCreatedAt());
            res.add(m);
        }
        return res;
    }
}
