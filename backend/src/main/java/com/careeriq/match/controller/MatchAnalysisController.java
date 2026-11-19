package com.careeriq.match.controller;

import com.careeriq.match.dto.MatchAnalysisRequest;
import com.careeriq.match.dto.MatchAnalysisResponse;
import com.careeriq.match.service.MatchAnalysisService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/match-analysis")
public class MatchAnalysisController {

    private final MatchAnalysisService matchAnalysisService;

    public MatchAnalysisController(MatchAnalysisService matchAnalysisService) {
        this.matchAnalysisService = matchAnalysisService;
    }

    @PostMapping
    public ResponseEntity<MatchAnalysisResponse> runAnalysis(@Valid @RequestBody MatchAnalysisRequest request) {
        MatchAnalysisResponse response = matchAnalysisService.runAnalysis(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<MatchAnalysisResponse>> getAllAnalyses() {
        List<MatchAnalysisResponse> list = matchAnalysisService.getAllAnalyses();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchAnalysisResponse> getAnalysisById(@PathVariable Long id) {
        MatchAnalysisResponse response = matchAnalysisService.getAnalysisById(id);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAnalysis(@PathVariable Long id) {
        matchAnalysisService.deleteAnalysis(id);
        return ResponseEntity.noContent().build();
    }
}
