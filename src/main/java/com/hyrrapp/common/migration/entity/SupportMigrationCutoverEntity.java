package com.hyrrapp.common.migration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_migration_cutovers")
public class SupportMigrationCutoverEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cutover_id", nullable = false, unique = true, length = 64)
    private String cutoverId;

    @Column(name = "migration_id", nullable = false, length = 64)
    private String migrationId;

    @Column(name = "readiness_status", nullable = false, length = 32)
    private String readinessStatus; // PENDING_RECONCILIATION, READY, APPROVED, CUTOVER_COMPLETED, REJECTED

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "two_person_approver", length = 128)
    private String twoPersonApprover;

    @Column(name = "cutover_notes", length = 500)
    private String cutoverNotes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (readinessStatus == null) readinessStatus = "READY";
    }
}

