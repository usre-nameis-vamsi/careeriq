package com.careeriq.dashboard;

import com.careeriq.dashboard.controller.DashboardController;
import com.careeriq.dashboard.dto.DashboardAnalyticsDto;
import com.careeriq.dashboard.dto.DashboardSummaryDto;
import com.careeriq.dashboard.dto.RecentActivityDto;
import com.careeriq.dashboard.service.DashboardService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DashboardControllerTest {

    private final DashboardService dashboardService = mock(DashboardService.class);
    private final DashboardController controller = new DashboardController(dashboardService);

    @Test
    @DisplayName("Should return Dashboard summary with all KPI fields")
    void testGetSummary() {
        Map<String, Long> stageCounts = new LinkedHashMap<>();
        stageCounts.put("APPLIED", 3L);

        DashboardSummaryDto summary = new DashboardSummaryDto(
                2L, 10L, 4L, 5L, 4L, 2L, 1L, 3L, 82.5, 65, 13, 20, stageCounts
        );
        when(dashboardService.getSummary()).thenReturn(summary);

        ResponseEntity<DashboardSummaryDto> resp = controller.getSummary();
        assertNotNull(resp);
        assertEquals(200, resp.getStatusCode().value());
        DashboardSummaryDto body = resp.getBody();
        assertNotNull(body);
        assertEquals(2L, body.getTotalResumes());
        assertEquals(10L, body.getTotalJobs());
        assertEquals(4L, body.getSavedJobsCount());
        assertEquals(5L, body.getTotalApplications());
        assertEquals(4L, body.getActiveApplications());
        assertEquals(82.5, body.getAverageAtsScore());
        assertEquals(65, body.getInterviewCompletionRate());
    }

    @Test
    @DisplayName("Should return Recent Activities list without errors")
    void testGetRecentActivities() {
        RecentActivityDto act = new RecentActivityDto(
                "resume-1", "RESUME", "Uploaded: Backend Resume", "Vamsi (Engineer)", "/resumes", Instant.now(), "📄", "1"
        );
        when(dashboardService.getRecentActivities()).thenReturn(List.of(act));

        ResponseEntity<List<RecentActivityDto>> resp = controller.getRecentActivities();
        assertNotNull(resp);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals(1, resp.getBody().size());
        assertEquals("resume-1", resp.getBody().get(0).getId());
        assertEquals("📄", resp.getBody().get(0).getIcon());
    }

    @Test
    @DisplayName("Should return empty list for Recent Activities when no activity exists")
    void testGetRecentActivitiesEmpty() {
        when(dashboardService.getRecentActivities()).thenReturn(List.of());

        ResponseEntity<List<RecentActivityDto>> resp = controller.getRecentActivities();
        assertNotNull(resp);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().isEmpty());
    }
}
