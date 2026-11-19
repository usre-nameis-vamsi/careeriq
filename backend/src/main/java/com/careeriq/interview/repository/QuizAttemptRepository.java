package com.careeriq.interview.repository;

import com.careeriq.interview.entity.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {

    List<QuizAttempt> findByUserIdOrderByStartedAtDesc(Long userId);

    List<QuizAttempt> findByUserIdAndCategoryAndSubsectionIdOrderByAttemptNumberAsc(Long userId, String category, String subsectionId);

    Optional<QuizAttempt> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndCategoryAndSubsectionId(Long userId, String category, String subsectionId);

    long countByUserId(Long userId);

    @Query("SELECT COUNT(DISTINCT q.subsectionId) FROM QuizAttempt q WHERE q.user.id = :userId AND q.status = 'COMPLETED'")
    long countAttemptedSubsectionsForUser(@Param("userId") Long userId);

    @Query("SELECT COALESCE(AVG(q.scorePercentage), 0.0) FROM QuizAttempt q WHERE q.user.id = :userId AND q.status = 'COMPLETED'")
    Double getAverageScoreForUser(@Param("userId") Long userId);

    @Query("SELECT COALESCE(MAX(q.scorePercentage), 0) FROM QuizAttempt q WHERE q.user.id = :userId AND q.status = 'COMPLETED'")
    Integer getBestScoreForUser(@Param("userId") Long userId);
}
