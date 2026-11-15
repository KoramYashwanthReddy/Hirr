package com.hyrrapp.modules.support.audit.platform.dto;

import jakarta.validation.constraints.Min;
import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateDetectionRuleRequest {

    @Min(value = 1, message = "Threshold must be at least 1")
    private Integer threshold;

    @Min(value = 1, message = "Window minutes must be at least 1")
    private Integer windowMinutes;

    private List<String> applicableEvents;

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    private Boolean isEnabled;
}

