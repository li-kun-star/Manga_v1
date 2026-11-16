-- 手绘活动：活动 / 参赛作品 / 活动投票（一次性迁移脚本）
-- 执行库：manga   MySQL 8.4
-- 说明：
--   1. activity 保存活动配置，published=1 才对外可见；
--   2. activity_submission 把一张手绘图挂到一个活动，唯一键保证每个活动每人只能投稿一张；
--   3. activity_vote 保存活动票，唯一键保证全活动每人只有一票，改投由业务层先删后插。

CREATE TABLE IF NOT EXISTS `activity` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(60)  NOT NULL COMMENT '活动标题',
  `theme`       VARCHAR(120) NOT NULL DEFAULT '' COMMENT '一句话主题',
  `category`    VARCHAR(50)  NOT NULL DEFAULT '手绘' COMMENT '本期投稿类别，由管理员指定',
  `cover_url`   VARCHAR(512) NOT NULL DEFAULT '' COMMENT '活动封面直连地址',
  `rule_text`   TEXT NULL COMMENT '活动规则文案',
  `start_time`  DATETIME NOT NULL COMMENT '开始时间',
  `end_time`    DATETIME NOT NULL COMMENT '截止时间',
  `published`   TINYINT NOT NULL DEFAULT 0 COMMENT '是否发布：1-展示 0-草稿',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_published_time` (`published`, `start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='手绘活动表';

CREATE TABLE IF NOT EXISTS `activity_submission` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `activity_id` BIGINT UNSIGNED NOT NULL COMMENT '活动ID',
  `freehand_id` BIGINT UNSIGNED NOT NULL COMMENT '手绘图ID',
  `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '投稿用户ID',
  `vote_count`  INT NOT NULL DEFAULT 0 COMMENT '活动票数，冗余用于榜单排序',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '投稿时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_user` (`activity_id`, `user_id`),
  UNIQUE KEY `uk_activity_freehand` (`activity_id`, `freehand_id`),
  KEY `idx_rank` (`activity_id`, `vote_count`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动参赛作品表';

CREATE TABLE IF NOT EXISTS `activity_vote` (
  `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `activity_id`   BIGINT UNSIGNED NOT NULL COMMENT '活动ID',
  `submission_id` BIGINT UNSIGNED NOT NULL COMMENT '参赛作品ID',
  `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '投票用户ID',
  `create_time`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '投票时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_user` (`activity_id`, `user_id`),
  KEY `idx_submission` (`submission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动投票表';

-- 如果已执行过不含 category 的旧版本活动脚本，再单独执行：
-- ALTER TABLE `activity` ADD COLUMN `category` VARCHAR(50) NOT NULL DEFAULT '手绘' AFTER `theme`;
