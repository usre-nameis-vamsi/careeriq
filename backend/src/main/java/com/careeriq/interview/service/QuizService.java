package com.careeriq.interview.service;

import com.careeriq.interview.dto.*;
import com.careeriq.interview.entity.QuizAttempt;
import com.careeriq.interview.entity.QuizAttemptAnswer;
import com.careeriq.interview.entity.UserSubsectionProgress;
import com.careeriq.interview.repository.QuizAttemptAnswerRepository;
import com.careeriq.interview.repository.QuizAttemptRepository;
import com.careeriq.interview.repository.UserSubsectionProgressRepository;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class QuizService {

    public static final int MAX_ATTEMPTS = 4; // 1 initial + 3 reattempts
    public static final int PASS_THRESHOLD_PCT = 60;

    private final InterviewCurriculumService curriculumService;
    private final QuizAttemptRepository attemptRepository;
    private final QuizAttemptAnswerRepository answerRepository;
    private final UserSubsectionProgressRepository progressRepository;

    public QuizService(InterviewCurriculumService curriculumService,
                       QuizAttemptRepository attemptRepository,
                       QuizAttemptAnswerRepository answerRepository,
                       UserSubsectionProgressRepository progressRepository) {
        this.curriculumService = curriculumService;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.progressRepository = progressRepository;
    }

    @Transactional(readOnly = true)
    public LearningContentDto getLearningContent(User user, String category, String subsectionId, String difficulty) {
        InterviewCurriculumService.SubsectionDef def = curriculumService.getSubsection(subsectionId);
        if (def == null) {
            throw new ResourceNotFoundException("Subsection not found: " + subsectionId);
        }

        boolean learningCompleted = false;
        boolean quizCompleted = false;
        int bestScore = 0;
        int attemptsCount = 0;

        if (user != null) {
            Optional<UserSubsectionProgress> opt = progressRepository.findByUserIdAndCategoryAndSubsectionId(
                    user.getId(), def.category(), def.id());
            if (opt.isPresent()) {
                UserSubsectionProgress p = opt.get();
                learningCompleted = p.getLearningCompleted();
                quizCompleted = p.getQuizCompleted();
                bestScore = p.getBestQuizScore();
                attemptsCount = p.getAttemptsCount();
            }
        }

        int remainingAttempts = Math.max(0, MAX_ATTEMPTS - attemptsCount);
        return curriculumService.buildLearningContent(def, difficulty, learningCompleted, quizCompleted, bestScore, attemptsCount, remainingAttempts);
    }

    @Transactional
    public boolean markLearningCompleted(User user, String subsectionId) {
        InterviewCurriculumService.SubsectionDef def = curriculumService.getSubsection(subsectionId);
        if (def == null) {
            throw new ResourceNotFoundException("Subsection not found: " + subsectionId);
        }

        UserSubsectionProgress progress = progressRepository.findByUserIdAndCategoryAndSubsectionId(
                user.getId(), def.category(), def.id())
                .orElseGet(() -> new UserSubsectionProgress(user, def.category(), def.id(), def.title(), def.difficulty()));

        progress.setLearningCompleted(true);
        progress.setDifficulty(def.difficulty());
        progressRepository.save(progress);
        return true;
    }

    @Transactional
    public StartQuizResponseDto startQuiz(User user, StartQuizRequest request) {
        InterviewCurriculumService.SubsectionDef def = curriculumService.getSubsection(request.subsectionId());
        if (def == null) {
            throw new ResourceNotFoundException("Subsection not found: " + request.subsectionId());
        }

        String category = def.category();
        String difficulty = (request.difficulty() != null && !request.difficulty().isBlank()) ? request.difficulty() : "Mid";

        long existingAttempts = attemptRepository.countByUserIdAndCategoryAndSubsectionId(user.getId(), category, def.id());
        if (existingAttempts >= MAX_ATTEMPTS) {
            throw new IllegalStateException("Maximum of " + MAX_ATTEMPTS + " attempts (1 initial + 3 reattempts) reached for this subsection.");
        }

        int attemptNumber = (int) existingAttempts + 1;
        List<InterviewCurriculumService.CuratedQuestion> curated = curriculumService.getCuratedQuizQuestions(def, difficulty);

        QuizAttempt attempt = new QuizAttempt(
                user,
                category,
                def.id(),
                def.title(),
                difficulty,
                attemptNumber,
                curated.size()
        );

        for (int i = 0; i < curated.size(); i++) {
            InterviewCurriculumService.CuratedQuestion cq = curated.get(i);
            QuizAttemptAnswer answer = new QuizAttemptAnswer(
                    attempt,
                    i + 1,
                    cq.questionText(),
                    cq.optionA(),
                    cq.optionB(),
                    cq.optionC(),
                    cq.optionD(),
                    cq.correctOption(),
                    cq.explanation()
            );
            attempt.addAnswer(answer);
        }

        attempt = attemptRepository.save(attempt);

        List<QuizQuestionDto> questionDtos = attempt.getAnswers().stream()
                .map(a -> new QuizQuestionDto(
                        a.getQuestionIndex(),
                        a.getQuestionText(),
                        a.getOptionA(),
                        a.getOptionB(),
                        a.getOptionC(),
                        a.getOptionD(),
                        a.getSelectedOption()
                ))
                .sorted(Comparator.comparingInt(QuizQuestionDto::index))
                .collect(Collectors.toList());

        int timeLimitSeconds = curated.size() * 90; // 90 seconds per question (15 minutes for 10 questions)
        int remainingAttempts = MAX_ATTEMPTS - attemptNumber;

        return new StartQuizResponseDto(
                attempt.getId(),
                category,
                def.id(),
                def.title(),
                difficulty,
                attemptNumber,
                curated.size(),
                timeLimitSeconds,
                remainingAttempts,
                questionDtos
        );
    }

    @Transactional
    public Map<String, Object> saveAnswer(User user, Long attemptId, SubmitAnswerRequest request) {
        QuizAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quiz attempt not found: " + attemptId));

        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            throw new IllegalStateException("Cannot update answers on a completed or timed-out quiz attempt.");
        }

        int qIndex = request.questionIndex();
        Optional<QuizAttemptAnswer> answerOpt = answerRepository.findByAttemptIdAndQuestionIndex(attempt.getId(), qIndex);
        if (answerOpt.isEmpty() && qIndex >= 0) {
            answerOpt = answerRepository.findByAttemptIdAndQuestionIndex(attempt.getId(), qIndex + 1);
        }

        QuizAttemptAnswer answer = answerOpt
                .orElseThrow(() -> new ResourceNotFoundException("Question index not found: " + request.questionIndex()));

        answer.selectAnswer(request.selectedOption());
        answerRepository.save(answer);

        return Map.of("saved", true, "questionIndex", request.questionIndex(), "selectedOption", request.selectedOption().toUpperCase());
    }

    @Transactional
    public QuizResultDto submitQuiz(User user, Long attemptId, SubmitQuizRequest request) {
        QuizAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quiz attempt not found: " + attemptId));

        if ("COMPLETED".equals(attempt.getStatus())) {
            return buildQuizResultDto(attempt);
        }

        List<QuizAttemptAnswer> answers = answerRepository.findByAttemptIdOrderByQuestionIndexAsc(attempt.getId());

        int correctCount = 0;
        for (QuizAttemptAnswer a : answers) {
            if (a.getSelectedOption() != null && a.getSelectedOption().equalsIgnoreCase(a.getCorrectOption())) {
                a.setIsCorrect(true);
                correctCount++;
            } else {
                a.setIsCorrect(false);
            }
        }
        answerRepository.saveAll(answers);

        int total = answers.isEmpty() ? attempt.getTotalQuestions() : answers.size();
        int scorePct = total > 0 ? (correctCount * 100) / total : 0;
        boolean passed = scorePct >= PASS_THRESHOLD_PCT;

        OffsetDateTime now = OffsetDateTime.now();
        int timeSpent = (request != null && request.timeSpentSeconds() != null && request.timeSpentSeconds() > 0)
                ? request.timeSpentSeconds()
                : (int) Math.max(1, Duration.between(attempt.getStartedAt(), now).toSeconds());

        attempt.setCorrectAnswers(correctCount);
        attempt.setScorePercentage(scorePct);
        attempt.setPassed(passed);
        attempt.setTimeSpentSeconds(timeSpent);
        attempt.setStatus("COMPLETED");
        attempt.setSubmittedAt(now);

        final String category = attempt.getCategory();
        final String subsectionId = attempt.getSubsectionId();
        final String subsectionTitle = attempt.getSubsectionTitle();

        QuizAttempt savedAttempt = attemptRepository.save(attempt);

        // Update Subsection Progress
        UserSubsectionProgress progress = progressRepository.findByUserIdAndCategoryAndSubsectionId(
                user.getId(), category, subsectionId)
                .orElseGet(() -> new UserSubsectionProgress(user, category, subsectionId, subsectionTitle, attempt.getDifficulty()));

        progress.setQuizCompleted(true);
        progress.setDifficulty(attempt.getDifficulty());
        progress.setAttemptsCount(progress.getAttemptsCount() + 1);
        progress.setBestQuizScore(Math.max(progress.getBestQuizScore(), scorePct));
        progressRepository.save(progress);

        return buildQuizResultDto(savedAttempt);
    }

    @Transactional(readOnly = true)
    public QuizResultDto getQuizResult(User user, Long attemptId) {
        QuizAttempt attempt = attemptRepository.findByIdAndUserId(attemptId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quiz attempt not found: " + attemptId));
        return buildQuizResultDto(attempt);
    }

    @Transactional(readOnly = true)
    public List<QuizResultDto> getQuizHistory(User user) {
        List<QuizAttempt> attempts = attemptRepository.findByUserIdOrderByStartedAtDesc(user.getId());
        return attempts.stream()
                .filter(a -> "COMPLETED".equals(a.getStatus()))
                .map(this::buildQuizResultDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CurriculumProgressSummaryDto getCurriculumProgress(User user) {
        return getCurriculumProgress(user, null);
    }

    @Transactional(readOnly = true)
    public CurriculumProgressSummaryDto getCurriculumProgress(User user, String difficulty) {
        List<String> categories = curriculumService.getCategories();
        boolean hasDiff = difficulty != null && !difficulty.isBlank() && !"all".equalsIgnoreCase(difficulty);

        int totalSubsections = hasDiff
                ? curriculumService.getTotalSubsectionsCount(difficulty)
                : curriculumService.getTotalSubsectionsCount();

        List<UserSubsectionProgress> userProgresses = Collections.emptyList();
        if (user != null) {
            userProgresses = hasDiff
                    ? progressRepository.findByUserIdAndDifficulty(user.getId(), difficulty)
                    : progressRepository.findByUserId(user.getId());
        }

        Map<String, UserSubsectionProgress> progressMap = userProgresses.stream()
                .collect(Collectors.toMap(p -> p.getCategory() + "::" + p.getSubsectionId(), p -> p, (a, b) -> a));

        int completedSubsections = 0;
        Map<String, CategoryProgressDto> categoryMap = new LinkedHashMap<>();

        for (String cat : categories) {
            List<InterviewCurriculumService.SubsectionDef> defs = hasDiff
                    ? curriculumService.getSubsectionsForCategoryAndDifficulty(cat, difficulty)
                    : curriculumService.getAllSubsectionsForCategory(cat);

            int catTotal = defs.size();
            int catCompleted = 0;
            int bestCatScore = 0;
            long catAttempts = 0;

            for (InterviewCurriculumService.SubsectionDef def : defs) {
                UserSubsectionProgress p = progressMap.get(cat + "::" + def.id());
                if (p != null) {
                    if (p.isFullyCompleted()) {
                        catCompleted++;
                        completedSubsections++;
                    }
                    if (p.getBestQuizScore() > bestCatScore) {
                        bestCatScore = p.getBestQuizScore();
                    }
                    catAttempts += p.getAttemptsCount();
                }
            }

            int catPct = catTotal > 0 ? (catCompleted * 100) / catTotal : 0;
            categoryMap.put(cat, new CategoryProgressDto(cat, catTotal, catCompleted, catPct, catAttempts, bestCatScore));
        }

        int overallPct = totalSubsections > 0 ? (completedSubsections * 100) / totalSubsections : 0;
        long totalQuizzes = (user != null) ? attemptRepository.countByUserId(user.getId()) : 0;
        Double avgScoreDouble = (user != null) ? attemptRepository.getAverageScoreForUser(user.getId()) : null;
        int avgScore = avgScoreDouble != null ? avgScoreDouble.intValue() : 0;
        Integer bestScore = (user != null) ? attemptRepository.getBestScoreForUser(user.getId()) : null;

        return new CurriculumProgressSummaryDto(
                overallPct,
                totalSubsections,
                completedSubsections,
                totalQuizzes,
                avgScore,
                bestScore != null ? bestScore : 0,
                categoryMap
        );
    }

    private QuizResultDto buildQuizResultDto(QuizAttempt attempt) {
        List<QuizAttemptAnswer> answers = answerRepository.findByAttemptIdOrderByQuestionIndexAsc(attempt.getId());

        List<QuizQuestionResultDto> questionResults = answers.stream()
                .map(a -> new QuizQuestionResultDto(
                        a.getQuestionIndex(),
                        a.getQuestionText(),
                        a.getOptionA(),
                        a.getOptionB(),
                        a.getOptionC(),
                        a.getOptionD(),
                        a.getSelectedOption(),
                        a.getCorrectOption(),
                        a.getIsCorrect(),
                        a.getExplanation()
                ))
                .sorted(Comparator.comparingInt(QuizQuestionResultDto::index))
                .collect(Collectors.toList());

        Optional<UserSubsectionProgress> progress = progressRepository.findByUserIdAndCategoryAndSubsectionId(
                attempt.getUser().getId(), attempt.getCategory(), attempt.getSubsectionId());

        int remainingAttempts = Math.max(0, MAX_ATTEMPTS - attempt.getAttemptNumber());
        int bestScore = progress.map(UserSubsectionProgress::getBestQuizScore).orElse(attempt.getScorePercentage());
        boolean fullyCompleted = progress.map(UserSubsectionProgress::isFullyCompleted).orElse(false);

        return new QuizResultDto(
                attempt.getId(),
                attempt.getCategory(),
                attempt.getSubsectionId(),
                attempt.getSubsectionTitle(),
                attempt.getDifficulty(),
                attempt.getAttemptNumber(),
                attempt.getTotalQuestions(),
                attempt.getCorrectAnswers(),
                attempt.getScorePercentage(),
                attempt.getPassed(),
                attempt.getTimeSpentSeconds(),
                attempt.getStatus(),
                attempt.getStartedAt(),
                attempt.getSubmittedAt(),
                remainingAttempts,
                bestScore,
                fullyCompleted,
                questionResults
        );
    }
}
