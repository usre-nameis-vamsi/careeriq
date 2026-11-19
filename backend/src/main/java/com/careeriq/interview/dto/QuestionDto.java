package com.careeriq.interview.dto;

import com.careeriq.interview.entity.InterviewQuestion;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class QuestionDto {

    private Long id;
    private String category;
    private String difficulty;
    private String question;
    private String answer;
    private String explanation;
    private String codeSnippet;
    private List<String> keyPoints;
    private boolean isBookmarked;
    private boolean isCompleted;
    private Instant createdAt;

    public QuestionDto() {
    }

    public static QuestionDto fromEntity(InterviewQuestion entity, boolean isBookmarked, boolean isCompleted) {
        QuestionDto dto = new QuestionDto();
        dto.setId(entity.getId());
        dto.setCategory(entity.getCategory());
        dto.setDifficulty(entity.getDifficulty());
        dto.setQuestion(entity.getQuestion());
        dto.setAnswer(entity.getAnswer());
        dto.setExplanation(entity.getExplanation());
        dto.setCodeSnippet(entity.getCodeSnippet());
        dto.setBookmarked(isBookmarked);
        dto.setCompleted(isCompleted);
        dto.setCreatedAt(entity.getCreatedAt());

        if (entity.getKeyPoints() != null && !entity.getKeyPoints().isBlank()) {
            dto.setKeyPoints(Arrays.stream(entity.getKeyPoints().split("\\s*;\\s*"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList()));
        } else {
            dto.setKeyPoints(Collections.emptyList());
        }

        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public String getCodeSnippet() {
        return codeSnippet;
    }

    public void setCodeSnippet(String codeSnippet) {
        this.codeSnippet = codeSnippet;
    }

    public List<String> getKeyPoints() {
        return keyPoints;
    }

    public void setKeyPoints(List<String> keyPoints) {
        this.keyPoints = keyPoints;
    }

    public boolean isBookmarked() {
        return isBookmarked;
    }

    public void setBookmarked(boolean bookmarked) {
        isBookmarked = bookmarked;
    }

    public boolean isCompleted() {
        return isCompleted;
    }

    public void setCompleted(boolean completed) {
        isCompleted = completed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
