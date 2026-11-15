package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrityVerificationResultDto {
    private String partitionKey;
    private Long startSequence;
    private Long endSequence;
    private long recordsChecked;
    private String status; // VERIFIED, TAMPER_DETECTED, INCOMPLETE
    private String algorithm;
    private String latestHash;
    private String mismatchedEventId;
    private Long mismatchedSequence;
    private String mismatchDetails;
    private long durationMs;
    private Instant verifiedAt;
    private String verifiedBy;
    private List<String> warnings;
}

