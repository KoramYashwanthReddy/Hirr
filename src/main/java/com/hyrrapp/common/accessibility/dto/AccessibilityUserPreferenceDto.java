package com.hyrrapp.common.accessibility.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessibilityUserPreferenceDto {
    private Long id;
    private String preferenceId;
    private Long userId;
    private String username;
    private String contrastMode;
    private String reducedMotionOverride;
    private Integer textScalePercent;
    private String fontPreference;
    private Boolean screenReaderHintsEnabled;
    private Instant updatedAt;
}

