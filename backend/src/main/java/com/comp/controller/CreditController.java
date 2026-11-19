package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.PageResult;
import com.comp.service.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/credit")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService creditService;

    // 2. 学生发起申请（兼容校内与校外）
    @PostMapping("/apply")
    public Result<?> apply(@RequestBody Map<String, Object> body) {
        // 如果前端传了 awardId，说明是校内统赛（走原有逻辑）
        if (body.get("awardId") != null) {
            Long awardId = Long.valueOf(body.get("awardId").toString());
            return creditService.apply(awardId);
        }
        String compName = body.get("compName") != null ? body.get("compName").toString() : "";
        String awardLevel = body.get("awardLevel") != null ? body.get("awardLevel").toString() : "";
        String certPath = body.get("certificatePath") != null ? body.get("certificatePath").toString() : "";
        String certDate = body.get("certDate") != null ? body.get("certDate").toString() : "";
        return creditService.applyExternal(compName, awardLevel, certPath, certDate);
    }

    // 3. 我的申请
    @GetMapping("/my")
    public Result<?> my() {
        return creditService.my();
    }

    // 4. 学院/学校审核接口
    @GetMapping("/pending-college/page")
    public Result<PageResult<Map<String, Object>>> pendingCollegePage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return creditService.pendingCollegePage(page, size);
    }

    @PostMapping("/{id}/audit-college")
    public Result<?> auditCollege(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return creditService.auditCollege(id, body);
    }

    @GetMapping("/pending-school/page")
    public Result<PageResult<Map<String, Object>>> pendingSchoolPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return creditService.pendingSchoolPage(page, size);
    }

    @PostMapping("/{id}/audit-school")
    public Result<?> auditSchool(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return creditService.auditSchool(id, body);
    }

}
