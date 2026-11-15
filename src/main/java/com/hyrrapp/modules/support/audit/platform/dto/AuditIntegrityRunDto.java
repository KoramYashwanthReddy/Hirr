package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditIntegrityRunDto {

    private String runId;
    private String partitionKey;
    private Long startSequence;
    private Long endSequence;
    private Long recordsChecked;
    private String status; // VERIFIED, TAMPER_DETECTED, ERROR
    private String mismatchedEventId;
    private String mismatchDetails;
    private String verifiedBy;
    private Instant startedAt;
    private Instant completedAt;
}

