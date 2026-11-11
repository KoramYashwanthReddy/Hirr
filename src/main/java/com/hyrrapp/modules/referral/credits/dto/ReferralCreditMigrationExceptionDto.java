package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HistoricalRecordClassification;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionCategory;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionResolutionStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCreditMigrationExceptionDto {

    private Long id;
    private String exceptionReference;
    private Long migrationRunId;
    private Long companyId;
    private HistoricalRecordClassification recordClassification;
    private MigrationExceptionCategory exceptionCategory;
    private String severity;
    private String sourceTable;
    private Long sourceRecordId;
    private String sourceReference;
    private String diagnosticSummary;
    private MigrationExceptionResolutionStatus resolutionStatus;
    private Long resolvedByUserId;
    private String resolutionNotes;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}

