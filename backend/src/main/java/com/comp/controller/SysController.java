package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.CollegeRequest;
import com.comp.dto.MajorRequest;
import com.comp.dto.UserView;
import com.comp.dto.PageResult;
import com.comp.entity.CompUser;
import com.comp.service.CompetitionCategoryService;
import com.comp.service.OrgService;
import com.comp.service.StudentImportService;
import com.comp.service.SysService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sys")
@RequiredArgsConstructor
public class SysController {

    private final SysService sysService;
    private final OrgService orgService;
    private final StudentImportService importService;
    private final CompetitionCategoryService categoryService;

    @GetMapping("/org")
    public Result<List<Map<String, Object>>> org() {
        return orgService.org();
    }

    @GetMapping("/school")
    public Result<Map<String, Object>> school() {
        return orgService.school();
    }

    @PutMapping("/school")
    public Result<?> updateSchool(@RequestBody Map<String, String> body) {
        return orgService.updateSchool(body);
    }

    @PostMapping("/college")
    public Result<?> createCollege(@RequestBody CollegeRequest request) {
        return orgService.saveCollege(null, request);
    }

    @PutMapping("/college/{id}")
    public Result<?> updateCollege(@PathVariable Long id, @RequestBody CollegeRequest request) {
        return orgService.saveCollege(id, request);
    }

    @PostMapping("/college/{id}/toggle")
    public Result<?> toggleCollege(@PathVariable Long id, @RequestParam boolean enabled) {
        return orgService.toggleCollege(id, enabled);
    }

    @DeleteMapping("/college/{id}")
    public Result<?> deleteCollege(@PathVariable Long id) {
        return orgService.deleteCollege(id);
    }

    @PostMapping("/major")
    public Result<?> createMajor(@RequestBody MajorRequest request) {
        return orgService.saveMajor(null, request);
    }

    @PutMapping("/major/{id}")
    public Result<?> updateMajor(@PathVariable Long id, @RequestBody MajorRequest request) {
        return orgService.saveMajor(id, request);
    }

    @PostMapping("/major/{id}/toggle")
    public Result<?> toggleMajor(@PathVariable Long id, @RequestParam boolean enabled) {
        return orgService.toggleMajor(id, enabled);
    }

    @DeleteMapping("/major/{id}")
    public Result<?> deleteMajor(@PathVariable Long id) {
        return orgService.deleteMajor(id);
    }

    @GetMapping("/import/students/template")
    public ResponseEntity<byte[]> studentTemplate(
            @RequestParam(defaultValue = "xlsx") String format) throws IOException {
        String normalized = "csv".equalsIgnoreCase(format) ? "csv" : "xlsx";
        byte[] content = importService.template(normalized);
        String fileName = "学生导入模板." + normalized;
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType("csv".equals(normalized)
                        ? new MediaType("text", "csv", StandardCharsets.UTF_8)
                        : MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(content);
    }

    @PostMapping("/import/students/preview")
    public Result<StudentImportService.ImportPreview> previewStudents(
            @RequestParam("file") MultipartFile file) throws IOException {
        return importService.preview(file);
    }

    @PostMapping("/import/students")
    public Result<StudentImportService.ImportResult> importStudents(
            @RequestParam("file") MultipartFile file,
            @RequestParam String initialPassword) throws IOException {
        return importService.importStudents(file, initialPassword);
    }

    @GetMapping("/users")
    public Result<List<UserView>> users(@RequestParam(required = false) String type,
                                        @RequestParam(required = false) String keyword) {
        return sysService.users(type, keyword);
    }

    @PostMapping("/user")
    public Result<Map<String, Object>> createUser(@RequestBody CompUser user) {
        return sysService.createUser(user);
    }

    @PostMapping("/user/{id}/toggle")
    public Result<?> toggleUser(@PathVariable Long id, @RequestParam Integer status) {
        return sysService.toggleUser(id, status);
    }

    @PostMapping("/user/{id}/reset-pwd")
    public Result<Map<String, String>> resetPwd(@PathVariable Long id) {
        return sysService.resetPwd(id);
    }

    @GetMapping("/dict")
    public Result<Map<String, Object>> dict() {
        return sysService.dict();
    }

    @GetMapping("/competition-categories")
    public Result<List<Map<String, Object>>> competitionCategories() {
        return categoryService.listAll();
    }

    @PostMapping("/competition-categories")
    public Result<?> createCompetitionCategory(@RequestBody Map<String, Object> body) {
        return categoryService.create(body);
    }

    @PutMapping("/competition-categories/{id}")
    public Result<?> updateCompetitionCategory(@PathVariable Long id,
                                               @RequestBody Map<String, Object> body) {
        return categoryService.update(id, body);
    }

    @PostMapping("/competition-categories/{id}/toggle")
    public Result<?> toggleCompetitionCategory(@PathVariable Long id,
                                               @RequestParam boolean enabled) {
        return categoryService.toggle(id, enabled);
    }

    @GetMapping("/logs")
    public Result<List<Map<String, Object>>> logs() {
        return sysService.logs();
    }

    @GetMapping("/logs/page")
    public Result<PageResult<Map<String, Object>>> logsPage(@RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return sysService.logsPage(page, size);
    }
}
