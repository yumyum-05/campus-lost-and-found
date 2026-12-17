package com.campus.lostfound.module.notify.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_notification")
public class SysNotification {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String bizType; // MATCH / CLAIM / COMMENT / AUDIT / CREDIT
    private Long bizId;
    private String title;
    private String content;
    private Integer isRead;
    private LocalDateTime createdAt;
}
