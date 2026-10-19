package com.hyrrapp.modules.billing.audit.dto;

import com.hyrrapp.modules.billing.audit.AuditIntegrityStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditIntegrityVerificationResultDto {

    private String runId;
    private String partitionKey;
    private Long startSequence;
    private Long endSequence;
    private Long recordsChecked;
    private AuditIntegrityStatus status;
    private String mismatchedEventId;
    private String mismatchDetails;
    private String verifiedBy;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}
