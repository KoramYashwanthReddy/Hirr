package com.hyrrapp.modules.automation.entity;

import com.hyrrapp.modules.automation.enums.EmergencyControlType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent emergency kill switch configuration for workflow automation (Module 33).
 */
@Entity
@Table(
        name = "workflow_kill_switches",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_wf_kill_switch_type_target",
                        columnNames = {"control_type", "target_identifier"}
                )
        },
        indexes = {
                @Index(name = "idx_wf_kill_switch_active", columnList = "control_type, active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowKillSwitchEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "control_type", nullable = false, length = 50)
    private EmergencyControlType controlType;

    @Column(name = "target_identifier", nullable = false, length = 100)
    private String targetIdentifier;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = false;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "updated_by", nullable = false, length = 100)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onPersist() {
        this.updatedAt = LocalDateTime.now();
    }
}

