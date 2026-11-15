package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessInitiativeDto {
    private String initiativeId;
    private String title;
    private String problemStatement;
    private String businessJustification;
    private String affectedProcess;
    private String companyId;
    private String affectedQueueOrTeam;
    private String proposedChange;
    private String expectedBenefits;
    private String riskAssessment;
    private String dependencies;
    private String successCriteria;
    private String pilotScope;
    private String status;
    private Long proposerId;
    private Long approverId;
    private LocalDate plannedStartDate;
    private LocalDate targetCompletionDate;
    private LocalDate actualCompletionDate;
    private String outcomeSummary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<ProcessApprovalDto> approvals;
    private List<ProcessRollbackDto> rollbacks;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProcessApprovalDto {
        private String approvalId;
        private String decision;
        private Long approverId;
        private String approverName;
        private String decisionReason;
        private String conditions;
        private LocalDateTime decidedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProcessRollbackDto {
        private String rollbackId;
        private String rollbackReason;
        private Long actorId;
        private String actorName;
        private LocalDateTime rollbackTimestamp;
        private String outcomeNotes;
    }
}

