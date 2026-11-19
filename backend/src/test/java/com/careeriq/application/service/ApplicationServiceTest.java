package com.careeriq.application.service;

import com.careeriq.application.dto.ApplicationCreateRequest;
import com.careeriq.application.dto.ApplicationDto;
import com.careeriq.application.dto.StageUpdateRequest;
import com.careeriq.application.entity.Application;
import com.careeriq.application.entity.ApplicationHistory;
import com.careeriq.application.entity.ApplicationStage;
import com.careeriq.application.repository.ApplicationHistoryRepository;
import com.careeriq.application.repository.ApplicationRepository;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationHistoryRepository historyRepository;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private AuthService authService;

    @InjectMocks
    private ApplicationService applicationService;

    private Application sampleApp;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User("test@careeriq.com", "Test User", null, "password", "USER");
        sampleUser.setId(1L);

        sampleApp = new Application(
            "Stripe",
            "Senior Backend Engineer",
            "https://stripe.com",
            ApplicationStage.APPLIED,
            "₹45L",
            "recruiter@stripe.com",
            "Initial application submitted",
            LocalDate.now().plusDays(5)
        );
        sampleApp.setId(10L);
        sampleApp.setUser(sampleUser);
    }

    @Test
    @DisplayName("Should create application and record initial history")
    void testCreateApplication() {
        ApplicationCreateRequest request = new ApplicationCreateRequest();
        request.setCompanyName("Google");
        request.setJobTitle("Staff Software Engineer");
        request.setStage(ApplicationStage.APPLIED);

        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(applicationRepository.save(any(Application.class))).thenAnswer(invocation -> {
            Application a = invocation.getArgument(0);
            a.setId(11L);
            return a;
        });

        ApplicationDto created = applicationService.createApplication(request);

        assertNotNull(created);
        assertEquals(11L, created.getId());
        assertEquals("Google", created.getCompanyName());
        verify(historyRepository, times(1)).save(any(ApplicationHistory.class));
    }

    @Test
    @DisplayName("Should update application stage and record history transition")
    void testUpdateStage() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(applicationRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(sampleApp));
        when(applicationRepository.save(any(Application.class))).thenReturn(sampleApp);

        StageUpdateRequest req = new StageUpdateRequest(ApplicationStage.TECHNICAL_INTERVIEW, "Passed recruiter screening");

        ApplicationDto updated = applicationService.updateStage(10L, req);

        assertNotNull(updated);
        assertEquals(ApplicationStage.TECHNICAL_INTERVIEW, updated.getCurrentStage());
        verify(historyRepository, times(1)).save(any(ApplicationHistory.class));
    }

    @Test
    @DisplayName("Should create application using frontend aliases company and roleTitle")
    void testCreateApplicationWithFrontendAliases() {
        ApplicationCreateRequest request = new ApplicationCreateRequest();
        request.setCompany("Atlassian");
        request.setRoleTitle("Full Stack Architect");
        request.setSalary("₹55L");
        request.setStage(ApplicationStage.APPLIED);

        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(applicationRepository.save(any(Application.class))).thenAnswer(invocation -> {
            Application a = invocation.getArgument(0);
            a.setId(12L);
            return a;
        });

        ApplicationDto created = applicationService.createApplication(request);

        assertNotNull(created);
        assertEquals(12L, created.getId());
        assertEquals("Atlassian", created.getCompany());
        assertEquals("Atlassian", created.getCompanyName());
        assertEquals("Full Stack Architect", created.getRoleTitle());
        assertEquals("Full Stack Architect", created.getJobTitle());
        assertEquals("₹55L", created.getSalary());
    }
}
