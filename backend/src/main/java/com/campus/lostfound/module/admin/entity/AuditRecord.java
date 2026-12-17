package com.campus.lostfound.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("audit_record")
public class AuditRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long itemId;
    private String triggerType; // SENSITIVE_CARD / HIGH_VALUE / USER_REPORT
    private Long reporterId;
    private String reason;
    private String status; // PENDING / APPROVED / REJECTED
    private Long adminId;
    private String handleRemark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
