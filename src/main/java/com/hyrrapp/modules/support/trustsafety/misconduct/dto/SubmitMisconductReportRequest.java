package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitMisconductReportRequest {

    @NotBlank(message = "Report type is required")
    private String reportType; // HARASSMENT, ABUSE, IMPERSONATION, MISCONDUCT, OTHER_POLICY_CONCERN

    @NotBlank(message = "Report category is required")
    private String reportCategory;

    @NotBlank(message = "Target type is required")
    private String targetType; // USER, RECRUITER, COMPANY, JOB_POSTING, COMMUNICATION_MESSAGE, OTHER

    @NotNull(message = "Target ID is required")
    private Long targetId;

    private String targetName;

    @NotBlank(message = "Description is required")
    @Size(min = 10, max = 5000, message = "Description must be between 10 and 5000 characters")
    private String description;

    private LocalDateTime incidentDate;

    private String incidentContext;

    @Builder.Default
    private Boolean goodFaithConfirmed = true;

    private String evidenceReferenceUrl;

    private String evidenceNotes;
}

