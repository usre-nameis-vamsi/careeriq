package com.careeriq.interview.repository;

import com.careeriq.interview.entity.UserInterviewProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserInterviewProgressRepository extends JpaRepository<UserInterviewProgress, Long> {

    List<UserInterviewProgress> findByUserId(Long userId);

    Optional<UserInterviewProgress> findByUserIdAndQuestionId(Long userId, Long questionId);

    long countByUserIdAndCompletedTrue(Long userId);

    @Query("SELECT q.category, COUNT(p) FROM UserInterviewProgress p JOIN p.question q WHERE p.user.id = :userId AND p.completed = true GROUP BY q.category")
    List<Object[]> countCompletedByCategory(@Param("userId") Long userId);
}
