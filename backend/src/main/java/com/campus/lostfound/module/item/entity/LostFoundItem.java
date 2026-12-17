package com.campus.lostfound.module.item.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lost_found_item")
public class LostFoundItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String type; // LOST / FOUND
    private String title;
    private String category;
    private String campusZone;
    private String exactLocation;
    private LocalDateTime happenTime;
    private String description;
    private String images; // JSON array string
    private String verifyQuestion;

    /**
     * 仅允许反序列化写入，绝不通过接口序列化返回给前端防冒领泄露
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String verifyAnswer;

    private Integer isUrgent;
    private String auditStatus;
    private String status; // OPEN / CLAIMING / RESOLVED / CLOSED
    private Integer viewCount;

    @Version
    private Integer version;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
