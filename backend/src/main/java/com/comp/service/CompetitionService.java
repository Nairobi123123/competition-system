package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompCollege;
import com.comp.entity.CompEdition;
import com.comp.entity.CompEditionQuota;
import com.comp.entity.CompEditionScope;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompMajor;
import com.comp.entity.CompUser;
import com.comp.entity.Competition;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompEditionQuotaMapper;
import com.comp.mapper.CompEditionScopeMapper;
import com.comp.mapper.CompMajorMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompetitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CompetitionService {

    private static final Set<String> COMPETITION_LEVELS = Set.of("国家级", "省级", "校级");
    private static final Set<String> ATTACHMENT_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "zip", "rar", "7z", "txt", "png", "jpg", "jpeg"
    );

    @Value("${upload.dir}")
    private String uploadDir;

    private final CompetitionMapper competitionMapper;
    private final CompEditionMapper editionMapper;
    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompEditionScopeMapper scopeMapper;
    private final CompEditionQuotaMapper quotaMapper;
    private final CompCollegeMapper collegeMapper;
    private final CompMajorMapper majorMapper;
    private final CompUserMapper userMapper;
    private final WorkflowService workflowService;
    private final RuleVersionService ruleVersionService;
    private final CompetitionCategoryService categoryService;

    public Result<List<Map<String, Object>>> open() {
        List<Competition> competitions = competitionMapper.selectList(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getStatus, PUBLISHED)
                .orderByDesc(Competition::getId));
        Set<Long> registeredEditionIds = registeredEditionIds();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Competition competition : competitions) {
            List<CompEdition> editions = editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                    .eq(CompEdition::getCompetitionId, competition.getId())
                    .orderByDesc(CompEdition::getId));
            for (CompEdition edition : editions) {
                if (!registrationOpen(edition) || registeredEditionIds.contains(edition.getId())) continue;
                Map<String, Object> row = competitionMap(competition);
                row.put("editionId", edition.getId());
                row.put("editionName", edition.getEditionName());
                row.put("registerEnd", edition.getRegisterEnd());
                row.put("minTeamSize", edition.getMinTeamSize());
                row.put("maxTeamSize", edition.getMaxTeamSize());
                row.put("isTeam", edition.getIsTeam());
                row.put("statusText", "报名中");
                row.put("canRegister", true);
                result.add(row);
            }
        }
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> catalog() {
        List<Competition> competitions = competitionMapper.selectList(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getStatus, PUBLISHED)
                .orderByDesc(Competition::getId));
        Set<Long> registeredEditionIds = registeredEditionIds();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Competition competition : competitions) {
            List<CompEdition> editions = editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                    .eq(CompEdition::getCompetitionId, competition.getId())
                    .orderByDesc(CompEdition::getId));
            CompEdition openEdition = editions.stream().filter(this::registrationOpen).findFirst().orElse(null);
            boolean hasNotStarted = editions.stream().anyMatch(edition ->
                    NOT_STARTED.equals(edition.getStatus())
                            && (edition.getRegisterStart() == null
                            || LocalDateTime.now().isBefore(edition.getRegisterStart())));
            Map<String, Object> row = competitionMap(competition);
            boolean registered = openEdition != null && registeredEditionIds.contains(openEdition.getId());
            row.put("statusText", registered ? "已报名"
                    : openEdition != null ? "报名中" : hasNotStarted ? "未开始" : "已结束");
            row.put("canRegister", openEdition != null && !registered);
            row.put("editionId", openEdition == null ? null : openEdition.getId());
            row.put("registerEnd", openEdition == null ? null : openEdition.getRegisterEnd());
            result.add(row);
        }
        return Result.ok(result);
    }

    public Result<List<Competition>> all() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看竞赛档案");
        return Result.ok(competitionMapper.selectList(
                new LambdaQueryWrapper<Competition>().orderByDesc(Competition::getId)));
    }

    public Result<Competition> create(Competition competition) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以新增竞赛");
        String error = validateCompetition(competition);
        if (error != null) return Result.fail(error);
        competition.setStatus(DRAFT);
        competition.setCreateBy(UserContext.userId());
        competitionMapper.insert(competition);
        workflowService.record("新增竞赛", "COMPETITION", competition.getId(),
                "新增竞赛草稿：" + competition.getName());
        return Result.ok(competition);
    }

    public Result<Competition> update(Competition competition) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以修改竞赛");
        if (competition.getId() == null) return Result.fail("竞赛记录不存在");
        String error = validateCompetition(competition);
        if (error != null) return Result.fail(error);
        competitionMapper.updateById(competition);
        workflowService.record("修改竞赛", "COMPETITION", competition.getId(),
                "修改竞赛：" + competition.getName());
        return Result.ok(competition);
    }

    @Transactional
    public Result<Competition> uploadAttachment(Long id, MultipartFile file) throws IOException {
        if (!UserContext.is("SCHOOL_ADMIN")) {
            return Result.fail("仅学校管理员可以上传竞赛附件");
        }
        Competition competition = competitionMapper.selectById(id);
        if (competition == null) return Result.fail("竞赛不存在");
        if (file == null || file.isEmpty()) return Result.fail("请选择竞赛附件");
        if (file.getSize() > 50L * 1024 * 1024) return Result.fail("竞赛附件不能超过 50 MB");

        String original = file.getOriginalFilename() == null ? "竞赛附件"
                : Paths.get(file.getOriginalFilename()).getFileName().toString();
        int dot = original.lastIndexOf('.');
        String extension = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ATTACHMENT_EXTENSIONS.contains(extension)) {
            return Result.fail("附件格式不支持，请上传文档、压缩包、PDF 或图片");
        }

        Path directory = Paths.get(uploadDir, "competitions").toAbsolutePath().normalize();
        Files.createDirectories(directory);
        String storedName = UUID.randomUUID() + "." + extension;
        file.transferTo(directory.resolve(storedName).toFile());

        competition.setAttachmentName(original);
        competition.setAttachmentPath("/uploads/competitions/" + storedName);
        competitionMapper.updateById(competition);
        workflowService.record("上传竞赛附件", "COMPETITION", id,
                "上传附件：" + original);
        return Result.ok(competition);
    }

    public Result<?> publish(Long id, String status) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以发布竞赛");
        if (!Set.of(DRAFT, PUBLISHED, CLOSED).contains(status)) return Result.fail("竞赛状态不正确");
        Competition competition = competitionMapper.selectById(id);
        if (competition == null) return Result.fail("竞赛不存在");
        competition.setStatus(status);
        competitionMapper.updateById(competition);
        workflowService.record("变更竞赛状态", "COMPETITION", id,
                "竞赛状态变更为：" + status);
        return Result.ok();
    }

    public Result<List<CompEdition>> editionsAll() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以维护届次");
        return Result.ok(editionMapper.selectList(
                new LambdaQueryWrapper<CompEdition>().orderByDesc(CompEdition::getId)));
    }

    public Result<List<Map<String, Object>>> filterOptions() {
        if (!UserContext.is("SCHOOL_ADMIN", "COLLEGE_ADMIN")) {
            return Result.fail(403, "仅学校或学院管理员可以查看竞赛筛选数据");
        }
        List<Competition> competitions = competitionMapper.selectList(
                new LambdaQueryWrapper<Competition>()
                        .eq(Competition::getStatus, PUBLISHED)
                        .orderByDesc(Competition::getId));
        List<CompEdition> editions = editionMapper.selectList(
                new LambdaQueryWrapper<CompEdition>().orderByDesc(CompEdition::getId));
        return Result.ok(competitions.stream().map(competition -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", competition.getId());
            row.put("name", competition.getName());
            row.put("editions", editions.stream()
                    .filter(edition -> Objects.equals(edition.getCompetitionId(), competition.getId()))
                    .map(edition -> Map.<String, Object>of(
                            "id", edition.getId(),
                            "name", edition.getEditionName()))
                    .toList());
            return row;
        }).toList());
    }

    @Transactional
    public Result<CompEdition> saveEdition(CompEdition edition) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以维护届次");
        Competition competition = competitionMapper.selectById(edition.getCompetitionId());
        if (competition == null) return Result.fail("所属竞赛不存在");
        String error = validateEdition(edition);
        if (error != null) return Result.fail(error);
        if (edition.getMaxTeamSize() == null) {
            edition.setMaxTeamSize(Objects.equals(edition.getIsTeam(), 0) ? 1 : 3);
        }
        if (edition.getMinTeamSize() == null) {
            edition.setMinTeamSize(1);
        }
        if (edition.getReviewExpertCount() == null) {
            edition.setReviewExpertCount(1);
        }
        if (edition.getCrossCollegeAllowed() == null) edition.setCrossCollegeAllowed(0);
        if (edition.getMaxCompetitionsPerStudent() == null) edition.setMaxCompetitionsPerStudent(0);
        if (edition.getIsTeam() == null) edition.setIsTeam(1);
        if (edition.getId() == null) editionMapper.insert(edition);
        else editionMapper.updateById(edition);
        if (!PUBLISHED.equals(competition.getStatus())) {
            competition.setStatus(PUBLISHED);
            competitionMapper.updateById(competition);
        }
        ruleVersionService.createSnapshotFromCurrentEdition(edition.getId());
        workflowService.record("保存竞赛届次", "EDITION", edition.getId(),
                "保存届次：" + edition.getEditionName());
        return Result.ok(edition);
    }

    public Result<Map<String, Object>> eligibilityOptions() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看资格选项");
        Map<String, Object> result = new LinkedHashMap<>();
        List<CompCollege> colleges = collegeMapper.selectList(
                new LambdaQueryWrapper<CompCollege>().eq(CompCollege::getEnabled, 1));
        Set<Long> enabledCollegeIds = colleges.stream().map(CompCollege::getId)
                .collect(java.util.stream.Collectors.toSet());
        result.put("colleges", colleges);
        result.put("majors", majorMapper.selectList(
                        new LambdaQueryWrapper<CompMajor>().eq(CompMajor::getEnabled, 1))
                .stream().filter(item -> enabledCollegeIds.contains(item.getCollegeId()))
                .map(item -> item.getName()).filter(Objects::nonNull).distinct().sorted().toList());
        result.put("grades", userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                        .eq(CompUser::getUserType, "STUDENT")
                        .isNotNull(CompUser::getGrade)
                        .ne(CompUser::getGrade, ""))
                .stream().map(CompUser::getGrade).distinct().sorted().toList());
        return Result.ok(result);
    }

    public Result<Map<String, Object>> editionRules(Long editionId) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看届次规则");
        CompEdition edition = editionMapper.selectById(editionId);
        if (edition == null) return Result.fail("竞赛届次不存在");
        List<CompEditionScope> scopes = scopeMapper.selectList(
                new LambdaQueryWrapper<CompEditionScope>()
                        .eq(CompEditionScope::getEditionId, editionId)
                        .orderByAsc(CompEditionScope::getId));
        List<CompEditionQuota> quotas = quotaMapper.selectList(
                new LambdaQueryWrapper<CompEditionQuota>()
                        .eq(CompEditionQuota::getEditionId, editionId)
                        .orderByAsc(CompEditionQuota::getCollegeId));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("editionId", editionId);
        result.put("crossCollegeAllowed", edition.getCrossCollegeAllowed() == 1);
        result.put("maxCompetitionsPerStudent",
                edition.getMaxCompetitionsPerStudent() == null ? 0 : edition.getMaxCompetitionsPerStudent());
        result.put("eligibleCollegeIds", scopeLongValues(scopes, "COLLEGE"));
        result.put("eligibleMajors", scopeValues(scopes, "MAJOR"));
        result.put("eligibleGrades", scopeValues(scopes, "GRADE"));
        result.put("quotas", quotas);
        return Result.ok(result);
    }

    @Transactional
    public Result<?> saveEditionRules(Long editionId, Map<String, Object> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以维护届次规则");
        CompEdition edition = editionMapper.selectByIdForUpdate(editionId);
        if (edition == null) return Result.fail("竞赛届次不存在");
        int maxCompetitions = intValue(body.get("maxCompetitionsPerStudent"), 0);
        if (maxCompetitions < 0 || maxCompetitions > 20) {
            return Result.fail("同时参赛上限应为 0 至 20，0 表示不限制");
        }
        edition.setCrossCollegeAllowed(booleanValue(body.get("crossCollegeAllowed")) ? 1 : 0);
        edition.setMaxCompetitionsPerStudent(maxCompetitions);
        editionMapper.updateById(edition);

        Object collegeValue = body.get("eligibleCollegeIds");
        List<Long> collegeIds = longList(collegeValue);
        if (collegeValue instanceof List<?> rawColleges && collegeIds.size() != rawColleges.size()) {
            return Result.fail("参赛学院配置格式不正确");
        }
        List<String> majors = stringList(body.get("eligibleMajors"));
        List<String> grades = stringList(body.get("eligibleGrades"));
        for (Long collegeId : collegeIds) {
            CompCollege college = collegeMapper.selectById(collegeId);
            if (college == null || !Objects.equals(college.getEnabled(), 1)) {
                return Result.fail("资格范围中的学院不存在或已停用");
            }
        }
        scopeMapper.delete(new LambdaQueryWrapper<CompEditionScope>()
                .eq(CompEditionScope::getEditionId, editionId));
        for (Long collegeId : collegeIds) {
            insertScope(editionId, "COLLEGE", String.valueOf(collegeId));
        }
        for (String major : majors) insertScope(editionId, "MAJOR", major);
        for (String grade : grades) insertScope(editionId, "GRADE", grade);

        Object quotaValue = body.get("quotas");
        Map<Long, Integer> quotaValues = new LinkedHashMap<>();
        if (quotaValue instanceof Map<?, ?> quotaMap) {
            for (Map.Entry<?, ?> entry : quotaMap.entrySet()) {
                Long collegeId;
                try {
                    collegeId = Long.valueOf(entry.getKey().toString());
                } catch (NumberFormatException e) {
                    return Result.fail("学院名额配置格式不正确");
                }
                Integer quota = intValue(entry.getValue(), -1);
                if (quota < 0) return Result.fail("学院名额不能小于 0");
                CompCollege college = collegeMapper.selectById(collegeId);
                if (college == null || !Objects.equals(college.getEnabled(), 1)) {
                    return Result.fail("配置名额的学院不存在或已停用");
                }
                long used = teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                        .eq(CompTeam::getEditionId, editionId)
                        .eq(CompTeam::getCollegeId, collegeId)
                        .in(CompTeam::getStatus, APPROVED, RECOMMENDED));
                if (quota < used) {
                    return Result.fail("学院名额不能低于当前已通过数量（已用 " + used + "）");
                }
                quotaValues.put(collegeId, quota);
            }
        }
        quotaMapper.delete(new LambdaQueryWrapper<CompEditionQuota>()
                .eq(CompEditionQuota::getEditionId, editionId));
        for (Map.Entry<Long, Integer> entry : quotaValues.entrySet()) {
            CompEditionQuota row = new CompEditionQuota();
            row.setEditionId(editionId);
            row.setCollegeId(entry.getKey());
            row.setQuota(entry.getValue());
            quotaMapper.insert(row);
        }
        ruleVersionService.createSnapshot(editionId,
                edition.getCrossCollegeAllowed() == 1,
                maxCompetitions,
                edition.getIsTeam() == null ? 1 : edition.getIsTeam(),
                edition.getMinTeamSize() == null ? 1 : edition.getMinTeamSize(),
                edition.getMaxTeamSize() == null ? 3 : edition.getMaxTeamSize(),
                edition.getReviewExpertCount() == null ? 1 : edition.getReviewExpertCount(),
                edition.getWorkEnd(),
                collegeIds, majors, grades, quotaValues);
        workflowService.record("更新参赛资格与名额", "EDITION", editionId,
                "更新学院范围、专业、年级、跨学院、参赛上限和学院名额");
        return Result.ok("资格与名额已保存");
    }

    private Map<String, Object> competitionMap(Competition competition) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", competition.getId());
        row.put("name", competition.getName());
        row.put("category", competition.getCategory());
        row.put("level", competition.getLevel());
        row.put("organizer", competition.getOrganizer());
        row.put("description", competition.getDescription());
        row.put("rules", competition.getRules());
        row.put("attachmentName", competition.getAttachmentName());
        row.put("attachmentPath", competition.getAttachmentPath());
        row.put("status", competition.getStatus());
        return row;
    }

    private void insertScope(Long editionId, String type, String value) {
        CompEditionScope scope = new CompEditionScope();
        scope.setEditionId(editionId);
        scope.setScopeType(type);
        scope.setScopeValue(value);
        scopeMapper.insert(scope);
    }

    private List<String> scopeValues(List<CompEditionScope> scopes, String type) {
        return scopes.stream().filter(item -> type.equals(item.getScopeType()))
                .map(CompEditionScope::getScopeValue).distinct().sorted().toList();
    }

    private List<Long> scopeLongValues(List<CompEditionScope> scopes, String type) {
        return scopeValues(scopes, type).stream().map(Long::valueOf).toList();
    }

    private List<Long> longList(Object value) {
        if (!(value instanceof List<?> list)) return List.of();
        LinkedHashSet<Long> result = new LinkedHashSet<>();
        for (Object item : list) {
            try {
                result.add(Long.valueOf(item.toString()));
            } catch (NumberFormatException ignored) {
                // Invalid values are ignored; the service validates through database references later.
            }
        }
        return new ArrayList<>(result);
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) return List.of();
        return list.stream().map(Object::toString).map(String::trim)
                .filter(item -> !item.isBlank()).distinct().sorted().toList();
    }

    private int intValue(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private boolean booleanValue(Object value) {
        return value instanceof Boolean booleanValue ? booleanValue
                : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private boolean registrationOpen(CompEdition edition) {
        if (!REGISTERING.equals(edition.getStatus())) return false;
        LocalDateTime now = LocalDateTime.now();
        if (edition.getRegisterStart() != null && now.isBefore(edition.getRegisterStart())) return false;
        return edition.getRegisterEnd() == null || !now.isAfter(edition.getRegisterEnd());
    }

    private Set<Long> registeredEditionIds() {
        if (!UserContext.is("STUDENT")) return Collections.emptySet();
        Set<Long> result = new HashSet<>();
        List<CompTeamMember> rows = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getUserId, UserContext.userId())
                .in(CompTeamMember::getStatus, PENDING, ACCEPTED));
        for (CompTeamMember row : rows) {
            CompTeam team = teamMapper.selectById(row.getTeamId());
            if (team != null && !Set.of(CANCELED, REJECTED).contains(team.getStatus())) {
                result.add(team.getEditionId());
            }
        }
        return result;
    }

    private String validateCompetition(Competition competition) {
        if (competition.getCategory() != null) {
            competition.setCategory(competition.getCategory().trim());
        }
        if (competition.getName() == null || competition.getName().isBlank()) return "请填写竞赛名称";
        if (!COMPETITION_LEVELS.contains(competition.getLevel())) {
            return "竞赛级别只能是国家级、省级或校级";
        }
        return categoryService.validationError(competition.getCategory());
    }

    private String validateEdition(CompEdition edition) {
        if (edition.getCompetitionId() == null) return "请选择所属竞赛";
        if (edition.getYear() == null || edition.getYear().isBlank()) return "请填写届次年份";
        if (edition.getEditionName() == null || edition.getEditionName().isBlank()) return "请填写届次名称";
        if (edition.getRegisterStart() != null && edition.getRegisterEnd() != null
                && edition.getRegisterStart().isAfter(edition.getRegisterEnd())) {
            return "报名开始时间不能晚于报名截止时间";
        }
        if (edition.getRegisterEnd() != null && edition.getWorkEnd() != null
                && edition.getRegisterEnd().isAfter(edition.getWorkEnd())) {
            return "作品截止时间不能早于报名截止时间";
        }
        if (edition.getMaxTeamSize() != null && edition.getMaxTeamSize() < 1) return "队伍人数至少为 1 人";
        if (edition.getMinTeamSize() != null && edition.getMinTeamSize() < 1) return "队伍最少人数至少为 1 人";
        if (edition.getMinTeamSize() != null && edition.getMaxTeamSize() != null
                && edition.getMinTeamSize() > edition.getMaxTeamSize()) {
            return "队伍最少人数不能大于最多人数";
        }
        if (edition.getReviewExpertCount() != null
                && (edition.getReviewExpertCount() < 1 || edition.getReviewExpertCount() > 9)) {
            return "评审专家人数应为 1 至 9 人";
        }
        if (edition.getMaxCompetitionsPerStudent() != null
                && (edition.getMaxCompetitionsPerStudent() < 0
                || edition.getMaxCompetitionsPerStudent() > 20)) {
            return "同时参赛上限应为 0 至 20";
        }
        return null;
    }
    public Result<?> delete(Long id) {
        if (!UserContext.is("SCHOOL_ADMIN")) {
            return Result.fail(403, "仅学校管理员可以删除竞赛");
        }

        Competition competition = competitionMapper.selectById(id);
        if (competition == null) {
            return Result.fail("竞赛不存在或已被删除");
        }
        if (!DRAFT.equals(competition.getStatus())) {
            return Result.fail("仅草稿状态的竞赛可以删除，已发布竞赛请先关闭并归档");
        }

        Long editionCount = editionMapper.selectCount(new LambdaQueryWrapper<CompEdition>()
                .eq(CompEdition::getCompetitionId, id));
        if (editionCount > 0) {
            return Result.fail("该竞赛下存在届次数据，不能删除");
        }

        competitionMapper.deleteById(id);
        workflowService.record("删除竞赛草稿", "COMPETITION", id,
                "删除竞赛草稿：" + competition.getName());
        return Result.ok("删除成功");
    }
}
