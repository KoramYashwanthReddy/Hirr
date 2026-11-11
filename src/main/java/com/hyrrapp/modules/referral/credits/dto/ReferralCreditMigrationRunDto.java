package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.MigrationExecutionMode;
import com.hyrrapp.modules.referral.credits.enums.MigrationRunStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCreditMigrationRunDto {

    private Long id;
    private String runReference;
    private String migrationVersion;
    private MigrationExecutionMode executionMode;
    private Long companyId;
    private MigrationRunStatus status;
    private Integer batchSize;
    private Integer recordsExamined;
    private Integer legacyMonetaryPreservedCount;
    private Integer authoritativeCreditVerifiedCount;
    private Integer historicalPromiseFlaggedCount;
    private Integer ambiguousQuarantinedCount;
    private Integer duplicateCandidateCount;
    private Integer recordsUpdatedCount;
    private Integer exceptionsDetectedCount;
    private Integer monetaryJournalsVerifiedCount;
    private Integer closedPeriodSnapshotsVerifiedCount;
    private Boolean monetaryIntegrityVerified;
    private Boolean creditIntegrityVerified;
    private Boolean attributionIntegrityVerified;
    private String idempotencyKey;
    private Long initiatedByUserId;
    private String initiatedByRole;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    @Builder.Default
    private Map<String, BigDecimal> monetaryTotalsByCurrency = new LinkedHashMap<>();

    @Builder.Default
    private BigDecimal totalVerifiedPendingCredits = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalVerifiedAvailableCredits = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalVerifiedReversedCredits = BigDecimal.ZERO;

    @Builder.Default
    private List<ReferralCreditMigrationExceptionDto> exceptions = new ArrayList<>();
}

