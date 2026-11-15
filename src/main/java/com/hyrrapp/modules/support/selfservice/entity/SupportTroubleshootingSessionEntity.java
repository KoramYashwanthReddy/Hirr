package com.hyrrapp.modules.support.selfservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_troubleshooting_sessions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sts_session_id", columnNames = {"session_id"})
        },
        indexes = {
                @Index(name = "idx_sts_session_id", columnList = "session_id"),
                @Index(name = "idx_sts_flow_id", columnList = "flow_id"),
                @Index(name = "idx_sts_user_id", columnList = "user_id"),
                @Index(name = "idx_sts_status", columnList = "session_status"),
                @Index(name = "idx_sts_outcome", columnList = "final_outcome"),
                @Index(name = "idx_sts_ticket_ref", columnList = "ticket_reference")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTroubleshootingSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Column(name = "flow_id", nullable = false, length = 64)
    private String flowId;

    @Column(name = "flow_version", nullable = false)
    @Builder.Default
    private int flowVersion = 1;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_email", length = 256)
    private String userEmail;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "current_node_id", nullable = false, length = 64)
    private String currentNodeId;

    @Column(name = "session_status", nullable = false, length = 32)
    @Builder.Default
    private String sessionStatus = "ACTIVE";

    @Column(name = "final_outcome", length = 32)
    private String finalOutcome;

    @Column(name = "steps_completed", nullable = false)
    @Builder.Default
    private int stepsCompleted = 0;

    @Column(name = "history_json", columnDefinition = "TEXT")
    private String historyJson;

    @Column(name = "ticket_reference", length = 64)
    private String ticketReference;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "last_activity_at", nullable = false)
    private LocalDateTime lastActivityAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Column(name = "opt_lock_version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

