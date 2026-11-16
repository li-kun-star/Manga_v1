-- 图片 / 手绘图类别表改造（一次性迁移脚本）
-- 执行库：manga   MySQL 8.4
-- 执行顺序：备份 -> 建类别表 -> 回填类别 -> 加 category_id -> 删旧列 -> 加外键
-- 注意：脚本只能执行一次；重复执行会在备份表已存在时中止。

-- 0. 备份现有数据
CREATE TABLE `image_bak_20261115` LIKE `image`;
INSERT INTO `image_bak_20261115` SELECT * FROM `image`;

CREATE TABLE `freehand_bak_20261115` LIKE `freehand`;
INSERT INTO `freehand_bak_20261115` SELECT * FROM `freehand`;

-- 1. 类别表（name 唯一，避免同名类别映射歧义）
CREATE TABLE `category_image` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
  `name` VARCHAR(50) NOT NULL COMMENT '类别',
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='类别表';

CREATE TABLE `category_freehand` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
  `name` VARCHAR(50) NOT NULL COMMENT '类别',
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='类别表';

-- 2. 把现有 category 字符串回填成类别记录
INSERT INTO `category_image` (`name`)
SELECT DISTINCT `category` FROM `image`;

INSERT INTO `category_freehand` (`name`)
SELECT DISTINCT `category` FROM `freehand`;

-- 3. image 表改为 category_id
ALTER TABLE `image`
  ADD COLUMN `category_id` BIGINT NULL COMMENT '类别ID' AFTER `id`;

UPDATE `image` i
JOIN `category_image` c ON c.`name` = i.`category`
SET i.`category_id` = c.`id`;

ALTER TABLE `image`
  MODIFY COLUMN `category_id` BIGINT NOT NULL COMMENT '类别ID';

ALTER TABLE `image` DROP INDEX `idx_category`;
ALTER TABLE `image` DROP COLUMN `category`;
ALTER TABLE `image` ADD INDEX `idx_category_id` (`category_id`);
ALTER TABLE `image`
  ADD CONSTRAINT `fk_image_category`
  FOREIGN KEY (`category_id`) REFERENCES `category_image` (`id`)
  ON DELETE RESTRICT ON UPDATE RESTRICT;

-- 4. freehand 表改为 category_id
ALTER TABLE `freehand`
  ADD COLUMN `category_id` BIGINT NULL COMMENT '类别ID' AFTER `id`;

UPDATE `freehand` f
JOIN `category_freehand` c ON c.`name` = f.`category`
SET f.`category_id` = c.`id`;

ALTER TABLE `freehand`
  MODIFY COLUMN `category_id` BIGINT NOT NULL COMMENT '类别ID';

ALTER TABLE `freehand` DROP INDEX `idx_category`;
ALTER TABLE `freehand` DROP COLUMN `category`;
ALTER TABLE `freehand` ADD INDEX `idx_category_id` (`category_id`);
ALTER TABLE `freehand`
  ADD CONSTRAINT `fk_freehand_category`
  FOREIGN KEY (`category_id`) REFERENCES `category_freehand` (`id`)
  ON DELETE RESTRICT ON UPDATE RESTRICT;
