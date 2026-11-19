package com.comp.controller;

import com.comp.common.Result;
import com.comp.service.ConfigCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class ConfigController {

    private final ConfigCatalogService catalogService;

    @GetMapping("/business-catalog")
    public Result<Map<String, Object>> businessCatalog() {
        return catalogService.businessCatalog();
    }

    @GetMapping("/technical-catalog")
    public Result<Map<String, Object>> technicalCatalog() {
        return catalogService.technicalCatalog();
    }

    @GetMapping("/status-catalog")
    public Result<Map<String, Object>> statusCatalog() {
        return catalogService.statusCatalog();
    }
}
