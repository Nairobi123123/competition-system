package com.comp.controller;

import com.comp.common.Result;
import com.comp.entity.CompEdition;
import com.comp.entity.Competition;
import com.comp.service.CompetitionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/competition")
@RequiredArgsConstructor
public class CompetitionController {

    private final CompetitionService competitionService;

    @GetMapping("/open")
    public Result<List<Map<String, Object>>> open() {
        return competitionService.open();
    }

    @GetMapping("/catalog")
    public Result<List<Map<String, Object>>> catalog() {
        return competitionService.catalog();
    }

    @GetMapping("/all")
    public Result<List<Competition>> all() {
        return competitionService.all();
    }

    @PostMapping
    public Result<Competition> create(@RequestBody Competition competition) {
        return competitionService.create(competition);
    }

    @PutMapping
    public Result<Competition> update(@RequestBody Competition competition) {
        return competitionService.update(competition);
    }

    @PostMapping("/{id}/attachment")
    public Result<Competition> uploadAttachment(@PathVariable Long id,
                                                @RequestParam("file") MultipartFile file)
            throws IOException {
        return competitionService.uploadAttachment(id, file);
    }

    @PostMapping("/{id}/publish")
    public Result<?> publish(@PathVariable Long id, @RequestParam String status) {
        return competitionService.publish(id, status);
    }

    @GetMapping("/editions-all")
    public Result<List<CompEdition>> editionsAll() {
        return competitionService.editionsAll();
    }

    @PostMapping("/edition")
    public Result<CompEdition> saveEdition(@RequestBody CompEdition edition) {
        return competitionService.saveEdition(edition);
    }

    @GetMapping("/eligibility-options")
    public Result<Map<String, Object>> eligibilityOptions() {
        return competitionService.eligibilityOptions();
    }

    @GetMapping("/edition/{id}/rules")
    public Result<Map<String, Object>> editionRules(@PathVariable Long id) {
        return competitionService.editionRules(id);
    }

    @PostMapping("/edition/{id}/rules")
    public Result<?> saveEditionRules(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return competitionService.saveEditionRules(id, body);
    }

    @GetMapping("/filter-options")
    public Result<List<Map<String, Object>>> filterOptions() {
        return competitionService.filterOptions();
    }
    /**
     * 删除竞赛
     */
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        return competitionService.delete(id);
    }
}
