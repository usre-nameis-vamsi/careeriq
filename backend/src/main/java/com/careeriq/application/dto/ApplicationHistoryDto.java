package com.careeriq.application.dto;

import com.careeriq.application.entity.ApplicationHistory;
import java.time.Instant;

public class ApplicationHistoryDto {

    private Long id;
    private String fromStage;
    private String toStage;
    private String note;
    private Instant createdAt;

    public ApplicationHistoryDto() {
    }

    public static ApplicationHistoryDto fromEntity(ApplicationHistory history) {
        ApplicationHistoryDto dto = new ApplicationHistoryDto();
        dto.setId(history.getId());
        dto.setFromStage(history.getFromStage());
        dto.setToStage(history.getToStage());
        dto.setNote(history.getNote());
        dto.setCreatedAt(history.getCreatedAt());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFromStage() {
        return fromStage;
    }

    public void setFromStage(String fromStage) {
        this.fromStage = fromStage;
    }

    public String getToStage() {
        return toStage;
    }

    public void setToStage(String toStage) {
        this.toStage = toStage;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
