package com.careeriq.job.controller;

import com.careeriq.application.service.ApplicationService;
import com.careeriq.job.entity.JobSearchHistory;
import com.careeriq.job.intelligence.JobDescriptionParserService;
import com.careeriq.job.intelligence.JobMarketAnalyticsService;
import com.careeriq.job.intelligence.JobMatchingService;
import com.careeriq.job.intelligence.JobRecommendationService;
import com.careeriq.job.provider.*;
import com.careeriq.job.service.JobFreshnessService;
import com.careeriq.job.service.JobSearchHistoryService;
import com.careeriq.job.service.JobService;
import com.careeriq.resume.exception.GlobalExceptionHandler;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(JobController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class})
class JobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JobService jobService;

    @MockBean
    private JobProviderRegistry providerRegistry;

    @MockBean
    private JobFreshnessService freshnessService;

    @MockBean
    private JobDescriptionParserService parserService;

    @MockBean
    private JobMatchingService matchingService;

    @MockBean
    private JobRecommendationService recommendationService;

    @MockBean
    private JobMarketAnalyticsService analyticsService;

    @MockBean
    private ApplicationService applicationService;

    @MockBean
    private JobSearchHistoryService searchHistoryService;

    @MockBean
    private AuthService authService;

    @Test
    @DisplayName("GET /api/jobs/search should return 200 and search response")
    void searchJobs_returnsHttp200AndResults() throws Exception {
        JobPosting job = new JobPosting(
                1L, "ext-1", "Remotive", "Senior Java Engineer", "Tech Innovators",
                "Worldwide Remote", "REMOTE", "Full-time", "Mid-Senior",
                "$120,000 - $150,000", BigDecimal.valueOf(120000), BigDecimal.valueOf(150000), "USD",
                "Job description text", List.of("Java", "Spring Boot"), List.of("AWS"),
                "https://remotive.com/jobs/1", "https://remotive.com/jobs/1", null,
                Instant.now(), null, Instant.now(), "ACTIVE", false, false
        );

        JobSearchResponse response = new JobSearchResponse(
                List.of(job), 1, 1, 12, 1,
                "Remotive Live Remote API", "Java Developer", true, Instant.now()
        );

        when(providerRegistry.search(any(JobSearchCriteria.class))).thenReturn(response);

        mockMvc.perform(get("/api/jobs/search")
                        .param("query", "Java Developer")
                        .param("page", "1")
                        .param("limit", "12")
                        .param("provider", "all")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.jobs[0].title").value("Senior Java Engineer"))
                .andExpect(jsonPath("$.jobs[0].company").value("Tech Innovators"))
                .andExpect(jsonPath("$.jobs[0].providerName").value("Remotive"))
                .andExpect(jsonPath("$.isLiveFeed").value(true))
                .andExpect(jsonPath("$.providerAttribution").value("Remotive Live Remote API"));
    }

    @Test
    @DisplayName("GET /api/jobs/search/history should return 200 and user search history")
    void getSearchHistory_returnsHttp200AndHistory() throws Exception {
        User user = new User("dev@careeriq.com", "Dev", null, "pass", "USER");
        user.setId(55L);
        when(authService.getRequiredCurrentUserEntity()).thenReturn(user);

        JobSearchHistory h1 = new JobSearchHistory(user, "Java Developer", "Remote", "REMOTE", "Mid-Senior", "all", 12);
        when(searchHistoryService.getSearchHistory(eq(55L), any(Pageable.class)))
                .thenReturn(List.of(h1));

        mockMvc.perform(get("/api/jobs/search/history")
                        .param("page", "0")
                        .param("limit", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].query").value("Java Developer"))
                .andExpect(jsonPath("$[0].location").value("Remote"))
                .andExpect(jsonPath("$[0].workArrangement").value("REMOTE"))
                .andExpect(jsonPath("$[0].resultsCount").value(12));
    }

    @Test
    @DisplayName("GET /api/jobs/providers/status should return 200 and provider diagnostic list")
    void getProvidersStatus_returnsHttp200AndStatuses() throws Exception {
        JobProviderStatus remotiveStatus = new JobProviderStatus(
                "remotive", "Remotive Live Remote API", true, "AVAILABLE",
                "Live feed operational", false, List.of(), Instant.now(),
                Instant.now(), null, 200, "NONE"
        );

        when(providerRegistry.getProvidersStatus()).thenReturn(List.of(remotiveStatus));

        mockMvc.perform(get("/api/jobs/providers/status")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].providerId").value("remotive"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].httpStatus").value(200))
                .andExpect(jsonPath("$[0].errorCategory").value("NONE"));
    }

    @Test
    @DisplayName("POST /api/jobs/save-posting should sync external posting and toggle bookmark")
    void savePosting_syncsAndTogglesBookmark() throws Exception {
        com.careeriq.job.entity.Job persistedJob = new com.careeriq.job.entity.Job(
                "Remotive Senior Engineer", "Acme Cloud", "Great job description",
                "Java, Spring", "AWS", "Worldwide Remote", "Full-time", "Mid-Senior",
                "$140,000", "https://remotive.com/jobs/99"
        );
        persistedJob.setId(99L);

        when(freshnessService.syncOrPersist(any(JobPosting.class))).thenReturn(persistedJob);
        when(jobService.toggleSaveJob(99L)).thenReturn(true);

        String jsonPayload = """
            {
              "title": "Remotive Senior Engineer",
              "company": "Acme Cloud",
              "applicationUrl": "https://remotive.com/jobs/99",
              "canonicalUrl": "https://remotive.com/jobs/99",
              "externalJobId": "99",
              "providerName": "REMOTIVE"
            }
            """;

        mockMvc.perform(post("/api/jobs/save-posting")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true))
                .andExpect(jsonPath("$.jobId").value(99))
                .andExpect(jsonPath("$.message").value("Job bookmarked successfully."));
    }

    @Test
    @DisplayName("POST /api/jobs/apply-posting should create or update application with employer application URL")
    void applyForPosting_persistsAndReturnsEmployerUrl() throws Exception {
        com.careeriq.job.entity.Job persistedJob = new com.careeriq.job.entity.Job(
                "Remotive Senior Engineer", "Acme Cloud", "Great job description",
                "Java, Spring", "AWS", "Worldwide Remote", "Full-time", "Mid-Senior",
                "$140,000", "https://remotive.com/jobs/99"
        );
        persistedJob.setId(99L);

        com.careeriq.application.dto.ApplicationDto appDto = new com.careeriq.application.dto.ApplicationDto();
        appDto.setId(501L);
        appDto.setJobTitle("Remotive Senior Engineer");
        appDto.setCompanyName("Acme Cloud");
        appDto.setJobUrl("https://remotive.com/jobs/99");
        appDto.setCurrentStage(com.careeriq.application.entity.ApplicationStage.APPLIED);
        appDto.setExpectedSalary("$145,000");
        appDto.setRecruiterContact("recruiter@acme.com");
        appDto.setNotes("Excited for this role");

        when(freshnessService.syncOrPersist(any(JobPosting.class))).thenReturn(persistedJob);
        when(applicationService.createOrUpdateApplicationForJob(
                eq(99L), eq("Acme Cloud"), eq("Remotive Senior Engineer"),
                eq("https://remotive.com/jobs/99"), eq(6L), eq("$145,000"),
                eq("recruiter@acme.com"), eq("Excited for this role")
        )).thenReturn(appDto);

        String jsonPayload = """
            {
              "posting": {
                "title": "Remotive Senior Engineer",
                "company": "Acme Cloud",
                "applicationUrl": "https://remotive.com/jobs/99",
                "canonicalUrl": "https://remotive.com/jobs/99",
                "externalJobId": "99",
                "providerName": "REMOTIVE"
              },
              "resumeId": 6,
              "expectedSalary": "$145,000",
              "recruiterContact": "recruiter@acme.com",
              "notes": "Excited for this role"
            }
            """;

        mockMvc.perform(post("/api/jobs/apply-posting")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(501))
                .andExpect(jsonPath("$.jobTitle").value("Remotive Senior Engineer"))
                .andExpect(jsonPath("$.companyName").value("Acme Cloud"))
                .andExpect(jsonPath("$.jobUrl").value("https://remotive.com/jobs/99"))
                .andExpect(jsonPath("$.currentStage").value("APPLIED"));
    }
}
