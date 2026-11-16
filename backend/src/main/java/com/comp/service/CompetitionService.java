package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompEdition;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.Competition;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompetitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CompetitionService {

    private final CompetitionMapper competitionMapper;
    private final CompEditionMapper editionMapper;
    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;

    public Result<List<Competition>> list() {
        return Result.ok(competitionMapper.selectList(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getStatus, "PUBLISHED")
                .orderByDesc(Competition::getId)));
    }

    public Result<List<Map<String, Object>>> open() {
        List<Competition> competitions = competitionMapper.selectList(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getStatus, "PUBLISHED")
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
                .eq(Competition::getStatus, "PUBLISHED")
                .orderByDesc(Competition::getId));
        Set<Long> registeredEditionIds = registeredEditionIds();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Competition competition : competitions) {
            List<CompEdition> editions = editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                    .eq(CompEdition::getCompetitionId, competition.getId())
                    .orderByDesc(CompEdition::getId));
            CompEdition openEdition = editions.stream().filter(this::registrationOpen).findFirst().orElse(null);
            boolean hasNotStarted = editions.stream().anyMatch(edition ->
                    "NOT_STARTED".equals(edition.getStatus())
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

    public Result<Competition> detail(Long id) {
        return Result.ok(competitionMapper.selectById(id));
    }

    public Result<Competition> create(Competition competition) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以新增竞赛");
        String error = validateCompetition(competition);
        if (error != null) return Result.fail(error);
        competition.setStatus("DRAFT");
        competition.setCreateBy(UserContext.userId());
        competitionMapper.insert(competition);
        return Result.ok(competition);
    }

    public Result<Competition> update(Competition competition) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以修改竞赛");
        if (competition.getId() == null) return Result.fail("竞赛记录不存在");
        String error = validateCompetition(competition);
        if (error != null) return Result.fail(error);
        competitionMapper.updateById(competition);
        return Result.ok(competition);
    }

    public Result<?> publish(Long id, String status) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以发布竞赛");
        if (!Set.of("DRAFT", "PUBLISHED", "CLOSED").contains(status)) return Result.fail("竞赛状态不正确");
        Competition competition = competitionMapper.selectById(id);
        if (competition == null) return Result.fail("竞赛不存在");
        competition.setStatus(status);
        competitionMapper.updateById(competition);
        return Result.ok();
    }

    public Result<List<CompEdition>> editions(Long competitionId) {
        return Result.ok(editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                .eq(CompEdition::getCompetitionId, competitionId)
                .orderByDesc(CompEdition::getId)));
    }

    public Result<List<CompEdition>> editionsAll() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以维护届次");
        return Result.ok(editionMapper.selectList(
                new LambdaQueryWrapper<CompEdition>().orderByDesc(CompEdition::getId)));
    }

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
        if (edition.getIsTeam() == null) edition.setIsTeam(1);
        if (edition.getId() == null) editionMapper.insert(edition);
        else editionMapper.updateById(edition);
        if (!"PUBLISHED".equals(competition.getStatus())) {
            competition.setStatus("PUBLISHED");
            competitionMapper.updateById(competition);
        }
        return Result.ok(edition);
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
        row.put("status", competition.getStatus());
        return row;
    }

    private boolean registrationOpen(CompEdition edition) {
        if (!"REGISTERING".equals(edition.getStatus())) return false;
        LocalDateTime now = LocalDateTime.now();
        if (edition.getRegisterStart() != null && now.isBefore(edition.getRegisterStart())) return false;
        return edition.getRegisterEnd() == null || !now.isAfter(edition.getRegisterEnd());
    }

    private Set<Long> registeredEditionIds() {
        if (!UserContext.is("STUDENT")) return Collections.emptySet();
        Set<Long> result = new HashSet<>();
        List<CompTeamMember> rows = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getUserId, UserContext.userId())
                .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
        for (CompTeamMember row : rows) {
            CompTeam team = teamMapper.selectById(row.getTeamId());
            if (team != null && !Set.of("CANCELED", "REJECTED").contains(team.getStatus())) {
                result.add(team.getEditionId());
            }
        }
        return result;
    }

    private String validateCompetition(Competition competition) {
        if (competition.getName() == null || competition.getName().isBlank()) return "请填写竞赛名称";
        if (competition.getLevel() == null || competition.getLevel().isBlank()) return "请选择竞赛级别";
        return null;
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
        return null;
    }
    public Result<?> delete(Long id) {

        // 校验存在性
        Competition competition = competitionMapper.selectById(id);
        if (competition == null) {
            return Result.fail("竞赛不存在或已被删除");
        }

        // 安全校验（重点！防止误删已发布的比赛）
        // 如果竞赛已经发布，或者下面已经有报名的届次，强行删除会引发脏数据
        if ("PUBLISHED".equals(competition.getStatus())) {
            // 如果你想演示删除已发布的数据，可以先注释掉下面这行；
            // 但在实际业务中，应当提示先将其下线（改为CLOSED）才能删除。
            // return Result.fail("该竞赛已发布，请先停止发布（关闭）后再删除");
        }

        // 可选：检查是否有相关的 edition（届次）数据
        Long editionCount = editionMapper.selectCount(new LambdaQueryWrapper<CompEdition>()
                .eq(CompEdition::getCompetitionId, id));
        if (editionCount > 0) {
            return Result.fail("该竞赛下存在届次数据，请先删除相关届次");
        }

        //  执行删除
        competitionMapper.deleteById(id);
        return Result.ok("删除成功");
    }
}
