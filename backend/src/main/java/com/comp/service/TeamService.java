package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.UserView;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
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

        Long userId = UserContext.userId();
        CompUser student = userMapper.selectById(userId);
        CompUser teacher = userMapper.selectById(teacherId);
        if (student == null || !Objects.equals(student.getUserType(), "STUDENT")) {
            return Result.fail("学生信息不存在");
        }
        if (teacher == null || !Objects.equals(teacher.getUserType(), "TEACHER")
                || Objects.equals(teacher.getStatus(), 0)) {
            return Result.fail("指导教师不存在或已停用");
        }
        if (existingRegistration(userId, editionId) != null) return Result.fail("你已报名该届次，不能重复报名");

        LinkedHashSet<Long> memberIds = numberList(body.get("memberIds"));
        memberIds.remove(userId);
        int maxTeamSize = edition.getMaxTeamSize() == null ? 3 : edition.getMaxTeamSize();
        if (Objects.equals(edition.getIsTeam(), 0)) {
            if (!memberIds.isEmpty()) return Result.fail("个人赛不能添加队友");
            maxTeamSize = 1;
        }
        if (memberIds.size() + 1 > maxTeamSize) {
            return Result.fail("队伍人数不能超过 " + maxTeamSize + " 人");
        }
        for (Long memberId : memberIds) {
            String error = validateAvailableStudent(memberId, student.getCollegeId(), editionId);
            if (error != null) return Result.fail(error);
        }

        CompTeam team = new CompTeam();
        team.setEditionId(editionId);
        team.setTeamName(teamName);
        team.setLeaderId(userId);
        team.setCollegeId(student.getCollegeId());
        team.setTeacherId(teacherId);
        team.setTeacherConfirm(0);
        team.setStatus("PENDING_TEACHER");
        teamMapper.insert(team);
        insertMember(team.getId(), userId, "LEADER");
        for (Long memberId : memberIds) insertMember(team.getId(), memberId, "MEMBER");

        workflowService.notify(teacherId, "新的指导邀请",
                "队伍“" + teamName + "”邀请您确认指导", "REG", team.getId());
        workflowService.record("提交报名", "TEAM", team.getId(), "学生创建队伍并邀请指导教师");
        return Result.ok(Map.of("team", team));
    }

    public Result<List<Map<String, Object>>> myTeams() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看我的队伍");
        List<CompTeamMember> myRows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getUserId, UserContext.userId()));
        List<Map<String, Object>> result = myRows.stream().map(member -> {
            CompTeam team = teamMapper.selectById(member.getTeamId());
            if (team == null) return null;
            Map<String, Object> row = new HashMap<>();
            row.put("team", team);
            row.put("roleInTeam", member.getRoleInTeam());
            row.put("memberCount", memberMapper.selectCount(
                    new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, team.getId())));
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
            CompReviewTask review = latestReview(team.getId());
            row.put("hasReview", review != null);
            row.put("reviewStatus", review == null ? null : review.getStatus());
            row.put("reviewScore", review == null ? null : review.getScore());
            row.put("reviewComment", review == null ? null : review.getComment());
            return row;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return Result.ok(result);
    }

    public Result<List<UserView>> searchStudent(String keyword, Long editionId) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以搜索队友");
        CompUser student = userMapper.selectById(UserContext.userId());
        List<CompUser> list = userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, "STUDENT")
                .eq(CompUser::getCollegeId, student == null ? null : student.getCollegeId())
                .eq(CompUser::getStatus, 1)
                .ne(CompUser::getId, UserContext.userId())
                .and(w -> w.like(CompUser::getUsername, keyword).or().like(CompUser::getRealName, keyword))
                .last("limit 10"));
        if (editionId != null) list.removeIf(item -> existingRegistration(item.getId(), editionId) != null);
        return Result.ok(list.stream().map(UserView::from).collect(Collectors.toList()));
    }

    public Result<List<UserView>> searchTeacher(String keyword) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以搜索指导教师");
        List<CompUser> list = userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, "TEACHER")
                .eq(CompUser::getStatus, 1)
                .and(!keyword.isBlank(), w -> w.like(CompUser::getUsername, keyword)
                        .or().like(CompUser::getRealName, keyword))
                .last("limit 10"));
        return Result.ok(list.stream().map(UserView::from).collect(Collectors.toList()));
    }

    public Result<?> addMember(Long teamId, Map<String, Object> body) {
        Long userId = longValue(body.get("userId"));
        CompTeam team = teamMapper.selectById(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!"PENDING_TEACHER".equals(team.getStatus())) return Result.fail("指导教师确认后不能修改队员");
        if (userId == null) return Result.fail("请选择队员");
        long exists = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId).eq(CompTeamMember::getUserId, userId));
        if (exists > 0) return Result.fail("该学生已在队伍中");
        CompEdition edition = editionMapper.selectById(team.getEditionId());
        if (Objects.equals(edition.getIsTeam(), 0)) return Result.fail("个人赛不能添加队友");
        long memberCount = memberMapper.selectCount(
                new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, teamId));
        int maxTeamSize = edition.getMaxTeamSize() == null ? 3 : edition.getMaxTeamSize();
        if (memberCount + 1 > maxTeamSize) return Result.fail("队伍人数不能超过 " + maxTeamSize + " 人");
        String error = validateAvailableStudent(userId, team.getCollegeId(), team.getEditionId());
        if (error != null) return Result.fail(error);
        insertMember(teamId, userId, "MEMBER");
        workflowService.record("添加队员", "TEAM", teamId, "队长添加队员");
        return Result.ok();
    }

    public Result<?> removeMember(Long teamId, Long userId) {
        CompTeam team = teamMapper.selectById(teamId);
        String permissionError = leaderPermission(team);
        if (permissionError != null) return Result.fail(permissionError);
        if (!"PENDING_TEACHER".equals(team.getStatus())) return Result.fail("指导教师确认后不能修改队员");
        if (Objects.equals(team.getLeaderId(), userId)) return Result.fail("不能移除队长");
        memberMapper.delete(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, teamId).eq(CompTeamMember::getUserId, userId));
        workflowService.record("移除队员", "TEAM", teamId, "队长移除队员");
        return Result.ok();
    }

    public Result<List<Map<String, Object>>> pendingTeacher() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以查看待确认队伍");
        List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, UserContext.userId())
                .eq(CompTeam::getStatus, "PENDING_TEACHER")
                .orderByDesc(CompTeam::getId));
        return Result.ok(teamWithNames(teams));
    }

    public Result<?> confirmTeacher(Long teamId, Map<String, String> body) {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以确认指导");
        CompTeam team = teamMapper.selectById(teamId);
        if (team == null) return Result.fail("队伍不存在");
        if (!Objects.equals(team.getTeacherId(), UserContext.userId())) return Result.fail("你不是该队伍的指导教师");
        if (!"PENDING_TEACHER".equals(team.getStatus())) return Result.fail("该队伍当前不能重复确认");
        boolean agree = "true".equals(body.get("agree"));
        team.setTeacherConfirm(agree ? 1 : 0);
        team.setStatus(agree ? "PENDING_COLLEGE" : "REJECTED");
        if (!agree) team.setRejectReason("指导教师拒绝：" + body.getOrDefault("reason", "请调整队伍信息"));
        teamMapper.updateById(team);
        notifyTeamMembers(team, agree ? "指导教师已确认" : "指导邀请被拒绝",
                agree ? "报名已进入学院审核" : "请查看驳回原因", "REG");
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

    public Result<List<Map<String, Object>>> approved() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看推荐审核");
        return Result.ok(teamWithNames(teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getStatus, "APPROVED")
                .orderByDesc(CompTeam::getId))));
    }

    public Result<?> recommend(Long teamId, Map<String, String> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以推荐队伍");
        CompTeam team = teamMapper.selectById(teamId);
        if (team == null) return Result.fail("队伍不存在");
        if (!"APPROVED".equals(team.getStatus())) return Result.fail("仅学院已通过的队伍可以推荐");
        boolean pass = "true".equals(body.get("ok"));
        team.setStatus(pass ? "RECOMMENDED" : "REJECTED");
        if (!pass) team.setRejectReason("校级审核不通过：" + body.getOrDefault("reason", "请补充材料"));
        teamMapper.updateById(team);
        notifyTeamMembers(team, pass ? "校级推荐已通过" : "校级推荐已退回",
                pass ? "队伍已进入推荐名单" : "请查看退回原因", "REG");
        workflowService.record(pass ? "校级推荐" : "校级退回", "TEAM", teamId,
                pass ? "学校推荐队伍" : "学校退回队伍");
        return Result.ok();
    }

    public Result<?> auditCollege(Long teamId, Map<String, String> body) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核报名");
        CompTeam team = teamMapper.selectById(teamId);
        if (team == null) return Result.fail("队伍不存在");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || !Objects.equals(admin.getCollegeId(), team.getCollegeId())) {
            return Result.fail("只能审核本学院队伍");
        }
        if (!"PENDING_COLLEGE".equals(team.getStatus())) return Result.fail("该队伍当前不在学院审核环节");
        boolean pass = "true".equals(body.get("pass"));
        team.setStatus(pass ? "APPROVED" : "REJECTED");
        if (!pass) team.setRejectReason("学院审核不通过：" + body.getOrDefault("reason", "请补充报名材料"));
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
        List<CompTeamMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, teamId));
        List<Map<String, Object>> memberDetail = members.stream().map(member -> {
            CompUser user = userMapper.selectById(member.getUserId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", member.getUserId());
            row.put("realName", user == null ? "" : user.getRealName());
            row.put("username", user == null ? "" : user.getUsername());
            row.put("roleInTeam", member.getRoleInTeam());
            return row;
        }).collect(Collectors.toList());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("team", team);
        data.put("members", memberDetail);
        if (team.getTeacherId() != null) {
            CompUser teacher = userMapper.selectById(team.getTeacherId());
            data.put("teacher", teacher == null ? null :
                    Map.of("realName", teacher.getRealName(), "username", teacher.getUsername()));
        }
        data.put("work", workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId)));
        CompReviewTask review = latestReview(teamId);
        data.put("reviewSubmitted", review != null);
        if (review != null) {
            Map<String, Object> reviewInfo = new LinkedHashMap<>();
            reviewInfo.put("status", review.getStatus());
            reviewInfo.put("score", review.getScore());
            reviewInfo.put("comment", review.getComment());
            reviewInfo.put("submitTime", review.getSubmitTime());
            data.put("review", reviewInfo);
        } else {
            data.put("review", null);
        }
        return Result.ok(data);
    }

    private CompReviewTask latestReview(Long teamId) {
        return reviewTaskMapper.selectOne(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .orderByDesc(CompReviewTask::getId)
                .last("limit 1"));
    }

    private String leaderPermission(CompTeam team) {
        if (!UserContext.is("STUDENT")) return "仅学生可以编辑队伍";
        if (team == null) return "队伍不存在";
        if (!Objects.equals(team.getLeaderId(), UserContext.userId())) return "仅队长可以编辑队伍";
        return null;
    }

    private String validateAvailableStudent(Long userId, Long collegeId, Long editionId) {
        CompUser student = userMapper.selectById(userId);
        if (student == null || !Objects.equals(student.getUserType(), "STUDENT")
                || Objects.equals(student.getStatus(), 0)) {
            return "队员不存在或已停用";
        }
        if (!Objects.equals(student.getCollegeId(), collegeId)) return "暂不支持跨学院组队";
        if (existingRegistration(userId, editionId) != null) return student.getRealName() + " 已报名该届次";
        return null;
    }

    private CompTeam existingRegistration(Long userId, Long editionId) {
        List<CompTeamMember> rows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getUserId, userId));
        for (CompTeamMember row : rows) {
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

    private void insertMember(Long teamId, Long userId, String role) {
        CompTeamMember member = new CompTeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRoleInTeam(role);
        member.setCreditRatio(java.math.BigDecimal.ONE);
        memberMapper.insert(member);
    }

    private void notifyTeamMembers(CompTeam team, String title, String content, String type) {
        List<CompTeamMember> members = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, team.getId()));
        for (CompTeamMember member : members) {
            workflowService.notify(member.getUserId(), title, content, type, team.getId());
        }
    }

    private List<Map<String, Object>> teamWithNames(List<CompTeam> teams) {
        return teams.stream().map(team -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("status", team.getStatus());
            row.put("createTime", team.getCreateTime());

            CompUser leader = userMapper.selectById(team.getLeaderId());
            row.put("leaderName", leader == null ? "" : leader.getRealName());
            row.put("leaderUsername", leader == null ? "" : leader.getUsername());

            if (team.getTeacherId() != null) {
                CompUser teacher = userMapper.selectById(team.getTeacherId());
                row.put("teacherName", teacher == null ? "" : teacher.getRealName());
            }

            // 核心：塞入届次和竞赛信息
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            if (edition != null) {
                row.put("editionName", edition.getEditionName());
                row.put("competitionId", edition.getCompetitionId());
                row.put("editionId", edition.getId());
                Competition comp = competitionMapper.selectById(edition.getCompetitionId());
                if (comp != null) {
                    row.put("competitionName", comp.getName());
                }
            }

            // 🔥 核心：塞入队员名单
            List<CompTeamMember> members = memberMapper.selectList(
                    new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, team.getId()));
            List<Map<String, String>> memberList = members.stream().map(m -> {
                Map<String, String> mInfo = new HashMap<>();
                CompUser user = userMapper.selectById(m.getUserId());
                if (user != null) {
                    mInfo.put("realName", user.getRealName());
                    mInfo.put("username", user.getUsername());
                }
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
