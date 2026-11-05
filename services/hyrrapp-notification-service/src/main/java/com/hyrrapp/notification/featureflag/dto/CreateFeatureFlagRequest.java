package com.hyrrapp.notification.featureflag.dto;

import com.hyrrapp.notification.featureflag.FeatureFlagCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFeatureFlagRequest {

    @NotBlank(message = "Flag key is required")
    @Size(max = 120, message = "Flag key must not exceed 120 characters")
    @Pattern(regexp = "^[a-z0-9]+(\\.[a-z0-9_-]+)+$", message = "Flag key must be lowercase dot-separated notation (e.g. 'notification.channel.webhook')")
    private String flagKey;

    @NotBlank(message = "Flag name is required")
    @Size(max = 200, message = "Name must not exceed 200 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Category is required")
    private FeatureFlagCategory category;

    @Builder.Default
    private boolean defaultEnabled = false;

    @Min(value = 0, message = "Rollout percentage must be at least 0")
    @Max(value = 100, message = "Rollout percentage cannot exceed 100")
    @Builder.Default
    private int rolloutPercentage = 0;

    private LocalDateTime expiresAt;

    @Size(max = 500, message = "Change reason must not exceed 500 characters")
    private String reason;
}

