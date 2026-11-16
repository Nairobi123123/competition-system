-- 安全与一致性加固迁移
-- 适用版本：已执行过旧版 init.sql 的 competition_system 数据库
-- 执行一次即可；脚本会先检查索引是否已经存在。

USE competition_system;
SET @schema_name = DATABASE();

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_award'
       AND index_name = 'uk_award_team') > 0,
    'SELECT 1',
    'ALTER TABLE comp_award ADD UNIQUE KEY uk_award_team (team_id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_credit_app'
       AND index_name = 'uk_credit_award_user') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD UNIQUE KEY uk_credit_award_user (award_id, user_id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_fund_app'
       AND index_name = 'uk_fund_invoice') > 0,
    'SELECT 1',
    'ALTER TABLE comp_fund_app ADD UNIQUE KEY uk_fund_invoice (invoice_path)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_team'
       AND index_name = 'idx_team_teacher_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_team ADD KEY idx_team_teacher_status (teacher_id, status)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_team'
       AND index_name = 'idx_team_college_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_team ADD KEY idx_team_college_status (college_id, status)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_team_member'
       AND index_name = 'idx_member_user') > 0,
    'SELECT 1',
    'ALTER TABLE comp_team_member ADD KEY idx_member_user (user_id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_review_task'
       AND index_name = 'idx_review_expert_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_review_task ADD KEY idx_review_expert_status (expert_id, status)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_review_task'
       AND index_name = 'idx_review_team_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_review_task ADD KEY idx_review_team_status (team_id, status)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_award'
       AND index_name = 'idx_award_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_award ADD KEY idx_award_status (status, id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_credit_app'
       AND index_name = 'idx_credit_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_credit_app ADD KEY idx_credit_status (status, id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_message'
       AND index_name = 'idx_message_user_read') > 0,
    'SELECT 1',
    'ALTER TABLE comp_message ADD KEY idx_message_user_read (user_id, is_read)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = @schema_name AND table_name = 'comp_fund_app'
       AND index_name = 'idx_fund_status') > 0,
    'SELECT 1',
    'ALTER TABLE comp_fund_app ADD KEY idx_fund_status (status, id)'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
