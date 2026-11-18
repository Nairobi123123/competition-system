-- JWT 失效与账号安全迁移

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_user'
       AND column_name = 'token_version') > 0,
    'SELECT 1',
    'ALTER TABLE comp_user ADD COLUMN token_version INT NOT NULL DEFAULT 0 COMMENT ''JWT版本，改密或重置后递增'' AFTER status'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
