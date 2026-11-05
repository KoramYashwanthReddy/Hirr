package com.hyrrapp.notification.featureflag.dto;

import com.hyrrapp.notification.featureflag.FeatureFlagCategory;
import com.hyrrapp.notification.featureflag.FeatureFlagStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureFlagDto {

    private Long id;
    private String flagKey;
    private String name;
    private String description;
    private FeatureFlagCategory category;
    private FeatureFlagStatus status;
    private boolean defaultEnabled;
    private boolean emergencyDisabled;
    private int rolloutPercentage;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiresAt;
    private String updatedBy;
    private String changeReason;
}

