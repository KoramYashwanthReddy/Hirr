package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceVerificationResultDto {
    private String evidenceId;
    private String title;
    private String recordedHash;
    private String computedHash;
    private String verificationStatus; // VALID, TAMPERED
    private boolean valid;
    private String details;
    private Instant verifiedAt;
    private String verifiedBy;
}

