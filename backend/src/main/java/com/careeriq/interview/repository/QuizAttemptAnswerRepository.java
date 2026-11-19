package com.careeriq.interview.repository;

import com.careeriq.interview.entity.QuizAttemptAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuizAttemptAnswerRepository extends JpaRepository<QuizAttemptAnswer, Long> {

    List<QuizAttemptAnswer> findByAttemptIdOrderByQuestionIndexAsc(Long attemptId);

    Optional<QuizAttemptAnswer> findByAttemptIdAndQuestionIndex(Long attemptId, Integer questionIndex);
}
