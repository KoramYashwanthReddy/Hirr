package com.hyrrapp.modules.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit trail of emergency control actions and kill switch state changes (Module 33).
 */
@Entity
@Table(
        name = "workflow_emergency_audits",
        indexes = {
                @Index(name = "idx_wf_emerg_audit_time", columnList = "timestamp"),
                @Index(name = "idx_wf_emerg_audit_target", columnList = "target_identifier")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowEmergencyAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action", nullable = false, length = 60)
    private String action;

    @Column(name = "target_identifier", nullable = false, length = 100)
    private String targetIdentifier;

    @Column(name = "performed_by", nullable = false, length = 100)
    private String performedBy;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
    }
}

