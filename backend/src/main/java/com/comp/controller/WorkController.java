package com.comp.controller;

import com.comp.common.Result;
import com.comp.entity.CompWork;
import com.comp.entity.CompWorkVersion;
import com.comp.service.WorkService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/work")
@RequiredArgsConstructor
public class WorkController {

    private final WorkService workService;

    @PostMapping("/upload")
    public Result<CompWork> upload(@RequestParam("file") MultipartFile file,
                                   @RequestParam Long teamId,
                                   @RequestParam(required = false) String workTitle) throws IOException {
        return workService.upload(file, teamId, workTitle);
    }

    @GetMapping("/{teamId}")
    public Result<CompWork> get(@PathVariable Long teamId) {
        return workService.get(teamId);
    }

    @GetMapping("/{teamId}/versions")
    public Result<List<CompWorkVersion>> versions(@PathVariable Long teamId) {
        return workService.versions(teamId);
    }

    @GetMapping("/download/{teamId}")
    public ResponseEntity<?> download(@PathVariable Long teamId) throws IOException {
        WorkService.DownloadFile file = workService.download(teamId);
        if (file == null) {
            return workService.canView(teamId)
                    ? ResponseEntity.notFound().build()
                    : ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        MediaType mediaType = file.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(file.contentType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(file.resource());
    }

    @GetMapping("/version/{versionId}/download")
    public ResponseEntity<?> downloadVersion(@PathVariable Long versionId) throws IOException {
        WorkService.DownloadFile file = workService.downloadVersion(versionId);
        if (file == null) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        MediaType mediaType = file.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(file.contentType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(file.resource());
    }
}
