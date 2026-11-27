package com.careeriq.job.service;

import com.careeriq.job.dto.JobCreateRequest;
import com.careeriq.job.dto.JobDto;
import com.careeriq.job.dto.JobUpdateRequest;
import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.SavedJob;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.job.repository.SavedJobRepository;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final SavedJobRepository savedJobRepository;
    private final AuthService authService;

    public JobService(JobRepository jobRepository,
                      SavedJobRepository savedJobRepository,
                      AuthService authService) {
        this.jobRepository = jobRepository;
        this.savedJobRepository = savedJobRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<JobDto> getJobs(String query, String employmentType, String location, String experienceLevel) {
        return getJobs(query, "ALL", employmentType, location, experienceLevel);
    }

    @Transactional(readOnly = true)
    public List<JobDto> getJobs(String query, String workArrangement, String employmentType, String location, String experienceLevel) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Set<Long> savedJobIds = getSavedJobIds(currentUser);

        List<Job> jobs = jobRepository.searchUserJobs(currentUser.getId(), query, workArrangement != null ? workArrangement : "ALL", employmentType, location, experienceLevel);
        return jobs.stream()
            .map(j -> JobDto.fromEntity(j, savedJobIds.contains(j.getId())))
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public JobDto getJobById(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = jobRepository.findAccessibleJobById(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + id));

        boolean isSaved = savedJobRepository.existsByUserIdAndJobId(currentUser.getId(), id);
        return JobDto.fromEntity(job, isSaved);
    }

    @Transactional
    public JobDto createJob(JobCreateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = new Job(
            request.getTitle(),
            request.getCompany(),
            request.getDescription(),
            request.getRequiredSkills(),
            request.getPreferredSkills(),
            request.getLocation(),
            request.getEmploymentType(),
            request.getExperienceLevel(),
            request.getSalaryRange(),
            request.getApplicationUrl()
        );
        job.setUser(currentUser);
        job = jobRepository.save(job);
        return JobDto.fromEntity(job, false);
    }

    @Transactional
    public JobDto updateJob(Long id, JobUpdateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = jobRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + id));

        job.setTitle(request.getTitle());
        job.setCompany(request.getCompany());
        job.setDescription(request.getDescription());
        job.setRequiredSkills(request.getRequiredSkills());
        job.setPreferredSkills(request.getPreferredSkills());
        job.setLocation(request.getLocation());
        if (request.getEmploymentType() != null) job.setEmploymentType(request.getEmploymentType());
        if (request.getExperienceLevel() != null) job.setExperienceLevel(request.getExperienceLevel());
        job.setSalaryRange(request.getSalaryRange());
        job.setApplicationUrl(request.getApplicationUrl());
        if (request.getStatus() != null) job.setStatus(request.getStatus());

        job = jobRepository.save(job);

        boolean isSaved = savedJobRepository.existsByUserIdAndJobId(currentUser.getId(), id);
        return JobDto.fromEntity(job, isSaved);
    }

    @Transactional
    public void deleteJob(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = jobRepository.findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + id));
        savedJobRepository.deleteByJobId(id);
        jobRepository.delete(job);
    }

    @Transactional
    public boolean toggleSaveJob(Long jobId) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = jobRepository.findAccessibleJobById(jobId, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        if (savedJobRepository.existsByUserIdAndJobId(currentUser.getId(), jobId)) {
            savedJobRepository.deleteByUserIdAndJobId(currentUser.getId(), jobId);
            return false;
        } else {
            savedJobRepository.save(new SavedJob(currentUser, job));
            return true;
        }
    }

    @Transactional
    public void saveJob(Long jobId) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Job job = jobRepository.findAccessibleJobById(jobId, currentUser.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        if (!savedJobRepository.existsByUserIdAndJobId(currentUser.getId(), jobId)) {
            savedJobRepository.save(new SavedJob(currentUser, job));
        }
    }

    @Transactional
    public void unsaveJob(Long jobId) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        savedJobRepository.deleteByUserIdAndJobId(currentUser.getId(), jobId);
    }

    @Transactional(readOnly = true)
    public List<JobDto> getSavedJobs() {
        User currentUser = authService.getRequiredCurrentUserEntity();
        return savedJobRepository.findByUserId(currentUser.getId()).stream()
            .map(sj -> JobDto.fromEntity(sj.getJob(), true))
            .collect(Collectors.toList());
    }

    private Set<Long> getSavedJobIds(User user) {
        if (user == null) {
            return new HashSet<>();
        }
        return savedJobRepository.findByUserId(user.getId())
            .stream()
            .map(sj -> sj.getJob().getId())
            .collect(Collectors.toSet());
    }
}
