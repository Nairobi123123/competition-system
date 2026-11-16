package com.comp.controller;

import com.comp.common.Result;
import com.comp.entity.CompUser;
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

    @GetMapping("/search-student")
    public Result<List<CompUser>> searchStudent(
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) Long editionId) {
        return teamService.searchStudent(keyword, editionId);
    }

    @GetMapping("/search-teacher")
    public Result<List<CompUser>> searchTeacher(
            @RequestParam(required = false, defaultValue = "") String keyword) {
        return teamService.searchTeacher(keyword);
    }

    @PostMapping("/{id}/add-member")
    public Result<?> addMember(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return teamService.addMember(id, body);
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
