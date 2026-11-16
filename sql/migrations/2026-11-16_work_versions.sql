-- 作品历史版本迁移
-- 为已有当前作品回填 v1 记录，后续上传由应用生成连续版本。

USE competition_system;

CREATE TABLE IF NOT EXISTS comp_work_version (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id         BIGINT NOT NULL,
  version_no      INT NOT NULL COMMENT '版本号，从1开始',
  work_title      VARCHAR(128),
  file_name       VARCHAR(255),
  file_path       VARCHAR(512),
  submitted_by    BIGINT COMMENT '提交人',
  submitted_at    DATETIME DEFAULT CURRENT_TIMESTAMP,
  status          VARCHAR(16) DEFAULT 'CURRENT' COMMENT 'CURRENT/HISTORY/VOIDED',
  UNIQUE KEY uk_work_version (team_id, version_no),
  KEY idx_work_version_team (team_id, version_no),
  KEY idx_work_version_path (file_path)
) COMMENT='作品版本历史';

INSERT INTO comp_work_version (
    team_id,
    version_no,
    work_title,
    file_name,
    file_path,
    submitted_by,
    submitted_at,
    status
)
SELECT
    w.team_id,
    COALESCE(w.version, 1),
    w.work_title,
    w.file_name,
    w.file_path,
    t.leader_id,
    COALESCE(w.submit_time, CURRENT_TIMESTAMP),
    'CURRENT'
FROM comp_work w
JOIN comp_team t ON t.id = w.team_id
WHERE w.file_path IS NOT NULL
  AND NOT EXISTS (
      SELECT 1
      FROM comp_work_version v
      WHERE v.team_id = w.team_id
        AND v.version_no = COALESCE(w.version, 1)
  );
