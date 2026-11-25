-- Competition system production schema
-- Generated from the latest migrated schema with no business data.
-- Run only against a new or empty competition_system database.


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `competition_system` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `competition_system`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_audit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `action` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '操作类型',
  `biz_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '业务类型',
  `biz_id` bigint DEFAULT NULL,
  `detail` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `ip` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_audit_user` (`user_id`),
  CONSTRAINT `fk_audit_user` FOREIGN KEY (`user_id`) REFERENCES `comp_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作日志';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_award` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint NOT NULL,
  `team_id` bigint NOT NULL,
  `award_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '国家级一等奖/省级二等奖/校级三等奖...',
  `award_rank` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '特等奖/一等奖/二等奖/三等奖',
  `certificate_path` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '证书扫描件',
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'PENDING_COLLEGE' COMMENT 'PENDING_COLLEGE院级核验/APPROVED已认定/REJECTED已驳回',
  `college_audit_by` bigint DEFAULT NULL,
  `school_audit_by` bigint DEFAULT NULL,
  `audit_note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status_changed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_award_team` (`team_id`),
  KEY `idx_award_status` (`status`,`id`),
  KEY `fk_award_edition` (`edition_id`),
  KEY `fk_award_college_auditor` (`college_audit_by`),
  KEY `fk_award_school_auditor` (`school_audit_by`),
  CONSTRAINT `fk_award_college_auditor` FOREIGN KEY (`college_audit_by`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_award_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`),
  CONSTRAINT `fk_award_school_auditor` FOREIGN KEY (`school_audit_by`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_award_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='获奖记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_college` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '学院名称',
  `short_name` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '简称',
  `dean` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '院长/负责人',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_college_enabled` CHECK ((`enabled` in (0,1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学院表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_competition_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `sort_order` int NOT NULL DEFAULT '100',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_competition_category_name` (`name`),
  KEY `idx_competition_category_enabled_sort` (`enabled`,`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学校可配置的竞赛类别';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_credit_app` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `award_id` bigint DEFAULT NULL,
  `user_id` bigint NOT NULL COMMENT '申请学分的学生',
  `team_id` bigint DEFAULT NULL,
  `source_type` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'INTERNAL' COMMENT 'INTERNAL/EXTERNAL',
  `external_competition` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '校外竞赛名称',
  `external_award_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '校外获奖等级',
  `certificate_path` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '证书文件路径',
  `certificate_date` date DEFAULT NULL COMMENT '证书取得日期',
  `credit_apply` decimal(4,1) DEFAULT NULL COMMENT '申请学分',
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'PENDING_COLLEGE' COMMENT 'PENDING_COLLEGE/PENDING_SCHOOL/APPROVED/REJECTED',
  `college_audit_by` bigint DEFAULT NULL,
  `school_audit_by` bigint DEFAULT NULL,
  `approved_credit` decimal(4,1) DEFAULT NULL COMMENT '最终认定学分',
  `audit_note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status_changed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_award_user` (`award_id`,`user_id`),
  UNIQUE KEY `uk_credit_external_cert` (`user_id`,`certificate_path`),
  KEY `idx_credit_status` (`status`,`id`),
  KEY `fk_credit_team` (`team_id`),
  KEY `fk_credit_college_auditor` (`college_audit_by`),
  KEY `fk_credit_school_auditor` (`school_audit_by`),
  CONSTRAINT `fk_credit_award` FOREIGN KEY (`award_id`) REFERENCES `comp_award` (`id`),
  CONSTRAINT `fk_credit_college_auditor` FOREIGN KEY (`college_audit_by`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_credit_school_auditor` FOREIGN KEY (`school_audit_by`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_credit_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`),
  CONSTRAINT `fk_credit_user` FOREIGN KEY (`user_id`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `chk_credit_apply` CHECK ((`credit_apply` >= 0)),
  CONSTRAINT `chk_credit_approved` CHECK (((`approved_credit` is null) or (`approved_credit` >= 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学分认定申请';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_credit_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `award_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '对应获奖级别',
  `credit_value` decimal(4,1) NOT NULL COMMENT '学分值',
  `remark` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学分认定规则';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_edition` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `competition_id` bigint NOT NULL,
  `year` varchar(8) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '届次年份 如2026',
  `edition_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '届次名称 如 第十八届蓝桥杯',
  `register_start` datetime DEFAULT NULL COMMENT '报名开始',
  `register_end` datetime DEFAULT NULL COMMENT '报名截止',
  `work_end` datetime DEFAULT NULL COMMENT '作品提交截止',
  `min_team_size` int DEFAULT '1' COMMENT '队伍最少人数',
  `max_team_size` int DEFAULT '3' COMMENT '队伍最大人数',
  `is_team` tinyint DEFAULT '1' COMMENT '1团队赛 0个人赛',
  `review_expert_count` int DEFAULT '1' COMMENT '每支作品需要评审的专家人数',
  `cross_college_allowed` tinyint DEFAULT '0' COMMENT '是否允许跨学院组队',
  `max_competitions_per_student` int DEFAULT '0' COMMENT '每名学生同时参加赛事上限，0表示不限',
  `budget` decimal(10,2) DEFAULT '10000.00' COMMENT '该届次总经费预算',
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'NOT_STARTED' COMMENT 'NOT_STARTED/REGISTERING/IN_PROGRESS/ENDED',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_edition_competition` (`competition_id`),
  CONSTRAINT `fk_edition_competition` FOREIGN KEY (`competition_id`) REFERENCES `competition` (`id`),
  CONSTRAINT `chk_edition_budget` CHECK ((`budget` >= 0)),
  CONSTRAINT `chk_edition_max_competitions` CHECK ((`max_competitions_per_student` between 0 and 20)),
  CONSTRAINT `chk_edition_review_count` CHECK ((`review_expert_count` between 1 and 9)),
  CONSTRAINT `chk_edition_team_size` CHECK (((`min_team_size` >= 1) and (`max_team_size` >= `min_team_size`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛届次表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_edition_quota` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint NOT NULL,
  `college_id` bigint NOT NULL,
  `quota` int NOT NULL COMMENT '学院推荐队伍名额',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_edition_college_quota` (`edition_id`,`college_id`),
  KEY `fk_quota_college` (`college_id`),
  CONSTRAINT `fk_quota_college` FOREIGN KEY (`college_id`) REFERENCES `comp_college` (`id`),
  CONSTRAINT `fk_quota_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`),
  CONSTRAINT `chk_quota_value` CHECK ((`quota` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛届次学院名额';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_edition_rule_version` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint NOT NULL,
  `version_no` int NOT NULL,
  `active` tinyint NOT NULL DEFAULT '1',
  `rule_json` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_edition_rule_version` (`edition_id`,`version_no`),
  KEY `idx_edition_rule_active` (`edition_id`,`active`),
  CONSTRAINT `fk_rule_version_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛届次资格规则版本';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_edition_scope` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint NOT NULL,
  `scope_type` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'COLLEGE/MAJOR/GRADE',
  `scope_value` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_edition_scope` (`edition_id`,`scope_type`,`scope_value`),
  KEY `idx_edition_scope_type` (`edition_id`,`scope_type`),
  CONSTRAINT `fk_scope_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛届次参赛资格范围';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_fund_app` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `team_id` bigint NOT NULL COMMENT '关联的队伍ID',
  `team_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '队伍名称',
  `applicant_id` bigint NOT NULL COMMENT '申请人用户ID',
  `fund_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '类型(报名费/交通费/住宿费/资料费)',
  `amount` decimal(10,2) NOT NULL COMMENT '申请金额',
  `description` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '费用明细说明',
  `invoice_path` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '发票/凭证图片路径',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT 'PENDING_TEACHER' COMMENT 'PENDING_TEACHER/PENDING_COLLEGE/PENDING_SCHOOL/APPROVED/REJECTED',
  `audit_note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '审批意见/驳回原因',
  `bank_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '开户行',
  `bank_account` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '银行卡号',
  `paid_at` datetime DEFAULT NULL COMMENT '模拟打款完成时间',
  `paid_by` bigint DEFAULT NULL COMMENT '模拟打款操作人',
  `payment_note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '支付批次或备注',
  `status_changed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fund_invoice` (`invoice_path`),
  KEY `idx_fund_status` (`status`,`id`),
  KEY `fk_fund_team` (`team_id`),
  KEY `fk_fund_applicant` (`applicant_id`),
  CONSTRAINT `fk_fund_applicant` FOREIGN KEY (`applicant_id`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_fund_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`),
  CONSTRAINT `chk_fund_amount` CHECK ((`amount` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='经费报销申请表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_major` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `college_id` bigint NOT NULL,
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '专业名称',
  `grade` varchar(8) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '年级',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_major_college` (`college_id`),
  CONSTRAINT `fk_major_college` FOREIGN KEY (`college_id`) REFERENCES `comp_college` (`id`),
  CONSTRAINT `chk_major_enabled` CHECK ((`enabled` in (0,1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='专业表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '接收人',
  `title` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `content` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'SYSTEM/REG/AWARD/CREDIT/REVIEW',
  `is_read` tinyint DEFAULT '0',
  `ref_id` bigint DEFAULT NULL COMMENT '关联业务ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_message_user_read` (`user_id`,`is_read`),
  CONSTRAINT `fk_message_user` FOREIGN KEY (`user_id`) REFERENCES `comp_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='站内消息';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_notice` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint DEFAULT NULL COMMENT '关联届次(可空=全站通知)',
  `title` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content` text COLLATE utf8mb4_unicode_ci,
  `publisher_id` bigint DEFAULT NULL,
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'PUBLISHED',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_notice_edition` (`edition_id`),
  KEY `fk_notice_publisher` (`publisher_id`),
  CONSTRAINT `fk_notice_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`),
  CONSTRAINT `fk_notice_publisher` FOREIGN KEY (`publisher_id`) REFERENCES `comp_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知公告';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_notice_target` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notice_id` bigint NOT NULL,
  `target_type` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'COLLEGE/MAJOR/GRADE',
  `target_value` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_target` (`notice_id`,`target_type`,`target_value`),
  KEY `idx_notice_target` (`target_type`,`target_value`),
  CONSTRAINT `fk_notice_target_notice` FOREIGN KEY (`notice_id`) REFERENCES `comp_notice` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知接收范围';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_reminder_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `reminder_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `biz_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `remind_date` date NOT NULL,
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'SENT',
  `message` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reminder_once` (`reminder_type`,`biz_id`,`user_id`,`remind_date`),
  KEY `idx_reminder_date` (`remind_date`,`reminder_type`),
  KEY `fk_reminder_user` (`user_id`),
  CONSTRAINT `fk_reminder_user` FOREIGN KEY (`user_id`) REFERENCES `comp_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='提醒发送记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_review_task` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint NOT NULL,
  `expert_id` bigint NOT NULL COMMENT '评审专家用户ID',
  `team_id` bigint NOT NULL,
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'PENDING' COMMENT 'PENDING/COMPLETED',
  `score` decimal(6,2) DEFAULT NULL COMMENT '总分',
  `comment` text COLLATE utf8mb4_unicode_ci COMMENT '评语',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `submit_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_expert_team` (`expert_id`,`team_id`),
  KEY `idx_review_expert_status` (`expert_id`,`status`),
  KEY `idx_review_team_status` (`team_id`,`status`),
  KEY `fk_review_edition` (`edition_id`),
  CONSTRAINT `fk_review_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`),
  CONSTRAINT `fk_review_expert` FOREIGN KEY (`expert_id`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_review_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`),
  CONSTRAINT `chk_review_score` CHECK (((`score` is null) or (`score` between 0 and 100)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='评审任务';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_system_config` (
  `config_key` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `config_value` varchar(512) COLLATE utf8mb4_unicode_ci NOT NULL,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统配置';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_team` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `edition_id` bigint NOT NULL,
  `rule_version_id` bigint DEFAULT NULL COMMENT '报名使用的资格规则版本',
  `team_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `leader_id` bigint NOT NULL COMMENT '队长用户ID',
  `college_id` bigint NOT NULL COMMENT '所属学院(队长所在学院)',
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'PENDING_TEACHER' COMMENT 'PENDING_TEACHER待老师确认/PENDING_COLLEGE待学院审核/APPROVED已通过/REJECTED已驳回/CANCELED已取消',
  `reject_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `teacher_id` bigint DEFAULT NULL COMMENT '指导教师用户ID',
  `teacher_confirm` tinyint DEFAULT '0' COMMENT '教师是否确认 0否 1是',
  `status_changed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '进入当前状态时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_team_teacher_status` (`teacher_id`,`status`),
  KEY `idx_team_college_status` (`college_id`,`status`),
  KEY `fk_team_edition` (`edition_id`),
  KEY `fk_team_rule_version` (`rule_version_id`),
  KEY `fk_team_leader` (`leader_id`),
  CONSTRAINT `fk_team_college` FOREIGN KEY (`college_id`) REFERENCES `comp_college` (`id`),
  CONSTRAINT `fk_team_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`),
  CONSTRAINT `fk_team_leader` FOREIGN KEY (`leader_id`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_team_rule_version` FOREIGN KEY (`rule_version_id`) REFERENCES `comp_edition_rule_version` (`id`),
  CONSTRAINT `fk_team_teacher` FOREIGN KEY (`teacher_id`) REFERENCES `comp_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='参赛队伍表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_team_member` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `team_id` bigint NOT NULL,
  `edition_id` bigint NOT NULL COMMENT '所属届次，用于唯一报名约束',
  `user_id` bigint NOT NULL,
  `role_in_team` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'MEMBER' COMMENT 'LEADER/MEMBER',
  `status` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACCEPTED' COMMENT 'PENDING/ACCEPTED/REJECTED/REMOVED/CANCELED',
  `invite_by` bigint DEFAULT NULL,
  `member_rank` int NOT NULL DEFAULT '1' COMMENT '成员排名，从1开始',
  `credit_ratio` decimal(5,2) DEFAULT '1.00' COMMENT '学分分配比例(队长可配)',
  `invite_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `respond_time` datetime DEFAULT NULL,
  `join_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `active_edition_id` bigint GENERATED ALWAYS AS ((case when (`status` in (_utf8mb4'PENDING',_utf8mb4'ACCEPTED')) then `edition_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_team_user` (`team_id`,`user_id`),
  UNIQUE KEY `uk_member_active_edition` (`user_id`,`active_edition_id`),
  KEY `idx_member_user` (`user_id`),
  KEY `idx_member_user_status` (`user_id`,`status`),
  KEY `fk_member_edition` (`edition_id`),
  KEY `fk_member_inviter` (`invite_by`),
  CONSTRAINT `fk_member_edition` FOREIGN KEY (`edition_id`) REFERENCES `comp_edition` (`id`),
  CONSTRAINT `fk_member_inviter` FOREIGN KEY (`invite_by`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_member_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`),
  CONSTRAINT `fk_member_user` FOREIGN KEY (`user_id`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `chk_member_credit_ratio` CHECK ((`credit_ratio` >= 0)),
  CONSTRAINT `chk_member_rank` CHECK ((`member_rank` >= 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='队伍成员';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '登录账号(学号/工号)',
  `password` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '密码(BCrypt)',
  `real_name` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '真实姓名',
  `college_id` bigint DEFAULT NULL COMMENT '所属学院(教师/学生)',
  `major_id` bigint DEFAULT NULL COMMENT '所属专业ID(学生)',
  `major` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '专业(学生)',
  `grade` varchar(8) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '年级(学生)',
  `class_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '班级',
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `user_type` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'STUDENT/TEACHER/COLLEGE_ADMIN/SCHOOL_ADMIN/EXPERT/SYS_ADMIN',
  `status` tinyint DEFAULT '1' COMMENT '1启用 0禁用',
  `token_version` int NOT NULL DEFAULT '0' COMMENT 'JWT版本，改密或重置后递增',
  `must_change_password` tinyint NOT NULL DEFAULT '0' COMMENT '1首次登录必须改密',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`),
  KEY `fk_user_college` (`college_id`),
  KEY `fk_user_major` (`major_id`),
  CONSTRAINT `fk_user_college` FOREIGN KEY (`college_id`) REFERENCES `comp_college` (`id`),
  CONSTRAINT `fk_user_major` FOREIGN KEY (`major_id`) REFERENCES `comp_major` (`id`),
  CONSTRAINT `chk_user_must_change` CHECK ((`must_change_password` in (0,1))),
  CONSTRAINT `chk_user_status` CHECK ((`status` in (0,1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `role_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色编码',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_code`),
  CONSTRAINT `fk_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `comp_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色关联';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_work` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `team_id` bigint NOT NULL,
  `work_title` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_path` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '作品文件路径',
  `file_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submit_time` datetime DEFAULT NULL,
  `version` int DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_team` (`team_id`),
  CONSTRAINT `fk_work_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='参赛作品';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `comp_work_version` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `team_id` bigint NOT NULL,
  `version_no` int NOT NULL COMMENT '版本号，从1开始',
  `work_title` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `file_path` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submitted_by` bigint DEFAULT NULL COMMENT '提交人',
  `submitted_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'CURRENT' COMMENT 'CURRENT/HISTORY/VOIDED',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_work_version` (`team_id`,`version_no`),
  KEY `idx_work_version_team` (`team_id`,`version_no`),
  KEY `idx_work_version_path` (`file_path`),
  KEY `fk_work_version_submitter` (`submitted_by`),
  CONSTRAINT `fk_work_version_submitter` FOREIGN KEY (`submitted_by`) REFERENCES `comp_user` (`id`),
  CONSTRAINT `fk_work_version_team` FOREIGN KEY (`team_id`) REFERENCES `comp_team` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作品版本历史';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `competition` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '竞赛名称',
  `category` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '类别(学科/文艺/体育/创业)',
  `level` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '国家级/省级/校级/院级',
  `organizer` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '主办单位',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT '竞赛简介',
  `rules` text COLLATE utf8mb4_unicode_ci COMMENT '竞赛规则',
  `attachment_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '竞赛附件原始文件名',
  `attachment_path` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '竞赛附件受保护存储路径',
  `status` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/CLOSED',
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='竞赛档案表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- Minimal production reference data.
INSERT IGNORE INTO comp_competition_category (name, enabled, sort_order) VALUES
    ('创新创业', 1, 10),
    ('学科专业', 1, 20),
    ('科技学术', 1, 30),
    ('技能', 1, 40),
    ('文体艺术', 1, 50);

INSERT INTO comp_credit_rule (award_level, credit_value, remark)
SELECT seed.award_level, seed.credit_value, seed.remark
FROM (
    SELECT '国家级一等奖' AS award_level, 4.0 AS credit_value, '第一课堂学分' AS remark
    UNION ALL SELECT '国家级二等奖', 3.0, ''
    UNION ALL SELECT '国家级三等奖', 2.0, ''
    UNION ALL SELECT '省级一等奖', 2.5, ''
    UNION ALL SELECT '省级二等奖', 2.0, ''
    UNION ALL SELECT '省级三等奖', 1.5, ''
    UNION ALL SELECT '校级一等奖', 1.0, ''
    UNION ALL SELECT '校级二等奖', 0.5, ''
) AS seed
WHERE NOT EXISTS (
    SELECT 1 FROM comp_credit_rule rule WHERE rule.award_level = seed.award_level
);

/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

