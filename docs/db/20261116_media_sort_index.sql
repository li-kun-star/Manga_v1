-- 图片 / 手绘图列表排序索引（需先执行 20261116_like_record.sql，确保 like_count 列存在）
-- 执行库：manga   MySQL 8.4
-- latest 排序走主键 id；likes 排序走 (like_count, id)；带类别筛选时走 (category_id, like_count, id)。

ALTER TABLE `image`
  ADD KEY `idx_like_count` (`like_count`, `id`),
  ADD KEY `idx_category_like` (`category_id`, `like_count`, `id`);

ALTER TABLE `freehand`
  ADD KEY `idx_like_count` (`like_count`, `id`),
  ADD KEY `idx_category_like` (`category_id`, `like_count`, `id`);
