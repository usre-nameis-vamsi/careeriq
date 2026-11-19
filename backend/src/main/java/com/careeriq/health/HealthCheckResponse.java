package com.careeriq.health;

import java.time.Instant;

public class HealthCheckResponse {

    private String status;
    private String service;
    private String version;
    private Instant timestamp;
    private String environment;

    public HealthCheckResponse() {
    }

    public HealthCheckResponse(String status, String service, String version, Instant timestamp, String environment) {
        this.status = status;
        this.service = service;
        this.version = version;
        this.timestamp = timestamp;
        this.environment = environment;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getService() {
        return service;
    }

    public void setService(String service) {
        this.service = service;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }
}
