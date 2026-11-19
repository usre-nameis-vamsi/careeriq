package com.careeriq.resume.intelligence.repository;

import com.careeriq.resume.intelligence.entity.ResumeAnalysis;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, Long> {

    List<ResumeAnalysis> findByResumeIdAndUserIdOrderByCreatedAtDesc(Long resumeId, Long userId);

    Page<ResumeAnalysis> findByResumeIdAndUserIdOrderByCreatedAtDesc(Long resumeId, Long userId, Pageable pageable);

    Optional<ResumeAnalysis> findFirstByResumeIdAndUserIdOrderByCreatedAtDesc(Long resumeId, Long userId);

    Optional<ResumeAnalysis> findByIdAndUserId(Long id, Long userId);

    long countByResumeIdAndUserId(Long resumeId, Long userId);

    void deleteByResumeId(Long resumeId);
}
