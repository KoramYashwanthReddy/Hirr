package com.hyrrapp.modules.support.attachment.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAttachmentDto {
    private String attachmentId;
    private String ticketReference;
    private String conversationId;
    private String messageId;
    private String noteId;
    private Long uploaderUserId;
    private String uploaderEmail;
    private String uploaderName;
    private String uploaderRole;
    private String uploaderType;
    private String companyId;
    private String originalFilename;
    private String sanitizedFilename;
    private String mediaType;
    private Long fileSize;
    private String visibility; // PUBLIC, INTERNAL
    private String status;     // PENDING_VALIDATION, AVAILABLE, QUARANTINED, REJECTED, SCAN_FAILED, DELETED
    @Builder.Default
    private String validationStatus = "PENDING";
    @Builder.Default
    private String scanStatus = "PENDING";
    private Instant scannedAt;
    private String scannerName;
    private String scanDetails;
    private String quarantineReason;
    @Builder.Default
    private Boolean sensitiveDataDetected = false;
    private String sensitiveDataCategory;
    @Builder.Default
    private Integer scanAttemptCount = 1;
    private String downloadUrl;
    @JsonProperty("canDownload")
    private boolean canDownload;
    private String sha256Checksum;
    @Builder.Default
    private Integer contentVersion = 1;
    @Builder.Default
    private String integrityStatus = "UNVERIFIED"; // UNVERIFIED, VERIFIED, INTEGRITY_FAILED
    private Instant integrityVerifiedAt;
    private String observedChecksum;
    private String retentionPolicyId;
    private Instant retentionDeadline;
    @Builder.Default
    private Boolean retentionHold = false;
    private String retentionHoldReason;
    private Long retentionHoldByUserId;
    private Instant retentionHoldAt;
    private Instant createdAt;
    private Instant updatedAt;
}

