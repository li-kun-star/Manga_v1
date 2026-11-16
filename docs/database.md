# 数据库表设计

## user表
```sql
CREATE TABLE IF NOT EXISTS `user` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
    `username`    VARCHAR(64)     NOT NULL                COMMENT '账号（唯一）',
    `password`    VARCHAR(128)    NOT NULL                COMMENT '密码（加密后）',
    `nickname`    VARCHAR(64)     DEFAULT NULL            COMMENT '昵称',
    `email`       VARCHAR(128)    DEFAULT NULL                COMMENT '邮箱（唯一）',
    `avatar`      VARCHAR(255)    DEFAULT NULL            COMMENT '头像地址',
    `role`        TINYINT         NOT NULL DEFAULT 1      COMMENT '角色：1-普通用户，2-管理员',
    `status`      TINYINT         NOT NULL DEFAULT 1      COMMENT '状态：1-正常，0-禁用',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_email` (`email`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci
  COMMENT = '用户表';
  ```
## 漫画表
```sql
CREATE TABLE `comic` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '漫画主键',
  `title` varchar(255) NOT NULL COMMENT '漫画名',
  `cover` varchar(512) NOT NULL DEFAULT '' COMMENT '封面url',
  `total_chapters` int NOT NULL DEFAULT 0 COMMENT '总话数',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序值',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除 0否1是',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_title` (`title`(64)),
  KEY `idx_deleted_sort` (`is_deleted`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
```

## 章节表（每一话对应一行记录）
```sql

CREATE TABLE `comic_episode` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comic_id` bigint NOT NULL COMMENT '漫画ID',
  `ep_no` int NOT NULL COMMENT '话号(业务编号)',
  `title` varchar(255) NOT NULL DEFAULT '' COMMENT '标题',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序值',
  `total_page` int NOT NULL DEFAULT 0 COMMENT '本话总页数',
  `deleted_at` bigint NOT NULL DEFAULT 0 COMMENT '删除时间戳,0=未删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comic_ep` (`comic_id`, `ep_no`, `deleted_at`),
  KEY `idx_comic_sort` (`comic_id`, `deleted_at`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

```

章节内容路径：`/comicID/ep_no/1~totalPage`

## 图片类别表
```sql
CREATE TABLE `category_image` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL COMMENT '类别',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='类别表';
```

## 手绘图类别表
```sql
CREATE TABLE `category_freehand` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL COMMENT '类别',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='类别表';
```

## 图片表
```sql
CREATE TABLE `image` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category_id` bigint NOT NULL COMMENT '类别ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `url` varchar(512) NOT NULL COMMENT '图片地址',
  `like_count` int NOT NULL DEFAULT 0 COMMENT '点赞数',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_category_id` (`category_id`),
  KEY `idx_like_count` (`like_count`, `id`),
  KEY `idx_category_like` (`category_id`, `like_count`, `id`),
  CONSTRAINT `fk_image_category` FOREIGN KEY (`category_id`) REFERENCES `category_image` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='图片表';
```

## 手绘图表
```sql
CREATE TABLE `freehand` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category_id` bigint NOT NULL COMMENT '类别ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `url` varchar(512) NOT NULL COMMENT '图片地址',
  `like_count` int NOT NULL DEFAULT 0 COMMENT '点赞数',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_category_id` (`category_id`),
  KEY `idx_like_count` (`like_count`, `id`),
  KEY `idx_category_like` (`category_id`, `like_count`, `id`),
  CONSTRAINT `fk_freehand_category` FOREIGN KEY (`category_id`) REFERENCES `category_freehand` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='图片表';
```

## 点赞记录表
```sql
CREATE TABLE `like_record` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` bigint unsigned NOT NULL COMMENT '点赞用户ID',
  `target_type` tinyint NOT NULL COMMENT '目标类型：1-图片 2-手绘图',
  `target_id` bigint unsigned NOT NULL COMMENT '目标内容ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_target` (`user_id`, `target_type`, `target_id`),
  KEY `idx_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='点赞记录表';
```

> 图片与手绘图共用 `like_record`，`target_type` 区分内容类型；唯一索引保证同一用户对同一内容只能点赞一次。`image` / `freehand` 的 `like_count` 为冗余计数，点赞 / 取消点赞时同步增减。迁移脚本见 `docs/db/20261116_like_record.sql`。

> 类别字段改造迁移脚本见 `docs/db/20261115_category_refactor.sql`，执行前会备份 `image_bak_20261115`、`freehand_bak_20261115`。
