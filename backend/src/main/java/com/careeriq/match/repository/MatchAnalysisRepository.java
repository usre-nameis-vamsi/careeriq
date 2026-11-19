package com.careeriq.match.repository;

import com.careeriq.match.entity.MatchAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MatchAnalysisRepository extends JpaRepository<MatchAnalysis, Long> {

    List<MatchAnalysis> findAllByOrderByCreatedAtDesc();

    List<MatchAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<MatchAnalysis> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    @Query("SELECT AVG(m.overallScore) FROM MatchAnalysis m")
    Double getAverageOverallScore();

    @Query("SELECT AVG(m.overallScore) FROM MatchAnalysis m WHERE m.user.id = :userId")
    Double getAverageOverallScoreForUser(@Param("userId") Long userId);
}
