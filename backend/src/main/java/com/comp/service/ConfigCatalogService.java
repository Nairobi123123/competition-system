package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompCompetitionCategory;
import com.comp.entity.CompCreditRule;
import com.comp.mapper.CompCreditRuleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ConfigCatalogService {

    private static final String VERSION = "2026-11-19";

    private final CompetitionCategoryService categoryService;
    private final CompCreditRuleMapper creditRuleMapper;

    public Result<Map<String, Object>> businessCatalog() {
        if (!UserContext.is("SCHOOL_ADMIN", "SYS_ADMIN")) {
            return Result.fail(403, "仅学校管理员和系统管理员可以查看业务规则目录");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("version", VERSION);
        result.put("dictionaryGroups", businessDictionaryGroups());
        result.put("workflows", businessWorkflows());
        result.put("rules", businessRules());
        result.put("reminderRules", reminderRules());
        return Result.ok(result);
    }

    public Result<Map<String, Object>> technicalCatalog() {
        if (!UserContext.is("SYS_ADMIN")) {
            return Result.fail(403, "仅系统管理员可以查看技术状态目录");
        }
        List<Map<String, Object>> groups = new ArrayList<>(businessDictionaryGroups());
        groups.addAll(statusDictionaryGroups());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("version", VERSION);
        result.put("dictionaryGroups", groups);
        result.put("workflows", technicalWorkflows());
        result.put("rules", businessRules());
        result.put("reminderRules", reminderRules());
        return Result.ok(result);
    }

    private List<Map<String, Object>> businessDictionaryGroups() {
        List<Map<String, Object>> groups = new ArrayList<>();
        groups.add(group("competition_level", "竞赛级别", false, List.of(
                option("国家级", "国家级", "全国性竞赛"),
                option("省级", "省级", "省级竞赛"),
                option("校级", "校级", "校内竞赛")
        )));
        groups.add(group("competition_category", "竞赛类别", true,
                categoryService.enabledCategories().stream()
                        .map(CompCompetitionCategory::getName)
                        .map(name -> option(name, name, "系统管理员维护的启用类别"))
                        .toList()));
        groups.add(group("team_type", "参赛形式", false, List.of(
                option("0", "个人赛", "仅允许一名学生报名"),
                option("1", "团队赛", "队伍人数以届次配置为准")
        )));
        List<CompCreditRule> creditRules = creditRuleMapper.selectList(
                new LambdaQueryWrapper<CompCreditRule>().orderByAsc(CompCreditRule::getAwardLevel));
        groups.add(group("award_level", "获奖等级", false, creditRules.stream()
                .map(rule -> option(rule.getAwardLevel(), rule.getAwardLevel(),
                        "已配置学分：" + rule.getCreditValue()))
                .toList()));
        groups.add(group("fund_type", "经费类型", false, List.of(
                option("报名费", "报名费", ""),
                option("交通费", "交通费", ""),
                option("住宿费", "住宿费", ""),
                option("资料费", "资料费", ""),
                option("其他", "其他", "")
        )));
        return groups;
    }

    private List<Map<String, Object>> statusDictionaryGroups() {
        return List.of(
                group("member_status", "队伍成员状态", false, List.of(
                        option("PENDING", "待接受邀请", ""),
                        option("ACCEPTED", "已加入队伍", ""),
                        option("REJECTED", "已拒绝邀请", ""),
                        option("REMOVED", "已被移除", ""),
                        option("CANCELED", "队伍已退赛", "")
                )),
                group("team_status", "队伍状态", false, List.of(
                        option("PENDING_MEMBER", "组队中", "等待成员接受邀请或补足人数"),
                        option("PENDING_TEACHER", "待教师确认", "组队已完成"),
                        option("PENDING_COLLEGE", "待学院审核", "教师已确认指导"),
                        option("APPROVED", "学院已通过", "作品提交和专家评审阶段"),
                        option("RECOMMENDED", "学校已推荐", "专家评审全部完成且学校推荐"),
                        option("REJECTED", "已驳回", "可修改重提"),
                        option("CANCELED", "已退赛", "")
                )),
                group("competition_status", "竞赛状态", false, List.of(
                        option("DRAFT", "草稿", ""),
                        option("PUBLISHED", "已发布", ""),
                        option("CLOSED", "已关闭", "")
                )),
                group("edition_status", "届次状态", false, List.of(
                        option("NOT_STARTED", "未开始", ""),
                        option("REGISTERING", "报名中", ""),
                        option("IN_PROGRESS", "进行中", ""),
                        option("ENDED", "已结束", "")
                )),
                group("work_version_status", "作品版本状态", false, List.of(
                        option("CURRENT", "当前版本", ""),
                        option("HISTORY", "历史版本", ""),
                        option("VOIDED", "已作废", "")
                )),
                group("review_status", "评审任务状态", false, List.of(
                        option("PENDING", "待专家评分", ""),
                        option("COMPLETED", "已完成评分", ""),
                        option("VOIDED", "已作废", "")
                )),
                group("award_status", "获奖核验状态", false, List.of(
                        option("PENDING_COLLEGE", "待学院核验", ""),
                        option("PENDING_SCHOOL", "待学校复核", ""),
                        option("APPROVED", "已核验", ""),
                        option("REJECTED", "已驳回", "")
                )),
                group("credit_status", "学分认定状态", false, List.of(
                        option("PENDING_COLLEGE", "待学院审核", ""),
                        option("PENDING_SCHOOL", "待学校终审", ""),
                        option("APPROVED", "已入账", ""),
                        option("REJECTED", "已驳回", "")
                )),
                group("fund_status", "经费报销状态", false, List.of(
                        option("PENDING_TEACHER", "待教师审批", ""),
                        option("PENDING_COLLEGE", "待学院审核", ""),
                        option("PENDING_SCHOOL", "待学校终审", ""),
                        option("APPROVED", "已终审、待打款", "等待申请人填写账户或财务打款"),
                        option("REJECTED", "已驳回", ""),
                        option("PAID", "已支付", "模拟支付完成")
                ))
        );
    }

    private List<Map<String, Object>> businessWorkflows() {
        return List.of(
                workflow("registration", "报名、作品、评审与推荐", List.of(
                        step(1, "学校", "创建竞赛并配置届次", "竞赛已发布且届次处于报名期"),
                        step(2, "学生", "创建队伍并邀请成员", "学生符合学院、专业、年级和数量限制"),
                        step(3, "指导教师", "确认或拒绝指导", "全部成员已接受邀请且人数达到要求"),
                        step(4, "学院管理员", "审核报名资格", "教师已确认指导"),
                        step(5, "学生队长", "提交参赛作品", "学院审核通过"),
                        step(6, "学校管理员", "分配评审专家", "作品已提交"),
                        step(7, "评审专家", "独立评分并填写意见", "任务已分配且作品仍处于评审阶段"),
                        step(8, "学校管理员", "完成校级推荐", "全部必需专家均已完成评分"),
                        step(9, "学校管理员", "登记获奖信息", "队伍已被学校推荐"),
                        step(10, "学院与学校", "完成获奖核验与复核", "获奖证书和等级符合要求")
                )),
                workflow("award", "获奖登记与核验", List.of(
                        step(1, "学校管理员", "登记获奖并上传证书", "队伍已获得校级推荐"),
                        step(2, "学院管理员", "核验获奖信息", "证书和获奖等级真实有效"),
                        step(3, "学校管理员", "完成校级复核", "学院核验通过")
                )),
                workflow("credit", "学分认定", List.of(
                        step(1, "学生", "基于已核验获奖发起申请", "获奖状态为已核验"),
                        step(2, "学院管理员", "审核学分申请", "申请属于本学院学生"),
                        step(3, "学校管理员", "完成学校终审", "学院审核通过且累计学分不超过上限")
                )),
                workflow("fund", "经费报销与打款", List.of(
                        step(1, "学生或教师", "提交经费申请", "队伍已通过学院审核"),
                        step(2, "指导教师", "审批经费", "申请属于本人指导队伍"),
                        step(3, "学院管理员", "审核经费", "教师审批通过"),
                        step(4, "学校管理员", "终审经费", "学院审核通过且不超过赛事预算"),
                        step(5, "申请人", "填写打款账户", "学校终审通过"),
                        step(6, "学校管理员", "模拟打款并标记已支付", "打款账户完整")
                ))
        );
    }

    private List<Map<String, Object>> technicalWorkflows() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(transition("TEAM", "PENDING_MEMBER", "PENDING_TEACHER", "学生", "全部邀请已处理且人数符合要求"));
        rows.add(transition("TEAM", "PENDING_TEACHER", "PENDING_COLLEGE", "指导教师", "教师确认指导"));
        rows.add(transition("TEAM", "PENDING_TEACHER", "REJECTED", "指导教师", "填写拒绝指导原因"));
        rows.add(transition("TEAM", "PENDING_COLLEGE", "APPROVED", "学院管理员", "资格和学院名额校验通过"));
        rows.add(transition("TEAM", "PENDING_COLLEGE", "REJECTED", "学院管理员", "填写驳回原因"));
        rows.add(transition("TEAM", "APPROVED", "RECOMMENDED", "学校管理员", "作品已提交且必需专家全部完成评分"));
        rows.add(transition("TEAM", "APPROVED", "REJECTED", "学校管理员", "尚无作品、评审、获奖或经费数据"));
        rows.add(transition("TEAM", "PENDING_MEMBER", "CANCELED", "学生队长", "主动退赛"));
        rows.add(transition("TEAM", "PENDING_TEACHER", "CANCELED", "学生队长", "主动退赛"));
        rows.add(transition("TEAM", "PENDING_COLLEGE", "CANCELED", "学生队长", "主动退赛"));
        rows.add(transition("TEAM", "REJECTED", "PENDING_TEACHER", "学生队长", "修改并重新提交报名"));
        rows.add(transition("REVIEW", "PENDING", "COMPLETED", "评审专家", "提交 0 至 100 分评分和评审意见"));
        rows.add(transition("REVIEW", "PENDING", "VOIDED", "系统", "报名修改或下游状态撤销时作废旧评审"));
        rows.add(transition("AWARD", "PENDING_COLLEGE", "PENDING_SCHOOL", "学院管理员", "证书及获奖信息核验通过"));
        rows.add(transition("AWARD", "PENDING_COLLEGE", "REJECTED", "学院管理员", "核验不通过"));
        rows.add(transition("AWARD", "PENDING_SCHOOL", "APPROVED", "学校管理员", "学校复核通过"));
        rows.add(transition("AWARD", "PENDING_SCHOOL", "REJECTED", "学校管理员", "复核不通过"));
        rows.add(transition("CREDIT", "PENDING_COLLEGE", "PENDING_SCHOOL", "学院管理员", "学院审核通过"));
        rows.add(transition("CREDIT", "PENDING_COLLEGE", "REJECTED", "学院管理员", "学院审核驳回"));
        rows.add(transition("CREDIT", "PENDING_SCHOOL", "APPROVED", "学校管理员", "学校终审通过且未超过 15 学分"));
        rows.add(transition("CREDIT", "PENDING_SCHOOL", "REJECTED", "学校管理员", "终审驳回或超过学分上限"));
        rows.add(transition("FUND", "PENDING_TEACHER", "PENDING_COLLEGE", "指导教师", "教师审批通过"));
        rows.add(transition("FUND", "PENDING_TEACHER", "REJECTED", "指导教师", "教师驳回"));
        rows.add(transition("FUND", "PENDING_COLLEGE", "PENDING_SCHOOL", "学院管理员", "学院审批通过"));
        rows.add(transition("FUND", "PENDING_COLLEGE", "REJECTED", "学院管理员", "学院驳回"));
        rows.add(transition("FUND", "PENDING_SCHOOL", "APPROVED", "学校管理员", "终审通过且未超过届次预算"));
        rows.add(transition("FUND", "PENDING_SCHOOL", "REJECTED", "学校管理员", "终审驳回或超出预算"));
        rows.add(transition("FUND", "APPROVED", "PAID", "学校管理员", "申请人已填写账户并完成模拟支付"));
        rows.add(transition("COMPETITION", "DRAFT", "PUBLISHED", "学校管理员", "发布竞赛"));
        rows.add(transition("COMPETITION", "PUBLISHED", "CLOSED", "学校管理员", "关闭竞赛"));
        return rows;
    }

    private List<Map<String, Object>> businessRules() {
        return List.of(
                rule("credit_limit", "学分上限", "每名学生累计已入账和审批中的学分不能超过 15 分。"),
                rule("fund_limit", "单笔经费上限", "单笔报销金额不能超过 100 万元，且整体不能超过所属届次预算。"),
                rule("review_gate", "评审前置条件", "每份作品需要 1 至 9 名专家，配置的专家全部完成后才能校级推荐。"),
                rule("eligibility", "参赛资格", "学院、专业、年级、跨学院、同时参赛数量和学院推荐名额由具体届次规则决定。"),
                rule("rework", "驳回与重提", "被驳回的报名可修改重提，但已产生下游业务数据后不能直接修改。"),
                rule("payment", "模拟支付", "系统不连接真实银行，学校管理员核验账户后人工标记为已支付。"),
                rule("category", "竞赛类别", "竞赛类别由系统管理员统一维护；学校管理员只能选择启用类别。")
        );
    }

    private List<Map<String, Object>> reminderRules() {
        return List.of(
                reminder("报名截止提醒", "报名截止前 7、3、1 天"),
                reminder("教师确认提醒", "等待 1 天"),
                reminder("学院报名审核提醒", "等待 3 天"),
                reminder("专家评审提醒", "等待 2 天"),
                reminder("获奖审核提醒", "等待 3 天"),
                reminder("学分审核提醒", "等待 3 天"),
                reminder("经费审批提醒", "等待 2 天")
        );
    }

    private Map<String, Object> group(String code, String name, boolean editable,
                                      List<Map<String, Object>> options) {
        Map<String, Object> group = new LinkedHashMap<>();
        group.put("code", code);
        group.put("name", name);
        group.put("editable", editable);
        group.put("options", options);
        return group;
    }

    private Map<String, Object> option(String value, String label, String description) {
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("value", value);
        option.put("label", label);
        option.put("description", description);
        return option;
    }

    private Map<String, Object> workflow(String key, String name, List<Map<String, Object>> steps) {
        Map<String, Object> workflow = new LinkedHashMap<>();
        workflow.put("key", key);
        workflow.put("name", name);
        workflow.put("steps", steps);
        return workflow;
    }

    private Map<String, Object> step(int order, String actor, String action, String condition) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("order", order);
        step.put("actor", actor);
        step.put("action", action);
        step.put("condition", condition);
        return step;
    }

    private Map<String, Object> transition(String entity, String from, String to,
                                           String actor, String condition) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("entity", entity);
        row.put("from", from);
        row.put("to", to);
        row.put("actor", actor);
        row.put("condition", condition);
        return row;
    }

    private Map<String, Object> rule(String key, String title, String description) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("key", key);
        row.put("title", title);
        row.put("description", description);
        return row;
    }

    private Map<String, Object> reminder(String name, String threshold) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", name);
        row.put("threshold", threshold);
        return row;
    }
}
