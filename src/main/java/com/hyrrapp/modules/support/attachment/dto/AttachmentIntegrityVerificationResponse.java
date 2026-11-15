package com.hyrrapp.modules.support.attachment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachmentIntegrityVerificationResponse {
    private String attachmentId;
    private String ticketReference;
    private Integer contentVersion;
    private String integrityStatus; // 'VERIFIED', 'INTEGRITY_FAILED', 'UNVERIFIED'
    private String expectedSha256;
    private String actualSha256;
    private boolean checksumMatches;
    private Instant verifiedAt;
    private String message;
}
