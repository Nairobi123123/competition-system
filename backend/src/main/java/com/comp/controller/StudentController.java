package com.comp.controller;

import com.comp.common.Result;
import com.comp.entity.CompCreditRule;
import com.comp.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return studentService.stats();
    }

    @GetMapping("/my-awards")
    public Result<List<Map<String, Object>>> myAwards() {
        return studentService.myAwards();
    }

    @GetMapping("/my-credits")
    public Result<List<Map<String, Object>>> myCredits() {
        return studentService.myCredits();
    }

    @GetMapping("/credit-rules")
    public Result<List<CompCreditRule>> creditRules() {
        return studentService.creditRules();
    }

    @GetMapping("/contest/{id}")
    public Result<Map<String, Object>> contestDetail(@PathVariable Long id) {
        return studentService.contestDetail(id);
    }

    @GetMapping("/my-registrations")
    public Result<List<Map<String, Object>>> myRegistrations() {
        return studentService.myRegistrations();
    }

    @PostMapping("/apply-credit")
    public Result<?> applyCredit(@RequestBody Map<String, Object> body) {
        return studentService.applyCredit(body);
    }
}
