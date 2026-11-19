package com.careeriq.job.repository;

import com.careeriq.job.entity.JobMatchAnalysis;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobMatchAnalysisRepository extends JpaRepository<JobMatchAnalysis, Long> {

    List<JobMatchAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<JobMatchAnalysis> findByResumeIdAndUserIdOrderByCreatedAtDesc(Long resumeId, Long userId);

    Optional<JobMatchAnalysis> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    Optional<JobMatchAnalysis> findFirstByUserIdAndResumeIdAndJobIdOrderByCreatedAtDesc(Long userId, Long resumeId, Long jobId);
}
