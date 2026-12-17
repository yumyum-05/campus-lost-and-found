package com.campus.lostfound.module.match.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("match_record")
public class MatchRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long lostItemId;
    private Long foundItemId;
    private Integer score;
    private String reasons; // JSON array string
    private String status; // ACTIVE / CONFIRMED / DISMISSED
    private LocalDateTime createdAt;
}
