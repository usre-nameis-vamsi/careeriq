package com.careeriq.resume.intelligence.repository;

import com.careeriq.resume.intelligence.entity.ResumeOptimization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeOptimizationRepository extends JpaRepository<ResumeOptimization, Long> {

    List<ResumeOptimization> findByResumeIdAndUserIdOrderByCreatedAtDesc(Long resumeId, Long userId);

    List<ResumeOptimization> findByResumeIdAndUserIdAndStatusOrderByCreatedAtDesc(Long resumeId, Long userId, String status);

    Optional<ResumeOptimization> findByIdAndUserId(Long id, Long userId);

    long countByResumeIdAndUserIdAndStatus(Long resumeId, Long userId, String status);

    void deleteByResumeId(Long resumeId);
}
