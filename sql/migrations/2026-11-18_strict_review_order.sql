-- 统一为“学院通过 → 提交作品 → 专家评审 → 学校推荐”。
-- 将尚未完成必需评审的已推荐队伍回退到学院通过阶段。

USE competition_system;

UPDATE comp_edition_rule_version
SET rule_json = JSON_SET(
    rule_json,
    '$.isTeam',
    CAST(JSON_UNQUOTE(JSON_UNQUOTE(JSON_EXTRACT(rule_json, '$.isTeam'))) AS UNSIGNED),
    '$.minTeamSize',
    CAST(JSON_UNQUOTE(JSON_UNQUOTE(JSON_EXTRACT(rule_json, '$.minTeamSize'))) AS UNSIGNED),
    '$.maxTeamSize',
    CAST(JSON_UNQUOTE(JSON_UNQUOTE(JSON_EXTRACT(rule_json, '$.maxTeamSize'))) AS UNSIGNED),
    '$.reviewExpertCount',
    CAST(JSON_UNQUOTE(JSON_UNQUOTE(JSON_EXTRACT(rule_json, '$.reviewExpertCount'))) AS UNSIGNED),
    '$.maxCompetitionsPerStudent',
    CAST(JSON_UNQUOTE(JSON_UNQUOTE(JSON_EXTRACT(rule_json, '$.maxCompetitionsPerStudent'))) AS UNSIGNED)
)
WHERE JSON_CONTAINS_PATH(rule_json, 'one', '$.isTeam') = 1;

UPDATE comp_team t
JOIN comp_edition e ON e.id = t.edition_id
LEFT JOIN comp_edition_rule_version v ON v.id = t.rule_version_id
LEFT JOIN comp_work w ON w.team_id = t.id
SET t.status = 'APPROVED',
    t.status_changed_at = CURRENT_TIMESTAMP
WHERE t.status = 'RECOMMENDED'
  AND (
      w.id IS NULL
      OR w.file_path IS NULL
      OR w.file_path = ''
      OR (
          SELECT COUNT(*)
          FROM comp_review_task r
          WHERE r.team_id = t.id
            AND r.status = 'COMPLETED'
      ) < COALESCE(
          NULLIF(
              CAST(JSON_UNQUOTE(JSON_EXTRACT(v.rule_json, '$.reviewExpertCount')) AS UNSIGNED),
              0
          ),
          e.review_expert_count,
          1
      )
  );
