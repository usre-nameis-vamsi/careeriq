package com.careeriq.security.dto;

public record UserPreferencesDto(
        String theme,
        String accentColor,
        String fontSize,
        boolean sidebarCollapsed,
        boolean reducedMotion,
        boolean highContrast
) {}
