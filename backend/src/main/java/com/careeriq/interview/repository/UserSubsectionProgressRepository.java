package com.careeriq.interview.repository;

import com.careeriq.interview.entity.UserSubsectionProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserSubsectionProgressRepository extends JpaRepository<UserSubsectionProgress, Long> {

    Optional<UserSubsectionProgress> findByUserIdAndCategoryAndSubsectionId(Long userId, String category, String subsectionId);

    List<UserSubsectionProgress> findByUserId(Long userId);

    List<UserSubsectionProgress> findByUserIdAndCategory(Long userId, String category);

    List<UserSubsectionProgress> findByUserIdAndCategoryAndDifficulty(Long userId, String category, String difficulty);

    List<UserSubsectionProgress> findByUserIdAndDifficulty(Long userId, String difficulty);

    @Query("SELECT COUNT(p) FROM UserSubsectionProgress p WHERE p.user.id = :userId AND p.learningCompleted = true AND p.quizCompleted = true")
    long countCompletedSubsectionsForUser(@Param("userId") Long userId);

    @Query("SELECT COUNT(p) FROM UserSubsectionProgress p WHERE p.user.id = :userId AND p.category = :category AND p.learningCompleted = true AND p.quizCompleted = true")
    long countCompletedSubsectionsForUserAndCategory(@Param("userId") Long userId, @Param("category") String category);
}
