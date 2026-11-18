-- 资格规则版本迁移

USE competition_system;

CREATE TABLE IF NOT EXISTS comp_edition_rule_version (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id      BIGINT NOT NULL,
  version_no      INT NOT NULL,
  active          TINYINT NOT NULL DEFAULT 1,
  rule_json       TEXT NOT NULL,
  created_by      BIGINT,
  create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_edition_rule_version (edition_id, version_no),
  KEY idx_edition_rule_active (edition_id, active)
) COMMENT='竞赛届次资格规则版本';

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'comp_team'
       AND column_name = 'rule_version_id') > 0,
    'SELECT 1',
    'ALTER TABLE comp_team ADD COLUMN rule_version_id BIGINT COMMENT ''报名使用的资格规则版本'' AFTER edition_id'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT INTO comp_edition_rule_version (
    edition_id, version_no, active, rule_json, created_by
)
SELECT
    e.id,
    1,
    1,
    JSON_OBJECT(
        'crossCollegeAllowed', COALESCE(e.cross_college_allowed, 0) = 1,
        'maxCompetitionsPerStudent', COALESCE(e.max_competitions_per_student, 0),
        'eligibleCollegeIds', (
            SELECT COALESCE(JSON_ARRAYAGG(CAST(s.scope_value AS UNSIGNED)), JSON_ARRAY())
            FROM comp_edition_scope s
            WHERE s.edition_id = e.id AND s.scope_type = 'COLLEGE'
        ),
        'eligibleMajors', (
            SELECT COALESCE(JSON_ARRAYAGG(s.scope_value), JSON_ARRAY())
            FROM comp_edition_scope s
            WHERE s.edition_id = e.id AND s.scope_type = 'MAJOR'
        ),
        'eligibleGrades', (
            SELECT COALESCE(JSON_ARRAYAGG(s.scope_value), JSON_ARRAY())
            FROM comp_edition_scope s
            WHERE s.edition_id = e.id AND s.scope_type = 'GRADE'
        ),
        'quotas', (
            SELECT COALESCE(
                JSON_OBJECTAGG(CAST(q.college_id AS CHAR), q.quota),
                JSON_OBJECT()
            )
            FROM comp_edition_quota q
            WHERE q.edition_id = e.id
        )
    ),
    30
FROM comp_edition e
WHERE NOT EXISTS (
    SELECT 1 FROM comp_edition_rule_version v
    WHERE v.edition_id = e.id AND v.version_no = 1
);

UPDATE comp_team t
JOIN comp_edition_rule_version v
  ON v.edition_id = t.edition_id AND v.active = 1
SET t.rule_version_id = v.id
WHERE t.rule_version_id IS NULL;
