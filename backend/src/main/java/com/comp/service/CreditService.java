package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.PageResult;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CreditService {

    private final CompCreditAppMapper creditMapper;
    private final CompAwardMapper awardMapper;
    private final CompUserMapper userMapper;
    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompCreditRuleMapper ruleMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final WorkflowService workflowService;

    @Transactional
    public Result<?> apply(Long awardId) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以申请");
        CompUser student = userMapper.selectByIdForUpdate(UserContext.userId());
        if (student == null || !"STUDENT".equals(student.getUserType())) {
            return Result.fail("学生信息不存在");
        }

        CompAward award = awardMapper.selectById(awardId);
        if (award == null) return Result.fail("获奖记录不存在");
        if (!"APPROVED".equals(award.getStatus())) return Result.fail("仅已核验获奖可以申请学分");
        long member = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, award.getTeamId())
                .eq(CompTeamMember::getUserId, UserContext.userId())
                .eq(CompTeamMember::getStatus, "ACCEPTED"));
        if (member == 0) return Result.fail("你不属于该获奖队伍");

        CompCreditApp existing = creditMapper.selectOne(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getAwardId, awardId)
                .eq(CompCreditApp::getUserId, UserContext.userId())
                .orderByDesc(CompCreditApp::getId)
                .last("limit 1"));
        if (existing != null && !"REJECTED".equals(existing.getStatus())) {
            return Result.fail("该获奖已发放或正在申请学分，请勿重复提交");
        }

        CompCreditRule rule = ruleMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                .eq(CompCreditRule::getAwardLevel, award.getAwardLevel())
                .last("limit 1"));
        if (rule == null || rule.getCreditValue() == null) return Result.fail("未配置该获奖等级对应的学分规则");
        if (exceedsLimit(rule.getCreditValue())) return Result.fail("申请后将超过 15 学分认定上限");

        CompCreditApp app = existing == null ? new CompCreditApp() : existing;
        app.setAwardId(awardId);
        app.setUserId(UserContext.userId());
        app.setTeamId(award.getTeamId());
        app.setSourceType("INTERNAL");
        app.setExternalCompetition(null);
        app.setExternalAwardLevel(null);
        app.setCertificatePath(null);
        app.setCertificateDate(null);
        app.setCreditApply(rule.getCreditValue());
        app.setStatus("PENDING_COLLEGE");
        app.setStatusChangedAt(LocalDateTime.now());
        app.setApprovedCredit(null);
        app.setCollegeAuditBy(null);
        app.setSchoolAuditBy(null);
        app.setAuditNote(null);
        app.setCreateTime(LocalDateTime.now());
        if (existing == null) creditMapper.insert(app);
        else creditMapper.updateById(app);

        workflowService.notifyRole("COLLEGE_ADMIN", student.getCollegeId(), "学分申请待学院审核",
                "学生“" + student.getRealName() + "”提交了校内获奖学分申请，等待学院审核",
                "CREDIT", app.getId());
        workflowService.record("发起学分申请", "CREDIT", app.getId(), "学生基于校内获奖发起学分申请");
        return Result.ok(app);
    }

    @Transactional
    public Result<?> applyExternal(String compName, String awardLevel, String certificatePath, String certDate) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以申请");
        CompUser student = userMapper.selectByIdForUpdate(UserContext.userId());
        if (student == null || !"STUDENT".equals(student.getUserType())) {
            return Result.fail("学生信息不存在");
        }
        if (compName == null || compName.isBlank()) return Result.fail("请填写竞赛名称");
        if (compName.trim().length() > 128) return Result.fail("竞赛名称不能超过 128 个字符");
        if (awardLevel == null || awardLevel.isBlank()) return Result.fail("请选择获奖等级");
        if (awardLevel.trim().length() > 32) return Result.fail("获奖等级不能超过 32 个字符");
        if (certificatePath == null
                || !certificatePath.startsWith("/uploads/certificates/")) {
            return Result.fail("请先上传有效的证书文件");
        }
        if (certificatePath.length() > 512) return Result.fail("证书路径过长");
        if (certDate == null || certDate.isBlank()) return Result.fail("请选择证书获取时间");

        LocalDate parsedDate;
        try {
            parsedDate = LocalDate.parse(certDate);
        } catch (DateTimeParseException e) {
            return Result.fail("证书获取时间格式不正确");
        }
        if (parsedDate.isAfter(LocalDate.now())) return Result.fail("证书获取时间不能晚于今天");

        CompCreditRule rule = ruleMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                .eq(CompCreditRule::getAwardLevel, awardLevel)
                .last("limit 1"));
        if (rule == null || rule.getCreditValue() == null) return Result.fail("该获奖等级尚未配置学分规则");
        if (exceedsLimit(rule.getCreditValue())) return Result.fail("申请后将超过 15 学分认定上限");

        CompCreditApp existing = creditMapper.selectOne(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getUserId, UserContext.userId())
                .eq(CompCreditApp::getSourceType, "EXTERNAL")
                .eq(CompCreditApp::getExternalCompetition, compName.trim())
                .eq(CompCreditApp::getCertificateDate, parsedDate)
                .orderByDesc(CompCreditApp::getId)
                .last("limit 1"));
        if (existing != null && !"REJECTED".equals(existing.getStatus())) {
            return Result.fail("该竞赛和证书日期的申请已经提交");
        }
        CompCreditApp certificateOwner = creditMapper.selectOne(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getUserId, UserContext.userId())
                .eq(CompCreditApp::getCertificatePath, certificatePath)
                .last("limit 1"));
        if (certificateOwner != null && (existing == null
                || !Objects.equals(certificateOwner.getId(), existing.getId()))) {
            return Result.fail("该证书文件已用于其他学分申请");
        }

        CompCreditApp app = existing == null ? new CompCreditApp() : existing;
        app.setUserId(UserContext.userId());
        app.setSourceType("EXTERNAL");
        app.setExternalCompetition(compName.trim());
        app.setExternalAwardLevel(awardLevel.trim());
        app.setCertificatePath(certificatePath);
        app.setCertificateDate(parsedDate);
        app.setCreditApply(rule.getCreditValue());
        app.setStatus("PENDING_COLLEGE");
        app.setStatusChangedAt(LocalDateTime.now());
        app.setApprovedCredit(null);
        app.setCollegeAuditBy(null);
        app.setSchoolAuditBy(null);
        app.setAuditNote(null);
        app.setCreateTime(LocalDateTime.now());
        if (existing == null) creditMapper.insert(app);
        else creditMapper.updateById(app);
        workflowService.notifyRole("COLLEGE_ADMIN", student.getCollegeId(), "校外学分申请待学院审核",
                "学生“" + student.getRealName() + "”提交了校外获奖学分申请，等待学院审核",
                "CREDIT", app.getId());
        workflowService.record("发起校外学分申请", "CREDIT", app.getId(), compName.trim());
        return Result.ok(app);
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

    public Result<PageResult<Map<String, Object>>> pendingCollegePage(int page, int size) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核学分");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        Page<CompCreditApp> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        creditMapper.selectPage(paging, new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getStatus, "PENDING_COLLEGE")
                .inSql(CompCreditApp::getUserId,
                        "SELECT id FROM comp_user WHERE college_id = " + admin.getCollegeId())
                .orderByDesc(CompCreditApp::getId));
        return Result.ok(PageResult.of(withNames(paging.getRecords()), paging));
    }

    @Transactional
    public Result<?> auditCollege(Long id, Map<String, String> body) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核学分");
        CompCreditApp credit = creditMapper.selectByIdForUpdate(id);
        if (credit == null) return Result.fail("学分申请不存在");
        if (!"PENDING_COLLEGE".equals(credit.getStatus())) return Result.fail("该申请当前不在学院审核环节");

        CompUser student = userMapper.selectById(credit.getUserId());
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (student == null || admin == null || student.getCollegeId() == null
                || !Objects.equals(student.getCollegeId(), admin.getCollegeId())) {
            return Result.fail("只能审核本学院学生的学分申请");
        }

        boolean pass = "true".equals(body.get("pass"));
        String note = stringValue(body.get("note"));
        if (!pass && note.isBlank()) return Result.fail("请填写学院驳回原因");
        credit.setStatus(pass ? "PENDING_SCHOOL" : "REJECTED");
        credit.setStatusChangedAt(LocalDateTime.now());
        credit.setCollegeAuditBy(UserContext.userId());

        // 🔥 核心修复：只有在真的传了意见时，才追加，不覆盖原始证书信息
        if (!note.isBlank()) {
            String oldNote = credit.getAuditNote() == null ? "" : credit.getAuditNote();
            credit.setAuditNote(oldNote + " | 学院意见:" + note);
        }

        creditMapper.updateById(credit);

        workflowService.notify(credit.getUserId(), pass ? "学分院级审核通过" : "学分院级审核被驳回",
                pass ? "申请已进入学校终审" : "请查看审核意见并重新申请", "CREDIT", credit.getId());
        if (pass) {
            workflowService.notifyRole("SCHOOL_ADMIN", null, "学分申请待学校终审",
                    "学生“" + student.getRealName() + "”的学分申请已通过学院审核，等待学校终审",
                    "CREDIT", credit.getId());
        }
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

    public Result<PageResult<Map<String, Object>>> pendingSchoolPage(int page, int size) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审学分");
        Page<CompCreditApp> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        creditMapper.selectPage(paging, new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getStatus, "PENDING_SCHOOL")
                .orderByDesc(CompCreditApp::getId));
        return Result.ok(PageResult.of(withNames(paging.getRecords()), paging));
    }

    @Transactional
    public Result<?> auditSchool(Long id, Map<String, String> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审学分");
        CompCreditApp credit = creditMapper.selectByIdForUpdate(id);
        if (credit == null) return Result.fail("学分申请不存在");
        if (!"PENDING_SCHOOL".equals(credit.getStatus())) return Result.fail("该申请当前不在学校终审环节");

        CompUser student = userMapper.selectByIdForUpdate(credit.getUserId());
        if (student == null) return Result.fail("申请学生不存在");

        boolean pass = "true".equals(body.get("pass"));
        String note = stringValue(body.get("note"));
        if (!pass && note.isBlank()) return Result.fail("请填写学校驳回原因");
        if (pass && exceedsLimitForUser(
                credit.getUserId(), credit.getCreditApply(), credit.getId())) {
            return Result.fail("终审通过后将超过 15 学分认定上限");
        }
        credit.setStatus(pass ? "APPROVED" : "REJECTED");
        credit.setStatusChangedAt(LocalDateTime.now());
        credit.setSchoolAuditBy(UserContext.userId());

        // 🔥 核心修复：学校终审意见，并且防止覆盖证书信息
        if (!note.isBlank()) {
            String oldNote = credit.getAuditNote() == null ? "" : credit.getAuditNote();
            credit.setAuditNote(oldNote + " | 学校意见:" + note);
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
        if (list.isEmpty()) return List.of();
        Set<Long> userIds = list.stream().map(CompCreditApp::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> teamIds = list.stream().map(CompCreditApp::getTeamId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> awardIds = list.stream().map(CompCreditApp::getAwardId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CompUser> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(CompUser::getId, item -> item));
        Map<Long, CompTeam> teams = teamIds.isEmpty() ? Map.of()
                : teamMapper.selectBatchIds(teamIds).stream()
                .collect(Collectors.toMap(CompTeam::getId, item -> item));
        Map<Long, CompAward> awards = awardIds.isEmpty() ? Map.of()
                : awardMapper.selectBatchIds(awardIds).stream()
                .collect(Collectors.toMap(CompAward::getId, item -> item));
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
            row.put("sourceType", credit.getSourceType());
            row.put("externalCompetition", credit.getExternalCompetition());
            row.put("externalAwardLevel", credit.getExternalAwardLevel());
            row.put("certificatePath", credit.getCertificatePath());
            row.put("certificateDate", credit.getCertificateDate());

            CompUser user = users.get(credit.getUserId());
            row.put("studentName", user == null ? "" : user.getRealName());
            row.put("studentUsername", user == null ? "" : user.getUsername());

            CompTeam team = credit.getTeamId() == null ? null : teams.get(credit.getTeamId());
            if (team != null) {
                row.put("teamId", team.getId());
                row.put("teamName", team.getTeamName());
                row.put("collegeId", team.getCollegeId());
            }

            CompAward award = credit.getAwardId() == null ? null : awards.get(credit.getAwardId());
            if (award != null) {
                row.put("award", award.getAwardLevel());
                row.put("certificatePath", award.getCertificatePath());
            } else {
                // 校外申请
                String note = credit.getAuditNote();
                if (credit.getCertificatePath() == null && note != null) {
                    int idx = note.indexOf("证书:");
                    if (idx >= 0) {
                        String certPath = note.substring(idx + 3);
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

    private boolean exceedsLimit(BigDecimal additional) {
        return exceedsLimitForUser(UserContext.userId(), additional, null);
    }

    private boolean exceedsLimitForUser(Long userId, BigDecimal additional, Long excludeId) {
        BigDecimal committedAndPending = creditMapper.selectList(
                        new LambdaQueryWrapper<CompCreditApp>()
                                .eq(CompCreditApp::getUserId, userId)
                                .in(CompCreditApp::getStatus,
                                        "PENDING_COLLEGE", "PENDING_SCHOOL", "APPROVED")
                                .ne(excludeId != null, CompCreditApp::getId, excludeId))
                .stream()
                .map(item -> "APPROVED".equals(item.getStatus())
                        && item.getApprovedCredit() != null
                        ? item.getApprovedCredit() : item.getCreditApply())
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return committedAndPending.add(additional).compareTo(new BigDecimal("15")) > 0;
    }
}
