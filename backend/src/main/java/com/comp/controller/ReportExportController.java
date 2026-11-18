package com.comp.controller;

import com.comp.common.Result;
import com.comp.service.ReportExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
public class ReportExportController {

    private final ReportExportService exportService;

    @GetMapping("/{type}")
    public ResponseEntity<?> export(@PathVariable String type,
                                    @RequestParam(required = false) Long editionId,
                                    @RequestParam(required = false) Long collegeId,
                                    @RequestParam(required = false) String major,
                                    @RequestParam(required = false) String grade,
                                    @RequestParam(required = false) String status) {
        Result<ReportExportService.ExportFile> result = exportService.export(
                type, editionId, collegeId, major, grade, status);
        if (result.getCode() != 200 || result.getData() == null) {
            return ResponseEntity.badRequest().body(result);
        }
        ReportExportService.ExportFile file = result.getData();
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(file.content());
    }
}
