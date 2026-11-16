package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AwardService {

    private static final Set<String> CERTIFICATE_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");

    private final CompAwardMapper awardMapper;
    private final CompTeamMapper teamMapper;
    private final CompReviewTaskMapper reviewTaskMapper;
    private final CompUserMapper userMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final CompCreditRuleMapper creditRuleMapper;
    private final WorkflowService workflowService;
    private final CompTeamMemberMapper memberMapper;
    private final CompCreditAppMapper creditAppMapper;


    @Value("${upload.dir}")
    private String uploadDir;

    public Result<List<Map<String, Object>>> candidates() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以登记获奖");
        List<CompReviewTask> completed = reviewTaskMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getStatus, "COMPLETED")
                .orderByDesc(CompReviewTask::getSubmitTime));
        List<Map<String, Object>> result = new ArrayList<>();
        Set<Long> handledTeams = new HashSet<>();
        for (CompReviewTask task : completed) {
            if (!handledTeams.add(task.getTeamId())) continue;
            long awardCount = awardMapper.selectCount(
                    new LambdaQueryWrapper<CompAward>().eq(CompAward::getTeamId, task.getTeamId()));
            if (awardCount > 0) continue;
            CompTeam team = teamMapper.selectById(task.getTeamId());
            if (team == null || !Set.of("APPROVED", "RECOMMENDED").contains(team.getStatus())) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("teamId", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("editionId", team.getEditionId());
            row.put("score", task.getScore());
            row.put("comment", task.getComment());
            row.put("editionName", editionName(team.getEditionId()));
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            Competition competition = edition == null ? null : competitionMapper.selectById(edition.getCompetitionId());
            row.put("editionLabel", edition == null ? "届次信息待补全" : edition.getEditionName());
            row.put("competitionId", competition == null ? null : competition.getId());
            row.put("competitionName", competition == null ? "竞赛信息待补全" : competition.getName());
            row.put("level", competition == null ? "" : competition.getLevel());
            result.add(row);
        }
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> scoreboard() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看专家评分汇总");
        List<CompReviewTask> completed = reviewTaskMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getStatus, "COMPLETED")
                .orderByDesc(CompReviewTask::getSubmitTime)
                .orderByDesc(CompReviewTask::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        Set<Long> handledTeams = new HashSet<>();
        for (CompReviewTask task : completed) {
            if (!handledTeams.add(task.getTeamId())) continue;
            CompTeam team = teamMapper.selectById(task.getTeamId());
            if (team == null) continue;
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            Competition competition = edition == null ? null : competitionMapper.selectById(edition.getCompetitionId());
            CompAward award = awardMapper.selectList(new LambdaQueryWrapper<CompAward>()
                            .eq(CompAward::getTeamId, team.getId())
                            .orderByDesc(CompAward::getId)
                            .last("limit 1"))
                    .stream().findFirst().orElse(null);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("teamId", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("editionId", team.getEditionId());
            row.put("editionName", edition == null ? "届次信息待补全" : edition.getEditionName());
            row.put("competitionId", competition == null ? null : competition.getId());
            row.put("competitionName", competition == null ? "竞赛信息待补全" : competition.getName());
            row.put("level", competition == null ? "" : competition.getLevel());
            row.put("score", task.getScore());
            row.put("comment", task.getComment());
            row.put("reviewTime", task.getSubmitTime());
            row.put("awardId", award == null ? null : award.getId());
            row.put("awardLevel", award == null ? null : award.getAwardLevel());
            row.put("awardStatus", award == null ? null : award.getStatus());
            result.add(row);
        }
        return Result.ok(result);
    }

    public Result<Map<String, String>> uploadCertificate(MultipartFile file) throws IOException {
        if (!UserContext.is("STUDENT", "SCHOOL_ADMIN")) {
            return Result.fail("无权上传证书或发票");
        }
        if (file.isEmpty()) return Result.fail("请选择证书文件");
        String original = file.getOriginalFilename() == null ? "证书" :
                Paths.get(file.getOriginalFilename()).getFileName().toString();
        String extension = extensionOf(original);
        if (!CERTIFICATE_EXTENSIONS.contains(extension)) return Result.fail("证书仅支持 PDF、PNG、JPG");
        Path directory = Paths.get(uploadDir, "certificates").toAbsolutePath().normalize();
        Files.createDirectories(directory);
        String storedName = UUID.randomUUID() + "." + extension;
        file.transferTo(directory.resolve(storedName).toFile());
        return Result.ok(Map.of(
                "path", "/uploads/certificates/" + storedName,
                "fileName", original
        ));
    }

    public Result<CompAward> create(CompAward award) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以登记获奖");
        if (award.getTeamId() == null) return Result.fail("请选择获奖队伍");
        if (award.getAwardLevel() == null || award.getAwardLevel().isBlank()) {
            return Result.fail("请选择获奖级别和等级");
        }
        if (award.getCertificatePath() == null || award.getCertificatePath().isBlank()) {
            return Result.fail("请上传获奖证书");
        }
        long ruleCount = creditRuleMapper.selectCount(new LambdaQueryWrapper<CompCreditRule>()
                .eq(CompCreditRule::getAwardLevel, award.getAwardLevel()));
        if (ruleCount == 0) return Result.fail("该获奖等级尚未配置学分认定规则");

        CompTeam team = teamMapper.selectById(award.getTeamId());
        if (team == null) return Result.fail("获奖队伍不存在");
        if (!Set.of("APPROVED", "RECOMMENDED").contains(team.getStatus())) {
            return Result.fail("该队伍当前不能登记获奖");
        }
        long completed = reviewTaskMapper.selectCount(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, team.getId())
                .eq(CompReviewTask::getStatus, "COMPLETED"));
        if (completed == 0) return Result.fail("该队伍尚未完成专家评审");
        long duplicate = awardMapper.selectCount(
                new LambdaQueryWrapper<CompAward>().eq(CompAward::getTeamId, team.getId()));
        if (duplicate > 0) return Result.fail("该队伍已经登记过获奖");

        // 🔥 1. 跳过所有审核，直接设为最终认定状态 APPROVED
        award.setEditionId(team.getEditionId());

        // 🔥 核心修改：不再进入 PENDING_SCHOOL，直接 APPROVED！
        award.setStatus("APPROVED");
        award.setSchoolAuditBy(UserContext.userId());
        award.setAuditNote("学校统一登记认定");
        awardMapper.insert(award);

        // 🔥 核心：瞬间给所有人发学分
        CompCreditRule rule = creditRuleMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                .eq(CompCreditRule::getAwardLevel, award.getAwardLevel()).last("limit 1"));

        if (rule != null && rule.getCreditValue() != null) {
            List<CompTeamMember> members = memberMapper.selectList(
                    new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, team.getId()));

            for (CompTeamMember member : members) {
                CompCreditApp creditApp = new CompCreditApp();
                creditApp.setAwardId(award.getId());
                creditApp.setUserId(member.getUserId());
                creditApp.setTeamId(team.getId());
                creditApp.setCreditApply(rule.getCreditValue());
                creditApp.setApprovedCredit(rule.getCreditValue());
                creditApp.setStatus("APPROVED"); // 学分直接通过
                creditApp.setSchoolAuditBy(UserContext.userId());
                creditApp.setCreateTime(java.time.LocalDateTime.now());
                creditAppMapper.insert(creditApp);
            }
        }

        // 发送通知
        workflowService.notify(team.getLeaderId(), "获奖及学分已下发",
                "队伍“" + team.getTeamName() + "”获奖已被学校直接认定，学分已入账。", "AWARD", award.getId());

        workflowService.record("登记并认定获奖", "AWARD", award.getId(), "登记获奖并自动发放学分");
        return Result.ok(award);
    }

    public Result<?> list() {
        if (!UserContext.is("SCHOOL_ADMIN", "COLLEGE_ADMIN")) return Result.fail("无权查看获奖记录");
        return Result.ok(awardMapper.selectList(
                new LambdaQueryWrapper<CompAward>().orderByDesc(CompAward::getId)));
    }

    public Result<List<Map<String, Object>>> pendingCollege() {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以初核获奖");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        List<CompAward> awards = awardMapper.selectList(new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getStatus, "PENDING_COLLEGE")
                .orderByDesc(CompAward::getId));
        return Result.ok(withTeamInfo(awards).stream()
                .filter(row -> Objects.equals(row.get("collegeId"), admin.getCollegeId()))
                .collect(Collectors.toList()));
    }

    public Result<?> auditCollege(Long id, Map<String, String> body) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以初核获奖");
        CompAward award = awardMapper.selectById(id);
        if (award == null) return Result.fail("获奖记录不存在");
        if (!"PENDING_COLLEGE".equals(award.getStatus())) return Result.fail("该获奖记录当前不在学院初核环节");
        CompTeam team = teamMapper.selectById(award.getTeamId());
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (team == null || admin == null || !Objects.equals(team.getCollegeId(), admin.getCollegeId())) {
            return Result.fail("只能核验本学院获奖记录");
        }
        boolean pass = "true".equals(body.get("pass"));
        award.setStatus(pass ? "PENDING_SCHOOL" : "REJECTED");
        award.setCollegeAuditBy(UserContext.userId());
        award.setAuditNote(stringValue(body.get("note")));
        awardMapper.updateById(award);
        workflowService.notify(team.getLeaderId(), pass ? "获奖初核通过" : "获奖初核被驳回",
                pass ? "获奖信息已进入学校复核" : "请补充或更正获奖材料", "AWARD", award.getId());
        workflowService.record(pass ? "获奖学院初核通过" : "获奖学院初核驳回", "AWARD", id,
                pass ? "学院核验证书通过" : "学院核验证书未通过");
        return Result.ok();
    }

    public Result<List<Map<String, Object>>> pendingSchool() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以复核获奖");
        List<CompAward> awards = awardMapper.selectList(new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getStatus, "PENDING_SCHOOL")
                .orderByDesc(CompAward::getId));
        return Result.ok(withTeamInfo(awards));
    }

    public Result<?> auditSchool(Long id, Map<String, String> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以复核获奖");
        CompAward award = awardMapper.selectById(id);
        if (award == null) return Result.fail("获奖记录不存在");
        if (!"PENDING_SCHOOL".equals(award.getStatus())) return Result.fail("该获奖记录当前不在学校复核环节");

        boolean pass = "true".equals(body.get("pass"));
        award.setStatus(pass ? "APPROVED" : "REJECTED");
        award.setSchoolAuditBy(UserContext.userId());
        award.setAuditNote(stringValue(body.get("note")));
        awardMapper.updateById(award);

        CompTeam team = teamMapper.selectById(award.getTeamId());
        if (team != null) {
            if (pass) {
                // 🔥 核心：自动匹配学分规则并下发给队伍所有成员
                CompCreditRule rule = creditRuleMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                        .eq(CompCreditRule::getAwardLevel, award.getAwardLevel()).last("limit 1"));

                if (rule != null && rule.getCreditValue() != null) {
                    List<CompTeamMember> members = memberMapper.selectList(
                            new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, team.getId()));

                    for (CompTeamMember member : members) {
                        CompCreditApp creditApp = new CompCreditApp();
                        creditApp.setAwardId(award.getId());
                        creditApp.setUserId(member.getUserId());
                        creditApp.setTeamId(team.getId());
                        creditApp.setCreditApply(rule.getCreditValue());
                        creditApp.setApprovedCredit(rule.getCreditValue()); // 直接发放
                        creditApp.setStatus("APPROVED"); // 直接打上已通过标签
                        creditApp.setSchoolAuditBy(UserContext.userId());
                        creditApp.setCreateTime(java.time.LocalDateTime.now());
                        creditAppMapper.insert(creditApp);
                    }
                }

                // 通知队长和老师
                workflowService.notify(team.getLeaderId(), "获奖认定通过",
                        "恭喜！您的获奖已被学校认定，对应学分已自动发放。", "AWARD", award.getId());
                if (team.getTeacherId() != null) {
                    workflowService.notify(team.getTeacherId(), "指导成果认定通过",
                            "您指导的【" + team.getTeamName() + "】获奖已被学校认定。", "AWARD", award.getId());
                }
            } else {
                workflowService.notify(team.getLeaderId(), "获奖认定被驳回",
                        "驳回原因：" + stringValue(body.get("note")), "AWARD", award.getId());
            }
        }

        workflowService.record(pass ? "获奖校级认定通过" : "获奖校级认定驳回", "AWARD", id,
                pass ? "学校认定通过，学分已自动下发" : "学校认定未通过");
        return Result.ok("认定成功，学分已自动发放");
    }

    private List<Map<String, Object>> withTeamInfo(List<CompAward> awards) {
        return awards.stream().map(award -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", award.getId());
            row.put("teamId", award.getTeamId());
            row.put("awardLevel", award.getAwardLevel());
            row.put("awardRank", award.getAwardRank());
            row.put("certificatePath", award.getCertificatePath());
            row.put("status", award.getStatus());
            row.put("createTime", award.getCreateTime());
            row.put("auditNote", award.getAuditNote());
            CompTeam team = teamMapper.selectById(award.getTeamId());
            if (team != null) {
                row.put("teamName", team.getTeamName());
                row.put("collegeId", team.getCollegeId());
                row.put("editionName", editionName(team.getEditionId()));
                CompUser leader = userMapper.selectById(team.getLeaderId());
                row.put("leaderName", leader == null ? "" : leader.getRealName());
            }
            return row;
        }).collect(Collectors.toList());
    }

    private String editionName(Long editionId) {
        CompEdition edition = editionMapper.selectById(editionId);
        if (edition == null) return "竞赛信息待补全";
        Competition competition = competitionMapper.selectById(edition.getCompetitionId());
        return (competition == null ? "" : competition.getName() + " · ") + edition.getEditionName();
    }

    private String extensionOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? "" : filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}
