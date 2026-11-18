-- 修正旧快照中把 SQL NULL 写成字符串 "null" 的作品截止时间。

USE competition_system;

UPDATE comp_edition_rule_version
SET rule_json = JSON_SET(
    rule_json,
    '$.workEnd',
    JSON_EXTRACT('null', '$')
)
WHERE JSON_CONTAINS_PATH(rule_json, 'one', '$.workEnd') = 1
  AND LOWER(TRIM(JSON_UNQUOTE(JSON_EXTRACT(rule_json, '$.workEnd')))) = 'null';
