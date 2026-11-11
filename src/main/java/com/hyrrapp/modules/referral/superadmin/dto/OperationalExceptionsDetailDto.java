package com.hyrrapp.modules.referral.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationalExceptionsDetailDto {

    private long activeQuarantinesCount;
    private long pendingConflictsCount;
    private long activeRecoveryCasesCount;
    private long totalExceptionsCount;
    private String systemHealth; // HEALTHY, DEGRADED, ATTENTION_REQUIRED

    private List<QuarantineSummaryItemDto> recentQuarantines;
    private List<ConflictSummaryItemDto> recentConflicts;
    private List<RecoveryCaseSummaryItemDto> recentRecoveryCases;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuarantineSummaryItemDto {
        private Long id;
        private String quarantineUuid;
        private String entityType;
        private Long recordId;
        private Long companyId;
        private String defectCategory;
        private String defectDescription;
        private String remediationStatus;
        private LocalDateTime quarantinedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConflictSummaryItemDto {
        private Long id;
        private Long companyId;
        private Long campaignId;
        private Long jobId;
        private String conflictClassification;
        private String status;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryCaseSummaryItemDto {
        private Long id;
        private String caseReference;
        private String workflowType;
        private String recoveryState;
        private BigDecimal expectedCredits;
        private String failureClassification;
        private LocalDateTime updatedAt;
    }
}

