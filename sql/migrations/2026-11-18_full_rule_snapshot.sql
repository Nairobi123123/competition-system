-- 补全规则版本快照字段。
-- 旧版本无法还原历史配置，因此缺失字段回填为当前届次配置；新版本会完整冻结配置。

USE competition_system;

UPDATE comp_edition_rule_version v
JOIN comp_edition e ON e.id = v.edition_id
SET v.rule_json = JSON_SET(
    v.rule_json,
    '$.isTeam',
    IF(
        JSON_CONTAINS_PATH(v.rule_json, 'one', '$.isTeam') = 1,
        JSON_EXTRACT(v.rule_json, '$.isTeam'),
        COALESCE(e.is_team, 1)
    ),
    '$.minTeamSize',
    IF(
        JSON_CONTAINS_PATH(v.rule_json, 'one', '$.minTeamSize') = 1,
        JSON_EXTRACT(v.rule_json, '$.minTeamSize'),
        COALESCE(e.min_team_size, 1)
    ),
    '$.maxTeamSize',
    IF(
        JSON_CONTAINS_PATH(v.rule_json, 'one', '$.maxTeamSize') = 1,
        JSON_EXTRACT(v.rule_json, '$.maxTeamSize'),
        COALESCE(e.max_team_size, 3)
    ),
    '$.reviewExpertCount',
    IF(
        JSON_CONTAINS_PATH(v.rule_json, 'one', '$.reviewExpertCount') = 1,
        JSON_EXTRACT(v.rule_json, '$.reviewExpertCount'),
        COALESCE(e.review_expert_count, 1)
    ),
    '$.workEnd',
    IF(
        JSON_CONTAINS_PATH(v.rule_json, 'one', '$.workEnd') = 1,
        JSON_EXTRACT(v.rule_json, '$.workEnd'),
        IF(
            e.work_end IS NULL,
            JSON_EXTRACT('null', '$'),
            DATE_FORMAT(e.work_end, '%Y-%m-%dT%H:%i:%s')
        )
    )
);
