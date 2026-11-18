-- 校外学分申请结构化字段迁移

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND column_name = 'source_type') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD COLUMN source_type VARCHAR(16) NOT NULL DEFAULT ''INTERNAL'' COMMENT ''INTERNAL/EXTERNAL'' AFTER team_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND column_name = 'external_competition') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD COLUMN external_competition VARCHAR(128) COMMENT ''校外竞赛名称'' AFTER source_type'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND column_name = 'external_award_level') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD COLUMN external_award_level VARCHAR(32) COMMENT ''校外获奖等级'' AFTER external_competition'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND column_name = 'certificate_path') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD COLUMN certificate_path VARCHAR(512) COMMENT ''证书文件路径'' AFTER external_award_level'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND column_name = 'certificate_date') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD COLUMN certificate_date DATE COMMENT ''证书取得日期'' AFTER certificate_path'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE comp_credit_app
SET source_type = 'EXTERNAL'
WHERE award_id IS NULL;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND index_name = 'uk_credit_external_cert') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD UNIQUE KEY uk_credit_external_cert (user_id, certificate_path)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
