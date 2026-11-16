-- 多专家评审迁移

USE competition_system;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE()
       AND table_name = 'comp_edition'
       AND column_name = 'review_expert_count') > 0,
    'SELECT 1',
    'ALTER TABLE comp_edition ADD COLUMN review_expert_count INT DEFAULT 1 COMMENT ''每支作品需要评审的专家人数'' AFTER is_team'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT INTO comp_user (
    username, password, real_name, college_id, major, class_name, user_type, status
)
SELECT
    'e002',
    '$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm',
    '林教授',
    NULL,
    NULL,
    NULL,
    'EXPERT',
    1
WHERE NOT EXISTS (
    SELECT 1 FROM comp_user WHERE username = 'e002'
);

INSERT INTO comp_user_role (user_id, role_code)
SELECT id, 'EXPERT'
FROM comp_user
WHERE NOT EXISTS (
    SELECT 1 FROM comp_user_role
    WHERE user_id = comp_user.id AND role_code = 'EXPERT'
)
AND username = 'e002';
