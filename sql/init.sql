-- ============================================================
-- 高校大学生学科竞赛管理系统 数据库脚本
-- DB: MySQL 8.x / 9.x
-- 字符集: utf8mb4
-- ============================================================

DROP DATABASE IF EXISTS competition_system;
CREATE DATABASE competition_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE competition_system;

-- ------------------------------------------------------------
-- 1. 组织架构：学院、专业
-- ------------------------------------------------------------
CREATE TABLE comp_college (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  name        VARCHAR(64) NOT NULL COMMENT '学院名称',
  short_name  VARCHAR(32) COMMENT '简称',
  dean        VARCHAR(32) COMMENT '院长/负责人',
  enabled     TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT='学院表';

CREATE TABLE comp_major (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  college_id  BIGINT NOT NULL,
  name        VARCHAR(64) NOT NULL COMMENT '专业名称',
  grade       VARCHAR(8) COMMENT '年级',
  enabled     TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time  DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT='专业表';

CREATE TABLE comp_system_config (
  config_key   VARCHAR(64) PRIMARY KEY,
  config_value VARCHAR(512) NOT NULL,
  update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT='系统配置';

CREATE TABLE comp_competition_category (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  name        VARCHAR(32) NOT NULL,
  enabled     TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  sort_order  INT NOT NULL DEFAULT 100,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_competition_category_name (name),
  KEY idx_competition_category_enabled_sort (enabled, sort_order)
) COMMENT='学校可配置的竞赛类别';

-- ------------------------------------------------------------
-- 2. 用户与角色
-- ------------------------------------------------------------
CREATE TABLE comp_user (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  username    VARCHAR(64) NOT NULL UNIQUE COMMENT '登录账号(学号/工号)',
  password    VARCHAR(128) NOT NULL DEFAULT '123456' COMMENT '密码(BCrypt)',
  real_name   VARCHAR(32) NOT NULL COMMENT '真实姓名',
  college_id  BIGINT COMMENT '所属学院(教师/学生)',
  major_id    BIGINT COMMENT '所属专业ID(学生)',
  major       VARCHAR(64) COMMENT '专业(学生)',
  grade       VARCHAR(8) COMMENT '年级(学生)，如2023',
  class_name  VARCHAR(64) COMMENT '班级',
  phone       VARCHAR(20),
  email       VARCHAR(64),
  user_type   VARCHAR(16) NOT NULL COMMENT 'STUDENT/TEACHER/COLLEGE_ADMIN/SCHOOL_ADMIN/EXPERT/SYS_ADMIN',
  status      TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
  token_version INT NOT NULL DEFAULT 0 COMMENT 'JWT版本，改密或重置后递增',
  must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT '1首次登录必须改密',
  create_time  DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT='用户表';

CREATE TABLE comp_user_role (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id     BIGINT NOT NULL,
  role_code   VARCHAR(32) NOT NULL COMMENT '角色编码',
  UNIQUE KEY uk_user_role (user_id, role_code)
) COMMENT='用户角色关联';

-- ------------------------------------------------------------
-- 3. 竞赛档案 + 届次
-- ------------------------------------------------------------
CREATE TABLE competition (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  name            VARCHAR(128) NOT NULL COMMENT '竞赛名称',
  category        VARCHAR(32) NOT NULL COMMENT '引用启用的竞赛类别',
  level           VARCHAR(16) NOT NULL COMMENT '国家级/省级/校级',
  organizer       VARCHAR(128) COMMENT '主办单位',
  description     TEXT COMMENT '竞赛简介',
  rules           TEXT COMMENT '竞赛规则',
  attachment_name VARCHAR(255) COMMENT '竞赛附件原始文件名',
  attachment_path VARCHAR(512) COMMENT '竞赛附件受保护存储路径',
  status          VARCHAR(16) DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/CLOSED',
  create_by       BIGINT,
  create_time      DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT='竞赛档案表';

CREATE TABLE comp_edition (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  competition_id  BIGINT NOT NULL,
  year            VARCHAR(8) NOT NULL COMMENT '届次年份 如2026',
  edition_name    VARCHAR(128) COMMENT '届次名称 如 第十八届蓝桥杯',
  register_start DATETIME COMMENT '报名开始',
  register_end    DATETIME COMMENT '报名截止',
  work_end        DATETIME COMMENT '作品提交截止',
  min_team_size   INT DEFAULT 1 COMMENT '队伍最少人数',
  max_team_size   INT DEFAULT 3 COMMENT '队伍最大人数',
  is_team         TINYINT DEFAULT 1 COMMENT '1团队赛 0个人赛',
  review_expert_count INT DEFAULT 1 COMMENT '每支作品需要评审的专家人数',
  cross_college_allowed TINYINT DEFAULT 0 COMMENT '是否允许跨学院组队',
  max_competitions_per_student INT DEFAULT 0 COMMENT '每名学生同时参加赛事上限，0表示不限制',
  budget          DECIMAL(10,2) DEFAULT 10000.00 COMMENT '该届次总经费预算',
  status          VARCHAR(16) DEFAULT 'NOT_STARTED' COMMENT 'NOT_STARTED/REGISTERING/IN_PROGRESS/ENDED',
  create_time      DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT='竞赛届次表';

CREATE TABLE comp_edition_scope (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id  BIGINT NOT NULL,
  scope_type  VARCHAR(16) NOT NULL COMMENT 'COLLEGE/MAJOR/GRADE',
  scope_value VARCHAR(64) NOT NULL,
  UNIQUE KEY uk_edition_scope (edition_id, scope_type, scope_value),
  KEY idx_edition_scope_type (edition_id, scope_type)
) COMMENT='竞赛届次参赛资格范围';

CREATE TABLE comp_edition_quota (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id  BIGINT NOT NULL,
  college_id  BIGINT NOT NULL,
  quota       INT NOT NULL COMMENT '学院推荐队伍名额',
  UNIQUE KEY uk_edition_college_quota (edition_id, college_id)
) COMMENT='竞赛届次学院名额';

CREATE TABLE comp_edition_rule_version (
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

-- ------------------------------------------------------------
-- 4. 通知公告
-- ------------------------------------------------------------
CREATE TABLE comp_notice (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id  BIGINT COMMENT '关联届次(可空=全站通知)',
  title       VARCHAR(128) NOT NULL,
  content     TEXT,
  publisher_id BIGINT,
  status      VARCHAR(16) DEFAULT 'PUBLISHED',
  create_time  DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT='通知公告';

CREATE TABLE comp_notice_target (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  notice_id   BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL COMMENT 'COLLEGE/MAJOR/GRADE',
  target_value VARCHAR(64) NOT NULL,
  UNIQUE KEY uk_notice_target (notice_id, target_type, target_value),
  KEY idx_notice_target (target_type, target_value)
) COMMENT='通知接收范围';

-- ------------------------------------------------------------
-- 5. 报名：队伍 + 队员 + 指导教师
-- ------------------------------------------------------------
CREATE TABLE comp_team (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id      BIGINT NOT NULL,
  rule_version_id BIGINT COMMENT '报名使用的资格规则版本',
  team_name       VARCHAR(64) NOT NULL,
  leader_id       BIGINT NOT NULL COMMENT '队长用户ID',
  college_id      BIGINT NOT NULL COMMENT '所属学院(队长所在学院)',
  status          VARCHAR(16) DEFAULT 'PENDING_MEMBER'
                  COMMENT 'PENDING_MEMBER组队中/PENDING_TEACHER待老师确认/PENDING_COLLEGE待学院审核/APPROVED已通过/RECOMMENDED已推荐/REJECTED已驳回/CANCELED已取消',
  reject_reason   VARCHAR(255),
  teacher_id      BIGINT COMMENT '指导教师用户ID',
  teacher_confirm TINYINT DEFAULT 0 COMMENT '教师是否确认 0否 1是',
  status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  create_time      DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_team_teacher_status (teacher_id, status),
  KEY idx_team_college_status (college_id, status)
) COMMENT='参赛队伍表';

CREATE TABLE comp_team_member (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id     BIGINT NOT NULL,
  edition_id  BIGINT NOT NULL,
  user_id     BIGINT NOT NULL,
  role_in_team VARCHAR(16) DEFAULT 'MEMBER' COMMENT 'LEADER/MEMBER',
  status      VARCHAR(16) NOT NULL DEFAULT 'ACCEPTED'
              COMMENT 'PENDING待接受/ACCEPTED已接受/REJECTED已拒绝/REMOVED已移除/CANCELED已取消',
  invite_by   BIGINT,
  member_rank INT NOT NULL DEFAULT 1 COMMENT '成员排名，从1开始',
  credit_ratio DECIMAL(5,2) DEFAULT 1.00 COMMENT '学分分配比例(队长可配)',
  invite_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  respond_time DATETIME,
  join_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
  active_edition_id BIGINT GENERATED ALWAYS AS (
    CASE WHEN status IN ('PENDING', 'ACCEPTED') THEN edition_id ELSE NULL END
  ) STORED,
  UNIQUE KEY uk_team_user (team_id, user_id),
  UNIQUE KEY uk_member_active_edition (user_id, active_edition_id),
  KEY idx_member_user (user_id)
) COMMENT='队伍成员';

-- ------------------------------------------------------------
-- 6. 作品提交
-- ------------------------------------------------------------
CREATE TABLE comp_work (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id         BIGINT NOT NULL,
  work_title      VARCHAR(128),
  file_path       VARCHAR(512) COMMENT '作品文件路径',
  file_name       VARCHAR(255),
  submit_time     DATETIME,
  version         INT DEFAULT 1,
  UNIQUE KEY uk_team (team_id)
) COMMENT='参赛作品';

CREATE TABLE comp_work_version (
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

-- ------------------------------------------------------------
-- 7. 评审
-- ------------------------------------------------------------
CREATE TABLE comp_review_task (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id      BIGINT NOT NULL,
  expert_id       BIGINT NOT NULL COMMENT '评审专家用户ID',
  team_id         BIGINT NOT NULL,
  status          VARCHAR(16) DEFAULT 'PENDING' COMMENT 'PENDING/COMPLETED',
  score           DECIMAL(6,2) COMMENT '总分',
  comment         TEXT COMMENT '评语',
  create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
  submit_time     DATETIME,
  UNIQUE KEY uk_expert_team (expert_id, team_id),
  KEY idx_review_expert_status (expert_id, status),
  KEY idx_review_team_status (team_id, status)
) COMMENT='评审任务';

-- ------------------------------------------------------------
-- 8. 获奖登记
-- ------------------------------------------------------------
CREATE TABLE comp_award (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  edition_id      BIGINT NOT NULL,
  team_id         BIGINT NOT NULL,
  award_level     VARCHAR(32) NOT NULL COMMENT '国家级一等奖/省级二等奖/校级三等奖...',
  award_rank      VARCHAR(16) COMMENT '特等奖/一等奖/二等奖/三等奖',
  certificate_path VARCHAR(512) COMMENT '证书扫描件',
  status          VARCHAR(16) DEFAULT 'PENDING_COLLEGE'
                  COMMENT 'PENDING_COLLEGE院级初核/PENDING_SCHOOL学校复核/APPROVED已认定/REJECTED已驳回',
  college_audit_by BIGINT,
  school_audit_by   BIGINT,
  audit_note      VARCHAR(255),
  status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  create_time      DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_award_team (team_id),
  KEY idx_award_status (status, id)
) COMMENT='获奖记录';

-- ------------------------------------------------------------
-- 9. 学分认定
-- ------------------------------------------------------------
CREATE TABLE comp_credit_rule (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  award_level     VARCHAR(32) NOT NULL COMMENT '对应获奖级别',
  credit_value    DECIMAL(4,1) NOT NULL COMMENT '学分值',
  remark          VARCHAR(128)
) COMMENT='学分认定规则';

CREATE TABLE comp_credit_app (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  award_id        BIGINT ,
  user_id         BIGINT NOT NULL COMMENT '申请学分的学生',
  team_id         BIGINT ,
  source_type     VARCHAR(16) NOT NULL DEFAULT 'INTERNAL' COMMENT 'INTERNAL/EXTERNAL',
  external_competition VARCHAR(128) COMMENT '校外竞赛名称',
  external_award_level VARCHAR(32) COMMENT '校外获奖等级',
  certificate_path VARCHAR(512) COMMENT '证书文件路径',
  certificate_date DATE COMMENT '证书取得日期',
  credit_apply    DECIMAL(4,1) COMMENT '申请学分',
  status          VARCHAR(16) DEFAULT 'PENDING_COLLEGE'
                  COMMENT 'PENDING_COLLEGE/PENDING_SCHOOL/APPROVED/REJECTED',
  college_audit_by BIGINT,
  school_audit_by BIGINT,
  approved_credit DECIMAL(4,1) COMMENT '最终认定学分',
  audit_note      VARCHAR(255),
  status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  create_time      DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_credit_award_user (award_id, user_id),
  UNIQUE KEY uk_credit_external_cert (user_id, certificate_path),
  KEY idx_credit_status (status, id)
) COMMENT='学分认定申请';

-- ------------------------------------------------------------
-- 10. 消息通知 + 操作日志
-- ------------------------------------------------------------
CREATE TABLE comp_message (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id     BIGINT NOT NULL COMMENT '接收人',
  title       VARCHAR(128),
  content     VARCHAR(512),
  type        VARCHAR(32) COMMENT 'SYSTEM/REG/AWARD/CREDIT/REVIEW',
  is_read     TINYINT DEFAULT 0,
  ref_id      BIGINT COMMENT '关联业务ID',
  create_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_message_user_read (user_id, is_read)
) COMMENT='站内消息';

CREATE TABLE comp_reminder_record (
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

CREATE TABLE comp_audit_log (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id     BIGINT,
  action      VARCHAR(64) COMMENT '操作类型',
  biz_type    VARCHAR(32) COMMENT '业务类型',
  biz_id      BIGINT,
  detail      VARCHAR(512),
  ip          VARCHAR(64),
  create_time  DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT='操作日志';

-- 11.经费报销申请
-- ------------------------------------------------------------
-- 11.经费报销申请
-- ------------------------------------------------------------
CREATE TABLE comp_fund_app (
                               id              BIGINT PRIMARY KEY AUTO_INCREMENT,
                               team_id         BIGINT NOT NULL COMMENT '关联的队伍ID',
                               team_name       VARCHAR(64) COMMENT '队伍名称',
                               applicant_id    BIGINT NOT NULL COMMENT '申请人用户ID',
                               fund_type       VARCHAR(32) NOT NULL COMMENT '类型(报名费/交通费/住宿费/资料费)',
                               amount          DECIMAL(10,2) NOT NULL COMMENT '申请金额',
                               description     VARCHAR(255) COMMENT '费用明细说明',
                               invoice_path    VARCHAR(512) COMMENT '发票/凭证图片路径',
                               status          VARCHAR(32) DEFAULT 'PENDING_TEACHER' COMMENT 'PENDING_TEACHER/PENDING_COLLEGE/PENDING_SCHOOL/APPROVED/REJECTED/PAID',
                               audit_note      VARCHAR(255) COMMENT '审批意见/驳回原因',
                               bank_name       VARCHAR(64) COMMENT '开户行',          -- 🔥 新增
                               bank_account    VARCHAR(64) COMMENT '银行卡号',        -- 🔥 新增
                               paid_at         DATETIME COMMENT '模拟打款完成时间',
                               paid_by         BIGINT COMMENT '模拟打款操作人',
                               payment_note    VARCHAR(255) COMMENT '支付批次或备注',
                               status_changed_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
                               create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
                               UNIQUE KEY uk_fund_invoice (invoice_path),
                               KEY idx_fund_status (status, id)
) COMMENT='经费报销申请表';


-- ============================================================
-- 种子数据
-- ============================================================

-- 学院
INSERT INTO comp_college (id, name, short_name) VALUES
                                                    (1,'软件学院','软院'),
                                                    (2,'计算机与信息工程学院','计信'),
                                                    (3,'机电工程学院','机电'),
                                                    (4,'经济管理学院','经管');

-- 专业
INSERT INTO comp_major (college_id, name, grade) VALUES
                                                     (1,'软件工程','2023'),(1,'软件工程','2024'),(1,'数据科学','2023'),
                                                     (2,'计算机科学与技术','2023'),(2,'网络工程','2024'),
                                                     (3,'机械设计制造','2023'),(4,'财务管理','2023');

INSERT INTO comp_system_config (config_key, config_value) VALUES
    ('school_name', '泉州信息工程学院');

INSERT INTO comp_competition_category (name, enabled, sort_order) VALUES
    ('创新创业', 1, 10),
    ('学科专业', 1, 20),
    ('科技学术', 1, 30),
    ('技能', 1, 40),
    ('文体艺术', 1, 50);

-- 用户
INSERT INTO comp_user (id, username, password, real_name, college_id, major, grade, class_name, user_type) VALUES
                                                                                                        (1,'2023001','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','吴灼斌',1,'软件工程','2023','软工2301','STUDENT'),
                                                                                                        (2,'2023002','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','林晓雨',1,'软件工程','2023','软工2301','STUDENT'),
                                                                                                        (3,'2023003','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','张子豪',1,'软件工程','2023','软工2302','STUDENT'),
                                                                                                        (4,'2023004','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','陈雨欣',2,'计算机科学与技术','2023','计科2301','STUDENT'),
                                                                                                        (10,'t001','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','陈建国',1,'软件工程',NULL,NULL,'TEACHER'),
                                                                                                        (11,'t002','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','李慧敏',1,'软件工程',NULL,NULL,'TEACHER'),
                                                                                                        (20,'c001','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','王教学',1,NULL,NULL,NULL,'COLLEGE_ADMIN'),
                                                                                                        (30,'s001','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','赵处长',NULL,NULL,NULL,NULL,'SCHOOL_ADMIN'),
                                                                                                        (40,'e001','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','周教授',NULL,NULL,NULL,NULL,'EXPERT'),
                                                                                                        (41,'e002','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','林教授',NULL,NULL,NULL,NULL,'EXPERT'),
                                                                                                        (50,'admin','$2a$10$rJwPxFLBVGXebIhoz0AfxeuTknIwpFrNanPM0UobE1XRTcpGulADm','系统管理员',NULL,NULL,NULL,NULL,'SYS_ADMIN');

-- 角色关联
INSERT INTO comp_user_role (user_id, role_code) VALUES
                                                    (1,'STUDENT'),(2,'STUDENT'),(3,'STUDENT'),(4,'STUDENT'),
                                                    (10,'TEACHER'),(11,'TEACHER'),
                                                    (20,'COLLEGE_ADMIN'),(30,'SCHOOL_ADMIN'),(40,'EXPERT'),(41,'EXPERT'),(50,'SYS_ADMIN');

-- 竞赛档案
INSERT INTO competition (id, name, category, level, organizer, description, status) VALUES
                                                                                        (1,'蓝桥杯全国软件和信息技术专业人才大赛','学科专业','国家级','工业和信息化部人才交流中心','全国普通高校学科竞赛排行榜赛事，分C/C++、Java、Python等组别','PUBLISHED'),
                                                                                        (2,'中国大学生计算机设计大赛','学科专业','国家级','教育部高等学校计算机类专业教学指导委员会','考察学生设计与实践能力','PUBLISHED'),
                                                                                        (3,'校级大学生程序设计竞赛','学科专业','校级','福州信息工程学院教务处','校内选拔赛，优秀者推荐参加省级比赛','PUBLISHED');

-- 届次（🔥 这里给校赛的预算设成 500 元，方便演示超支拦截）
INSERT INTO comp_edition (id, competition_id, year, edition_name, register_start, register_end, work_end, min_team_size, max_team_size, is_team, review_expert_count, cross_college_allowed, max_competitions_per_student, budget, status) VALUES
                                                                                                                                                      (1,1,'2026','第十八届蓝桥杯','2026-10-20 00:00:00','2026-12-31 23:59:59',NULL,1,1,0,1,0,0, 10000.00, 'REGISTERING'),
                                                                                                                                                      (2,2,'2026','2026年中国大学生计算机设计大赛','2026-11-01 00:00:00','2026-12-31 23:59:59','2027-03-01 23:59:59',2,3,1,2,0,0, 20000.00, 'REGISTERING'),
                                                                                                                                                      (3,3,'2026','2026年校程序设计竞赛','2026-09-01 00:00:00','2026-09-30 23:59:59','2026-10-15 23:59:59',1,3,1,1,0,0, 500.00, 'ENDED');

-- 通知
INSERT INTO comp_notice (edition_id, title, content, publisher_id) VALUES
                                                                       (1,'关于组织参加第十八届蓝桥杯的通知','各学院：今年我校继续组织学生参加蓝桥杯大赛，请有意向的同学在系统内报名登记，学院审核后统一参加国赛官网报名。',30),
                                                                       (NULL,'系统试运行通知','竞赛管理系统已上线试运行，如有问题请联系教务处赵处长。',30);

-- 学分规则
INSERT INTO comp_credit_rule (award_level, credit_value, remark) VALUES
                                                                     ('国家级一等奖',4.0,'第一课堂学分'),
                                                                     ('国家级二等奖',3.0,''),
                                                                     ('国家级三等奖',2.0,''),
                                                                     ('省级一等奖',2.5,''),
                                                                     ('省级二等奖',2.0,''),
                                                                     ('省级三等奖',1.5,''),
                                                                     ('校级一等奖',1.0,''),
                                                                     ('校级二等奖',0.5,'');

-- ============================================================
-- 演示数据
-- ============================================================

-- 1. 代码战神队（用于分配专家和报销）
INSERT INTO comp_team (id, edition_id, team_name, leader_id, college_id, status, teacher_id, teacher_confirm) VALUES
    (1, 3, '代码战神队', 1, 1, 'APPROVED', 10, 1);
INSERT INTO comp_team_member (team_id, edition_id, user_id, role_in_team, status, invite_by, member_rank, credit_ratio, respond_time) VALUES
    (1, 3, 1, 'LEADER', 'ACCEPTED', 1, 1, 1.00, NOW()),
    (1, 3, 2, 'MEMBER', 'ACCEPTED', 1, 2, 1.00, NOW()),
    (1, 3, 3, 'MEMBER', 'ACCEPTED', 1, 3, 1.00, NOW());
INSERT INTO comp_work (team_id, work_title, file_name, file_path, submit_time, version) VALUES
    (1, '校园二手交易平台设计与实现', 'final.zip', 'works/demo.pdf', '2026-10-10 14:30:00', 1);

-- 2. 算法梦之队（用于演示登记获奖）
INSERT INTO comp_team (id, edition_id, team_name, leader_id, college_id, status, teacher_id, teacher_confirm) VALUES
    (2, 3, '算法梦之队', 4, 2, 'APPROVED', 11, 1);
INSERT INTO comp_team_member (team_id, edition_id, user_id, role_in_team, status, invite_by, member_rank, credit_ratio, respond_time) VALUES
    (2, 3, 4, 'LEADER', 'ACCEPTED', 4, 1, 1.00, NOW());
INSERT INTO comp_work (team_id, work_title, file_name, file_path, submit_time, version) VALUES
    (2, '智能推荐算法设计', '论文.pdf', 'works/demo2.pdf', '2026-10-11 10:00:00', 1);
INSERT INTO comp_work_version (team_id, version_no, work_title, file_name, file_path, submitted_by, submitted_at, status) VALUES
    (1, 1, '校园二手交易平台设计与实现', 'final.zip', 'works/demo.pdf', 1, '2026-10-10 14:30:00', 'CURRENT'),
    (2, 1, '智能推荐算法设计', '论文.pdf', 'works/demo2.pdf', 4, '2026-10-11 10:00:00', 'CURRENT');
INSERT INTO comp_review_task (edition_id, expert_id, team_id, status, score, comment, submit_time) VALUES
    (3, 40, 2, 'COMPLETED', 92.50, '算法创新性强，代码规范，建议推荐至省赛。', '2026-10-20 09:30:00');

UPDATE comp_user u
JOIN (
    SELECT college_id, name, MIN(id) AS major_id
    FROM comp_major
    GROUP BY college_id, name
) m ON m.college_id = u.college_id AND m.name = u.major
SET u.major_id = m.major_id
WHERE u.user_type = 'STUDENT';

UPDATE comp_major m
JOIN (
    SELECT college_id, name, MIN(id) AS major_id
    FROM comp_major
    GROUP BY college_id, name
) canonical ON canonical.college_id = m.college_id AND canonical.name = m.name
SET m.enabled = IF(m.id = canonical.major_id, 1, 0);

-- 核心引用完整性和业务值约束
ALTER TABLE comp_major
    ADD CONSTRAINT fk_major_college FOREIGN KEY (college_id) REFERENCES comp_college(id),
    ADD CONSTRAINT chk_major_enabled CHECK (enabled IN (0, 1));
ALTER TABLE comp_college
    ADD CONSTRAINT chk_college_enabled CHECK (enabled IN (0, 1));
ALTER TABLE comp_user
    ADD CONSTRAINT fk_user_college FOREIGN KEY (college_id) REFERENCES comp_college(id),
    ADD CONSTRAINT fk_user_major FOREIGN KEY (major_id) REFERENCES comp_major(id),
    ADD CONSTRAINT chk_user_status CHECK (status IN (0, 1)),
    ADD CONSTRAINT chk_user_must_change CHECK (must_change_password IN (0, 1));
ALTER TABLE comp_user_role
    ADD CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES comp_user(id);
ALTER TABLE comp_edition
    ADD CONSTRAINT fk_edition_competition FOREIGN KEY (competition_id) REFERENCES competition(id),
    ADD CONSTRAINT chk_edition_team_size CHECK (min_team_size >= 1 AND max_team_size >= min_team_size),
    ADD CONSTRAINT chk_edition_review_count CHECK (review_expert_count BETWEEN 1 AND 9),
    ADD CONSTRAINT chk_edition_max_competitions CHECK (max_competitions_per_student BETWEEN 0 AND 20),
    ADD CONSTRAINT chk_edition_budget CHECK (budget >= 0);
ALTER TABLE comp_edition_scope
    ADD CONSTRAINT fk_scope_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id);
ALTER TABLE comp_edition_quota
    ADD CONSTRAINT fk_quota_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id),
    ADD CONSTRAINT fk_quota_college FOREIGN KEY (college_id) REFERENCES comp_college(id),
    ADD CONSTRAINT chk_quota_value CHECK (quota >= 0);
ALTER TABLE comp_edition_rule_version
    ADD CONSTRAINT fk_rule_version_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id);
ALTER TABLE comp_notice
    ADD CONSTRAINT fk_notice_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id),
    ADD CONSTRAINT fk_notice_publisher FOREIGN KEY (publisher_id) REFERENCES comp_user(id);
ALTER TABLE comp_notice_target
    ADD CONSTRAINT fk_notice_target_notice FOREIGN KEY (notice_id) REFERENCES comp_notice(id);
ALTER TABLE comp_team
    ADD CONSTRAINT fk_team_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id),
    ADD CONSTRAINT fk_team_rule_version FOREIGN KEY (rule_version_id) REFERENCES comp_edition_rule_version(id),
    ADD CONSTRAINT fk_team_leader FOREIGN KEY (leader_id) REFERENCES comp_user(id),
    ADD CONSTRAINT fk_team_college FOREIGN KEY (college_id) REFERENCES comp_college(id),
    ADD CONSTRAINT fk_team_teacher FOREIGN KEY (teacher_id) REFERENCES comp_user(id);
ALTER TABLE comp_team_member
    ADD CONSTRAINT fk_member_team FOREIGN KEY (team_id) REFERENCES comp_team(id),
    ADD CONSTRAINT fk_member_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id),
    ADD CONSTRAINT fk_member_user FOREIGN KEY (user_id) REFERENCES comp_user(id),
    ADD CONSTRAINT fk_member_inviter FOREIGN KEY (invite_by) REFERENCES comp_user(id),
    ADD CONSTRAINT chk_member_rank CHECK (member_rank >= 1),
    ADD CONSTRAINT chk_member_credit_ratio CHECK (credit_ratio >= 0);
ALTER TABLE comp_work
    ADD CONSTRAINT fk_work_team FOREIGN KEY (team_id) REFERENCES comp_team(id);
ALTER TABLE comp_work_version
    ADD CONSTRAINT fk_work_version_team FOREIGN KEY (team_id) REFERENCES comp_team(id),
    ADD CONSTRAINT fk_work_version_submitter FOREIGN KEY (submitted_by) REFERENCES comp_user(id);
ALTER TABLE comp_review_task
    ADD CONSTRAINT fk_review_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id),
    ADD CONSTRAINT fk_review_expert FOREIGN KEY (expert_id) REFERENCES comp_user(id),
    ADD CONSTRAINT fk_review_team FOREIGN KEY (team_id) REFERENCES comp_team(id),
    ADD CONSTRAINT chk_review_score CHECK (score IS NULL OR score BETWEEN 0 AND 100);
ALTER TABLE comp_award
    ADD CONSTRAINT fk_award_edition FOREIGN KEY (edition_id) REFERENCES comp_edition(id),
    ADD CONSTRAINT fk_award_team FOREIGN KEY (team_id) REFERENCES comp_team(id),
    ADD CONSTRAINT fk_award_college_auditor FOREIGN KEY (college_audit_by) REFERENCES comp_user(id),
    ADD CONSTRAINT fk_award_school_auditor FOREIGN KEY (school_audit_by) REFERENCES comp_user(id);
ALTER TABLE comp_credit_app
    ADD CONSTRAINT fk_credit_award FOREIGN KEY (award_id) REFERENCES comp_award(id),
    ADD CONSTRAINT fk_credit_user FOREIGN KEY (user_id) REFERENCES comp_user(id),
    ADD CONSTRAINT fk_credit_team FOREIGN KEY (team_id) REFERENCES comp_team(id),
    ADD CONSTRAINT fk_credit_college_auditor FOREIGN KEY (college_audit_by) REFERENCES comp_user(id),
    ADD CONSTRAINT fk_credit_school_auditor FOREIGN KEY (school_audit_by) REFERENCES comp_user(id),
    ADD CONSTRAINT chk_credit_apply CHECK (credit_apply >= 0),
    ADD CONSTRAINT chk_credit_approved CHECK (approved_credit IS NULL OR approved_credit >= 0);
ALTER TABLE comp_message
    ADD CONSTRAINT fk_message_user FOREIGN KEY (user_id) REFERENCES comp_user(id);
ALTER TABLE comp_reminder_record
    ADD CONSTRAINT fk_reminder_user FOREIGN KEY (user_id) REFERENCES comp_user(id);
ALTER TABLE comp_audit_log
    ADD CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES comp_user(id);
ALTER TABLE comp_fund_app
    ADD CONSTRAINT fk_fund_team FOREIGN KEY (team_id) REFERENCES comp_team(id),
    ADD CONSTRAINT fk_fund_applicant FOREIGN KEY (applicant_id) REFERENCES comp_user(id),
    ADD CONSTRAINT chk_fund_amount CHECK (amount > 0);
