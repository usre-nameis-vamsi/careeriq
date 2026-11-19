package com.careeriq.interview.repository;

import com.careeriq.interview.entity.InterviewQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewQuestionRepository extends JpaRepository<InterviewQuestion, Long> {

    @Query("SELECT q FROM InterviewQuestion q WHERE " +
           "(:category IS NULL OR :category = '' OR :category = 'All' OR q.category = :category) AND " +
           "(:difficulty IS NULL OR :difficulty = '' OR :difficulty = 'All' OR q.difficulty = :difficulty) AND " +
           "(:query IS NULL OR :query = '' OR LOWER(q.question) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(q.answer) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY q.id ASC")
    List<InterviewQuestion> searchQuestions(@Param("category") String category,
                                            @Param("difficulty") String difficulty,
                                            @Param("query") String query);

    List<InterviewQuestion> findByCategoryOrderByIdAsc(String category);

    @Query("SELECT DISTINCT q.category FROM InterviewQuestion q ORDER BY q.category ASC")
    List<String> findDistinctCategories();
}
