package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.TeamUserView;
import com.comp.dto.UserView;
import com.comp.dto.PageResult;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TeamService {

    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompUserMapper userMapper;
    private final CompWorkMapper workMapper;
    private final CompReviewTaskMapper reviewTaskMapper;
    private final CompEditionMapper editionMapper;
    private final WorkflowService workflowService;
    private final CompetitionMapper competitionMapper;
    private final TeamAccessService teamAccessService;
    private final RuleVersionService ruleVersionService;
    private final CompAwardMapper awardMapper;
    private final CompFundAppMapper fundMapper;
    private final CompCollegeMapper collegeMapper;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result<Map<String, Object>> create(Map<String, Object> body) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以创建队伍");
        Long editionId = longValue(body.get("editionId"));
        String teamName = stringValue(body.get("teamName"));
        Long teacherId = longValue(body.get("teacherId"));
        if (editionId == null) return Result.fail("请选择竞赛届次");
        if (teamName.isBlank()) return Result.fail("请填写队伍名称");
        if (teacherId == null) return Result.fail("请选择指导教师");

        CompEdition edition = editionMapper.selectById(editionId);
        if (edition == null) return Result.fail("竞赛届次不存在");
        if (!registrationOpen(edition)) return Result.fail("当前不在该竞赛的报名时间内");
        RuleVersionService.RuleSnapshot rule = ruleVersionService.currentRule(editionId);

        Long userId = UserContext.userId();
        CompUser student = userMapper.selectByIdForUpdate(userId);
        CompUser teacher = userMapper.selectById(teacherId);
        if (student == null || !Objects.equals(student.getUserType(), "STUDENT")) {
            return Result.fail("学生信息不存在");
        }
        if (teacher == null || !Objects.equals(teacher.getUserType(), "TEACHER")
                || Objects.equals(teacher.getStatus(), 0)) {
            return Result.fail("指导教师不存在或已停用");
        }
        String leaderEligibility = validateEditionEligibility(student, rule, null, null);
        if (leaderEligibility != null) return Result.fail(leaderEligibility);
        if (existingRegistration(userId, editionId) != null) return Result.fail("你已报名该届次，不能重复报名");

        LinkedHashSet<Long> memberIds = numberList(body.get("memberIds"));
        memberIds.remove(userId);
        int maxTeamSize = normalizedMaxSize(edition, rule);
        if (rule.isTeam() == 0) {
            if (!memberIds.isEmpty()) {
                return Result.fail("当前届次“" + edition.getEditionName()
                        + "”为个人赛，不能邀请队友");
            }
            maxTeamSize = 1;
        }
        if (memberIds.size() + 1 > maxTeamSize) {
            return Result.fail("队伍人数不能超过 " + maxTeamSize + " 人");
        }
        for (Long memberId : memberIds) {
            String error = validateAvailableStudent(
                    memberId, student.getCollegeId(), editionId, rule, null);
            if (error != null) return Result.fail(error);
        }

        CompTeam team = new CompTeam();
        team.setEditionId(editionId);
        team.setRuleVersionId(rule.id());
        team.setTeamName(teamName);
        team.setLeaderId(userId);
        team.setCollegeId(student.getCollegeId());
        team.setTeacherId(teacherId);
        team.setTeacherConfirm(0);
        team.setStatus("PENDING_MEMBER");
        team.setStatusChangedAt(LocalDateTime.now());
        teamMapper.insert(team);
        insertMember(team, userId, "LEADER", "ACCEPTED", 1);
        int memberRank = 2;
        for (Long memberId : memberIds) {
            insertMember(team, memberId, "MEMBER", "PENDING", memberRank++);
            workflowService.notify(memberId, "新的组队邀请",
                    "队伍“" + teamName + "”邀请你加入，请及时处理", "REG", team.getId());
        }
        refreshTeamReadiness(team, true);
        workflowService.record("创建队伍", "TEAM", team.getId(), "队长创建队伍并发送成员邀请");
        return Result.ok(Map.of("team", team));
    }

    public Result<List<Map<String, Object>>> myTeams() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看我的队伍");
        List<CompTeamMember> myRows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getUserId, UserContext.userId())
                        .eq(CompTeamMember::getStatus, "ACCEPTED"));
        List<Map<String, Object>> result = myRows.stream().map(member -> {
            CompTeam team = teamMapper.selectById(member.getTeamId());
            if (team == null || "CANCELED".equals(team.getStatus())) return null;
            Map<String, Object> row = new HashMap<>();
            row.put("team", team);
            row.put("roleInTeam", member.getRoleInTeam());
            row.put("memberRank", member.getMemberRank());
            row.put("memberCount", memberMapper.selectCount(
                    new LambdaQueryWrapper<CompTeamMember>()
                            .eq(CompTeamMember::getTeamId, team.getId())
                            .eq(CompTeamMember::getStatus, "ACCEPTED")));
            row.put("pendingInviteCount", memberMapper.selectCount(
                    new LambdaQueryWrapper<CompTeamMember>()
                            .eq(CompTeamMember::getTeamId, team.getId())
                            .eq(CompTeamMember::getStatus, "PENDING")));
            if (team.getTeacherId() != null) {
                CompUser teacher = userMapper.selectById(team.getTeacherId());
                row.put("teacherName", teacher == null ? "" : teacher.getRealName());
            }
            CompWork work = workMapper.selectOne(
                    new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, team.getId()));
            row.put("hasWork", work != null);
            row.put("workTitle", work == null ? null : work.getWorkTitle());
            row.put("workSubmitTime", work == null ? null : work.getSubmitTime());
            row.put("workVersion", work == null ? null : work.getVersion());
            row.put("hasFile", work != null && work.getFilePath() != null);
            ReviewState reviewState = reviewState(team);
            row.put("hasReview", reviewState.assigned() > 0);
            row.put("reviewStatus", reviewState.assigned() == 0 ? null
                    : reviewState.complete() ? "COMPLETED" : "PENDING");
            row.put("reviewAssigned", reviewState.assigned());
            row.put("reviewCompleted", reviewState.complete());
            row.put("requiredReviewCount", reviewState.required());
            row.put("completedReviewCount", reviewState.completed());
            row.put("reviewScore", reviewState.complete()
                    ? averageCompletedScore(team.getId()) : null);
            return row;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> invitations() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看组队邀请");
        List<CompTeamMember> rows = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getUserId, UserContext.userId())
                .eq(CompTeamMember::getStatus, "PENDING")
                .orderByDesc(CompTeamMember::getInviteTime));
        List<Map<String, Object>> result = new ArrayList<>();
        for (CompTeamMember member : rows) {
            CompTeam team = teamMapper.selectById(member.getTeamId());
            if (team == null || "CANCELED".equals(team.getStatus())
                    || "REJECTED".equals(team.getStatus())) continue;
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            Competition competition = edition == null ? null
                    : competitionMapper.selectById(edition.getCompetitionId());
            CompUser leader = userMapper.selectById(team.getLeaderId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("teamId", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("competitionName", competition == null ? "竞赛信息待补全" : competition.getName());
            row.put("editionName", edition == null ? "届次信息待补全" : edition.getEditionName());
            row.put("leaderName", leader == null ? "" : leader.getRealName());
            row.put("inviteTime", member.getInviteTime());
            row.put("memberCount", activeMemberCount(team.getId()));
            result.add(row);
        }
        return Result.ok(result);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result<?> respondInvitation(Long teamId, boolean accept, String reason) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以处理组队邀请");
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        if (team == null || Set.of("CANCELED", "REJECTED").contains(team.getStatus())) {
            return Result.fail("该队伍当前不能继续组队");
        }
        CompTeamMember member = memberMapper.selectOne(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .eq(CompTeamMember::getUserId, UserContext.userId())
                .eq(CompTeamMember::getStatus, "PENDING")
                .last("limit 1"));
        if (member == null) return Result.fail("组队邀请不存在或已处理");

        LocalDateTime now = LocalDateTime.now();
        member.setRespondTime(now);
        if (accept) {
            CompUser student = userMapper.selectByIdForUpdate(UserContext.userId());
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                    team.getEditionId(), team.getRuleVersionId());
            String eligibility = student == null || edition == null ? "学生或届次信息不存在"
                    : validateEditionEligibility(student, rule, team.getCollegeId(), teamId);
            if (eligibility != null) return Result.fail(eligibility);
            CompTeam registered = existingRegistration(UserContext.userId(), team.getEditionId(), teamId);
            if (registered != null) return Result.fail("你已在该届次的其他队伍中，不能重复加入");
            member.setStatus("ACCEPTED");
            member.setJoinTime(now);
        } else {
            member.setStatus("REJECTED");
        }
        memberMapper.updateById(member);
        compactMemberRanks(teamId);

        workflowService.notify(team.getLeaderId(), accept ? "成员已接受组队邀请" : "成员拒绝组队邀请",
                UserContext.get().realName() + (accept ? " 已加入队伍“" : " 拒绝了队伍“")
                        + team.getTeamName() + "”"
                        + (!accept && reason != null && !reason.isBlank() ? "，原因：" + reason.trim() : ""),
                "REG", teamId);
        workflowService.record(accept ? "接受组队邀请" : "拒绝组队邀请", "TEAM", teamId,
                UserContext.get().realName());

        refreshTeamReadiness(team, true);
        return Result.ok(accept ? "已加入队伍" : "已拒绝邀请");
    }

    public Result<List<TeamUserView>> searchStudent(String keyword, Long editionId) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以搜索队友");
        CompUser student = userMapper.selectById(UserContext.userId());
        CompEdition edition = editionId == null ? null : editionMapper.selectById(editionId);
        RuleVersionService.RuleSnapshot rule = edition == null
                ? null : ruleVersionService.currentRule(editionId);
        boolean crossCollege = rule != null && rule.crossCollegeAllowed();
        LambdaQueryWrapper<CompUser> query = new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, "STUDENT")
                .eq(!crossCollege, CompUser::getCollegeId, student == null ? null : student.getCollegeId())
                .eq(CompUser::getStatus, 1)
                .ne(CompUser::getId, UserContext.userId())
                .and(w -> w.like(CompUser::getUsername, keyword).or().like(CompUser::getRealName, keyword))
                .last(crossCollege ? "limit 50" : "limit 10");
        List<CompUser> list = userMapper.selectList(query);
        if (edition != null) {
            Long leaderCollegeId = student == null ? null : student.getCollegeId();
            list.removeIf(item -> validateEditionEligibility(item, rule, leaderCollegeId, null) != null);
            list = list.stream().limit(10).toList();
        }
        return Result.ok(list.stream().map(TeamUserView::from).collect(Collectors.toList()));
    }

    public Result<List<TeamUserView>> searchTeacher(String keyword) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以搜索指导教师");
        List<CompUser> list = userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, "TEACHER")
                .eq(CompUser::getStatus, 1)
                .and(!keyword.isBlank(), w -> w.like(CompUser::getUsername, keyword)
                        .or().like(CompUser::getRealName, keyword))
                .last("limit 10"));
        return Result.ok(list.stream().map(TeamUserView::from).collect(Collectors.toList()));
    }

    @Transactional
    public Result<?> addMember(Long teamId, Map<String, Object> body) {
        Long userId = longValue(body.get("userId"));
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!editableTeamStatus(team.getStatus())) return Result.fail("当前审核阶段不能修改队员");
        if (userId == null) return Result.fail("请选择队员");
        CompEdition edition = editionMapper.selectById(team.getEditionId());
        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        if (rule.isTeam() == 0) {
            return Result.fail("当前届次“" + edition.getEditionName()
                    + "”为个人赛，不能邀请队友");
        }
        int maxTeamSize = normalizedMaxSize(edition, rule);
        if (activeMemberCount(teamId) + 1 > maxTeamSize) {
            return Result.fail("队伍人数不能超过 " + maxTeamSize + " 人");
        }
        String error = validateAvailableStudent(
                userId, team.getCollegeId(), team.getEditionId(), rule, teamId);
        if (error != null) return Result.fail(error);

        CompTeamMember existing = findMember(teamId, userId);
        int rank = nextMemberRank(teamId);
        if (existing == null) {
            insertMember(team, userId, "MEMBER", "PENDING", rank);
        } else if (Set.of("REJECTED", "REMOVED", "CANCELED").contains(existing.getStatus())) {
            existing.setStatus("PENDING");
            existing.setInviteBy(UserContext.userId());
            existing.setInviteTime(LocalDateTime.now());
            existing.setRespondTime(null);
            existing.setMemberRank((long) rank);
            memberMapper.updateById(existing);
        } else {
            return Result.fail("该学生已在队伍中或已收到邀请");
        }
        compactMemberRanks(teamId);
        workflowService.notify(userId, "新的组队邀请",
                "队伍“" + team.getTeamName() + "”邀请你加入，请及时处理", "REG", teamId);
        workflowService.record("邀请队员", "TEAM", teamId, "队长邀请队员加入");
        refreshTeamReadiness(team, true);
        return Result.ok("邀请已发送，等待成员确认");
    }

    @Transactional
    public Result<?> removeMember(Long teamId, Long userId) {
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!editableTeamStatus(team.getStatus())) return Result.fail("当前审核阶段不能修改队员");
        if (Objects.equals(team.getLeaderId(), userId)) return Result.fail("不能移除队长");
        CompTeamMember member = findMember(teamId, userId);
        if (member == null || !Set.of("PENDING", "ACCEPTED").contains(member.getStatus())) {
            return Result.fail("该成员不在有效队伍名单中");
        }
        member.setStatus("REMOVED");
        member.setRespondTime(LocalDateTime.now());
        memberMapper.updateById(member);
        compactMemberRanks(teamId);
        workflowService.notify(userId, "已从队伍中移除",
                "你已被移出队伍“" + team.getTeamName() + "”", "REG", teamId);
        workflowService.record("移除队员", "TEAM", teamId, "队长移除队员");
        refreshTeamReadiness(team, true);
        return Result.ok("成员已移除");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result<?> updateRegistration(Long teamId, Map<String, Object> body) {
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!editableTeamStatus(team.getStatus())) return Result.fail("当前审核阶段不能修改报名");
        boolean wasRejected = "REJECTED".equals(team.getStatus());
        if (wasRejected && hasDownstreamBusiness(teamId)) {
            return Result.fail("该报名已产生作品、评审、获奖或经费数据，不能再通过报名重提修改成员");
        }

        CompEdition edition = editionMapper.selectById(team.getEditionId());
        if (edition == null || !registrationOpen(edition)) return Result.fail("当前不在该竞赛的报名时间内");
        RuleVersionService.RuleSnapshot currentRule = ruleVersionService.currentRule(edition.getId());
        CompUser leader = userMapper.selectByIdForUpdate(team.getLeaderId());
        String leaderEligibility = leader == null ? "队长信息不存在"
                : validateEditionEligibility(leader, currentRule, null, teamId);
        if (leaderEligibility != null) return Result.fail(leaderEligibility);
        String teamName = stringValue(body.get("teamName"));
        Long teacherId = longValue(body.get("teacherId"));
        if (teamName.isBlank()) return Result.fail("请填写队伍名称");
        String teacherError = validateTeacher(teacherId);
        if (teacherError != null) return Result.fail(teacherError);

        LinkedHashSet<Long> desiredIds = numberList(body.get("memberIds"));
        desiredIds.remove(team.getLeaderId());
        int maxSize = normalizedMaxSize(edition, currentRule);
        if (currentRule.isTeam() == 0) {
            if (!desiredIds.isEmpty()) {
                return Result.fail("当前届次“" + edition.getEditionName()
                        + "”为个人赛，不能邀请队友");
            }
            maxSize = 1;
        }
        if (desiredIds.size() + 1 > maxSize) return Result.fail("队伍人数不能超过 " + maxSize + " 人");
        for (Long userId : desiredIds) {
            String error = validateAvailableStudent(
                    userId, team.getCollegeId(), team.getEditionId(), currentRule, teamId);
            if (error != null) return Result.fail(error);
        }

        List<CompTeamMember> current = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
        for (CompTeamMember member : current) {
            if (Objects.equals(member.getUserId(), team.getLeaderId())) continue;
            if (!desiredIds.contains(member.getUserId())) {
                member.setStatus("REMOVED");
                member.setRespondTime(LocalDateTime.now());
                memberMapper.updateById(member);
            }
        }

        int rank = 2;
        for (Long userId : desiredIds) {
            CompTeamMember member = findMember(teamId, userId);
            if (member == null) {
                insertMember(team, userId, "MEMBER", "PENDING", rank);
                workflowService.notify(userId, "新的组队邀请",
                        "队伍“" + teamName + "”邀请你加入，请及时处理", "REG", teamId);
            } else {
                if (!Set.of("PENDING", "ACCEPTED").contains(member.getStatus())) {
                    member.setStatus("PENDING");
                    member.setInviteBy(UserContext.userId());
                    member.setInviteTime(LocalDateTime.now());
                    member.setRespondTime(null);
                    workflowService.notify(userId, "新的组队邀请",
                            "队伍“" + teamName + "”邀请你加入，请及时处理", "REG", teamId);
                }
                member.setMemberRank((long) rank);
                memberMapper.updateById(member);
            }
            rank++;
        }

        compactMemberRanks(teamId);
        team.setTeamName(teamName);
        team.setTeacherId(teacherId);
        team.setRuleVersionId(currentRule.id());
        team.setTeacherConfirm(0);
        team.setRejectReason(null);
        teamMapper.updateById(team);
        if (wasRejected) voidTeamReviews(teamId);
        boolean ready = refreshTeamReadiness(team, false);
        if (ready && team.getTeacherId() != null) {
            workflowService.notify(team.getTeacherId(), "报名信息已更新",
                    "队伍“" + team.getTeamName() + "”已修改报名信息，请重新确认", "REG", teamId);
        }
        workflowService.record("修改并重新提交报名", "TEAM", teamId, "队长更新报名信息");
        return Result.ok("报名信息已更新");
    }

    @Transactional
    public Result<?> reorderMembers(Long teamId, Map<String, Object> body) {
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!editableTeamStatus(team.getStatus())) return Result.fail("当前审核阶段不能调整排名");

        LinkedHashSet<Long> orderedIds = numberList(body.get("userIds"));
        List<CompTeamMember> accepted = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .eq(CompTeamMember::getStatus, "ACCEPTED"));
        Set<Long> acceptedIds = accepted.stream().map(CompTeamMember::getUserId).collect(Collectors.toSet());
        if (orderedIds.size() != acceptedIds.size()) {
            return Result.fail("成员排名数据不完整");
        }
        if (!orderedIds.containsAll(acceptedIds)) return Result.fail("成员排名与当前成员不一致");

        Map<Long, CompTeamMember> byUser = accepted.stream()
                .collect(Collectors.toMap(CompTeamMember::getUserId, member -> member));
        long rank = 1;
        for (Long userId : orderedIds) {
            CompTeamMember member = byUser.get(userId);
            member.setMemberRank(rank++);
            memberMapper.updateById(member);
        }
        compactMemberRanks(teamId);
        workflowService.record("调整成员排名", "TEAM", teamId, "队长更新成员排名");
        return Result.ok("成员排名已更新");
    }

    @Transactional
    public Result<?> cancel(Long teamId) {
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!Set.of("PENDING_MEMBER", "PENDING_TEACHER", "PENDING_COLLEGE", "REJECTED")
                .contains(team.getStatus())) {
            return Result.fail("当前阶段不能自行退赛");
        }
        team.setStatus("CANCELED");
        team.setStatusChangedAt(LocalDateTime.now());
        team.setRejectReason(null);
        teamMapper.updateById(team);

        List<CompTeamMember> members = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
        for (CompTeamMember member : members) {
            member.setStatus("CANCELED");
            member.setRespondTime(LocalDateTime.now());
            memberMapper.updateById(member);
        }
        if (team.getTeacherId() != null) {
            workflowService.notify(team.getTeacherId(), "队伍已退赛",
                    "队伍“" + team.getTeamName() + "”已由队长退赛", "REG", teamId);
        }
        workflowService.record("退赛", "TEAM", teamId, "队长取消报名");
        return Result.ok("已退赛");
    }

    public Result<List<Map<String, Object>>> pendingTeacher() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以查看待确认队伍");
        List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, UserContext.userId())
                .eq(CompTeam::getStatus, "PENDING_TEACHER")
                .orderByDesc(CompTeam::getId));
        return Result.ok(teamWithNames(teams));
    }

    @Transactional
    public Result<?> confirmTeacher(Long teamId, Map<String, String> body) {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以确认指导");
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        if (team == null) return Result.fail("队伍不存在");
        if (!Objects.equals(team.getTeacherId(), UserContext.userId())) return Result.fail("你不是该队伍的指导教师");
        if (!"PENDING_TEACHER".equals(team.getStatus())) return Result.fail("该队伍当前不能重复确认");
        CompEdition edition = editionMapper.selectById(team.getEditionId());
        if (edition == null) return Result.fail("竞赛届次不存在");
        long pending = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .eq(CompTeamMember::getStatus, "PENDING"));
        long accepted = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .eq(CompTeamMember::getStatus, "ACCEPTED"));
        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        int minSize = normalizedMinSize(edition, rule);
        if (pending > 0) return Result.fail("仍有成员未接受邀请");
        if (accepted < minSize) return Result.fail("队伍人数不足，至少需要 " + minSize + " 人");
        boolean agree = "true".equals(body.get("agree"));
        String reason = stringValue(body.get("reason"));
        if (!agree && reason.isBlank()) return Result.fail("请填写拒绝指导的原因");
        team.setTeacherConfirm(agree ? 1 : 0);
        team.setStatus(agree ? "PENDING_COLLEGE" : "REJECTED");
        team.setStatusChangedAt(LocalDateTime.now());
        if (!agree) team.setRejectReason("指导教师拒绝：" + reason);
        teamMapper.updateById(team);
        notifyTeamMembers(team, agree ? "指导教师已确认" : "指导邀请被拒绝",
                agree ? "报名已进入学院审核" : "请查看驳回原因", "REG");
        if (agree) {
            workflowService.notifyRole("COLLEGE_ADMIN", team.getCollegeId(), "报名待学院审核",
                    "队伍“" + team.getTeamName() + "”已由指导教师确认，等待学院审核",
                    "REG", teamId);
        }
        workflowService.record(agree ? "确认指导" : "拒绝指导", "TEAM", teamId,
                agree ? "指导教师确认指导" : "指导教师拒绝指导");
        return Result.ok();
    }

    public Result<List<Map<String, Object>>> pendingCollege() {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核报名");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        return Result.ok(teamWithNames(teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getCollegeId, admin.getCollegeId())
                .eq(CompTeam::getStatus, "PENDING_COLLEGE")
                .orderByDesc(CompTeam::getId))));
    }

    public Result<PageResult<Map<String, Object>>> pendingCollegePage(int page, int size) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核报名");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        Page<CompTeam> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        teamMapper.selectPage(paging, new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getCollegeId, admin.getCollegeId())
                .eq(CompTeam::getStatus, "PENDING_COLLEGE")
                .orderByDesc(CompTeam::getId));
        return Result.ok(PageResult.of(teamWithNames(paging.getRecords()), paging));
    }

    public Result<List<Map<String, Object>>> collegeQuota() {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以查看本院名额");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("学院管理员未绑定学院");
        List<Map<String, Object>> result = new ArrayList<>();
        for (CompEdition edition : editionMapper.selectList(
                new LambdaQueryWrapper<CompEdition>().orderByAsc(CompEdition::getId))) {
            RuleVersionService.RuleSnapshot rule = ruleVersionService.currentRule(edition.getId());
            Integer quota = rule.quotas().get(admin.getCollegeId());
            if (quota == null) continue;
            Competition competition = competitionMapper.selectById(edition.getCompetitionId());
            long used = teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                    .eq(CompTeam::getEditionId, edition.getId())
                    .eq(CompTeam::getCollegeId, admin.getCollegeId())
                    .in(CompTeam::getStatus, "APPROVED", "RECOMMENDED"));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("editionId", edition.getId());
            row.put("editionName", edition.getEditionName());
            row.put("competitionName", competition == null ? "" : competition.getName());
            row.put("quota", quota);
            row.put("used", used);
            row.put("remaining", Math.max(0, quota - used));
            result.add(row);
        }
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> approved() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看推荐审核");
        List<Map<String, Object>> rows = teamWithNames(teamMapper.selectList(
                new LambdaQueryWrapper<CompTeam>()
                        .eq(CompTeam::getStatus, "APPROVED")
                        .orderByDesc(CompTeam::getId)));
        for (Map<String, Object> row : rows) {
            Long teamId = (Long) row.get("id");
            row.put("hasDownstream", hasDownstreamBusiness(teamId));
            CompTeam team = teamMapper.selectById(teamId);
            ReviewState reviewState = team == null ? ReviewState.empty() : reviewState(team);
            row.put("hasWork", reviewState.hasWork());
            row.put("reviewAssigned", reviewState.assigned());
            row.put("reviewCompleted", reviewState.complete());
            row.put("requiredReviewCount", reviewState.required());
            row.put("completedReviewCount", reviewState.completed());
        }
        return Result.ok(rows);
    }

    @Transactional
    public Result<?> recommend(Long teamId, Map<String, String> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以推荐队伍");
        CompTeam snapshot = teamMapper.selectById(teamId);
        if (snapshot == null) return Result.fail("队伍不存在");
        if (editionMapper.selectByIdForUpdate(snapshot.getEditionId()) == null) {
            return Result.fail("竞赛届次不存在");
        }
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        if (team == null) return Result.fail("队伍不存在");
        boolean pass = "true".equals(body.get("ok"));
        if (pass && !"APPROVED".equals(team.getStatus())) {
            return Result.fail("仅学院已通过且尚未推荐的队伍可以推荐");
        }
        if (pass) {
            ReviewState reviewState = reviewState(team);
            String reviewError = reviewGateError(reviewState);
            if (reviewError != null) return Result.fail(reviewError);
        }
        if (!pass && !Set.of("APPROVED", "RECOMMENDED").contains(team.getStatus())) {
            return Result.fail("当前队伍不能由学校退回");
        }
        String reason = stringValue(body.get("reason"));
        if (!pass && reason.isBlank()) return Result.fail("请填写校级退回原因");
        if (!pass && hasDownstreamBusiness(teamId)) {
            return Result.fail("该队伍已产生作品、评审、获奖或经费数据，请通过正式撤销流程处理");
        }
        team.setStatus(pass ? "RECOMMENDED" : "REJECTED");
        team.setStatusChangedAt(LocalDateTime.now());
        if (!pass) team.setRejectReason("校级审核不通过：" + reason);
        teamMapper.updateById(team);
        notifyTeamMembers(team, pass ? "校级推荐已通过" : "校级推荐已退回",
                pass ? "队伍已进入推荐名单" : "请查看退回原因", "REG");
        workflowService.record(pass ? "校级推荐" : "校级退回", "TEAM", teamId,
                pass ? "学校推荐队伍" : "学校退回队伍");
        return Result.ok();
    }

    @Transactional
    public Result<?> auditCollege(Long teamId, Map<String, String> body) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核报名");
        CompTeam snapshot = teamMapper.selectById(teamId);
        if (snapshot == null) return Result.fail("队伍不存在");
        if (editionMapper.selectByIdForUpdate(snapshot.getEditionId()) == null) {
            return Result.fail("竞赛届次不存在");
        }
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        if (team == null) return Result.fail("队伍不存在");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || !Objects.equals(admin.getCollegeId(), team.getCollegeId())) {
            return Result.fail("只能审核本学院队伍");
        }
        if (!"PENDING_COLLEGE".equals(team.getStatus())) return Result.fail("该队伍当前不在学院审核环节");
        boolean pass = "true".equals(body.get("pass"));
        String reason = stringValue(body.get("reason"));
        if (!pass && reason.isBlank()) return Result.fail("请填写学院退回原因");
        if (pass) {
            String quotaError = enforceCollegeQuota(team);
            if (quotaError != null) return Result.fail(quotaError);
        }
        team.setStatus(pass ? "APPROVED" : "REJECTED");
        team.setStatusChangedAt(LocalDateTime.now());
        if (!pass) team.setRejectReason("学院审核不通过：" + reason);
        teamMapper.updateById(team);
        notifyTeamMembers(team, pass ? "学院报名审核通过" : "学院报名审核驳回",
                pass ? "队伍可以提交参赛作品" : "请查看驳回原因", "REG");
        workflowService.record(pass ? "学院报名通过" : "学院报名驳回", "TEAM", teamId,
                pass ? "学院审核通过" : "学院审核驳回");
        return Result.ok();
    }

    public Result<Map<String, Object>> detail(Long teamId) {
        CompTeam team = teamMapper.selectById(teamId);
        if (team == null) return Result.fail("队伍不存在");
        if (!teamAccessService.canView(team)) return Result.fail(403, "无权查看该队伍");
        CompTeamMember viewer = findMember(teamId, UserContext.userId());
        List<CompTeamMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getTeamId, teamId)
                        .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED")
                        .orderByAsc(CompTeamMember::getMemberRank)
                        .orderByAsc(CompTeamMember::getId));
        List<Map<String, Object>> memberDetail = members.stream().map(member -> {
            CompUser user = userMapper.selectById(member.getUserId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", member.getUserId());
            row.put("realName", user == null ? "" : user.getRealName());
            row.put("username", user == null ? "" : user.getUsername());
            row.put("roleInTeam", member.getRoleInTeam());
            row.put("status", member.getStatus());
            row.put("memberRank", member.getMemberRank());
            return row;
        }).collect(Collectors.toList());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("team", team);
        CompEdition edition = editionMapper.selectById(team.getEditionId());
        data.put("edition", edition);
        if (edition != null) {
            data.put("competition", competitionMapper.selectById(edition.getCompetitionId()));
        }
        data.put("members", memberDetail);
        data.put("currentMemberStatus", viewer == null ? null : viewer.getStatus());
        if (team.getTeacherId() != null) {
            CompUser teacher = userMapper.selectById(team.getTeacherId());
            data.put("teacher", teacher == null ? null :
                    Map.of("realName", teacher.getRealName(), "username", teacher.getUsername()));
        }
        boolean fullView = !UserContext.is("STUDENT")
                || (viewer != null && "ACCEPTED".equals(viewer.getStatus()));
        data.put("work", fullView ? workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId)) : null);
        ReviewState reviewState = fullView ? reviewState(team) : ReviewState.empty();
        CompReviewTask review = fullView ? reviewForCurrentViewer(teamId) : null;
        data.put("reviewSubmitted", reviewState.assigned() > 0);
        data.put("reviewAssigned", reviewState.assigned());
        data.put("reviewCompleted", reviewState.complete());
        data.put("requiredReviewCount", reviewState.required());
        data.put("completedReviewCount", reviewState.completed());
        if (reviewState.assigned() > 0) {
            Map<String, Object> reviewInfo = new LinkedHashMap<>();
            if (UserContext.is("EXPERT") && review != null) {
                reviewInfo.put("status", review.getStatus());
                reviewInfo.put("score", review.getScore());
                reviewInfo.put("comment", review.getComment());
                reviewInfo.put("submitTime", review.getSubmitTime());
            } else {
                reviewInfo.put("status", reviewState.complete() ? "COMPLETED" : "PENDING");
                reviewInfo.put("score", reviewState.complete()
                        ? averageCompletedScore(teamId) : null);
            }
            data.put("review", reviewInfo);
        } else {
            data.put("review", null);
        }
        return Result.ok(data);
    }

    private CompReviewTask latestReview(Long teamId) {
        return reviewTaskMapper.selectOne(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .ne(CompReviewTask::getStatus, "VOIDED")
                .orderByDesc(CompReviewTask::getId)
                .last("limit 1"));
    }

    private CompReviewTask reviewForCurrentViewer(Long teamId) {
        if (!UserContext.is("EXPERT")) return latestReview(teamId);
        return reviewTaskMapper.selectOne(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .eq(CompReviewTask::getExpertId, UserContext.userId())
                .ne(CompReviewTask::getStatus, "VOIDED")
                .orderByDesc(CompReviewTask::getId)
                .last("limit 1"));
    }

    private BigDecimal averageCompletedScore(Long teamId) {
        List<CompReviewTask> completed = reviewTaskMapper.selectList(
                new LambdaQueryWrapper<CompReviewTask>()
                        .eq(CompReviewTask::getTeamId, teamId)
                        .eq(CompReviewTask::getStatus, "COMPLETED"));
        List<BigDecimal> scores = completed.stream().map(CompReviewTask::getScore)
                .filter(Objects::nonNull).toList();
        if (scores.isEmpty()) return null;
        BigDecimal total = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
    }

    private String leaderPermission(CompTeam team) {
        if (!UserContext.is("STUDENT")) return "仅学生可以编辑队伍";
        if (team == null) return "队伍不存在";
        if (!Objects.equals(team.getLeaderId(), UserContext.userId())) return "仅队长可以编辑队伍";
        return null;
    }

    private String validateAvailableStudent(Long userId, Long collegeId, Long editionId,
                                            RuleVersionService.RuleSnapshot rule, Long excludeTeamId) {
        CompUser student = userMapper.selectById(userId);
        if (student == null || !Objects.equals(student.getUserType(), "STUDENT")
                || Objects.equals(student.getStatus(), 0)) {
            return "队员不存在或已停用";
        }
        CompEdition edition = editionMapper.selectById(editionId);
        if (edition == null) return "竞赛届次不存在";
        String eligibility = validateEditionEligibility(student, rule, collegeId, excludeTeamId);
        if (eligibility != null) return eligibility;
        if (existingRegistration(userId, editionId, excludeTeamId) != null) {
            return student.getRealName() + " 已报名该届次";
        }
        return null;
    }

    private String validateEditionEligibility(CompUser student, RuleVersionService.RuleSnapshot rule,
                                              Long leaderCollegeId, Long excludeTeamId) {
        boolean crossCollege = rule.crossCollegeAllowed();
        if (!crossCollege && leaderCollegeId != null
                && !Objects.equals(student.getCollegeId(), leaderCollegeId)) {
            return "该届次不允许跨学院组队";
        }
        if (!rule.eligibleCollegeIds().isEmpty()
                && (student.getCollegeId() == null
                || !rule.eligibleCollegeIds().contains(student.getCollegeId()))) {
            return student.getRealName() + " 所在学院不符合该届次参赛范围";
        }
        if (!rule.eligibleMajors().isEmpty()
                && (student.getMajor() == null || !rule.eligibleMajors().contains(student.getMajor()))) {
            return student.getRealName() + " 所学专业不符合该届次参赛范围";
        }
        if (!rule.eligibleGrades().isEmpty()
                && (student.getGrade() == null || !rule.eligibleGrades().contains(student.getGrade()))) {
            return student.getRealName() + " 所在年级不符合该届次参赛范围";
        }
        int maxCompetitions = rule.maxCompetitionsPerStudent();
        if (maxCompetitions > 0
                && activeCompetitionCount(student.getId(), excludeTeamId) >= maxCompetitions) {
            return student.getRealName() + " 已达到同时参赛数量上限";
        }
        return null;
    }

    private long activeCompetitionCount(Long userId, Long excludeTeamId) {
        List<CompTeamMember> memberships = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getUserId, userId)
                        .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
        Set<Long> editions = new HashSet<>();
        for (CompTeamMember membership : memberships) {
            if (Objects.equals(membership.getTeamId(), excludeTeamId)) continue;
            CompTeam team = teamMapper.selectById(membership.getTeamId());
            if (team != null && !Set.of("CANCELED", "REJECTED").contains(team.getStatus())) {
                editions.add(team.getEditionId());
            }
        }
        return editions.size();
    }

    private String enforceCollegeQuota(CompTeam team) {
        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        Integer quotaLimit = rule.quotas().get(team.getCollegeId());
        if (quotaLimit == null) return null;
        editionMapper.selectByIdForUpdate(team.getEditionId());
        int used = teamMapper.selectQuotaOccupying(
                team.getEditionId(), team.getCollegeId()).size();
        if (used >= quotaLimit) {
            return "本学院推荐名额已用完（已用 " + used + " / " + quotaLimit + "）";
        }
        return null;
    }

    private String validateTeacher(Long teacherId) {
        if (teacherId == null) return "请选择指导教师";
        CompUser teacher = userMapper.selectById(teacherId);
        if (teacher == null || !Objects.equals(teacher.getUserType(), "TEACHER")
                || Objects.equals(teacher.getStatus(), 0)) {
            return "指导教师不存在或已停用";
        }
        return null;
    }

    private CompTeam existingRegistration(Long userId, Long editionId) {
        return existingRegistration(userId, editionId, null);
    }

    private CompTeam existingRegistration(Long userId, Long editionId, Long excludeTeamId) {
        List<CompTeamMember> rows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getUserId, userId)
                        .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED")
                        .eq(CompTeamMember::getEditionId, editionId));
        for (CompTeamMember row : rows) {
            if (Objects.equals(row.getTeamId(), excludeTeamId)) continue;
            CompTeam team = teamMapper.selectById(row.getTeamId());
            if (team != null && Objects.equals(team.getEditionId(), editionId)
                    && !"CANCELED".equals(team.getStatus()) && !"REJECTED".equals(team.getStatus())) {
                return team;
            }
        }
        return null;
    }

    private boolean registrationOpen(CompEdition edition) {
        if (!"REGISTERING".equals(edition.getStatus())) return false;
        LocalDateTime now = LocalDateTime.now();
        if (edition.getRegisterStart() != null && now.isBefore(edition.getRegisterStart())) return false;
        return edition.getRegisterEnd() == null || !now.isAfter(edition.getRegisterEnd());
    }

    private void insertMember(CompTeam team, Long userId, String role, String status, int rank) {
        CompTeamMember member = new CompTeamMember();
        member.setTeamId(team.getId());
        member.setEditionId(team.getEditionId());
        member.setUserId(userId);
        member.setRoleInTeam(role);
        member.setStatus(status);
        member.setInviteBy(team.getLeaderId());
        member.setMemberRank((long) rank);
        member.setCreditRatio(java.math.BigDecimal.ONE);
        member.setInviteTime(LocalDateTime.now());
        if ("ACCEPTED".equals(status)) {
            member.setRespondTime(LocalDateTime.now());
            member.setJoinTime(LocalDateTime.now());
        }
        memberMapper.insert(member);
    }

    private void notifyTeamMembers(CompTeam team, String title, String content, String type) {
        List<CompTeamMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getTeamId, team.getId())
                        .eq(CompTeamMember::getStatus, "ACCEPTED"));
        for (CompTeamMember member : members) {
            workflowService.notify(member.getUserId(), title, content, type, team.getId());
        }
    }

    private boolean refreshTeamReadiness(CompTeam team, boolean notifyWhenReady) {
        CompEdition edition = editionMapper.selectById(team.getEditionId());
        if (edition == null) return false;
        String previous = team.getStatus();
        long pending = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, team.getId())
                .eq(CompTeamMember::getStatus, "PENDING"));
        long accepted = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, team.getId())
                .eq(CompTeamMember::getStatus, "ACCEPTED"));
        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        int minSize = normalizedMinSize(edition, rule);
        int maxSize = normalizedMaxSize(edition, rule);
        boolean ready = pending == 0 && accepted >= minSize && accepted <= maxSize;
        team.setTeacherConfirm(0);
        team.setStatus(ready ? "PENDING_TEACHER" : "PENDING_MEMBER");
        team.setStatusChangedAt(LocalDateTime.now());
        teamMapper.updateById(team);
        if (ready && notifyWhenReady && !"PENDING_TEACHER".equals(previous) && team.getTeacherId() != null) {
            workflowService.notify(team.getTeacherId(), "新的指导邀请",
                    "队伍“" + team.getTeamName() + "”成员已确认，邀请您确认指导", "REG", team.getId());
        }
        return ready;
    }

    private CompTeamMember findMember(Long teamId, Long userId) {
        return memberMapper.selectOne(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .eq(CompTeamMember::getUserId, userId)
                .last("limit 1"));
    }

    private long activeMemberCount(Long teamId) {
        return memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
    }

    private int nextMemberRank(Long teamId) {
        List<CompTeamMember> members = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
        return members.stream().map(CompTeamMember::getMemberRank)
                .filter(Objects::nonNull).mapToInt(Long::intValue).max().orElse(0) + 1;
    }

    private void compactMemberRanks(Long teamId) {
        List<CompTeamMember> members = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId)
                .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED"));
        members.sort(Comparator
                .comparingInt((CompTeamMember member) -> "ACCEPTED".equals(member.getStatus()) ? 0 : 1)
                .thenComparingLong(member -> member.getMemberRank() == null ? Long.MAX_VALUE : member.getMemberRank())
                .thenComparingLong(CompTeamMember::getId));
        long rank = 1;
        for (CompTeamMember member : members) {
            if (!Objects.equals(member.getMemberRank(), rank)) {
                member.setMemberRank(rank);
                memberMapper.updateById(member);
            }
            rank++;
        }
    }

    private int normalizedMinSize(CompEdition edition, RuleVersionService.RuleSnapshot rule) {
        if (rule != null && rule.isTeam() == 0) return 1;
        if (rule != null) return Math.max(1, rule.minTeamSize());
        return edition.getMinTeamSize() == null ? 1 : Math.max(1, edition.getMinTeamSize());
    }

    private int normalizedMaxSize(CompEdition edition, RuleVersionService.RuleSnapshot rule) {
        if (rule != null && rule.isTeam() == 0) return 1;
        int min = normalizedMinSize(edition, rule);
        int max = rule != null ? rule.maxTeamSize()
                : edition.getMaxTeamSize() == null ? Math.max(3, min) : edition.getMaxTeamSize();
        return Math.max(min, max);
    }

    private boolean editableTeamStatus(String status) {
        return Set.of("PENDING_MEMBER", "PENDING_TEACHER", "REJECTED").contains(status);
    }

    private void voidTeamReviews(Long teamId) {
        List<CompReviewTask> reviews = reviewTaskMapper.selectList(
                new LambdaQueryWrapper<CompReviewTask>()
                        .eq(CompReviewTask::getTeamId, teamId)
                        .ne(CompReviewTask::getStatus, "VOIDED"));
        for (CompReviewTask review : reviews) {
            review.setStatus("VOIDED");
            reviewTaskMapper.updateById(review);
        }
    }

    private boolean hasDownstreamBusiness(Long teamId) {
        long works = workMapper.selectCount(new LambdaQueryWrapper<CompWork>()
                .eq(CompWork::getTeamId, teamId));
        if (works > 0) return true;
        long reviews = reviewTaskMapper.selectCount(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .ne(CompReviewTask::getStatus, "VOIDED"));
        if (reviews > 0) return true;
        long awards = awardMapper.selectCount(new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getTeamId, teamId));
        if (awards > 0) return true;
        return fundMapper.selectCount(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getTeamId, teamId)) > 0;
    }

    private ReviewState reviewState(CompTeam team) {
        CompWork work = workMapper.selectOne(new LambdaQueryWrapper<CompWork>()
                .eq(CompWork::getTeamId, team.getId()));
        boolean hasWork = work != null && work.getFilePath() != null && !work.getFilePath().isBlank();
        List<CompReviewTask> tasks = reviewTaskMapper.selectList(
                new LambdaQueryWrapper<CompReviewTask>()
                        .eq(CompReviewTask::getTeamId, team.getId())
                        .in(CompReviewTask::getStatus, "PENDING", "COMPLETED"));
        int required = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId()).reviewExpertCount();
        int completed = (int) tasks.stream()
                .filter(task -> "COMPLETED".equals(task.getStatus()))
                .count();
        return new ReviewState(hasWork, tasks.size(), completed, required,
                hasWork && tasks.size() >= required && completed >= required);
    }

    private String reviewGateError(ReviewState state) {
        if (!state.hasWork()) return "作品尚未提交，不能进行校级推荐";
        if (state.assigned() < state.required()) {
            return "评审专家尚未分配完成（已分配 " + state.assigned()
                    + " / 需要 " + state.required() + "）";
        }
        if (state.completed() < state.required()) {
            return "专家评审尚未完成（已完成 " + state.completed()
                    + " / 需要 " + state.required() + "）";
        }
        return null;
    }

    private record ReviewState(
            boolean hasWork,
            int assigned,
            int completed,
            int required,
            boolean complete
    ) {
        private static ReviewState empty() {
            return new ReviewState(false, 0, 0, 1, false);
        }
    }

    private List<Map<String, Object>> teamWithNames(List<CompTeam> teams) {
        if (teams.isEmpty()) return List.of();
        Set<Long> userIds = new HashSet<>();
        Set<Long> editionIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        for (CompTeam team : teams) {
            userIds.add(team.getLeaderId());
            if (team.getTeacherId() != null) userIds.add(team.getTeacherId());
            editionIds.add(team.getEditionId());
            collegeIds.add(team.getCollegeId());
        }
        Map<Long, CompUser> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(CompUser::getId, item -> item));
        Map<Long, CompEdition> editions = editionMapper.selectBatchIds(editionIds).stream()
                .collect(Collectors.toMap(CompEdition::getId, item -> item));
        Map<Long, CompCollege> colleges = collegeMapper.selectBatchIds(collegeIds).stream()
                .collect(Collectors.toMap(CompCollege::getId, item -> item));
        Set<Long> competitionIds = editions.values().stream()
                .map(CompEdition::getCompetitionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Competition> competitions = competitionIds.isEmpty() ? Map.of()
                : competitionMapper.selectBatchIds(competitionIds).stream()
                .collect(Collectors.toMap(Competition::getId, item -> item));
        List<Long> teamIds = teams.stream().map(CompTeam::getId).toList();
        List<CompTeamMember> allMembers = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .in(CompTeamMember::getTeamId, teamIds)
                        .in(CompTeamMember::getStatus, "PENDING", "ACCEPTED")
                        .orderByAsc(CompTeamMember::getMemberRank)
                        .orderByAsc(CompTeamMember::getId));
        Set<Long> memberUserIds = allMembers.stream().map(CompTeamMember::getUserId)
                .collect(Collectors.toSet());
        if (!memberUserIds.isEmpty()) {
            users.putAll(userMapper.selectBatchIds(memberUserIds).stream()
                    .collect(Collectors.toMap(CompUser::getId, item -> item)));
        }
        Map<Long, List<CompTeamMember>> membersByTeam = allMembers.stream()
                .collect(Collectors.groupingBy(CompTeamMember::getTeamId,
                        LinkedHashMap::new, Collectors.toList()));
        Map<Long, CompUser> userMap = users;
        return teams.stream().map(team -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("status", team.getStatus());
            row.put("createTime", team.getCreateTime());
            row.put("collegeId", team.getCollegeId());
            CompCollege college = colleges.get(team.getCollegeId());
            row.put("collegeName", college == null ? "" : college.getName());

            CompUser leader = userMap.get(team.getLeaderId());
            row.put("leaderName", leader == null ? "" : leader.getRealName());
            row.put("leaderUsername", leader == null ? "" : leader.getUsername());

            if (team.getTeacherId() != null) {
                CompUser teacher = userMap.get(team.getTeacherId());
                row.put("teacherName", teacher == null ? "" : teacher.getRealName());
            }

            CompEdition edition = editions.get(team.getEditionId());
            if (edition != null) {
                row.put("editionName", edition.getEditionName());
                row.put("competitionId", edition.getCompetitionId());
                row.put("editionId", edition.getId());
                Competition comp = competitions.get(edition.getCompetitionId());
                if (comp != null) {
                    row.put("competitionName", comp.getName());
                }
            }

            List<CompTeamMember> members = membersByTeam.getOrDefault(team.getId(), List.of());
            List<Map<String, Object>> memberList = members.stream().map(m -> {
                Map<String, Object> mInfo = new LinkedHashMap<>();
                CompUser user = userMap.get(m.getUserId());
                if (user != null) {
                    mInfo.put("realName", user.getRealName());
                    mInfo.put("username", user.getUsername());
                }
                mInfo.put("roleInTeam", m.getRoleInTeam());
                mInfo.put("status", m.getStatus());
                mInfo.put("memberRank", m.getMemberRank());
                return mInfo;
            }).collect(Collectors.toList());
            row.put("members", memberList);

            return row;
        }).collect(Collectors.toList());
    }

    private Long longValue(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private LinkedHashSet<Long> numberList(Object value) {
        LinkedHashSet<Long> result = new LinkedHashSet<>();
        if (!(value instanceof List<?> list)) return result;
        for (Object item : list) {
            Long parsed = longValue(item);
            if (parsed != null) result.add(parsed);
        }
        return result;
    }
}
