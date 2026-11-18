-- 通知范围与提醒记录迁移

USE competition_system;

CREATE TABLE IF NOT EXISTS comp_notice_target (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  notice_id   BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL COMMENT 'COLLEGE/MAJOR/GRADE',
  target_value VARCHAR(64) NOT NULL,
  UNIQUE KEY uk_notice_target (notice_id, target_type, target_value),
  KEY idx_notice_target (target_type, target_value)
) COMMENT='通知接收范围';

CREATE TABLE IF NOT EXISTS comp_reminder_record (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  reminder_type VARCHAR(32) NOT NULL,
  biz_id        BIGINT NOT NULL,
  user_id       BIGINT NOT NULL,
  remind_date   DATE NOT NULL,
  status        VARCHAR(16) DEFAULT 'SENT',
  message       VARCHAR(255),
  create_time   DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_reminder_once (reminder_type, biz_id, user_id, remind_date),
  KEY idx_reminder_date (remind_date, reminder_type)
) COMMENT='提醒发送记录';

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_review_task'
       AND column_name = 'create_time') > 0,
    'SELECT 1',
    'ALTER TABLE comp_review_task ADD COLUMN create_time DATETIME DEFAULT CURRENT_TIMESTAMP AFTER comment'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
