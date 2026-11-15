package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_resolution_reopens",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_srro_ref", columnNames = {"reopen_reference"})
        },
        indexes = {
                @Index(name = "idx_srro_ref", columnList = "reopen_reference"),
                @Index(name = "idx_srro_resolution_id", columnList = "resolution_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportResolutionReopenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "reopen_reference", nullable = false, unique = true, length = 64)
    private String reopenReference;

    @Column(name = "resolution_id", nullable = false)
    private Long resolutionId;

    @Column(name = "trigger_type", nullable = false, length = 64)
    private String triggerType;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "failed_criteria_summary", columnDefinition = "TEXT")
    private String failedCriteriaSummary;

    @Column(name = "reopened_by_id", nullable = false, length = 64)
    private String reopenedById;

    @Column(name = "reopened_by_name", nullable = false, length = 128)
    private String reopenedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

