package com.careeriq.interview.repository;

import com.careeriq.interview.entity.BookmarkedQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookmarkedQuestionRepository extends JpaRepository<BookmarkedQuestion, Long> {

    List<BookmarkedQuestion> findByUserId(Long userId);

    boolean existsByUserIdAndQuestionId(Long userId, Long questionId);

    Optional<BookmarkedQuestion> findByUserIdAndQuestionId(Long userId, Long questionId);

    void deleteByUserIdAndQuestionId(Long userId, Long questionId);
}
