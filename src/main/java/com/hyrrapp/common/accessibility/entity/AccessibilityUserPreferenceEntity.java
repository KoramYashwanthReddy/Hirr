package com.hyrrapp.common.accessibility.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_accessibility_user_preferences")
public class AccessibilityUserPreferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "preference_id", nullable = false, unique = true, length = 64)
    private String preferenceId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "username", nullable = false, unique = true, length = 128)
    private String username;

    @Column(name = "contrast_mode", nullable = false, length = 32)
    @Builder.Default
    private String contrastMode = "STANDARD"; // STANDARD, HIGH_CONTRAST, INVERTED

    @Column(name = "reduced_motion_override", nullable = false, length = 32)
    @Builder.Default
    private String reducedMotionOverride = "SYSTEM"; // SYSTEM, ENABLED, DISABLED

    @Column(name = "text_scale_percent", nullable = false)
    @Builder.Default
    private Integer textScalePercent = 100; // 100, 125, 150, 175, 200

    @Column(name = "font_preference", nullable = false, length = 32)
    @Builder.Default
    private String fontPreference = "DEFAULT"; // DEFAULT, OPENDYSLEXIC, HIGH_LEGIBILITY

    @Column(name = "screen_reader_hints_enabled", nullable = false)
    @Builder.Default
    private Boolean screenReaderHintsEnabled = true;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

