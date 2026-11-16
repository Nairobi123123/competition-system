-- 报名资格与学院名额迁移

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_user' AND column_name = 'grade') > 0,
    'SELECT 1',
    'ALTER TABLE comp_user ADD COLUMN grade VARCHAR(8) COMMENT ''年级(学生)'' AFTER major'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_edition'
       AND column_name = 'cross_college_allowed') > 0,
    'SELECT 1',
    'ALTER TABLE comp_edition ADD COLUMN cross_college_allowed TINYINT DEFAULT 0 COMMENT ''是否允许跨学院组队'' AFTER review_expert_count'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_edition'
       AND column_name = 'max_competitions_per_student') > 0,
    'SELECT 1',
    'ALTER TABLE comp_edition ADD COLUMN max_competitions_per_student INT DEFAULT 0 COMMENT ''每名学生同时参加赛事上限，0表示不限'' AFTER cross_college_allowed'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS comp_edition_scope (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id  BIGINT NOT NULL,
  scope_type  VARCHAR(16) NOT NULL COMMENT 'COLLEGE/MAJOR/GRADE',
  scope_value VARCHAR(64) NOT NULL,
  UNIQUE KEY uk_edition_scope (edition_id, scope_type, scope_value),
  KEY idx_edition_scope_type (edition_id, scope_type)
) COMMENT='竞赛届次参赛资格范围';

CREATE TABLE IF NOT EXISTS comp_edition_quota (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id  BIGINT NOT NULL,
  college_id  BIGINT NOT NULL,
  quota       INT NOT NULL COMMENT '学院推荐队伍名额',
  UNIQUE KEY uk_edition_college_quota (edition_id, college_id)
) COMMENT='竞赛届次学院名额';

UPDATE comp_user
SET grade = LEFT(username, 4)
WHERE user_type = 'STUDENT'
  AND (grade IS NULL OR grade = '')
  AND username REGEXP '^20[0-9]{2}';
