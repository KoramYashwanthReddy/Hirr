package com.hyrrapp.modules.anomaly.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnomalyEvaluationRequest {

    @Builder.Default
    private String subjectType = "ACCOUNT";

    @NotBlank(message = "Subject ID is required")
    private String subjectId;

    private Long companyId;

    @NotBlank(message = "Activity type is required")
    private String activityType;

    private String rawIp;

    private String userAgent;

    private String rawClientId;

    private String sessionId;

    private String correlationId;
}

