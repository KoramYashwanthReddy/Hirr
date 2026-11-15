package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrityVerificationResultResponse {

    private Long logId;
    private Long evidenceId;
    private String evidenceReference;
    private String expectedDigest;
    private String computedDigest;
    private String verificationStatus; // VERIFIED, INTEGRITY_MISMATCH, SOURCE_UNAVAILABLE
    private Boolean matched;
    private String verifiedById;
    private String verifiedByName;
    private String notes;
    private LocalDateTime verifiedAt;
}

