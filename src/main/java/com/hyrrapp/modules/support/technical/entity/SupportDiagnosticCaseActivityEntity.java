package com.hyrrapp.modules.support.technical.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_case_activities",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sdca_activity_id", columnNames = {"activity_id"})
        },
        indexes = {
                @Index(name = "idx_sdca_case_id", columnList = "case_id"),
                @Index(name = "idx_sdca_created_at", columnList = "created_at DESC"),
                @Index(name = "idx_sdca_actor", columnList = "actor_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticCaseActivityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "activity_id", nullable = false, unique = true, length = 64)
    private String activityId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "activity_type", nullable = false, length = 64)
    private String activityType;

    @Column(name = "actor_id", nullable = false, length = 128)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 128)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "previous_value", length = 255)
    private String previousValue;

    @Column(name = "new_value", length = 255)
    private String newValue;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

