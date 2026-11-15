package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProposalDto {

    private Long id;
    private String proposalRef;
    private String title;
    private String problemStatement;
    private String supportingEvidence;
    private String affectedFunctionality;
    private String expectedBenefit;
    private String proposedChange;
    private String riskAssessment;
    private String acceptanceCriteria;
    private String authorEmail;
    private String reviewerEmail;
    private String decisionRationale;
    private ProposalStatus status;
    private String implementationReference;
    private String validationOutcome;
    private LocalDateTime reviewedAt;
    private LocalDateTime completedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ProposalAuditDto> auditHistory;
}

