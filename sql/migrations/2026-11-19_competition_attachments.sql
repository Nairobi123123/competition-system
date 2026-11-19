-- 为竞赛档案增加一个可下载附件。

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'competition'
       AND column_name = 'attachment_name') > 0,
    'SELECT 1',
    'ALTER TABLE competition ADD COLUMN attachment_name VARCHAR(255) COMMENT ''竞赛附件原始文件名'' AFTER rules'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'competition'
       AND column_name = 'attachment_path') > 0,
    'SELECT 1',
    'ALTER TABLE competition ADD COLUMN attachment_path VARCHAR(512) COMMENT ''竞赛附件受保护存储路径'' AFTER attachment_name'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
