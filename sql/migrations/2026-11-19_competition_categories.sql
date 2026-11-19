-- 竞赛类别改为学校可配置数据。
-- 本迁移可重复执行，不改动已有类别的启停状态和排序。

USE competition_system;

CREATE TABLE IF NOT EXISTS comp_competition_category (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  name        VARCHAR(32) NOT NULL,
  enabled     TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  sort_order  INT NOT NULL DEFAULT 100,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_competition_category_name (name),
  KEY idx_competition_category_enabled_sort (enabled, sort_order)
) COMMENT='学校可配置的竞赛类别';

UPDATE competition
SET category = '学科专业'
WHERE category = '学科';

UPDATE competition
SET category = '创新创业'
WHERE category = '科创';

INSERT IGNORE INTO comp_competition_category (name, enabled, sort_order) VALUES
    ('创新创业', 1, 10),
    ('学科专业', 1, 20),
    ('科技学术', 1, 30),
    ('技能', 1, 40),
    ('文体艺术', 1, 50);

INSERT IGNORE INTO comp_competition_category (name, enabled, sort_order)
SELECT DISTINCT TRIM(category), 1, 100
FROM competition
WHERE category IS NOT NULL AND TRIM(category) <> '';
