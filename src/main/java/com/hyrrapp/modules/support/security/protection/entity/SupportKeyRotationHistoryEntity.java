package com.hyrrapp.modules.support.security.protection.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

/**
 * Audit record of key rotation workflows, tracking migration counts, error states, and transition timestamps.
 */
@Entity
@Table(name = "support_security_key_rotation_history", indexes = {
    @Index(name = "idx_sec_rot_hist_id", columnList = "rotation_id"),
    @Index(name = "idx_sec_rot_hist_cat", columnList = "key_category"),
    @Index(name = "idx_sec_rot_hist_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportKeyRotationHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rotation_id", nullable = false, unique = true, length = 64)
    private String rotationId;

    @Column(name = "key_category", nullable = false, length = 64)
    private String keyCategory; // JWT_SIGNING_KEY, APP_ENCRYPTION_KEY, SERVICE_CREDENTIAL, WEBHOOK_SECRET

    @Column(name = "previous_key_identifier", length = 64)
    private String previousKeyIdentifier;

    @Column(name = "new_key_identifier", nullable = false, length = 64)
    private String newKeyIdentifier;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // IN_PROGRESS, COMPLETED, FAILED, ROLLED_BACK

    @Column(name = "records_migrated", nullable = false)
    @Builder.Default
    private Integer recordsMigrated = 0;

    @Column(name = "records_failed", nullable = false)
    @Builder.Default
    private Integer recordsFailed = 0;

    @Column(name = "initiated_by", nullable = false, length = 128)
    private String initiatedBy;

    @CreationTimestamp
    @Column(name = "initiated_at", nullable = false, updatable = false)
    private OffsetDateTime initiatedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
}

