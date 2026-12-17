package com.campus.lostfound.module.admin.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.Result;
import com.campus.lostfound.module.admin.entity.AuditRecord;
import com.campus.lostfound.module.admin.mapper.AuditRecordMapper;
import com.campus.lostfound.module.item.entity.LostFoundItem;
import com.campus.lostfound.module.item.mapper.LostFoundItemMapper;
import com.campus.lostfound.module.notify.service.NotificationService;
import com.campus.lostfound.module.user.entity.SysUser;
import com.campus.lostfound.module.user.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "管理员审核台与举报")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AdminAuditController {

    private final AuditRecordMapper auditMapper;
    private final LostFoundItemMapper itemMapper;
    private final SysUserMapper userMapper;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "学生举报违规帖子")
    @PostMapping("/reports")
    public Result<Void> report(@Valid @RequestBody ReportReq req, Authentication auth) {
        Long userId = (Long) auth.getPrincipal();
        LostFoundItem item = itemMapper.selectById(req.getItemId());
        if (item == null) throw new BizException(404, "帖子不存在");

        AuditRecord rec = new AuditRecord();
        rec.setItemId(req.getItemId());
        rec.setTriggerType("USER_REPORT");
        rec.setReporterId(userId);
        rec.setReason(req.getReason().trim());
        rec.setStatus("PENDING");
        rec.setCreatedAt(LocalDateTime.now());
        auditMapper.insert(rec);
        return Result.ok();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "获取待审核与已处理队列")
    @GetMapping("/admin/audits")
    public Result<List<Map<String, Object>>> listAudits(@RequestParam(defaultValue = "PENDING") String status) {
        LambdaQueryWrapper<AuditRecord> qw = new LambdaQueryWrapper<AuditRecord>()
                .eq(!"ALL".equalsIgnoreCase(status), AuditRecord::getStatus, status)
                .orderByDesc(AuditRecord::getCreatedAt);
        List<AuditRecord> list = auditMapper.selectList(qw);
        if (list.isEmpty()) return Result.ok(List.of());

        Set<Long> itemIds = list.stream().map(AuditRecord::getItemId).collect(Collectors.toSet());
        Map<Long, LostFoundItem> itemMap = itemMapper.selectBatchIds(itemIds).stream()
                .collect(Collectors.toMap(LostFoundItem::getId, i -> i));

        Set<Long> uids = itemMap.values().stream().map(LostFoundItem::getUserId).collect(Collectors.toSet());
        Map<Long, SysUser> userMap = uids.isEmpty() ? Map.of() :
                userMapper.selectBatchIds(uids).stream().collect(Collectors.toMap(SysUser::getId, u -> u));

        List<Map<String, Object>> res = new ArrayList<>();
        for (AuditRecord a : list) {
            LostFoundItem it = itemMap.get(a.getItemId());
            SysUser author = it != null ? userMap.get(it.getUserId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("itemId", a.getItemId());
            m.put("itemTitle", it != null ? it.getTitle() : "已删除帖子");
            m.put("campusZone", it != null ? it.getCampusZone() : "");
            m.put("authorName", author != null ? author.getUsername() : "未知");
            m.put("triggerType", a.getTriggerType());
            m.put("reason", a.getReason());
            m.put("status", a.getStatus());
            m.put("handleRemark", a.getHandleRemark());
            m.put("createdAt", a.getCreatedAt());
            res.add(m);
        }
        return Result.ok(res);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "管理员审核通过或驳回下架")
    @PostMapping("/admin/audits/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @Valid @RequestBody HandleReq req, Authentication auth) {
        Long adminId = (Long) auth.getPrincipal();
        AuditRecord audit = auditMapper.selectById(id);
        if (audit == null) throw new BizException(404, "审核记录不存在");

        boolean approve = Boolean.TRUE.equals(req.getApprove());
        audit.setStatus(approve ? "APPROVED" : "REJECTED");
        audit.setAdminId(adminId);
        audit.setHandleRemark(req.getRemark());
        auditMapper.updateById(audit);

        LostFoundItem item = itemMapper.selectById(audit.getItemId());
        if (item != null) {
            item.setAuditStatus(approve ? "APPROVED" : "REJECTED");
            itemMapper.updateById(item);
            notificationService.send(
                    item.getUserId(),
                    "AUDIT",
                    item.getId(),
                    approve ? "帖子审核已通过" : "帖子被管理员驳回下架",
                    approve
                            ? "你发布的「" + item.getTitle() + "」已通过管理员复核。"
                            : "你发布的「" + item.getTitle() + "」未通过审核：" + (req.getRemark() != null ? req.getRemark() : "请检查隐私脱敏或规范内容")
            );
        }
        return Result.ok();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "获取校园用户列表")
    @GetMapping("/admin/users")
    public Result<List<SysUser>> listUsers() {
        return Result.ok(userMapper.selectList(new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "封禁/解封用户账号")
    @PatchMapping("/admin/users/{userId}/status")
    public Result<Void> toggleUserStatus(@PathVariable Long userId, @RequestBody Map<String, Integer> body) {
        SysUser u = userMapper.selectById(userId);
        if (u == null) throw new BizException(404, "用户不存在");
        if ("ADMIN".equals(u.getRole())) throw new BizException(403, "不可封禁管理员账号");
        Integer status = body.get("status");
        u.setStatus(status != null && status == 0 ? 0 : 1);
        userMapper.updateById(u);
        return Result.ok();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "管理员修改用户账号（学号）、资料及重置密码")
    @PutMapping("/admin/users/{userId}")
    public Result<SysUser> updateUser(@PathVariable Long userId, @RequestBody AdminUpdateUserReq req) {
        SysUser u = userMapper.selectById(userId);
        if (u == null) throw new BizException(404, "用户不存在");

        if (req.getStudentNo() != null && !req.getStudentNo().isBlank()) {
            String newNo = req.getStudentNo().trim();
            if (!newNo.equals(u.getStudentNo())) {
                Long dup = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getStudentNo, newNo)
                        .ne(SysUser::getId, userId));
                if (dup > 0) throw new BizException(409, "该学号/账号已被其他用户占用");
                u.setStudentNo(newNo);
            }
        }
        if (req.getUsername() != null && !req.getUsername().isBlank()) {
            u.setUsername(req.getUsername().trim());
        }
        if (req.getCollege() != null) {
            u.setCollege(req.getCollege().trim());
        }
        if (req.getPhone() != null) {
            u.setPhone(req.getPhone().trim());
        }
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            if (req.getPassword().trim().length() < 6) {
                throw new BizException(400, "新密码长度不能少于 6 位");
            }
            u.setPassword(passwordEncoder.encode(req.getPassword().trim()));
        }
        userMapper.updateById(u);
        return Result.ok(u);
    }

    @Data
    public static class ReportReq {
        @NotNull
        private Long itemId;
        @NotBlank(message = "请填写举报理由")
        private String reason;
    }

    @Data
    public static class HandleReq {
        @NotNull
        private Boolean approve;
        private String remark;
    }

    @Data
    public static class AdminUpdateUserReq {
        private String studentNo;
        private String username;
        private String college;
        private String phone;
        private String password;
    }
}
