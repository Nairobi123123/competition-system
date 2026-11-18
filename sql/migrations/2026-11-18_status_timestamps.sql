-- 记录待办进入当前状态的时间，供超时提醒使用。

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_team'
       AND column_name = 'status_changed_at') > 0,
    'SELECT 1',
    'ALTER TABLE comp_team ADD COLUMN status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT ''进入当前状态时间'' AFTER teacher_confirm'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_award'
       AND column_name = 'status_changed_at') > 0,
    'SELECT 1',
    'ALTER TABLE comp_award ADD COLUMN status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT ''进入当前状态时间'' AFTER audit_note'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_credit_app'
       AND column_name = 'status_changed_at') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD COLUMN status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT ''进入当前状态时间'' AFTER audit_note'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_fund_app'
       AND column_name = 'status_changed_at') > 0,
    'SELECT 1',
    'ALTER TABLE comp_fund_app ADD COLUMN status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT ''进入当前状态时间'' AFTER payment_note'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE comp_team SET status_changed_at = COALESCE(create_time, CURRENT_TIMESTAMP)
WHERE status_changed_at IS NULL;
UPDATE comp_award SET status_changed_at = COALESCE(create_time, CURRENT_TIMESTAMP)
WHERE status_changed_at IS NULL;
UPDATE comp_credit_app SET status_changed_at = COALESCE(create_time, CURRENT_TIMESTAMP)
WHERE status_changed_at IS NULL;
UPDATE comp_fund_app SET status_changed_at = COALESCE(create_time, CURRENT_TIMESTAMP)
WHERE status_changed_at IS NULL;
