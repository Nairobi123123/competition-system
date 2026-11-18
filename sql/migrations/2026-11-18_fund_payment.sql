-- 经费模拟支付状态迁移

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_fund_app'
       AND column_name = 'paid_at') > 0,
    'SELECT 1',
    'ALTER TABLE comp_fund_app ADD COLUMN paid_at DATETIME COMMENT ''模拟打款完成时间'' AFTER bank_account'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_fund_app'
       AND column_name = 'paid_by') > 0,
    'SELECT 1',
    'ALTER TABLE comp_fund_app ADD COLUMN paid_by BIGINT COMMENT ''模拟打款操作人'' AFTER paid_at'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_fund_app'
       AND column_name = 'payment_note') > 0,
    'SELECT 1',
    'ALTER TABLE comp_fund_app ADD COLUMN payment_note VARCHAR(255) COMMENT ''支付批次或备注'' AFTER paid_by'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
