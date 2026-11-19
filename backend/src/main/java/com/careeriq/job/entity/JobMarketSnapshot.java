package com.careeriq.job.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "job_market_snapshots")
public class JobMarketSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_name", nullable = false)
    private String providerName;

    @Column(name = "sample_size", nullable = false)
    private Integer sampleSize = 0;

    @Column(name = "collection_period")
    private String collectionPeriod;

    @Column(name = "top_languages_json", columnDefinition = "TEXT")
    private String topLanguagesJson;

    @Column(name = "top_frameworks_json", columnDefinition = "TEXT")
    private String topFrameworksJson;

    @Column(name = "top_databases_json", columnDefinition = "TEXT")
    private String topDatabasesJson;

    @Column(name = "top_cloud_tools_json", columnDefinition = "TEXT")
    private String topCloudToolsJson;

    @Column(name = "top_ai_ml_tools_json", columnDefinition = "TEXT")
    private String topAiMlToolsJson;

    @Column(name = "remote_percentage")
    private BigDecimal remotePercentage;

    @CreationTimestamp
    @Column(name = "last_refreshed_at", nullable = false)
    private Instant lastRefreshedAt;

    public JobMarketSnapshot() {
    }

    public JobMarketSnapshot(String providerName, Integer sampleSize, String collectionPeriod,
                             String topLanguagesJson, String topFrameworksJson, String topDatabasesJson,
                             String topCloudToolsJson, String topAiMlToolsJson, BigDecimal remotePercentage) {
        this.providerName = providerName;
        this.sampleSize = sampleSize;
        this.collectionPeriod = collectionPeriod;
        this.topLanguagesJson = topLanguagesJson;
        this.topFrameworksJson = topFrameworksJson;
        this.topDatabasesJson = topDatabasesJson;
        this.topCloudToolsJson = topCloudToolsJson;
        this.topAiMlToolsJson = topAiMlToolsJson;
        this.remotePercentage = remotePercentage;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public Integer getSampleSize() {
        return sampleSize;
    }

    public void setSampleSize(Integer sampleSize) {
        this.sampleSize = sampleSize;
    }

    public String getCollectionPeriod() {
        return collectionPeriod;
    }

    public void setCollectionPeriod(String collectionPeriod) {
        this.collectionPeriod = collectionPeriod;
    }

    public String getTopLanguagesJson() {
        return topLanguagesJson;
    }

    public void setTopLanguagesJson(String topLanguagesJson) {
        this.topLanguagesJson = topLanguagesJson;
    }

    public String getTopFrameworksJson() {
        return topFrameworksJson;
    }

    public void setTopFrameworksJson(String topFrameworksJson) {
        this.topFrameworksJson = topFrameworksJson;
    }

    public String getTopDatabasesJson() {
        return topDatabasesJson;
    }

    public void setTopDatabasesJson(String topDatabasesJson) {
        this.topDatabasesJson = topDatabasesJson;
    }

    public String getTopCloudToolsJson() {
        return topCloudToolsJson;
    }

    public void setTopCloudToolsJson(String topCloudToolsJson) {
        this.topCloudToolsJson = topCloudToolsJson;
    }

    public String getTopAiMlToolsJson() {
        return topAiMlToolsJson;
    }

    public void setTopAiMlToolsJson(String topAiMlToolsJson) {
        this.topAiMlToolsJson = topAiMlToolsJson;
    }

    public BigDecimal getRemotePercentage() {
        return remotePercentage;
    }

    public void setRemotePercentage(BigDecimal remotePercentage) {
        this.remotePercentage = remotePercentage;
    }

    public Instant getLastRefreshedAt() {
        return lastRefreshedAt;
    }

    public void setLastRefreshedAt(Instant lastRefreshedAt) {
        this.lastRefreshedAt = lastRefreshedAt;
    }
}
