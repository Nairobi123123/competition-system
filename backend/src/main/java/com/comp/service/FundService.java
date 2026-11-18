package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.PageResult;
import com.comp.entity.CompEdition;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompMessage;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompUser;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompMessageMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FundService {

    private final CompFundAppMapper fundMapper;
    private final CompTeamMapper teamMapper;
    private final CompUserMapper userMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompEditionMapper editionMapper;
    private final CompMessageMapper messageMapper; // 🔥 补上这个注入
    private final WorkflowService workflowService;

    @Transactional
    public Result<?> apply(CompFundApp app) {
        if (!UserContext.is("STUDENT", "TEACHER")) return Result.fail("仅学生或教师可以申请经费");
        if (app.getAmount() == null || app.getAmount().compareTo(java.math.BigDecimal.ZERO) <= 0) {
            return Result.fail("报销金额必须大于 0");
        }
        if (app.getAmount().scale() > 2) {
            return Result.fail("报销金额最多保留两位小数");
        }
        if (app.getAmount().compareTo(new java.math.BigDecimal("1000000.00")) > 0) {
            return Result.fail("单笔报销金额不能超过 100 万元");
        }
        if (app.getDescription() == null || app.getDescription().isBlank()) {
            return Result.fail("请填写费用说明");
        }
        if (app.getDescription().length() > 255) return Result.fail("费用说明不能超过 255 个字符");
        if (app.getFundType() == null || !Set.of("报名费", "交通费", "住宿费", "资料费", "其他")
                .contains(app.getFundType())) {
            return Result.fail("费用类型不正确");
        }
        if (app.getInvoicePath() == null
                || !app.getInvoicePath().startsWith("/uploads/certificates/")) {
            return Result.fail("请先上传有效的发票凭证");
        }
        if (app.getTeamId() == null) return Result.fail("请选择报销队伍");

        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team == null) return Result.fail("队伍不存在");
        if (!"APPROVED".equals(team.getStatus()) && !"RECOMMENDED".equals(team.getStatus())) {
            return Result.fail("该队伍尚未通过学院审核，无法报销");
        }
        if (UserContext.is("STUDENT")) {
            long member = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                    .eq(CompTeamMember::getTeamId, team.getId())
                    .eq(CompTeamMember::getUserId, UserContext.userId())
                    .eq(CompTeamMember::getStatus, "ACCEPTED"));
            if (member == 0) return Result.fail("只能为自己所在的队伍申请经费");
        } else if (!Objects.equals(team.getTeacherId(), UserContext.userId())) {
            return Result.fail("只能为自己指导的队伍申请经费");
        }
        CompFundApp existing = fundMapper.selectOne(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getInvoicePath, app.getInvoicePath())
                .orderByDesc(CompFundApp::getId)
                .last("limit 1"));
        if (existing != null) {
            if (!Objects.equals(existing.getApplicantId(), UserContext.userId())) {
                return Result.fail("该发票已被其他申请使用");
            }
            if (!"REJECTED".equals(existing.getStatus())) {
                return Result.fail("该发票已提交过报销申请");
            }
        }

        CompFundApp target = existing == null ? app : existing;
        target.setTeamId(app.getTeamId());
        target.setFundType(app.getFundType());
        target.setAmount(app.getAmount());
        target.setDescription(app.getDescription());
        target.setInvoicePath(app.getInvoicePath());
        target.setTeamName(team.getTeamName());
        target.setApplicantId(UserContext.userId());
        target.setStatus("PENDING_TEACHER");
        target.setStatusChangedAt(LocalDateTime.now());
        target.setAuditNote(null);
        target.setBankName(null);
        target.setBankAccount(null);
        target.setPaidAt(null);
        target.setPaidBy(null);
        target.setPaymentNote(null);
        target.setCreateTime(LocalDateTime.now());
        if (existing == null) fundMapper.insert(target);
        else fundMapper.updateById(target);

        // 🔥 通知指导教师
        sendMessage(team.getTeacherId(), "新的经费报销待审批",
                "您指导的队伍【" + team.getTeamName() + "】提交了一笔 " + target.getAmount() + " 元的报销，请及时登录系统审批。", "FUND");
        workflowService.record("提交经费申请", "FUND", target.getId(),
                "提交经费申请：" + target.getAmount() + " 元");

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

    public Result<PageResult<Map<String, Object>>> pendingTeacherPage(int page, int size) {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以审批经费");
        Page<CompFundApp> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        fundMapper.selectPage(paging, new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_TEACHER")
                .inSql(CompFundApp::getTeamId,
                        "SELECT id FROM comp_team WHERE teacher_id = " + UserContext.userId())
                .orderByDesc(CompFundApp::getId));
        return Result.ok(PageResult.of(
                paging.getRecords().stream().map(this::buildFundMap).toList(), paging));
    }

    @Transactional
    public Result<?> auditTeacher(Long id, boolean pass, String note) {
        if (!UserContext.is("TEACHER")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectByIdForUpdate(id);
        if (app == null || !"PENDING_TEACHER".equals(app.getStatus())) return Result.fail("状态不正确");
        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team == null || !Objects.equals(team.getTeacherId(), UserContext.userId())) {
            return Result.fail("只能审批自己指导队伍的经费");
        }
        String normalizedNote = note == null ? "" : note.trim();
        if (!pass && normalizedNote.isBlank()) return Result.fail("请填写教师驳回原因");
        app.setStatus(pass ? "PENDING_COLLEGE" : "REJECTED");
        app.setStatusChangedAt(LocalDateTime.now());
        app.setAuditNote(normalizedNote);
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), pass ? "经费报销进度更新" : "经费报销被驳回",
                pass ? "您的报销申请已通过【指导教师】审核，正在等待学院审核。"
                        : "您的报销申请被指导教师驳回，原因：" + normalizedNote, "FUND");
        if (pass) {
            workflowService.notifyRole("COLLEGE_ADMIN", team.getCollegeId(), "经费申请待学院审核",
                    "队伍“" + team.getTeamName() + "”的经费申请已通过教师审核，等待学院审核",
                    "FUND", app.getId());
        }
        workflowService.record(pass ? "经费教师审核通过" : "经费教师审核驳回",
                "FUND", id, normalizedNote);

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

    public Result<PageResult<Map<String, Object>>> pendingCollegePage(int page, int size) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以审核经费");
        CompUser admin = userMapper.selectById(UserContext.userId());
        if (admin == null || admin.getCollegeId() == null) return Result.fail("未绑定学院");
        Page<CompFundApp> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        fundMapper.selectPage(paging, new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_COLLEGE")
                .inSql(CompFundApp::getTeamId,
                        "SELECT id FROM comp_team WHERE college_id = " + admin.getCollegeId())
                .orderByDesc(CompFundApp::getId));
        return Result.ok(PageResult.of(
                paging.getRecords().stream().map(this::buildFundMap).toList(), paging));
    }

    @Transactional
    public Result<?> auditCollege(Long id, boolean pass, String note) {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectByIdForUpdate(id);
        if (app == null || !"PENDING_COLLEGE".equals(app.getStatus())) return Result.fail("状态不正确");
        CompUser admin = userMapper.selectById(UserContext.userId());
        CompTeam team = teamMapper.selectById(app.getTeamId());
        if (team == null || admin == null || !Objects.equals(team.getCollegeId(), admin.getCollegeId())) {
            return Result.fail("只能审批本学院队伍的经费");
        }
        String normalizedNote = note == null ? "" : note.trim();
        if (!pass && normalizedNote.isBlank()) return Result.fail("请填写学院驳回原因");
        app.setStatus(pass ? "PENDING_SCHOOL" : "REJECTED");
        app.setStatusChangedAt(LocalDateTime.now());
        app.setAuditNote(normalizedNote);
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), pass ? "经费报销进度更新" : "经费报销被驳回",
                pass ? "您的报销申请已通过【学院】审核，正在等待学校财务终审。"
                        : "您的报销申请被学院驳回，原因：" + normalizedNote, "FUND");
        if (pass) {
            workflowService.notifyRole("SCHOOL_ADMIN", null, "经费申请待学校终审",
                    "队伍“" + team.getTeamName() + "”的经费申请已通过学院审核，等待学校终审",
                    "FUND", app.getId());
        }
        workflowService.record(pass ? "经费学院审核通过" : "经费学院审核驳回",
                "FUND", id, normalizedNote);

        return Result.ok(pass ? "已通过，进入学校终审" : "已驳回");
    }

    // 7. 学校获取待终审列表
    public Result<List<Map<String, Object>>> pendingSchool() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审经费");
        List<CompFundApp> list = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_SCHOOL"));
        return Result.ok(list.stream().map(this::buildFundMap).collect(Collectors.toList()));
    }

    public Result<PageResult<Map<String, Object>>> pendingSchoolPage(int page, int size) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以终审经费");
        Page<CompFundApp> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        fundMapper.selectPage(paging, new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, "PENDING_SCHOOL")
                .orderByDesc(CompFundApp::getId));
        return Result.ok(PageResult.of(
                paging.getRecords().stream().map(this::buildFundMap).toList(), paging));
    }

    @Transactional
    public Result<?> auditSchool(Long id, boolean pass, String note) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectByIdForUpdate(id);
        if (app == null || !"PENDING_SCHOOL".equals(app.getStatus())) return Result.fail("状态不正确");
        String normalizedNote = note == null ? "" : note.trim();
        if (!pass && normalizedNote.isBlank()) return Result.fail("请填写学校驳回原因");

        if (pass) {
            CompTeam team = teamMapper.selectById(app.getTeamId());
            if (team == null) return Result.fail("队伍不存在");
            CompEdition edition = editionMapper.selectByIdForUpdate(team.getEditionId());
            java.math.BigDecimal budget = (edition != null && edition.getBudget() != null) ? edition.getBudget() : new java.math.BigDecimal("10000.00");

            List<CompFundApp> approvedList =
                    fundMapper.selectBudgetOccupyingForEditionForUpdate(team.getEditionId());
            java.math.BigDecimal alreadyUsed = java.math.BigDecimal.ZERO;
            for (CompFundApp a : approvedList) {
                alreadyUsed = alreadyUsed.add(a.getAmount());
            }

            java.math.BigDecimal currentTotal = alreadyUsed.add(app.getAmount());
            if (currentTotal.compareTo(budget) > 0) {
                return Result.fail("❌ 拦截：该赛事总预算为 ¥" + budget + "，已批复 ¥" + alreadyUsed + "。本次申请 ¥" + app.getAmount() + "，若通过将超支！");
            }
        }
        app.setStatus(pass ? "APPROVED" : "REJECTED");
        app.setStatusChangedAt(LocalDateTime.now());
        app.setAuditNote(normalizedNote);
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), pass ? "经费报销已通过终审" : "经费报销被驳回",
                pass ? "您的报销申请已通过【学校】终审！请尽快前往经费报销页面，填写您的打款银行账户。"
                        : "您的报销申请被学校驳回，原因：" + normalizedNote, "FUND");
        workflowService.record(pass ? "经费学校终审通过" : "经费学校终审驳回",
                "FUND", id, normalizedNote);

        return Result.ok(pass ? "终审已通过，财务可打款" : "已驳回");
    }

    @Transactional
    public Result<?> markPaid(Long id, String paymentNote) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectByIdForUpdate(id);
        if (app == null || !"APPROVED".equals(app.getStatus())) {
            return Result.fail("只有待打款的经费记录可以标记支付");
        }
        if (app.getBankName() == null || app.getBankName().isBlank()
                || app.getBankAccount() == null || app.getBankAccount().isBlank()) {
            return Result.fail("申请人尚未填写完整的打款账户");
        }
        String normalizedNote = paymentNote == null ? "" : paymentNote.trim();
        if (normalizedNote.length() > 255) {
            return Result.fail("支付备注不能超过 255 个字符");
        }
        app.setStatus("PAID");
        app.setStatusChangedAt(LocalDateTime.now());
        app.setPaidAt(LocalDateTime.now());
        app.setPaidBy(UserContext.userId());
        app.setPaymentNote(normalizedNote.isBlank() ? "模拟打款完成" : normalizedNote);
        fundMapper.updateById(app);
        sendMessage(app.getApplicantId(), "经费已完成打款",
                "您的经费申请已完成打款，支付备注：" + app.getPaymentNote(), "FUND");
        workflowService.record("经费模拟打款完成", "FUND", id,
                "模拟支付 " + app.getAmount() + " 元；" + app.getPaymentNote());
        return Result.ok("已标记为支付完成");
    }

    @Transactional
    public Result<?> updateBankInfo(Long id, String bankName, String bankAccount) {
        CompFundApp app = fundMapper.selectByIdForUpdate(id);
        if (app == null) return Result.fail("记录不存在");
        if (!Objects.equals(app.getApplicantId(), UserContext.userId())) return Result.fail("只能修改自己的申请");
        if (!"APPROVED".equals(app.getStatus())) return Result.fail("只有在学校终审通过后才能填写账户");
        if (bankName == null || bankName.isBlank() || bankName.length() > 64) {
            return Result.fail("请填写有效的开户行");
        }
        String normalizedAccount = bankAccount == null ? "" : bankAccount.replace(" ", "");
        if (!normalizedAccount.matches("\\d{8,32}")) return Result.fail("请填写有效的银行卡号");

        app.setBankName(bankName.trim());
        app.setBankAccount(normalizedAccount);
        // 清除之前的打回备注
        if (app.getAuditNote() != null && app.getAuditNote().contains("打回")) {
            app.setAuditNote("");
        }
        fundMapper.updateById(app);
        workflowService.notifyRole("SCHOOL_ADMIN", null, "经费打款账户待处理",
                "队伍“" + app.getTeamName() + "”的经费申请已填写打款账户，请安排打款",
                "FUND", id);
        return Result.ok("账户信息已提交，等待财务打款");
    }

    // 10. 学校获取已通过的报销总表
    public Result<List<Map<String, Object>>> approvedList() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        List<CompFundApp> list = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .in(CompFundApp::getStatus, "APPROVED", "PAID")
                .orderByDesc(CompFundApp::getId));
        return Result.ok(list.stream().map(this::buildFundMap).collect(Collectors.toList()));
    }

    public Result<PageResult<Map<String, Object>>> approvedListPage(int page, int size) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        Page<CompFundApp> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        fundMapper.selectPage(paging, new LambdaQueryWrapper<CompFundApp>()
                .in(CompFundApp::getStatus, "APPROVED", "PAID")
                .orderByDesc(CompFundApp::getId));
        return Result.ok(PageResult.of(
                paging.getRecords().stream().map(this::buildFundMap).toList(), paging));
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
        row.put("paidAt", app.getPaidAt());
        row.put("paidBy", app.getPaidBy());
        row.put("paymentNote", app.getPaymentNote());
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

    @Transactional
    public Result<?> rejectBankInfo(Long id) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("无权限");
        CompFundApp app = fundMapper.selectByIdForUpdate(id);
        if (app == null || !"APPROVED".equals(app.getStatus())) return Result.fail("状态不正确");

        app.setBankName(null);
        app.setBankAccount(null);
        app.setAuditNote("银行账户有误，已打回重填");
        fundMapper.updateById(app);

        // 🔥 通知学生
        sendMessage(app.getApplicantId(), "打款账户被退回",
                "财务核验发现您的银行卡信息有误，已打回。请重新进入经费报销页面填写。", "FUND");
        workflowService.record("经费打款账户退回", "FUND", id,
                "打款账户信息有误，退回重填");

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
