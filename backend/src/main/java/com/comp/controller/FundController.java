package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.PageResult;
import com.comp.entity.CompFundApp;
import com.comp.service.FundService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/fund")
@RequiredArgsConstructor
public class FundController {

    private final FundService fundService;

    // 1. 学生发起报销
    @PostMapping("/apply")
    public Result<?> apply(@RequestBody CompFundApp app) {
        return fundService.apply(app);
    }

    // 2. 查当前学生自己的报销记录
    @GetMapping("/my")
    public Result<List<CompFundApp>> myFunds() {
        return fundService.myFunds();
    }

    // 3. 教师获取待审批列表
    @GetMapping("/pending-teacher")
    public Result<List<Map<String, Object>>> pendingTeacher() {
        return fundService.pendingTeacher();
    }

    @GetMapping("/pending-teacher/page")
    public Result<PageResult<Map<String, Object>>> pendingTeacherPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fundService.pendingTeacherPage(page, size);
    }

    // 4. 教师审核
    @PostMapping("/{id}/audit-teacher")
    public Result<?> auditTeacher(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        if (body.get("pass") == null) return Result.fail("请选择审批结果");
        boolean pass = Boolean.parseBoolean(body.get("pass").toString());
        String note = body.get("note") == null ? "" : body.get("note").toString();
        return fundService.auditTeacher(id, pass, note);
    }

    // 5. 学院获取待审批列表
    @GetMapping("/pending-college")
    public Result<List<Map<String, Object>>> pendingCollege() {
        return fundService.pendingCollege();
    }

    @GetMapping("/pending-college/page")
    public Result<PageResult<Map<String, Object>>> pendingCollegePage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fundService.pendingCollegePage(page, size);
    }

    // 6. 学院审核
    @PostMapping("/{id}/audit-college")
    public Result<?> auditCollege(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        if (body.get("pass") == null) return Result.fail("请选择审批结果");
        boolean pass = Boolean.parseBoolean(body.get("pass").toString());
        String note = body.get("note") == null ? "" : body.get("note").toString();
        return fundService.auditCollege(id, pass, note);
    }

    // 7. 学校获取待终审列表
    @GetMapping("/pending-school")
    public Result<List<Map<String, Object>>> pendingSchool() {
        return fundService.pendingSchool();
    }

    @GetMapping("/pending-school/page")
    public Result<PageResult<Map<String, Object>>> pendingSchoolPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fundService.pendingSchoolPage(page, size);
    }

    // 8. 学校终审
    @PostMapping("/{id}/audit-school")
    public Result<?> auditSchool(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        if (body.get("pass") == null) return Result.fail("请选择审批结果");
        boolean pass = Boolean.parseBoolean(body.get("pass").toString());
        String note = body.get("note") == null ? "" : body.get("note").toString();
        return fundService.auditSchool(id, pass, note);
    }

    // 9. 学生填写打款账户
    @PostMapping("/{id}/bank-info")
    public Result<?> updateBankInfo(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return fundService.updateBankInfo(id, body.get("bankName"), body.get("bankAccount"));
    }

    // 10. 学校获取已通过的报销总表
    @GetMapping("/approved-list")
    public Result<List<Map<String, Object>>> approvedList() {
        return fundService.approvedList();
    }

    @GetMapping("/approved-list/page")
    public Result<PageResult<Map<String, Object>>> approvedListPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fundService.approvedListPage(page, size);
    }

    // 11. 🔥 学校打回打款账户（要求重新填写）—— 注意这里要放在类的大括号里面！
    @PostMapping("/{id}/reject-bank")
    public Result<?> rejectBankInfo(@PathVariable Long id) {
        return fundService.rejectBankInfo(id);
    }

    @PostMapping("/{id}/mark-paid")
    public Result<?> markPaid(@PathVariable Long id,
                              @RequestBody(required = false) Map<String, String> body) {
        String paymentNote = body == null ? "" : body.get("paymentNote");
        return fundService.markPaid(id, paymentNote);
    }
}
