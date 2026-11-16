-- 报名组队真实流程迁移
-- 将现有成员迁移为已接受状态，并增加邀请、排名和同届次唯一报名约束。

USE competition_system;

DROP PROCEDURE IF EXISTS ensure_competition_column;
DROP PROCEDURE IF EXISTS ensure_competition_index;

DELIMITER //
CREATE PROCEDURE ensure_competition_column(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column
    ) THEN
        SET @ddl = CONCAT(
            'ALTER TABLE `', REPLACE(p_table, '`', '``'),
            '` ADD COLUMN `', REPLACE(p_column, '`', '``'),
            '` ', p_definition
        );
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END//

CREATE PROCEDURE ensure_competition_index(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND index_name = p_index
    ) THEN
        SET @ddl = CONCAT(
            'ALTER TABLE `', REPLACE(p_table, '`', '``'),
            '` ADD ', p_definition
        );
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END//
DELIMITER ;

CALL ensure_competition_column(
    'comp_edition',
    'min_team_size',
    'INT DEFAULT 1 COMMENT ''队伍最少人数'' AFTER work_end'
);

CALL ensure_competition_column(
    'comp_team_member',
    'edition_id',
    'BIGINT NULL COMMENT ''所属届次，用于唯一报名约束'' AFTER team_id'
);
CALL ensure_competition_column(
    'comp_team_member',
    'status',
    'VARCHAR(16) NOT NULL DEFAULT ''ACCEPTED'' COMMENT ''PENDING/ACCEPTED/REJECTED/REMOVED/CANCELED'' AFTER role_in_team'
);
CALL ensure_competition_column(
    'comp_team_member',
    'invite_by',
    'BIGINT NULL AFTER status'
);
CALL ensure_competition_column(
    'comp_team_member',
    'member_rank',
    'INT NOT NULL DEFAULT 1 COMMENT ''成员排名，从1开始'' AFTER invite_by'
);
CALL ensure_competition_column(
    'comp_team_member',
    'invite_time',
    'DATETIME DEFAULT CURRENT_TIMESTAMP AFTER credit_ratio'
);
CALL ensure_competition_column(
    'comp_team_member',
    'respond_time',
    'DATETIME NULL AFTER invite_time'
);

UPDATE comp_team_member tm
JOIN comp_team t ON t.id = tm.team_id
SET tm.edition_id = t.edition_id,
    tm.status = 'ACCEPTED',
    tm.invite_by = t.leader_id,
    tm.invite_time = COALESCE(tm.invite_time, tm.join_time),
    tm.respond_time = COALESCE(tm.respond_time, tm.join_time)
WHERE tm.edition_id IS NULL OR tm.status IS NULL;

UPDATE comp_team_member tm
JOIN (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY team_id
               ORDER BY CASE WHEN role_in_team = 'LEADER' THEN 0 ELSE 1 END,
                        join_time,
                        id
           ) AS ranking
    FROM comp_team_member
) ranked ON ranked.id = tm.id
SET tm.member_rank = ranked.ranking;

ALTER TABLE comp_team_member
    MODIFY COLUMN edition_id BIGINT NOT NULL COMMENT '所属届次，用于唯一报名约束';

CALL ensure_competition_column(
    'comp_team_member',
    'active_edition_id',
    'BIGINT GENERATED ALWAYS AS (CASE WHEN status IN (''PENDING'', ''ACCEPTED'') THEN edition_id ELSE NULL END) STORED'
);

CALL ensure_competition_index(
    'comp_team_member',
    'uk_member_active_edition',
    'UNIQUE KEY uk_member_active_edition (user_id, active_edition_id)'
);
CALL ensure_competition_index(
    'comp_team_member',
    'idx_member_user_status',
    'KEY idx_member_user_status (user_id, status)'
);

DROP PROCEDURE IF EXISTS ensure_competition_column;
DROP PROCEDURE IF EXISTS ensure_competition_index;
