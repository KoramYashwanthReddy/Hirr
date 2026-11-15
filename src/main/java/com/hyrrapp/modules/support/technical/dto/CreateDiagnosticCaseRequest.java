package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDiagnosticCaseRequest {

    private String ticketReference;

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    private String companyId;

    private String category; // SYSTEM_ERROR, DATA_INTEGRITY, INTEGRATION_FAILURE, PERFORMANCE_DEGRADATION, ACCESS_SECURITY, OTHER

    private String severity; // CRITICAL, HIGH, MEDIUM, LOW

    private String priority; // P1, P2, P3, P4

    private String assignedEngineerId;

    private String assignedEngineerName;

    private String owningTeamId;

    private String owningTeamName;

    private String environment; // PRODUCTION, STAGING, DEVELOPMENT, SANDBOX

    private String affectedFeature;

    private String reproductionStatus; // NOT_ATTEMPTED, REPRODUCED, INTERMITTENT, UNABLE_TO_REPRODUCE, NOT_REPRODUCIBLE

    private LocalDateTime dueAt;
}

