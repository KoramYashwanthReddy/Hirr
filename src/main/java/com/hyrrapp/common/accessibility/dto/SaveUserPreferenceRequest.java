package com.hyrrapp.common.accessibility.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveUserPreferenceRequest {
    @NotBlank(message = "Username is required")
    private String username;

    private Long userId;

    @Builder.Default
    private String contrastMode = "STANDARD"; // STANDARD, HIGH_CONTRAST, INVERTED

    @Builder.Default
    private String reducedMotionOverride = "SYSTEM"; // SYSTEM, ENABLED, DISABLED

    @Builder.Default
    private Integer textScalePercent = 100; // 100, 125, 150, 175, 200

    @Builder.Default
    private String fontPreference = "DEFAULT"; // DEFAULT, OPENDYSLEXIC, HIGH_LEGIBILITY

    @Builder.Default
    private Boolean screenReaderHintsEnabled = true;
}

