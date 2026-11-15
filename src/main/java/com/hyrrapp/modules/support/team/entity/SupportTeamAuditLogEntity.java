package com.hyrrapp.modules.support.team.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_team_audit_log",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_stal_audit_id", columnNames = {"audit_id"})
        },
        indexes = {
                @Index(name = "idx_stal_audit_id", columnList = "audit_id"),
                @Index(name = "idx_stal_team_id", columnList = "team_id"),
                @Index(name = "idx_stal_user_id", columnList = "user_id"),
                @Index(name = "idx_stal_timestamp", columnList = "timestamp DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_id", nullable = false, unique = true, length = 64)
    private String auditId;

    @Column(name = "entity_type", nullable = false, length = 32)
    private String entityType;

    @Column(name = "entity_id", nullable = false, length = 64)
    private String entityId;

    @Column(name = "team_id", nullable = false, length = 64)
    private String teamId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "action", nullable = false, length = 32)
    private String action;

    @Column(name = "previous_state", columnDefinition = "TEXT")
    private String previousState;

    @Column(name = "new_state", nullable = false, columnDefinition = "TEXT")
    private String newState;

    @Column(name = "acting_admin", nullable = false, length = 128)
    private String actingAdmin;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @CreationTimestamp
    @Column(name = "timestamp", nullable = false, updatable = false)
    private LocalDateTime timestamp;
}

