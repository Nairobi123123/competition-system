package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompEdition;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompMessage;
import com.comp.entity.CompTeam;
import com.comp.entity.CompUser;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompMessageMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FundService {

    private final CompFundAppMapper fundMapper;
    private final CompTeamMapper teamMapper;
    private final CompUserMapper userMapper;
    private final CompEditionMapper editionMapper;
    private final CompMessageMapper messageMapper; // 🔥 补上这个注入

    // 1. 学生/教师发起报销申请
    public Result<?> apply(CompFundApp app) {
        if (!UserContext.is("STUDENT", "TEACHER")) return Result.fail("仅学生或教师可以申请经费");
        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team == null) return Result.fail("队伍不存在");
        if (!"APPROVED".equals(team.getStatus()) && !"RECOMMENDED".equals(team.getStatus())) {
            return Result.fail("该队伍尚未通过学院审核，无法报销");
        }
        app.setApplicantId(UserContext.userId());
        app.setTeamName(team.getTeamName());
        app.setStatus("PENDING_TEACHER");
        app.setCreateTime(LocalDateTime.now());
        fundMapper.insert(app);

        // 🔥 通知指导教师
        sendMessage(team.getTeacherId(), "新的经费报销待审批",
                "您指导的队伍【" + team.getTeamName() + "】提交了一笔 " + app.getAmount() + " 元的报销，请及时登录系统审批。", "FUND");

        return Result.ok("经费申请已提交，等待指导教师审批");
    }

    // 2. 获取当前学生自己的所有报销记录
    public Result<List<CompFundApp>> myFunds() {
        if (!UserContext.is("STUDENT", "TEACHER")) return Result.fail("无权限");
        return Result.ok(fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getApplicantId, UserContext.userId())
                .orderByDesc(CompFundApp::getId)));
    }

    // 3. 教师获取待审批列表
    public Result<List<Map<String, Object>>> pendingTeacher() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以审批经费");
        List<CompFundApp> list = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_TEACHER"));
        return Result.ok(list.stream()
                .filter(app -> {
                    CompTeam team = teamMapper.selectById(app.getTeamId());
                    return team != null && Objects.equals(team.getTeacherId(), UserContext.userId());
                })
                .map(this::buildFundMap).collect(Collectors.toList()));
    }

    // 4. 教师审核
    public Result<?> auditTeacher(Long id, boolean pass, String note) {
        if (!UserContext.is("TEACHER")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectById(id);
        if (app == null || !"PENDING_TEACHER".equals(app.getStatus())) return Result.fail("状态不正确");
        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team == null || !Objects.equals(team.getTeacherId(), UserContext.userId())) {
            return Result.fail("只能审批自己指导队伍的经费");
        }
        app.setStatus(pass ? "PENDING_COLLEGE" : "REJECTED");
        app.setAuditNote(note);
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), pass ? "经费报销进度更新" : "经费报销被驳回",
                pass ? "您的报销申请已通过【指导教师】审核，正在等待学院审核。" : "您的报销申请被指导教师驳回，原因：" + note, "FUND");

        return Result.ok(pass ? "已通过，进入学院审核" : "已驳回");
    }

    // 5. 学院获取待审批列表
    public Result<List<Map<String, Object>>> pendingCollege() {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核经费");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("未绑定学院");

        List<CompFundApp> list = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_COLLEGE"));
        return Result.ok(list.stream()
                .filter(app -> {
                    CompTeam team = teamMapper.selectById(app.getTeamId());
                    return team != null && Objects.equals(team.getCollegeId(), admin.getCollegeId());
                })
                .map(this::buildFundMap).collect(Collectors.toList()));
    }

    // 6. 学院审核
    public Result<?> auditCollege(Long id, boolean pass, String note) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectById(id);
        if (app == null || !"PENDING_COLLEGE".equals(app.getStatus())) return Result.fail("状态不正确");
        CompUser admin = userMapper.selectById(UserContext.userId());
        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team == null || admin == null || !Objects.equals(team.getCollegeId(), admin.getCollegeId())) {
            return Result.fail("只能审批本学院队伍的经费");
        }
        app.setStatus(pass ? "PENDING_SCHOOL" : "REJECTED");
        app.setAuditNote(note);
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), pass ? "经费报销进度更新" : "经费报销被驳回",
                pass ? "您的报销申请已通过【学院】审核，正在等待学校财务终审。" : "您的报销申请被学院驳回，原因：" + note, "FUND");

        return Result.ok(pass ? "已通过，进入学校终审" : "已驳回");
    }

    // 7. 学校获取待终审列表
    public Result<List<Map<String, Object>>> pendingSchool() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审经费");
        List<CompFundApp> list = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_SCHOOL"));
        return Result.ok(list.stream().map(this::buildFundMap).collect(Collectors.toList()));
    }

    // 8. 学校终审（带预算拦截）
    public Result<?> auditSchool(Long id, boolean pass, String note) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectById(id);
        if (app == null || !"PENDING_SCHOOL".equals(app.getStatus())) return Result.fail("状态不正确");

        if (pass) {
            CompTeam team = teamMapper.selectById(app.getTeamId());
            if (team == null) return Result.fail("队伍不存在");
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            java.math.BigDecimal budget = (edition != null && edition.getBudget() != null) ? edition.getBudget() : new java.math.BigDecimal("10000.00");

            List<CompFundApp> approvedList = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                    .eq(CompFundApp::getStatus, "APPROVED"));
            java.math.BigDecimal alreadyUsed = java.math.BigDecimal.ZERO;
            for (CompFundApp a : approvedList) {
                CompTeam t = teamMapper.selectById(a.getTeamId());
                if (t != null && Objects.equals(t.getEditionId(), team.getEditionId())) {
                    alreadyUsed = alreadyUsed.add(a.getAmount());
                }
            }

            java.math.BigDecimal currentTotal = alreadyUsed.add(app.getAmount());
            if (currentTotal.compareTo(budget) > 0) {
                return Result.fail("❌ 拦截：该赛事总预算为 ¥" + budget + "，已批复 ¥" + alreadyUsed + "。本次申请 ¥" + app.getAmount() + "，若通过将超支！");
            }
        }
        app.setStatus(pass ? "APPROVED" : "REJECTED");
        app.setAuditNote(note);
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), pass ? "经费报销已通过终审" : "经费报销被驳回",
                pass ? "您的报销申请已通过【学校】终审！请尽快前往经费报销页面，填写您的打款银行账户。" : "您的报销申请被学校驳回，原因：" + note, "FUND");

        return Result.ok(pass ? "终审已通过，财务可打款" : "已驳回");
    }

    // 9. 学生填写打款账户
    public Result<?> updateBankInfo(Long id, String bankName, String bankAccount) {
        CompFundApp app = fundMapper.selectById(id);
        if (app == null) return Result.fail("记录不存在");
        if (!Objects.equals(app.getApplicantId(), UserContext.userId())) return Result.fail("只能修改自己的申请");
        if (!"APPROVED".equals(app.getStatus())) return Result.fail("只有在学校终审通过后才能填写账户");

        app.setBankName(bankName);
        app.setBankAccount(bankAccount);
        // 清除之前的打回备注
        if (app.getAuditNote() != null && app.getAuditNote().contains("打回")) {
            app.setAuditNote("");
        }
        fundMapper.updateById(app);
        return Result.ok("账户信息已提交，等待财务打款");
    }

    // 10. 学校获取已通过的报销总表
    public Result<List<Map<String, Object>>> approvedList() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        List<CompFundApp> list = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "APPROVED")
                .orderByDesc(CompFundApp::getId));
        return Result.ok(list.stream().map(this::buildFundMap).collect(Collectors.toList()));
    }

    private Map<String, Object> buildFundMap(CompFundApp app) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", app.getId());
        row.put("teamName", app.getTeamName());
        row.put("fundType", app.getFundType());
        row.put("amount", app.getAmount());
        row.put("description", app.getDescription());
        row.put("invoicePath", app.getInvoicePath());
        row.put("status", app.getStatus());
        row.put("createTime", app.getCreateTime());
        row.put("bankName", app.getBankName());
        row.put("bankAccount", app.getBankAccount());
        row.put("auditNote", app.getAuditNote()); // 🔥 把备注也传给前端（用于前端判断是否被打回）

        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team != null) {
            row.put("teamId", team.getId());
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            if (edition != null) {
                row.put("editionId", edition.getId());
                row.put("editionName", edition.getEditionName());
            } else {
                row.put("editionId", null);
                row.put("editionName", "未关联赛事");
            }
            CompUser user = userMapper.selectById(app.getApplicantId());
            if (user != null) {
                row.put("applicantName", user.getRealName());
            }
        } else {
            row.put("editionId", null);
            row.put("editionName", "未关联赛事");
        }
        return row;
    }

    // 11. 打回学生的账户信息
    public Result<?> rejectBankInfo(Long id) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectById(id);
        if (app == null || !"APPROVED".equals(app.getStatus())) return Result.fail("状态不正确");

        app.setBankName(null);
        app.setBankAccount(null);
        app.setAuditNote("银行账户有误，已打回重填");
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), "打款账户被退回",
                "财务核验发现您的银行卡信息有误，已打回。请重新进入经费报销页面填写。", "FUND");

        return Result.ok("已打回，学生将收到通知并重新填写");
    }

    // 🔥 私有方法：统一发送站内信
    private void sendMessage(Long userId, String title, String content, String type) {
        if (userId == null) return;
        CompMessage msg = new CompMessage();
        msg.setUserId(userId);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setType(type);
        msg.setIsRead(0);
        msg.setCreateTime(LocalDateTime.now());
        messageMapper.insert(msg);
    }
}