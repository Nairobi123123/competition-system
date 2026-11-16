package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CreditService {

    private final CompCreditAppMapper creditMapper;
    private final CompAwardMapper awardMapper;
    private final CompUserMapper userMapper;
    private final CompTeamMapper teamMapper;
    private final CompCreditRuleMapper ruleMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final WorkflowService workflowService;

    // 🔥 修改点1：真正的申请逻辑
    public Result<?> apply(Long awardId, BigDecimal creditApply) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以申请");

        CompAward award = awardMapper.selectById(awardId);
        if (award == null) return Result.fail("获奖记录不存在");

        // 查重：该获奖是否已经申请过学分
        long exist = creditMapper.selectCount(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getAwardId, awardId)
                .eq(CompCreditApp::getUserId, UserContext.userId()));
        if (exist > 0) return Result.fail("该获奖已发放或正在申请学分，请勿重复提交");

        CompCreditApp app = new CompCreditApp();
        app.setAwardId(awardId);
        app.setUserId(UserContext.userId());
        app.setTeamId(award.getTeamId());
        app.setCreditApply(creditApply);
        app.setStatus("PENDING_COLLEGE"); // 个人申请必须走学院审核
        app.setCreateTime(LocalDateTime.now());
        creditMapper.insert(app);

        workflowService.record("发起学分申请", "CREDIT", app.getId(), "学生发起校外比赛学分申请");
        return Result.ok("申请已提交，等待学院审核");
    }

    public Result<?> my() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看本人学分申请");
        return Result.ok(creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getUserId, UserContext.userId())
                .orderByDesc(CompCreditApp::getId)));
    }

    public Result<List<Map<String, Object>>> pendingCollege() {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核学分");

        // 1. 获取当前登录的学院管理员信息
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) {
            return Result.fail("学院管理员未绑定学院");
        }

        // 2. 查出数据库中所有“待学院审核”的记录
        List<CompCreditApp> list = creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getStatus, "PENDING_COLLEGE")
                .orderByDesc(CompCreditApp::getId));

        // 3. 🔥 核心：过滤出属于当前管理员学院的学生申请
        return Result.ok(withNames(list).stream()
                .filter(row -> {
                    // 第一步：拿到发起申请学生的ID
                    Long studentId = (Long) row.get("userId");
                    if (studentId == null) return false;

                    // 第二步：查出这个学生属于哪个学院
                    CompUser student = userMapper.selectById(studentId);
                    if (student == null || student.getCollegeId() == null) return false;

                    // 第三步：比对！如果学生学院 == 管理员学院，保留数据；否则过滤掉！
                    return Objects.equals(student.getCollegeId(), admin.getCollegeId());
                })
                .collect(Collectors.toList()));
    }

    public Result<?> auditCollege(Long id, Map<String, String> body) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核学分");
        CompCreditApp credit = creditMapper.selectById(id);
        if (credit == null) return Result.fail("学分申请不存在");
        if (!"PENDING_COLLEGE".equals(credit.getStatus())) return Result.fail("该申请当前不在学院审核环节");

        CompUser student = userMapper.selectById(credit.getUserId());
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (student == null || admin == null || student.getCollegeId() == null
                || !Objects.equals(student.getCollegeId(), admin.getCollegeId())) {
            return Result.fail("只能审核本学院学生的学分申请");
        }

        boolean pass = "true".equals(body.get("pass"));
        credit.setStatus(pass ? "PENDING_SCHOOL" : "REJECTED");
        credit.setCollegeAuditBy(UserContext.userId());

        // 🔥 核心修复：只有在真的传了意见时，才追加，不覆盖原始证书信息
        if (body.get("note") != null && !body.get("note").isEmpty()) {
            String oldNote = credit.getAuditNote() == null ? "" : credit.getAuditNote();
            credit.setAuditNote(oldNote + " | 学院意见:" + body.get("note"));
        }

        creditMapper.updateById(credit);

        workflowService.notify(credit.getUserId(), pass ? "学分院级审核通过" : "学分院级审核被驳回",
                pass ? "申请已进入学校终审" : "请查看审核意见并重新申请", "CREDIT", credit.getId());
        workflowService.record(pass ? "学分学院审核通过" : "学分学院审核驳回", "CREDIT", id,
                pass ? "学院审核通过" : "学院审核驳回");
        return Result.ok();
    }
    public Result<List<Map<String, Object>>> pendingSchool() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审学分");

        List<CompCreditApp> list = creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getStatus, "PENDING_SCHOOL")
                .orderByDesc(CompCreditApp::getId));

        // 🔥 核心：必须调用 withNames(list) 来组装数据
        return Result.ok(withNames(list));
    }

    public Result<?> auditSchool(Long id, Map<String, String> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审学分");
        CompCreditApp credit = creditMapper.selectById(id);
        if (credit == null) return Result.fail("学分申请不存在");
        if (!"PENDING_SCHOOL".equals(credit.getStatus())) return Result.fail("该申请当前不在学校终审环节");

        boolean pass = "true".equals(body.get("pass"));
        credit.setStatus(pass ? "APPROVED" : "REJECTED");
        credit.setSchoolAuditBy(UserContext.userId());

        // 🔥 核心修复：学校终审意见，并且防止覆盖证书信息
        if (body.get("note") != null && !body.get("note").isEmpty()) {
            String oldNote = credit.getAuditNote() == null ? "" : credit.getAuditNote();
            credit.setAuditNote(oldNote + " | 学校意见:" + body.get("note")); // 修正为“学校意见”
        }

        if (pass) credit.setApprovedCredit(credit.getCreditApply());
        creditMapper.updateById(credit);
        // ... 后续通知代码不变 ...
        workflowService.notify(credit.getUserId(), pass ? "学分认定已入账" : "学分认定被驳回",
                pass ? "本次学分认定已完成" : "请查看审核意见", "CREDIT", credit.getId());
        workflowService.record(pass ? "学分学校终审通过" : "学分学校终审驳回", "CREDIT", id,
                pass ? "学校终审通过并记入学分" : "学校终审驳回");
        return Result.ok();
    }

    private List<Map<String, Object>> withNames(List<CompCreditApp> list) {
        return list.stream().map(credit -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", credit.getId());
            row.put("creditApply", credit.getCreditApply());
            row.put("approvedCredit", credit.getApprovedCredit());
            row.put("status", credit.getStatus());
            row.put("createTime", credit.getCreateTime());

            // 🔥 核心修复：把 userId 加上，否则上层过滤拿不到学生信息！
            row.put("userId", credit.getUserId());

            // 把备注信息（包含比赛名、时间等）返回给前端
            row.put("auditNote", credit.getAuditNote());

            CompUser user = userMapper.selectById(credit.getUserId());
            row.put("studentName", user == null ? "" : user.getRealName());
            row.put("studentUsername", user == null ? "" : user.getUsername());

            CompTeam team = teamMapper.selectById(credit.getTeamId());
            if (team != null) {
                row.put("teamId", team.getId());
                row.put("teamName", team.getTeamName());
                row.put("collegeId", team.getCollegeId());
            }

            CompAward award = awardMapper.selectById(credit.getAwardId());
            if (award != null) {
                row.put("award", award.getAwardLevel());
                row.put("certificatePath", award.getCertificatePath());
            } else {
                // 校外申请
                String note = credit.getAuditNote();
                if (note != null) {
                    int idx = note.indexOf("证书:");
                    if (idx >= 0) {
                        String certPath = note.substring(idx + 3);
                        // 🔥 核心修复：遇到下一个分隔符 | 就截断，防止把审核意见也拼进 URL 里！
                        int end = certPath.indexOf("|");
                        if (end >= 0) certPath = certPath.substring(0, end);
                        row.put("certificatePath", certPath.trim());
                    }
                }
            }
            return row;
        }).collect(Collectors.toList());
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}