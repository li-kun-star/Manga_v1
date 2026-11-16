-- 图片 / 手绘图点赞功能（一次性迁移脚本）
-- 执行库：manga   MySQL 8.4
-- 说明：like_record 统一记录图片与手绘图的点赞；image / freehand 冗余点赞数，列表查询无需聚合。
-- 兼容旧库：历史上 image / freehand 使用 alike 字段，这里改为 like_count。

-- 1. 点赞记录表
CREATE TABLE IF NOT EXISTS `like_record` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '点赞用户ID',
  `target_type` TINYINT         NOT NULL COMMENT '目标类型：1-图片 2-手绘图',
  `target_id`   BIGINT UNSIGNED NOT NULL COMMENT '目标内容ID',
  `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_target` (`user_id`, `target_type`, `target_id`),
  KEY `idx_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='点赞记录表';

-- 2. 图片表：alike -> like_count
UPDATE `image` SET `alike` = 0 WHERE `alike` IS NULL;
ALTER TABLE `image`
  CHANGE COLUMN `alike` `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数';

-- 3. 手绘图表：alike -> like_count
UPDATE `freehand` SET `alike` = 0 WHERE `alike` IS NULL;
ALTER TABLE `freehand`
  CHANGE COLUMN `alike` `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数';
