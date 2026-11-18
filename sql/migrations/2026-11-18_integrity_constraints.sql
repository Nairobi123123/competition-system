-- 核心引用完整性和业务值约束
-- 执行前应先把历史孤儿数据修复为 0；本脚本只对现有结构执行一次。

USE competition_system;

ALTER TABLE comp_major
    ADD CONSTRAINT fk_major_college FOREIGN KEY (college_id) REFERENCES comp_college(id);
ALTER TABLE comp_user
    ADD CONSTRAINT fk_user_college FOREIGN KEY (college_id) REFERENCES comp_college(id),
    ADD CONSTRAINT chk_user_status CHECK (status IN (0, 1));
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
