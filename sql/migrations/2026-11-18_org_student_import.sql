-- 组织架构可配置与学生批量导入基础迁移
-- 迁移保留历史专业记录，只停用重复项，不删除业务数据。

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_college'
       AND column_name = 'enabled') > 0,
    'SELECT 1',
    'ALTER TABLE comp_college ADD COLUMN enabled TINYINT NOT NULL DEFAULT 1 COMMENT ''1启用 0停用'' AFTER dean'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_major'
       AND column_name = 'enabled') > 0,
    'SELECT 1',
    'ALTER TABLE comp_major ADD COLUMN enabled TINYINT NOT NULL DEFAULT 1 COMMENT ''1启用 0停用'' AFTER grade'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_user'
       AND column_name = 'major_id') > 0,
    'SELECT 1',
    'ALTER TABLE comp_user ADD COLUMN major_id BIGINT COMMENT ''所属专业ID(学生)'' AFTER college_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_user'
       AND column_name = 'must_change_password') > 0,
    'SELECT 1',
    'ALTER TABLE comp_user ADD COLUMN must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT ''1首次登录必须改密'' AFTER token_version'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS comp_system_config (
  config_key   VARCHAR(64) PRIMARY KEY,
  config_value VARCHAR(512) NOT NULL,
  update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT='系统配置';

INSERT INTO comp_system_config (config_key, config_value)
SELECT 'school_name', '泉州信息工程学院'
WHERE NOT EXISTS (
    SELECT 1 FROM comp_system_config WHERE config_key = 'school_name'
);

UPDATE comp_user u
JOIN (
    SELECT college_id, name, MIN(id) AS major_id
    FROM comp_major
    GROUP BY college_id, name
) m ON m.college_id = u.college_id AND m.name = u.major
SET u.major_id = m.major_id
WHERE u.user_type = 'STUDENT'
  AND u.major_id IS NULL;

UPDATE comp_major m
JOIN (
    SELECT college_id, name, MIN(id) AS major_id
    FROM comp_major
    GROUP BY college_id, name
) canonical ON canonical.college_id = m.college_id AND canonical.name = m.name
SET m.enabled = IF(m.id = canonical.major_id, 1, 0);

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.referential_constraints
     WHERE constraint_schema = DATABASE() AND constraint_name = 'fk_user_major') > 0,
    'SELECT 1',
    'ALTER TABLE comp_user ADD CONSTRAINT fk_user_major FOREIGN KEY (major_id) REFERENCES comp_major(id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.table_constraints
     WHERE constraint_schema = DATABASE() AND table_name = 'comp_college'
       AND constraint_name = 'chk_college_enabled') > 0,
    'SELECT 1',
    'ALTER TABLE comp_college ADD CONSTRAINT chk_college_enabled CHECK (enabled IN (0, 1))'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.table_constraints
     WHERE constraint_schema = DATABASE() AND table_name = 'comp_major'
       AND constraint_name = 'chk_major_enabled') > 0,
    'SELECT 1',
    'ALTER TABLE comp_major ADD CONSTRAINT chk_major_enabled CHECK (enabled IN (0, 1))'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.table_constraints
     WHERE constraint_schema = DATABASE() AND table_name = 'comp_user'
       AND constraint_name = 'chk_user_must_change') > 0,
    'SELECT 1',
    'ALTER TABLE comp_user ADD CONSTRAINT chk_user_must_change CHECK (must_change_password IN (0, 1))'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
