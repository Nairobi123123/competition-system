package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.ProfileUpdateRequest;
import com.comp.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public Result<Map<String, Object>> get() {
        return profileService.get();
    }

    @PutMapping
    public Result<Map<String, Object>> update(@RequestBody ProfileUpdateRequest request) {
        return profileService.update(request);
    }
}
