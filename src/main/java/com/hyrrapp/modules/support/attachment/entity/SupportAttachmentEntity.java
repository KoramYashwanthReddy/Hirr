package com.hyrrapp.modules.support.attachment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@Table(name = "support_attachments")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAttachmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attachment_id", nullable = false, unique = true, length = 64)
    private String attachmentId;

    @Column(name = "ticket_reference", nullable = false, length = 32)
    private String ticketReference;

    @Column(name = "conversation_id", length = 64)
    private String conversationId;

    @Column(name = "message_id", length = 64)
    private String messageId;

    @Column(name = "note_id", length = 64)
    private String noteId;

    @Column(name = "uploader_user_id", nullable = false)
    private Long uploaderUserId;

    @Column(name = "uploader_email", nullable = false, length = 255)
    private String uploaderEmail;

    @Column(name = "uploader_name", nullable = false, length = 150)
    private String uploaderName;

    @Column(name = "uploader_role", nullable = false, length = 100)
    private String uploaderRole;

    @Column(name = "uploader_type", nullable = false, length = 32)
    private String uploaderType; // 'CUSTOMER', 'AGENT', 'SYSTEM'

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "sanitized_filename", nullable = false, length = 255)
    private String sanitizedFilename;

    @Column(name = "media_type", nullable = false, length = 128)
    private String mediaType;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(name = "storage_key", nullable = false, length = 512)
    private String storageKey;

    @Column(name = "storage_provider", nullable = false, length = 32)
    private String storageProvider; // 'LOCAL_FILESYSTEM'

    @Column(name = "visibility", nullable = false, length = 32)
    private String visibility; // 'PUBLIC', 'INTERNAL'

    @Column(name = "status", nullable = false, length = 32)
    private String status; // 'PENDING_VALIDATION', 'AVAILABLE', 'QUARANTINED', 'REJECTED', 'SCAN_FAILED', 'DELETED'

    @Column(name = "validation_status", nullable = false, length = 32)
    @Builder.Default
    private String validationStatus = "PENDING";

    @Column(name = "scan_status", nullable = false, length = 32)
    @Builder.Default
    private String scanStatus = "PENDING";

    @Column(name = "scanned_at")
    private Instant scannedAt;

    @Column(name = "scanner_name", length = 128)
    private String scannerName;

    @Column(name = "scan_details", length = 255)
    private String scanDetails;

    @Column(name = "quarantine_reason", length = 255)
    private String quarantineReason;

    @Column(name = "sensitive_data_detected", nullable = false)
    @Builder.Default
    private Boolean sensitiveDataDetected = false;

    @Column(name = "sensitive_data_category", length = 128)
    private String sensitiveDataCategory;

    @Column(name = "scan_attempt_count", nullable = false)
    @Builder.Default
    private Integer scanAttemptCount = 1;

    @Column(name = "sha256_checksum", length = 64)
    private String sha256Checksum;

    @Column(name = "content_version", nullable = false)
    @Builder.Default
    private Integer contentVersion = 1;

    @Column(name = "integrity_status", nullable = false, length = 32)
    @Builder.Default
    private String integrityStatus = "UNVERIFIED";

    @Column(name = "integrity_verified_at")
    private Instant integrityVerifiedAt;

    @Column(name = "observed_checksum", length = 64)
    private String observedChecksum;

    @Column(name = "retention_policy_id", length = 64)
    private String retentionPolicyId;

    @Column(name = "retention_deadline")
    private Instant retentionDeadline;

    @Column(name = "retention_hold", nullable = false)
    @Builder.Default
    private Boolean retentionHold = false;

    @Column(name = "retention_hold_reason", length = 255)
    private String retentionHoldReason;

    @Column(name = "retention_hold_by_user_id")
    private Long retentionHoldByUserId;

    @Column(name = "retention_hold_at")
    private Instant retentionHoldAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}

