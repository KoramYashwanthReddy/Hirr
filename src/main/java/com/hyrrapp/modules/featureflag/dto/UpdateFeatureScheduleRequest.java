package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFeatureScheduleRequest {

    @Size(max = 150, message = "Schedule name cannot exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    private Instant scheduledTime;

    private String localDateTime;

    private String timezone;

    private Map<String, Object> payload;

    @Min(value = 0, message = "Max retries cannot be negative")
    @Max(value = 10, message = "Max retries cannot exceed 10")
    private Integer maxRetries;

    private ScheduleStatus status;
}
