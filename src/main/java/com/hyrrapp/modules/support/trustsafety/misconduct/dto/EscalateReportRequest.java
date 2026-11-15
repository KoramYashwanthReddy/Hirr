package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscalateReportRequest {

    @NotBlank(message = "Escalation reason is required")
    private String escalationReason;

    private String targetTeam;
}

