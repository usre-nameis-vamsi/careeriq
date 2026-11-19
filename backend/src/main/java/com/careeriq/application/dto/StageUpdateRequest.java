package com.careeriq.application.dto;

import com.careeriq.application.entity.ApplicationStage;
import jakarta.validation.constraints.NotNull;

public class StageUpdateRequest {

    @NotNull(message = "Stage is required")
    private ApplicationStage stage;

    private String note;

    public StageUpdateRequest() {
    }

    public StageUpdateRequest(ApplicationStage stage, String note) {
        this.stage = stage;
        this.note = note;
    }

    public ApplicationStage getStage() {
        return stage;
    }

    public void setStage(ApplicationStage stage) {
        this.stage = stage;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
