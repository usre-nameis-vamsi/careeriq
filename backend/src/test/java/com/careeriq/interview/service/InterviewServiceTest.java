package com.careeriq.interview.service;

import com.careeriq.interview.dto.InterviewProgressDto;
import com.careeriq.interview.dto.QuestionDto;
import com.careeriq.interview.entity.InterviewQuestion;
import com.careeriq.interview.repository.BookmarkedQuestionRepository;
import com.careeriq.interview.repository.InterviewQuestionRepository;
import com.careeriq.interview.repository.UserInterviewProgressRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InterviewServiceTest {

    @Mock
    private InterviewQuestionRepository questionRepository;

    @Mock
    private BookmarkedQuestionRepository bookmarkRepository;

    @Mock
    private UserInterviewProgressRepository progressRepository;

    @Mock
    private AuthService authService;

    @InjectMocks
    private InterviewService interviewService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User("test@careeriq.com", "Test User", null, "password", "USER");
        sampleUser.setId(1L);
    }

    @Test
    @DisplayName("Should retrieve questions with active filters")
    void testGetQuestions() {
        InterviewQuestion q = new InterviewQuestion(
            "Java 21", "Intermediate", "What are Virtual Threads?", "Lightweight threads.", "JVM managed.", "code", "Key point 1"
        );
        q.setId(1L);

        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(questionRepository.searchQuestions(any(), any(), any())).thenReturn(List.of(q));

        List<QuestionDto> questions = interviewService.getQuestions("Java 21", "Intermediate", "");

        assertNotNull(questions);
        assertEquals(1, questions.size());
        assertEquals("What are Virtual Threads?", questions.get(0).getQuestion());
    }

    @Test
    @DisplayName("Should return valid progress metrics")
    void testGetProgress() {
        when(questionRepository.count()).thenReturn(10L);
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(progressRepository.countByUserIdAndCompletedTrue(1L)).thenReturn(0L);
        when(bookmarkRepository.findByUserId(1L)).thenReturn(List.of());
        when(progressRepository.countCompletedByCategory(1L)).thenReturn(List.of());

        InterviewProgressDto progress = interviewService.getProgress();

        assertNotNull(progress);
        assertEquals(10L, progress.getTotalQuestions());
        assertEquals(0L, progress.getCompletedQuestions());
    }
}
