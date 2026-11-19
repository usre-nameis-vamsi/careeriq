package com.careeriq.application.controller;

import com.careeriq.application.dto.*;
import com.careeriq.application.entity.ApplicationStage;
import com.careeriq.application.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    public ResponseEntity<List<ApplicationDto>> getApplications(
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ApplicationStage stage) {
        String filter = (search != null && !search.isBlank()) ? search : company;
        List<ApplicationDto> applications = applicationService.getApplications(filter, stage);
        return ResponseEntity.ok(applications);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApplicationDto> getApplicationById(@PathVariable Long id) {
        ApplicationDto application = applicationService.getApplicationById(id);
        return ResponseEntity.ok(application);
    }

    @PostMapping
    public ResponseEntity<ApplicationDto> createApplication(@Valid @RequestBody ApplicationCreateRequest request) {
        ApplicationDto created = applicationService.createApplication(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApplicationDto> updateApplication(@PathVariable Long id, @Valid @RequestBody ApplicationUpdateRequest request) {
        ApplicationDto updated = applicationService.updateApplication(id, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/{id}/stage")
    public ResponseEntity<ApplicationDto> updateStage(@PathVariable Long id, @Valid @RequestBody StageUpdateRequest request) {
        ApplicationDto updated = applicationService.updateStage(id, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteApplication(@PathVariable Long id) {
        applicationService.deleteApplication(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<ApplicationHistoryDto>> getApplicationHistory(@PathVariable Long id) {
        List<ApplicationHistoryDto> history = applicationService.getApplicationHistory(id);
        return ResponseEntity.ok(history);
    }
}
