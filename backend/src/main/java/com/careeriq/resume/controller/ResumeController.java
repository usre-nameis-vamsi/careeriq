package com.careeriq.resume.controller;

import com.careeriq.resume.dto.*;
import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.service.ResumeService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/resumes")
@CrossOrigin(origins = "*")
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping
    public ResponseEntity<ResumeResponse> createResume(@Valid @RequestBody ResumeCreateRequest request) {
        ResumeResponse response = resumeService.registerResume(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping(value = "/with-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumeDetailResponse> createResumeWithFile(
            @RequestPart("data") @Valid ResumeCreateRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file
    ) {
        ResumeDetailResponse response = resumeService.registerResumeWithFile(request, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping(value = "/{id}/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumeDetailResponse> uploadFile(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        ResumeDetailResponse response = resumeService.uploadResumeFile(id, file);
        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/parse-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ParsedResumePreviewDto> parsePreview(
            @RequestParam("file") MultipartFile file
    ) {
        ParsedResumePreviewDto preview = resumeService.previewAndExtract(file);
        return ResponseEntity.ok(preview);
    }

    @GetMapping
    public ResponseEntity<List<ResumeResponse>> listResumes(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "status", required = false) ExtractionStatus status
    ) {
        List<ResumeResponse> list = resumeService.listResumes(search, status);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResumeDetailResponse> getResume(@PathVariable Long id) {
        ResumeDetailResponse detail = resumeService.getResumeById(id);
        return ResponseEntity.ok(detail);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ResumeDetailResponse> updateResume(
            @PathVariable Long id,
            @Valid @RequestBody ResumeUpdateRequest request
    ) {
        ResumeDetailResponse updated = resumeService.updateResume(id, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteResume(@PathVariable Long id) {
        resumeService.deleteResume(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/count")
    public ResponseEntity<ResumeCountResponse> getCount() {
        ResumeCountResponse count = resumeService.getResumeCount();
        return ResponseEntity.ok(count);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long id) {
        ResumeService.DownloadableFile downloadable = resumeService.getDownloadableFile(id);

        String encodedFilename = URLEncoder.encode(downloadable.originalFilename(), StandardCharsets.UTF_8)
                .replaceAll("\\+", "%20");

        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(downloadable.contentType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + downloadable.originalFilename() + "\"; filename*=UTF-8''" + encodedFilename)
                .body(downloadable.resource());
    }
}
