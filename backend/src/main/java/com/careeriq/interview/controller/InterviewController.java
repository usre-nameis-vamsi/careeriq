package com.careeriq.interview.controller;

import com.careeriq.interview.dto.*;
import com.careeriq.interview.service.InterviewCurriculumService;
import com.careeriq.interview.service.InterviewService;
import com.careeriq.interview.service.QuizService;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/interview")
public class InterviewController {

    private final InterviewService interviewService;
    private final InterviewCurriculumService curriculumService;
    private final QuizService quizService;
    private final AuthService authService;

    public InterviewController(InterviewService interviewService,
                               InterviewCurriculumService curriculumService,
                               QuizService quizService,
                               AuthService authService) {
        this.interviewService = interviewService;
        this.curriculumService = curriculumService;
        this.quizService = quizService;
        this.authService = authService;
    }

    // =========================================================================
    // 1. CURRICULUM, SUBSECTIONS & LEARNING
    // =========================================================================

    @GetMapping("/curriculum/categories")
    public ResponseEntity<List<String>> getCurriculumCategories() {
        return ResponseEntity.ok(curriculumService.getCategories());
    }

    @GetMapping("/curriculum/{category}/subsections")
    public ResponseEntity<List<SubsectionOverviewDto>> getCategorySubsections(
            @PathVariable String category,
            @RequestParam(required = false, defaultValue = "Mid") String difficulty) {
        User currentUser = authService.getCurrentUserEntity();
        List<InterviewCurriculumService.SubsectionDef> defs = curriculumService.getSubsectionsForCategoryAndDifficulty(category, difficulty);

        List<SubsectionOverviewDto> overviews = defs.stream().map(d -> {
            LearningContentDto content = quizService.getLearningContent(currentUser, category, d.id(), d.difficulty());
            boolean fully = content.learningCompleted() && content.quizCompleted();
            return new SubsectionOverviewDto(
                    d.id(),
                    d.title(),
                    d.category(),
                    d.orderIndex(),
                    content.learningCompleted(),
                    content.quizCompleted(),
                    fully,
                    content.bestQuizScore(),
                    content.attemptsCount()
            );
        }).toList();

        return ResponseEntity.ok(overviews);
    }

    @GetMapping("/subsections/{subsectionId}")
    public ResponseEntity<LearningContentDto> getSubsectionLearningContent(
            @PathVariable String subsectionId,
            @RequestParam(required = false, defaultValue = "Mid") String difficulty) {
        User currentUser = authService.getCurrentUserEntity();
        LearningContentDto content = quizService.getLearningContent(currentUser, null, subsectionId, difficulty);
        return ResponseEntity.ok(content);
    }

    @PostMapping("/subsections/{subsectionId}/complete-learning")
    public ResponseEntity<Map<String, Object>> markLearningCompleted(@PathVariable String subsectionId) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        boolean completed = quizService.markLearningCompleted(currentUser, subsectionId);
        return ResponseEntity.ok(Map.of("completed", completed, "subsectionId", subsectionId));
    }

    // =========================================================================
    // 2. QUIZZES, ATTEMPTS & RESULTS
    // =========================================================================

    @PostMapping("/quizzes/start")
    public ResponseEntity<StartQuizResponseDto> startQuiz(@Valid @RequestBody StartQuizRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        StartQuizResponseDto response = quizService.startQuiz(currentUser, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/attempts/{attemptId}/answers")
    public ResponseEntity<Map<String, Object>> saveAnswer(
            @PathVariable Long attemptId,
            @Valid @RequestBody SubmitAnswerRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Map<String, Object> result = quizService.saveAnswer(currentUser, attemptId, request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public ResponseEntity<QuizResultDto> submitQuiz(
            @PathVariable Long attemptId,
            @RequestBody(required = false) SubmitQuizRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        QuizResultDto result = quizService.submitQuiz(currentUser, attemptId, request);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/attempts/{attemptId}/results")
    public ResponseEntity<QuizResultDto> getQuizResult(@PathVariable Long attemptId) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        QuizResultDto result = quizService.getQuizResult(currentUser, attemptId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/attempts/history")
    public ResponseEntity<List<QuizResultDto>> getQuizHistory() {
        User currentUser = authService.getRequiredCurrentUserEntity();
        List<QuizResultDto> history = quizService.getQuizHistory(currentUser);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/curriculum/progress")
    public ResponseEntity<CurriculumProgressSummaryDto> getCurriculumProgress(@RequestParam(required = false) String difficulty) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        CurriculumProgressSummaryDto progress = quizService.getCurriculumProgress(currentUser, difficulty);
        return ResponseEntity.ok(progress);
    }

    // =========================================================================
    // 3. LEGACY QUESTION BANK ENDPOINTS (PRESERVED FOR BACKWARD COMPATIBILITY)
    // =========================================================================

    @GetMapping("/questions")
    public ResponseEntity<List<QuestionDto>> getQuestions(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String query) {
        List<QuestionDto> questions = interviewService.getQuestions(category, difficulty, query);
        return ResponseEntity.ok(questions);
    }

    @GetMapping("/questions/{id}")
    public ResponseEntity<QuestionDto> getQuestionById(@PathVariable Long id) {
        QuestionDto question = interviewService.getQuestionById(id);
        return ResponseEntity.ok(question);
    }

    @PostMapping("/questions/{id}/toggle-bookmark")
    public ResponseEntity<Map<String, Object>> toggleBookmark(@PathVariable Long id) {
        boolean bookmarked = interviewService.toggleBookmark(id);
        return ResponseEntity.ok(Map.of("bookmarked", bookmarked));
    }

    @PostMapping("/questions/{id}/toggle-complete")
    public ResponseEntity<Map<String, Object>> toggleComplete(@PathVariable Long id) {
        boolean completed = interviewService.toggleCompletion(id);
        return ResponseEntity.ok(Map.of("completed", completed));
    }

    @GetMapping("/progress")
    public ResponseEntity<InterviewProgressDto> getProgress() {
        InterviewProgressDto progress = interviewService.getProgress();
        return ResponseEntity.ok(progress);
    }

    @GetMapping("/mock-session")
    public ResponseEntity<List<QuestionDto>> getMockInterviewSession(
            @RequestParam(required = false, defaultValue = "All") String category,
            @RequestParam(required = false, defaultValue = "5") int count) {
        List<QuestionDto> questions = interviewService.getMockInterviewQuestions(category, count);
        return ResponseEntity.ok(questions);
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> getCategories() {
        List<String> categories = interviewService.getCategories();
        return ResponseEntity.ok(categories);
    }
}
