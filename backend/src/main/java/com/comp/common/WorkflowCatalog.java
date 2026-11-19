package com.comp.common;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class WorkflowCatalog {

    public static final String PENDING = "PENDING";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String REJECTED = "REJECTED";
    public static final String REMOVED = "REMOVED";
    public static final String CANCELED = "CANCELED";
    public static final String PENDING_MEMBER = "PENDING_MEMBER";
    public static final String PENDING_TEACHER = "PENDING_TEACHER";
    public static final String PENDING_COLLEGE = "PENDING_COLLEGE";
    public static final String PENDING_SCHOOL = "PENDING_SCHOOL";
    public static final String APPROVED = "APPROVED";
    public static final String RECOMMENDED = "RECOMMENDED";
    public static final String COMPLETED = "COMPLETED";
    public static final String VOIDED = "VOIDED";
    public static final String DRAFT = "DRAFT";
    public static final String PUBLISHED = "PUBLISHED";
    public static final String CLOSED = "CLOSED";
    public static final String NOT_STARTED = "NOT_STARTED";
    public static final String REGISTERING = "REGISTERING";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String ENDED = "ENDED";
    public static final String CURRENT = "CURRENT";
    public static final String HISTORY = "HISTORY";
    public static final String PAID = "PAID";

    public static final List<StatusDefinition> STATUSES = List.of(
            status("MEMBER", PENDING, "待接受邀请", ""),
            status("MEMBER", ACCEPTED, "已加入队伍", ""),
            status("MEMBER", REJECTED, "已拒绝邀请", ""),
            status("MEMBER", REMOVED, "已被移除", ""),
            status("MEMBER", CANCELED, "队伍已退赛", ""),
            status("TEAM", PENDING_MEMBER, "组队中", "等待成员接受邀请或补足人数"),
            status("TEAM", PENDING_TEACHER, "待教师确认", "组队已完成"),
            status("TEAM", PENDING_COLLEGE, "待学院审核", "教师已确认指导"),
            status("TEAM", APPROVED, "学院已通过", "作品提交和专家评审阶段"),
            status("TEAM", RECOMMENDED, "学校已推荐", "专家评审全部完成且学校推荐"),
            status("TEAM", REJECTED, "已驳回", "可修改重提"),
            status("TEAM", CANCELED, "已退赛", ""),
            status("COMPETITION", DRAFT, "草稿", ""),
            status("COMPETITION", PUBLISHED, "已发布", ""),
            status("COMPETITION", CLOSED, "已关闭", ""),
            status("EDITION", NOT_STARTED, "未开始", ""),
            status("EDITION", REGISTERING, "报名中", ""),
            status("EDITION", IN_PROGRESS, "进行中", ""),
            status("EDITION", ENDED, "已结束", ""),
            status("WORK_VERSION", CURRENT, "当前版本", ""),
            status("WORK_VERSION", HISTORY, "历史版本", ""),
            status("WORK_VERSION", VOIDED, "已作废", ""),
            status("REVIEW", PENDING, "待专家评分", ""),
            status("REVIEW", COMPLETED, "已完成评分", ""),
            status("REVIEW", VOIDED, "已作废", ""),
            status("AWARD", PENDING_COLLEGE, "待学院核验", ""),
            status("AWARD", PENDING_SCHOOL, "待学校复核", ""),
            status("AWARD", APPROVED, "已核验", ""),
            status("AWARD", REJECTED, "已驳回", ""),
            status("CREDIT", PENDING_COLLEGE, "待学院审核", ""),
            status("CREDIT", PENDING_SCHOOL, "待学校终审", ""),
            status("CREDIT", APPROVED, "已入账", ""),
            status("CREDIT", REJECTED, "已驳回", ""),
            status("FUND", PENDING_TEACHER, "待教师审批", ""),
            status("FUND", PENDING_COLLEGE, "待学院审核", ""),
            status("FUND", PENDING_SCHOOL, "待学校终审", ""),
            status("FUND", APPROVED, "已终审、待打款", "等待申请人填写账户或财务打款"),
            status("FUND", REJECTED, "已驳回", ""),
            status("FUND", PAID, "已支付", "模拟支付完成")
    );

    private WorkflowCatalog() {
    }

    public static Map<String, List<StatusDefinition>> byEntity() {
        return STATUSES.stream().collect(Collectors.groupingBy(
                StatusDefinition::entity,
                java.util.LinkedHashMap::new,
                Collectors.toList()));
    }

    private static StatusDefinition status(String entity, String code, String label, String description) {
        return new StatusDefinition(entity, code, label, description);
    }

    public record StatusDefinition(String entity, String code, String label, String description) {
    }
}
