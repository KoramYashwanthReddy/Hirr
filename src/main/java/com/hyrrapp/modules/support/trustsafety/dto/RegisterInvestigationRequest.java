package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterInvestigationRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Category is required")
    private String category;

    @NotBlank(message = "Initial summary is required")
    private String initialSummary;

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    private String priority; // LOW, MEDIUM, HIGH, URGENT

    private String confidentialityLevel; // STANDARD_INTERNAL, CONFIDENTIAL, HIGHLY_RESTRICTED

    private String reportingSource; // INTERNAL_DETECTION, USER_REPORT, RECRUITER_REPORT, AUTOMATED_ALERT, EXTERNAL_REPORT

    private String assignedInvestigatorId;

    private String assignedInvestigatorName;

    private String assignedTeamId;

    private String assignedTeamName;

    private LocalDateTime dueDate;

    private List<AddRelatedEntityRequest> initialRelatedEntities;
}

