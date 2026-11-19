package com.careeriq.user;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "user_preferences")
public class UserPreferences {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "theme", nullable = false)
    private String theme = "DARK";

    @Column(name = "accent_color")
    private String accentColor = "PURPLE";

    @Column(name = "font_size")
    private String fontSize = "MEDIUM";

    @Column(name = "sidebar_collapsed")
    private Boolean sidebarCollapsed = false;

    @Column(name = "reduced_motion")
    private Boolean reducedMotion = false;

    @Column(name = "high_contrast")
    private Boolean highContrast = false;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public UserPreferences() {
    }

    public UserPreferences(User user) {
        this.user = user;
        this.theme = "DARK";
        this.accentColor = "PURPLE";
        this.fontSize = "MEDIUM";
        this.sidebarCollapsed = false;
        this.reducedMotion = false;
        this.highContrast = false;
    }

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme != null ? theme.toUpperCase() : "DARK";
    }

    public String getAccentColor() {
        return accentColor;
    }

    public void setAccentColor(String accentColor) {
        this.accentColor = accentColor;
    }

    public String getFontSize() {
        return fontSize;
    }

    public void setFontSize(String fontSize) {
        this.fontSize = fontSize;
    }

    public Boolean getSidebarCollapsed() {
        return sidebarCollapsed != null && sidebarCollapsed;
    }

    public void setSidebarCollapsed(Boolean sidebarCollapsed) {
        this.sidebarCollapsed = sidebarCollapsed;
    }

    public Boolean getReducedMotion() {
        return reducedMotion != null && reducedMotion;
    }

    public void setReducedMotion(Boolean reducedMotion) {
        this.reducedMotion = reducedMotion;
    }

    public Boolean getHighContrast() {
        return highContrast != null && highContrast;
    }

    public void setHighContrast(Boolean highContrast) {
        this.highContrast = highContrast;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
