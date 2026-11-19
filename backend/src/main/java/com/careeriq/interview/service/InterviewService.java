package com.careeriq.interview.service;

import com.careeriq.interview.dto.InterviewProgressDto;
import com.careeriq.interview.dto.QuestionDto;
import com.careeriq.interview.entity.BookmarkedQuestion;
import com.careeriq.interview.entity.InterviewQuestion;
import com.careeriq.interview.entity.UserInterviewProgress;
import com.careeriq.interview.repository.BookmarkedQuestionRepository;
import com.careeriq.interview.repository.InterviewQuestionRepository;
import com.careeriq.interview.repository.UserInterviewProgressRepository;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InterviewService {

    private final InterviewQuestionRepository questionRepository;
    private final BookmarkedQuestionRepository bookmarkRepository;
    private final UserInterviewProgressRepository progressRepository;
    private final AuthService authService;

    public InterviewService(InterviewQuestionRepository questionRepository,
                            BookmarkedQuestionRepository bookmarkRepository,
                            UserInterviewProgressRepository progressRepository,
                            AuthService authService) {
        this.questionRepository = questionRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.progressRepository = progressRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<QuestionDto> getQuestions(String category, String difficulty, String query) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Set<Long> bookmarkedIds = getBookmarkedIds(currentUser);
        Set<Long> completedIds = getCompletedIds(currentUser);

        List<InterviewQuestion> questions = questionRepository.searchQuestions(category, difficulty, query);
        return questions.stream()
            .map(q -> QuestionDto.fromEntity(q, bookmarkedIds.contains(q.getId()), completedIds.contains(q.getId())))
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public QuestionDto getQuestionById(Long id) {
        InterviewQuestion question = questionRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Interview question not found with ID: " + id));

        User currentUser = authService.getRequiredCurrentUserEntity();
        boolean isBookmarked = bookmarkRepository.existsByUserIdAndQuestionId(currentUser.getId(), id);
        boolean isCompleted = progressRepository.findByUserIdAndQuestionId(currentUser.getId(), id)
            .map(UserInterviewProgress::isCompleted)
            .orElse(false);

        return QuestionDto.fromEntity(question, isBookmarked, isCompleted);
    }

    @Transactional
    public boolean toggleBookmark(Long questionId) {
        User currentUser = authService.getRequiredCurrentUserEntity();

        InterviewQuestion question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ResourceNotFoundException("Question not found with ID: " + questionId));

        if (bookmarkRepository.existsByUserIdAndQuestionId(currentUser.getId(), questionId)) {
            bookmarkRepository.deleteByUserIdAndQuestionId(currentUser.getId(), questionId);
            return false;
        } else {
            bookmarkRepository.save(new BookmarkedQuestion(currentUser, question));
            return true;
        }
    }

    @Transactional
    public boolean toggleCompletion(Long questionId) {
        User currentUser = authService.getRequiredCurrentUserEntity();

        InterviewQuestion question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ResourceNotFoundException("Question not found with ID: " + questionId));

        Optional<UserInterviewProgress> existing = progressRepository.findByUserIdAndQuestionId(currentUser.getId(), questionId);
        if (existing.isPresent()) {
            UserInterviewProgress p = existing.get();
            p.setCompleted(!p.isCompleted());
            p.setLastReviewedAt(Instant.now());
            progressRepository.save(p);
            return p.isCompleted();
        } else {
            UserInterviewProgress p = new UserInterviewProgress(currentUser, question, true);
            progressRepository.save(p);
            return true;
        }
    }

    @Transactional(readOnly = true)
    public InterviewProgressDto getProgress() {
        long totalQuestions = questionRepository.count();
        User currentUser = authService.getRequiredCurrentUserEntity();

        if (totalQuestions == 0) {
            return new InterviewProgressDto(totalQuestions, 0, 0, 0, Collections.emptyMap());
        }

        long completedCount = progressRepository.countByUserIdAndCompletedTrue(currentUser.getId());
        long bookmarkedCount = bookmarkRepository.findByUserId(currentUser.getId()).size();
        int overallPercentage = (int) Math.round(((double) completedCount / totalQuestions) * 100.0);

        List<Object[]> categoryCounts = progressRepository.countCompletedByCategory(currentUser.getId());
        Map<String, Integer> categoryPercentages = new HashMap<>();
        for (Object[] row : categoryCounts) {
            String cat = (String) row[0];
            Long count = (Long) row[1];
            long totalInCat = questionRepository.findByCategoryOrderByIdAsc(cat).size();
            int pct = totalInCat > 0 ? (int) Math.round(((double) count / totalInCat) * 100.0) : 0;
            categoryPercentages.put(cat, pct);
        }

        return new InterviewProgressDto(
            totalQuestions, completedCount, bookmarkedCount, overallPercentage, categoryPercentages
        );
    }

    @Transactional(readOnly = true)
    public List<QuestionDto> getMockInterviewQuestions(String category, int count) {
        List<InterviewQuestion> pool;
        if (category != null && !category.isBlank() && !category.equalsIgnoreCase("All")) {
            pool = questionRepository.findByCategoryOrderByIdAsc(category);
        } else {
            pool = questionRepository.findAll();
        }

        Collections.shuffle(pool);
        List<InterviewQuestion> selected = pool.stream().limit(Math.max(1, count)).toList();

        User currentUser = authService.getRequiredCurrentUserEntity();
        Set<Long> bookmarkedIds = getBookmarkedIds(currentUser);
        Set<Long> completedIds = getCompletedIds(currentUser);

        return selected.stream()
            .map(q -> QuestionDto.fromEntity(q, bookmarkedIds.contains(q.getId()), completedIds.contains(q.getId())))
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<String> getCategories() {
        return questionRepository.findDistinctCategories();
    }

    private Set<Long> getBookmarkedIds(User user) {
        if (user == null) return Collections.emptySet();
        return bookmarkRepository.findByUserId(user.getId()).stream()
            .map(b -> b.getQuestion().getId())
            .collect(Collectors.toSet());
    }

    private Set<Long> getCompletedIds(User user) {
        if (user == null) return Collections.emptySet();
        return progressRepository.findByUserId(user.getId()).stream()
            .filter(UserInterviewProgress::isCompleted)
            .map(p -> p.getQuestion().getId())
            .collect(Collectors.toSet());
    }
}
