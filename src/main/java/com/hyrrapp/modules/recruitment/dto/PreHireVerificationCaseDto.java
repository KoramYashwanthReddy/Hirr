package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.PreHireRequirementCategory;
import com.hyrrapp.modules.recruitment.enums.VerificationCaseStatus;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireVerificationCaseDto {

    private Long id;
    private Long workflowId;
    private Long companyId;
    private Long templateId;
    private String requirementKey;
    private String requirementName;
    private PreHireRequirementCategory category;
    private String description;
    private Boolean isMandatory;
    private Boolean evidenceRequired;
    private VerificationCaseStatus status;
    private Long reviewerUserId;
    private String reviewerName;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private String failureReason;
    private Boolean isWaived;
    private String waiverReason;
    private Long waivedByUserId;
    private String waivedByName;
    private LocalDateTime waivedAt;
    private String candidateNotes;
    private LocalDate dueDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<PreHireEvidenceSubmissionDto> submissions;
}

