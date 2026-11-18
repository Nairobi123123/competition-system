package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.PageResult;
import com.comp.entity.CompAward;
import com.comp.service.AwardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/award")
@RequiredArgsConstructor
public class AwardController {

    private final AwardService awardService;

    @GetMapping("/candidates")
    public Result<List<Map<String, Object>>> candidates() {
        return awardService.candidates();
    }

    @GetMapping("/scoreboard")
    public Result<List<Map<String, Object>>> scoreboard() {
        return awardService.scoreboard();
    }

    @PostMapping("/certificate")
    public Result<Map<String, String>> uploadCertificate(@RequestParam("file") MultipartFile file) throws IOException {
        return awardService.uploadCertificate(file);
    }

    @PostMapping
    public Result<CompAward> create(@RequestBody CompAward award) {
        return awardService.create(award);
    }

    @GetMapping("/list")
    public Result<?> list() {
        return awardService.list();
    }

    @GetMapping("/pending-college")
    public Result<List<Map<String, Object>>> pendingCollege() {
        return awardService.pendingCollege();
    }

    @GetMapping("/pending-college/page")
    public Result<PageResult<Map<String, Object>>> pendingCollegePage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return awardService.pendingCollegePage(page, size);
    }

    @PostMapping("/{id}/audit-college")
    public Result<?> auditCollege(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return awardService.auditCollege(id, body);
    }

    @GetMapping("/pending-school")
    public Result<List<Map<String, Object>>> pendingSchool() {
        return awardService.pendingSchool();
    }

    @GetMapping("/pending-school/page")
    public Result<PageResult<Map<String, Object>>> pendingSchoolPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return awardService.pendingSchoolPage(page, size);
    }

    @PostMapping("/{id}/audit-school")
    public Result<?> auditSchool(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return awardService.auditSchool(id, body);
    }
}
