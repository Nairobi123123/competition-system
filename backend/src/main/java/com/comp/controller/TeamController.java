package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.PageResult;
import com.comp.dto.TeamUserView;
import com.comp.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/team")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;

    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return teamService.create(body);
    }

    @GetMapping("/my")
    public Result<List<Map<String, Object>>> myTeams() {
        return teamService.myTeams();
    }

    @GetMapping("/invitations")
    public Result<List<Map<String, Object>>> invitations() {
        return teamService.invitations();
    }

    @PostMapping("/{id}/invitation")
    public Result<?> respondInvitation(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean accept = Boolean.parseBoolean(String.valueOf(body.get("accept")));
        String reason = body.get("reason") == null ? "" : body.get("reason").toString();
        return teamService.respondInvitation(id, accept, reason);
    }

    @GetMapping("/search-student")
    public Result<List<TeamUserView>> searchStudent(
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) Long editionId) {
        return teamService.searchStudent(keyword, editionId);
    }

    @GetMapping("/search-teacher")
    public Result<List<TeamUserView>> searchTeacher(
            @RequestParam(required = false, defaultValue = "") String keyword) {
        return teamService.searchTeacher(keyword);
    }

    @PostMapping("/{id}/add-member")
    public Result<?> addMember(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return teamService.addMember(id, body);
    }

    @PutMapping("/{id}")
    public Result<?> updateRegistration(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return teamService.updateRegistration(id, body);
    }

    @PutMapping("/{id}/member-order")
    public Result<?> reorderMembers(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return teamService.reorderMembers(id, body);
    }

    @PostMapping("/{id}/cancel")
    public Result<?> cancel(@PathVariable Long id) {
        return teamService.cancel(id);
    }

    @DeleteMapping("/{id}/remove-member/{userId}")
    public Result<?> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        return teamService.removeMember(id, userId);
    }

    @GetMapping("/pending-teacher")
    public Result<List<Map<String, Object>>> pendingTeacher() {
        return teamService.pendingTeacher();
    }

    @PostMapping("/{id}/confirm-teacher")
    public Result<?> confirmTeacher(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return teamService.confirmTeacher(id, body);
    }

    @GetMapping("/pending-college")
    public Result<List<Map<String, Object>>> pendingCollege() {
        return teamService.pendingCollege();
    }

    @GetMapping("/pending-college/page")
    public Result<PageResult<Map<String, Object>>> pendingCollegePage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return teamService.pendingCollegePage(page, size);
    }

    @GetMapping("/college-quota")
    public Result<List<Map<String, Object>>> collegeQuota() {
        return teamService.collegeQuota();
    }

    @GetMapping("/approved")
    public Result<List<Map<String, Object>>> approved() {
        return teamService.approved();
    }

    @PostMapping("/{id}/recommend")
    public Result<?> recommend(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return teamService.recommend(id, body);
    }

    @PostMapping("/{id}/audit-college")
    public Result<?> auditCollege(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return teamService.auditCollege(id, body);
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return teamService.detail(id);
    }
}
