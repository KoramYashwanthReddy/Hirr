package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRecruitmentInvestigationRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Investigation sub-type is required")
    private String investigationSubType; // FRAUDULENT_JOB, SUSPICIOUS_COMPANY, RECRUITMENT_SCAM, EMPLOYMENT_OFFER_FRAUD

    @NotBlank(message = "Initial summary is required")
    private String initialSummary;

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    private String priority; // LOW, MEDIUM, HIGH, URGENT

    private String confidentialityLevel; // STANDARD_INTERNAL, CONFIDENTIAL, HIGHLY_RESTRICTED

    private Long targetJobId;

    private Long targetCompanyId;

    private Long targetRecruiterUserId;

    private Long sourceReportId;

    private String sourceReportType; // JOB_FEEDBACK, USER_REPORT, SUPPORT_REFERRAL, INTERNAL_DETECTION

    private String assignedInvestigatorId;

    private String assignedInvestigatorName;

    private String assignedTeamId;

    private LocalDateTime dueDate;

    private RecordAllegationRequest initialAllegation;
}

