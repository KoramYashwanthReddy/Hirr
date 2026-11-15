package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyEvidenceResultDto {

    private String evidenceId;
    private String controlId;
    private String verificationStatus; // VERIFIED, REJECTED, CORRUPTED
    private boolean checksumMatched;
    private String storedChecksum;
    private String recomputedChecksum;
    private OffsetDateTime verifiedAt;
    private String verifiedBy;
    private String message;
}

