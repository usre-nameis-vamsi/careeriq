package com.careeriq.dashboard.controller;

import com.careeriq.dashboard.dto.DashboardAnalyticsDto;
import com.careeriq.dashboard.dto.DashboardSummaryDto;
import com.careeriq.dashboard.dto.RecentActivityDto;
import com.careeriq.dashboard.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryDto> getSummary() {
        DashboardSummaryDto summary = dashboardService.getSummary();
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/analytics")
    public ResponseEntity<DashboardAnalyticsDto> getAnalytics() {
        DashboardAnalyticsDto analytics = dashboardService.getAnalytics();
        return ResponseEntity.ok(analytics);
    }

    @GetMapping({"/recent-activities", "/recent-activity"})
    public ResponseEntity<List<RecentActivityDto>> getRecentActivities() {
        List<RecentActivityDto> activities = dashboardService.getRecentActivities();
        return ResponseEntity.ok(activities);
    }
}
