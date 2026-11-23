-- 学院核验通过后直接认定获奖，不再等待学校终审。
-- 迁移可重复执行；历史记录立即生效并保留原审核备注。

UPDATE comp_award
SET status = 'APPROVED',
    status_changed_at = CURRENT_TIMESTAMP,
    audit_note = CASE
        WHEN audit_note IS NULL OR TRIM(audit_note) = ''
            THEN '历史待学校复核记录已按新流程认定为已核验'
        WHEN audit_note LIKE '%历史待学校复核记录已按新流程认定为已核验%'
            THEN audit_note
        ELSE LEFT(CONCAT(audit_note, '；历史待学校复核记录已按新流程认定为已核验'), 255)
    END
WHERE status = 'PENDING_SCHOOL';
