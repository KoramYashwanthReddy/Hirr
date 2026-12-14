package com.hyrrapp.modules.anomaly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnomalyEvaluationRequest {

    @Builder.Default
    @Size(max = 32)
    private String subjectType = "ACCOUNT";

    @NotBlank(message = "Subject ID is required")
    @Size(max = 128)
    private String subjectId;

    private Long companyId;

    @NotBlank(message = "Activity type is required")
    @Size(max = 64)
    private String activityType;

    @Size(max = 64)
    private String rawIp;

    @Size(max = 512)
    private String userAgent;

    @Size(max = 128)
    private String rawClientId;

    @Size(max = 128)
    private String sessionId;

    @Size(max = 128)
    private String correlationId;
}

