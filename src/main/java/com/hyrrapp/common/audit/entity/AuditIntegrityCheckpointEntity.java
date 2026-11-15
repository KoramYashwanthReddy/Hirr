package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_integrity_checkpoints")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditIntegrityCheckpointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checkpoint_id", nullable = false, unique = true, length = 64)
    private String checkpointId;

    @Column(name = "partition_key", nullable = false, length = 64)
    private String partitionKey;

    @Column(name = "highest_sequence", nullable = false)
    private Long highestSequence;

    @Column(name = "integrity_hash", nullable = false, length = 64)
    private String integrityHash;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus; // VERIFIED, TAMPER_DETECTED, INCOMPLETE

    @Column(name = "algorithm_version", nullable = false, length = 32)
    private String algorithmVersion; // SHA256_V1

    @Column(name = "checkpoint_type", nullable = false, length = 32)
    private String checkpointType; // INTERNAL, ANCHORED_EXTERNAL

    @Column(name = "created_by", nullable = false, length = 255)
    private String createdBy;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "checkpoint_timestamp", nullable = false)
    private Instant checkpointTimestamp;

    @PrePersist
    public void prePersist() {
        if (checkpointTimestamp == null) {
            checkpointTimestamp = Instant.now();
        }
        if (algorithmVersion == null) {
            algorithmVersion = "SHA256_V1";
        }
        if (checkpointType == null) {
            checkpointType = "INTERNAL";
        }
        if (verificationStatus == null) {
            verificationStatus = "VERIFIED";
        }
    }
}

