package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.ScheduleOperationType;
import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFeatureScheduleRequest {

    @NotBlank(message = "Schedule name is required")
    @Size(max = 150, message = "Schedule name cannot exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    @NotNull(message = "Operation type is required")
    private ScheduleOperationType operationType;

    @NotNull(message = "Target feature flag ID is required")
    private Long featureFlagId;

    private Long environmentId;

    private Long rolloutId;

    private Instant scheduledTime;

    private String localDateTime;

    @NotBlank(message = "Timezone is required")
    private String timezone;

    private Map<String, Object> payload;

    @Min(value = 0, message = "Max retries cannot be negative")
    @Max(value = 10, message = "Max retries cannot exceed 10")
    @Builder.Default
    private Integer maxRetries = 3;

    private ScheduleStatus initialStatus;
}
