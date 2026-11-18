package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.PageResult;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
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
    private final RuleVersionService ruleVersionService;


    @Value("${upload.dir}")
    private String uploadDir;

    public Result<List<Map<String, Object>>> candidates() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以登记获奖");
        Map<Long, List<CompReviewTask>> grouped = groupedReviewTasks();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, List<CompReviewTask>> entry : grouped.entrySet()) {
            CompTeam team = teamMapper.selectById(entry.getKey());
            if (team == null || !"RECOMMENDED".equals(team.getStatus())) continue;
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            ReviewAggregate aggregate = aggregate(entry.getValue(), requiredReviewCount(team));
            if (!aggregate.complete()) continue;
            CompAward existingAward = awardMapper.selectOne(new LambdaQueryWrapper<CompAward>()
                    .eq(CompAward::getTeamId, team.getId())
                    .orderByDesc(CompAward::getId)
                    .last("limit 1"));
            if (existingAward != null && !"REJECTED".equals(existingAward.getStatus())) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("teamId", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("editionId", team.getEditionId());
            putAggregate(row, aggregate);
            row.put("editionName", editionName(team.getEditionId()));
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
        Map<Long, List<CompReviewTask>> grouped = groupedReviewTasks();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, List<CompReviewTask>> entry : grouped.entrySet()) {
            CompTeam team = teamMapper.selectById(entry.getKey());
            if (team == null || !"RECOMMENDED".equals(team.getStatus())) continue;
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            ReviewAggregate aggregate = aggregate(entry.getValue(), requiredReviewCount(team));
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
            putAggregate(row, aggregate);
            row.put("reviewTime", aggregate.lastSubmitTime());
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
        if (file.getSize() > 20L * 1024 * 1024) {
            return Result.fail("证书或发票文件不能超过 20 MB");
        }
        String original = file.getOriginalFilename() == null ? "证书" :
                Paths.get(file.getOriginalFilename()).getFileName().toString();
        String extension = extensionOf(original);
        if (!CERTIFICATE_EXTENSIONS.contains(extension)) return Result.fail("证书仅支持 PDF、PNG、JPG");
        if (!validCertificateSignature(file, extension)) {
            return Result.fail("文件内容与证书格式不匹配");
        }
        Path directory = Paths.get(uploadDir, "certificates").toAbsolutePath().normalize();
        Files.createDirectories(directory);
        String storedName = UUID.randomUUID() + "." + extension;
        file.transferTo(directory.resolve(storedName).toFile());
        return Result.ok(Map.of(
                "path", "/uploads/certificates/" + storedName,
                "fileName", original
        ));
    }

    @Transactional
    public Result<CompAward> create(CompAward award) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以登记获奖");
        if (award.getTeamId() == null) return Result.fail("请选择获奖队伍");
        if (award.getAwardLevel() == null || award.getAwardLevel().isBlank()) {
            return Result.fail("请选择获奖级别和等级");
        }
        if (award.getCertificatePath() == null || award.getCertificatePath().isBlank()) {
            return Result.fail("请上传获奖证书");
        }
        if (!award.getCertificatePath().startsWith("/uploads/certificates/")) {
            return Result.fail("获奖证书路径无效，请重新上传");
        }
        long ruleCount = creditRuleMapper.selectCount(new LambdaQueryWrapper<CompCreditRule>()
                .eq(CompCreditRule::getAwardLevel, award.getAwardLevel()));
        if (ruleCount == 0) return Result.fail("该获奖等级尚未配置学分认定规则");

        CompTeam team = teamMapper.selectByIdForUpdate(award.getTeamId());
        if (team == null) return Result.fail("获奖队伍不存在");
        if (!"RECOMMENDED".equals(team.getStatus())) {
            return Result.fail("仅学校已完成推荐且评分完整的队伍可以登记获奖");
        }
        int requiredReviewCount = requiredReviewCount(team);
        List<CompReviewTask> tasks = activeReviewTasks(team.getId());
        long completed = tasks.stream()
                .filter(task -> "COMPLETED".equals(task.getStatus())).count();
        if (completed < requiredReviewCount) {
            return Result.fail("评审尚未完成，需要 " + requiredReviewCount
                    + " 名专家，当前已完成 " + completed + " 名");
        }
        CompAward existing = awardMapper.selectOne(new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getTeamId, team.getId())
                .orderByDesc(CompAward::getId)
                .last("limit 1"));
        if (existing != null && !"REJECTED".equals(existing.getStatus())) {
            return Result.fail("该队伍已经登记过获奖");
        }

        if (existing != null) award.setId(existing.getId());
        award.setEditionId(team.getEditionId());
        award.setStatus("PENDING_COLLEGE");
        award.setStatusChangedAt(LocalDateTime.now());
        award.setCollegeAuditBy(null);
        award.setSchoolAuditBy(null);
        award.setAuditNote("学校已登记，待学院核验证书");
        if (existing == null) awardMapper.insert(award);
        else awardMapper.updateById(award);

        workflowService.notify(team.getLeaderId(), "获奖信息已登记",
                "队伍“" + team.getTeamName() + "”的获奖信息已提交学院核验。", "AWARD", award.getId());
        workflowService.notifyRole("COLLEGE_ADMIN", team.getCollegeId(), "获奖信息待学院核验",
                "队伍“" + team.getTeamName() + "”的获奖信息等待学院核验",
                "AWARD", award.getId());
        workflowService.record("登记获奖", "AWARD", award.getId(), "登记获奖并提交学院核验");
        return Result.ok(award);
    }

    public Result<?> list() {
        if (!UserContext.is("SCHOOL_ADMIN", "COLLEGE_ADMIN")) return Result.fail("无权查看获奖记录");
        List<CompAward> awards = awardMapper.selectList(
                new LambdaQueryWrapper<CompAward>().orderByDesc(CompAward::getId));
        if (UserContext.is("SCHOOL_ADMIN")) return Result.ok(awards);

        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        return Result.ok(withTeamInfo(awards).stream()
                .filter(row -> Objects.equals(row.get("collegeId"), admin.getCollegeId()))
                .collect(Collectors.toList()));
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

    public Result<PageResult<Map<String, Object>>> pendingCollegePage(int page, int size) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以初核获奖");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        Page<CompAward> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        awardMapper.selectPage(paging, new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getStatus, "PENDING_COLLEGE")
                .inSql(CompAward::getTeamId,
                        "SELECT id FROM comp_team WHERE college_id = " + admin.getCollegeId())
                .orderByDesc(CompAward::getId));
        return Result.ok(PageResult.of(withTeamInfo(paging.getRecords()), paging));
    }

    @Transactional
    public Result<?> auditCollege(Long id, Map<String, String> body) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以初核获奖");
        CompAward award = awardMapper.selectByIdForUpdate(id);
        if (award == null) return Result.fail("获奖记录不存在");
        if (!"PENDING_COLLEGE".equals(award.getStatus())) return Result.fail("该获奖记录当前不在学院初核环节");
        CompTeam team = teamMapper.selectById(award.getTeamId());
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (team == null || admin == null || !Objects.equals(team.getCollegeId(), admin.getCollegeId())) {
            return Result.fail("只能核验本学院获奖记录");
        }
        boolean pass = "true".equals(body.get("pass"));
        String note = stringValue(body.get("note"));
        if (!pass && note.isBlank()) return Result.fail("请填写学院驳回原因");
        award.setStatus(pass ? "PENDING_SCHOOL" : "REJECTED");
        award.setStatusChangedAt(LocalDateTime.now());
        award.setCollegeAuditBy(UserContext.userId());
        award.setAuditNote(note);
        awardMapper.updateById(award);
        workflowService.notify(team.getLeaderId(), pass ? "获奖初核通过" : "获奖初核被驳回",
                pass ? "获奖信息已进入学校复核" : "请补充或更正获奖材料", "AWARD", award.getId());
        if (pass) {
            workflowService.notifyRole("SCHOOL_ADMIN", null, "获奖信息待校级复核",
                    "队伍“" + team.getTeamName() + "”的获奖信息已通过学院核验，等待学校复核",
                    "AWARD", award.getId());
        }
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

    public Result<PageResult<Map<String, Object>>> pendingSchoolPage(int page, int size) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以复核获奖");
        Page<CompAward> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        awardMapper.selectPage(paging, new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getStatus, "PENDING_SCHOOL")
                .orderByDesc(CompAward::getId));
        return Result.ok(PageResult.of(withTeamInfo(paging.getRecords()), paging));
    }

    @Transactional
    public Result<?> auditSchool(Long id, Map<String, String> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以复核获奖");
        CompAward award = awardMapper.selectByIdForUpdate(id);
        if (award == null) return Result.fail("获奖记录不存在");
        if (!"PENDING_SCHOOL".equals(award.getStatus())) return Result.fail("该获奖记录当前不在学校复核环节");

        boolean pass = "true".equals(body.get("pass"));
        String note = stringValue(body.get("note"));
        if (!pass && note.isBlank()) return Result.fail("请填写学校驳回原因");
        award.setStatus(pass ? "APPROVED" : "REJECTED");
        award.setStatusChangedAt(LocalDateTime.now());
        award.setSchoolAuditBy(UserContext.userId());
        award.setAuditNote(note);
        awardMapper.updateById(award);

        CompTeam team = teamMapper.selectById(award.getTeamId());
        if (team != null) {
            if (pass) {
                workflowService.notify(team.getLeaderId(), "获奖认定通过",
                        "恭喜！您的获奖已被学校认定，可前往学分认定页面发起申请。", "AWARD", award.getId());
                if (team.getTeacherId() != null) {
                    workflowService.notify(team.getTeacherId(), "指导成果认定通过",
                            "您指导的【" + team.getTeamName() + "】获奖已被学校认定。", "AWARD", award.getId());
                }
            } else {
                workflowService.notify(team.getLeaderId(), "获奖认定被驳回",
                        "驳回原因：" + note, "AWARD", award.getId());
            }
        }

        workflowService.record(pass ? "获奖校级认定通过" : "获奖校级认定驳回", "AWARD", id,
                pass ? "学校认定通过，学生可申请学分" : "学校认定未通过");
        return Result.ok("认定成功，学生可申请学分");
    }

    private List<Map<String, Object>> withTeamInfo(List<CompAward> awards) {
        if (awards.isEmpty()) return List.of();
        Set<Long> teamIds = awards.stream().map(CompAward::getTeamId).collect(Collectors.toSet());
        Map<Long, CompTeam> teams = teamMapper.selectBatchIds(teamIds).stream()
                .collect(Collectors.toMap(CompTeam::getId, item -> item));
        Set<Long> editionIds = teams.values().stream().map(CompTeam::getEditionId)
                .collect(Collectors.toSet());
        Map<Long, CompEdition> editions = editionIds.isEmpty() ? Map.of()
                : editionMapper.selectBatchIds(editionIds).stream()
                .collect(Collectors.toMap(CompEdition::getId, item -> item));
        Set<Long> competitionIds = editions.values().stream().map(CompEdition::getCompetitionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Competition> competitions = competitionIds.isEmpty() ? Map.of()
                : competitionMapper.selectBatchIds(competitionIds).stream()
                .collect(Collectors.toMap(Competition::getId, item -> item));
        Set<Long> leaderIds = teams.values().stream().map(CompTeam::getLeaderId)
                .collect(Collectors.toSet());
        Map<Long, CompUser> leaders = leaderIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(leaderIds).stream()
                .collect(Collectors.toMap(CompUser::getId, item -> item));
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
            CompTeam team = teams.get(award.getTeamId());
            if (team != null) {
                row.put("teamName", team.getTeamName());
                row.put("collegeId", team.getCollegeId());
                CompEdition edition = editions.get(team.getEditionId());
                Competition competition = edition == null ? null
                        : competitions.get(edition.getCompetitionId());
                row.put("editionName", edition == null ? "竞赛信息待补全"
                        : (competition == null ? "" : competition.getName() + " · ")
                        + edition.getEditionName());
                CompUser leader = leaders.get(team.getLeaderId());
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

    private Map<Long, List<CompReviewTask>> groupedReviewTasks() {
        List<CompReviewTask> tasks = reviewTaskMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .in(CompReviewTask::getStatus, "PENDING", "COMPLETED")
                .orderByDesc(CompReviewTask::getSubmitTime)
                .orderByDesc(CompReviewTask::getId));
        Map<Long, List<CompReviewTask>> grouped = new LinkedHashMap<>();
        for (CompReviewTask task : tasks) {
            grouped.computeIfAbsent(task.getTeamId(), key -> new ArrayList<>()).add(task);
        }
        return grouped;
    }

    private List<CompReviewTask> activeReviewTasks(Long teamId) {
        return reviewTaskMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .in(CompReviewTask::getStatus, "PENDING", "COMPLETED")
                .orderByAsc(CompReviewTask::getId));
    }

    private int requiredReviewCount(CompTeam team) {
        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        return Math.max(1, rule.reviewExpertCount());
    }

    private ReviewAggregate aggregate(List<CompReviewTask> tasks, int requiredCount) {
        List<CompReviewTask> completed = tasks.stream()
                .filter(task -> "COMPLETED".equals(task.getStatus()) && task.getScore() != null)
                .toList();
        BigDecimal average = null;
        BigDecimal minimum = null;
        BigDecimal maximum = null;
        LocalDateTime lastSubmitTime = null;
        if (!completed.isEmpty()) {
            BigDecimal total = BigDecimal.ZERO;
            for (CompReviewTask task : completed) {
                total = total.add(task.getScore());
                minimum = minimum == null || task.getScore().compareTo(minimum) < 0
                        ? task.getScore() : minimum;
                maximum = maximum == null || task.getScore().compareTo(maximum) > 0
                        ? task.getScore() : maximum;
                if (task.getSubmitTime() != null
                        && (lastSubmitTime == null || task.getSubmitTime().isAfter(lastSubmitTime))) {
                    lastSubmitTime = task.getSubmitTime();
                }
            }
            average = total.divide(BigDecimal.valueOf(completed.size()), 2, RoundingMode.HALF_UP);
        }
        List<Map<String, Object>> reviews = tasks.stream().map(task -> {
            CompUser expert = userMapper.selectById(task.getExpertId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("expertId", task.getExpertId());
            row.put("expertName", expert == null ? "评审专家" : expert.getRealName());
            row.put("status", task.getStatus());
            row.put("score", task.getScore());
            row.put("comment", task.getComment());
            row.put("submitTime", task.getSubmitTime());
            return row;
        }).toList();
        return new ReviewAggregate(tasks.size(), completed.size(), requiredCount,
                tasks.size() >= requiredCount && completed.size() >= requiredCount,
                average, minimum, maximum, lastSubmitTime, reviews);
    }

    private void putAggregate(Map<String, Object> row, ReviewAggregate aggregate) {
        row.put("score", aggregate.average());
        row.put("averageScore", aggregate.average());
        row.put("minScore", aggregate.minimum());
        row.put("maxScore", aggregate.maximum());
        row.put("assignedCount", aggregate.assignedCount());
        row.put("completedCount", aggregate.completedCount());
        row.put("requiredCount", aggregate.requiredCount());
        row.put("reviewCompleted", aggregate.complete());
        row.put("reviews", aggregate.reviews());
        row.put("comment", aggregate.completedCount() + "/" + aggregate.requiredCount()
                + " 名专家已提交评分"
                + (aggregate.average() == null ? "" : "，平均 " + aggregate.average() + " 分"));
    }

    private String extensionOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? "" : filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private boolean validCertificateSignature(MultipartFile file, String extension) throws IOException {
        byte[] header = file.getInputStream().readNBytes(8);
        return switch (extension) {
            case "pdf" -> header.length >= 5
                    && header[0] == '%' && header[1] == 'P'
                    && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
            case "png" -> header.length >= 8
                    && (header[0] & 0xFF) == 0x89 && header[1] == 'P'
                    && header[2] == 'N' && header[3] == 'G';
            case "jpg", "jpeg" -> header.length >= 3
                    && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            default -> false;
        };
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private record ReviewAggregate(
            int assignedCount,
            int completedCount,
            int requiredCount,
            boolean complete,
            BigDecimal average,
            BigDecimal minimum,
            BigDecimal maximum,
            LocalDateTime lastSubmitTime,
            List<Map<String, Object>> reviews
    ) {
    }
}
