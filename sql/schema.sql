-- =========================================================================
-- 拾光 · 校园失物招领平台 (Campus Lost & Found)
-- 数据库建表脚本 (MySQL 8.0+ / utf8mb4)
-- 三人表归属：
--   成员 A: sys_user, item_comment, sys_notification
--   成员 B: lost_found_item, claim_record
--   成员 C: match_record, audit_record
-- =========================================================================

CREATE DATABASE IF NOT EXISTS `campus_lost_found`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `campus_lost_found`;

-- -------------------------------------------------------------------------
-- 1. 用户表 [成员 A 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `student_no`    VARCHAR(32)  NOT NULL COMMENT '学号/工号（登录账号）',
  `username`      VARCHAR(50)  NOT NULL COMMENT '姓名/昵称',
  `password`      VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密密码',
  `college`       VARCHAR(64)  DEFAULT NULL COMMENT '学院/部门',
  `phone`         VARCHAR(20)  DEFAULT NULL COMMENT '联系电话（认领通过后按需解锁）',
  `wechat`        VARCHAR(50)  DEFAULT NULL COMMENT '微信号（可选）',
  `avatar`        VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  `role`          VARCHAR(20)  NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT / ADMIN',
  `credit_score`  INT          NOT NULL DEFAULT 100 COMMENT '校园信用分（初始100）',
  `verified`      TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否校园实名认证：0否 1是',
  `status`        TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '账号状态：1正常 0封禁',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_no` (`student_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户与校园信用分表';

-- -------------------------------------------------------------------------
-- 2. 失物/招领主表 [成员 B 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `lost_found_item`;
CREATE TABLE `lost_found_item` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id`         BIGINT        NOT NULL COMMENT '发布人ID',
  `type`            VARCHAR(16)   NOT NULL COMMENT '类型：LOST(寻物启事) / FOUND(失物招领)',
  `title`           VARCHAR(120)  NOT NULL COMMENT '物品标题',
  `category`        VARCHAR(32)   NOT NULL COMMENT '物品分类：电子数码/校园卡证件/雨伞水杯/钥匙饰品/书包文具/其他',
  `campus_zone`     VARCHAR(32)   NOT NULL COMMENT '校园大区（联动地图）：图书馆/第一教学楼/梅园食堂/体育馆/东区宿舍',
  `exact_location`  VARCHAR(150)  NOT NULL COMMENT '具体位置（楼层/教室/座位号）',
  `happen_time`     DATETIME      NOT NULL COMMENT '丢失或拾获时间',
  `description`     TEXT          NOT NULL COMMENT '详细特征描述',
  `images`          JSON          DEFAULT NULL COMMENT '图片URL数组 JSON',
  `verify_question` VARCHAR(200)  DEFAULT NULL COMMENT '防冒领核验问题（FOUND类型推荐）',
  `verify_answer`   VARCHAR(200)  DEFAULT NULL COMMENT '参考核验答案（仅拾主可见，接口不直接暴露）',
  `is_urgent`       TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否急寻/高价值：0否 1是',
  `audit_status`    VARCHAR(16)   NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态：PENDING/APPROVED/REJECTED',
  `status`          VARCHAR(16)   NOT NULL DEFAULT 'OPEN' COMMENT '流转状态：OPEN(进行中)/CLAIMING(核验中)/RESOLVED(已找回)/CLOSED(已关闭)',
  `view_count`      INT           NOT NULL DEFAULT 0 COMMENT '浏览次数',
  `version`         INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号（防并发抢领）',
  `deleted`         TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删 1已删',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_type_status` (`type`, `status`, `audit_status`),
  KEY `idx_zone_cat` (`campus_zone`, `category`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='失物招领主表';

-- -------------------------------------------------------------------------
-- 3. 防冒领认领核验记录表 [成员 B 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `claim_record`;
CREATE TABLE `claim_record` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `item_id`         BIGINT        NOT NULL COMMENT '关联失物/招领ID',
  `claimer_id`      BIGINT        NOT NULL COMMENT '认领申请人ID',
  `answer_text`     VARCHAR(300)  NOT NULL COMMENT '申请人提交的特征核验答案',
  `proof_images`    JSON          DEFAULT NULL COMMENT '补充证明图片URL数组（可选）',
  `status`          VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT '核验状态：PENDING(待核验)/APPROVED(已通过)/REJECTED(已驳回)/CANCELLED(已取消)',
  `review_remark`   VARCHAR(200)  DEFAULT NULL COMMENT '拾主审核备注或交接地点',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_item_id` (`item_id`),
  KEY `idx_claimer_id` (`claimer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='防冒领认领申请与核验记录表';

-- -------------------------------------------------------------------------
-- 4. 线索评论与回复表 [成员 A 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `item_comment`;
CREATE TABLE `item_comment` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `item_id`         BIGINT        NOT NULL COMMENT '关联帖子ID',
  `user_id`         BIGINT        NOT NULL COMMENT '评论人ID',
  `parent_id`       BIGINT        DEFAULT 0 COMMENT '父评论ID（0为一级评论）',
  `reply_to_user`   BIGINT        DEFAULT NULL COMMENT '被回复用户ID',
  `content`         VARCHAR(500)  NOT NULL COMMENT '评论内容（经过DFA敏感词过滤）',
  `deleted`         TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_item_created` (`item_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物品线索评论表';

-- -------------------------------------------------------------------------
-- 5. 站内消息通知表 [成员 A 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `sys_notification`;
CREATE TABLE `sys_notification` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id`         BIGINT        NOT NULL COMMENT '接收人ID',
  `biz_type`        VARCHAR(24)   NOT NULL COMMENT '业务类型：MATCH(智能匹配)/CLAIM(认领进度)/COMMENT(新评论)/AUDIT(审核结果)/CREDIT(信用分)',
  `biz_id`          BIGINT        DEFAULT NULL COMMENT '关联业务ID（如 item_id 或 match_id）',
  `title`           VARCHAR(120)  NOT NULL COMMENT '通知标题',
  `content`         VARCHAR(400)  NOT NULL COMMENT '通知正文',
  `is_read`         TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`, `is_read`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息通知表';

-- -------------------------------------------------------------------------
-- 6. 智能寻物-招领撮合记录表 [成员 C 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `match_record`;
CREATE TABLE `match_record` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `lost_item_id`    BIGINT        NOT NULL COMMENT '寻物启事ID',
  `found_item_id`   BIGINT        NOT NULL COMMENT '失物招领ID',
  `score`           INT           NOT NULL COMMENT '综合匹配分（0-100）',
  `reasons`         JSON          NOT NULL COMMENT '命中理由数组 JSON',
  `status`          VARCHAR(16)   NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE(有效)/CONFIRMED(已确认)/DISMISSED(已忽略)',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_lost_found` (`lost_item_id`, `found_item_id`),
  KEY `idx_score` (`score` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='智能寻物-招领匹配记录表';

-- -------------------------------------------------------------------------
-- 7. 内容审核与举报处理表 [成员 C 负责]
-- -------------------------------------------------------------------------
DROP TABLE IF EXISTS `audit_record`;
CREATE TABLE `audit_record` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `item_id`         BIGINT        NOT NULL COMMENT '关联帖子ID',
  `trigger_type`    VARCHAR(24)   NOT NULL COMMENT '触发来源：SENSITIVE_CARD(敏感证件)/HIGH_VALUE(高价值)/USER_REPORT(用户举报)',
  `reporter_id`     BIGINT        DEFAULT NULL COMMENT '举报人ID（系统触发为NULL）',
  `reason`          VARCHAR(255)  NOT NULL COMMENT '待审/举报原因',
  `status`          VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT '处理状态：PENDING/APPROVED/REJECTED',
  `admin_id`        BIGINT        DEFAULT NULL COMMENT '处理管理员ID',
  `handle_remark`   VARCHAR(255)  DEFAULT NULL COMMENT '处理意见',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='内容审核与举报队列';
