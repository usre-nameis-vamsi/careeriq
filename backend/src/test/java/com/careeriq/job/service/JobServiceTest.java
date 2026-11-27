package com.careeriq.job.service;

import com.careeriq.job.dto.JobCreateRequest;
import com.careeriq.job.dto.JobDto;
import com.careeriq.job.dto.JobUpdateRequest;
import com.careeriq.job.entity.Job;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private SavedJobRepository savedJobRepository;

    @Mock
    private AuthService authService;

    @InjectMocks
    private JobService jobService;

    private Job sampleJob;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User("test@careeriq.com", "Test User", null, "password", "USER");
        sampleUser.setId(1L);

        sampleJob = new Job(
            "Senior Java Engineer",
            "Stripe",
            "Build scalable payment engines.",
            "Java 21, Spring Boot",
            "Kafka, Docker",
            "Remote",
            "Remote",
            "Senior",
            "₹40L - ₹55L",
            "https://stripe.com"
        );
        sampleJob.setId(1L);
        sampleJob.setUser(sampleUser);
    }

    @Test
    @DisplayName("Should list jobs matching search criteria")
    void testGetJobs() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(jobRepository.searchUserJobs(eq(1L), any(), any(), any(), any(), any())).thenReturn(List.of(sampleJob));

        List<JobDto> jobs = jobService.getJobs("Java", "Remote", null, null);

        assertNotNull(jobs);
        assertEquals(1, jobs.size());
        assertEquals("Senior Java Engineer", jobs.get(0).getTitle());
        assertEquals("Stripe", jobs.get(0).getCompany());
    }

    @Test
    @DisplayName("Should create a new job successfully")
    void testCreateJob() {
        JobCreateRequest request = new JobCreateRequest();
        request.setTitle("Full Stack Architect");
        request.setCompany("Atlassian");
        request.setDescription("Design modern Angular & Spring Boot architectures.");

        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(jobRepository.save(any(Job.class))).thenAnswer(invocation -> {
            Job j = invocation.getArgument(0);
            j.setId(2L);
            return j;
        });

        JobDto created = jobService.createJob(request);

        assertNotNull(created);
        assertEquals(2L, created.getId());
        assertEquals("Full Stack Architect", created.getTitle());
        verify(jobRepository, times(1)).save(any(Job.class));
    }

    @Test
    @DisplayName("Should update an existing job")
    void testUpdateJob() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(jobRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(sampleJob));
        when(jobRepository.save(any(Job.class))).thenReturn(sampleJob);

        JobUpdateRequest request = new JobUpdateRequest();
        request.setTitle("Lead Java Architect");
        request.setCompany("Stripe");
        request.setDescription("Updated description");

        JobDto updated = jobService.updateJob(1L, request);

        assertNotNull(updated);
        assertEquals("Lead Java Architect", updated.getTitle());
    }

    @Test
    @DisplayName("Should delete job when found")
    void testDeleteJob() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(jobRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(sampleJob));
        doNothing().when(savedJobRepository).deleteByJobId(1L);
        doNothing().when(jobRepository).delete(sampleJob);

        assertDoesNotThrow(() -> jobService.deleteJob(1L));
        verify(jobRepository, times(1)).delete(sampleJob);
    }
}
