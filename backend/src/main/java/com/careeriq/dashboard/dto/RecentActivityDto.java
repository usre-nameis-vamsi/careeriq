package com.careeriq.dashboard.dto;

import java.time.Instant;

public class RecentActivityDto {

    private String id;
    private String type; // RESUME, APPLICATION, MATCH, SAVED_JOB
    private String title;
    private String description;
    private String route;
    private Instant timestamp;
    private String icon;
    private String referenceId;

    public RecentActivityDto() {
    }

    public RecentActivityDto(String type, String title, String description, String route, Instant timestamp) {
        this.type = type;
        this.title = title;
        this.description = description;
        this.route = route;
        this.timestamp = timestamp;
    }

    public RecentActivityDto(String id, String type, String title, String description, String route, Instant timestamp, String icon, String referenceId) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.description = description;
        this.route = route;
        this.timestamp = timestamp;
        this.icon = icon;
        this.referenceId = referenceId;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRoute() {
        return route;
    }

    public void setRoute(String route) {
        this.route = route;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }
}
