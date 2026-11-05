package com.hyrrapp.notification.featureflag.dto;

import com.hyrrapp.notification.featureflag.FeatureFlagStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class UpdateFeatureFlagRequest {

    @Size(max = 200, message = "Name must not exceed 200 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private FeatureFlagStatus status;

    private Boolean defaultEnabled;

    @Min(0)
    @Max(100)
    private Integer rolloutPercentage;

    private LocalDateTime expiresAt;

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}

