package com.hyrrapp.modules.support.technical.troubleshooting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_troubleshooting_playbook_steps",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_stps_step_id", columnNames = {"step_id"}),
                @UniqueConstraint(name = "uq_stps_playbook_order", columnNames = {"playbook_id", "step_order"})
        },
        indexes = {
                @Index(name = "idx_stps_step_id", columnList = "step_id"),
                @Index(name = "idx_stps_playbook_id", columnList = "playbook_id"),
                @Index(name = "idx_stps_order", columnList = "step_order ASC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTroubleshootingPlaybookStepEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "step_id", nullable = false, unique = true, length = 64)
    private String stepId;

    @Column(name = "playbook_id", nullable = false, length = 64)
    private String playbookId;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "instruction", nullable = false, columnDefinition = "TEXT")
    private String instruction;

    @Column(name = "expected_observation", nullable = false, columnDefinition = "TEXT")
    private String expectedObservation;

    @Column(name = "verification_type", nullable = false, length = 64)
    @Builder.Default
    private String verificationType = "INSPECTION";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

