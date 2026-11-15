package com.hyrrapp.modules.support.selfservice.portal.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_self_service_escalations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceEscalationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_id", nullable = false, unique = true, length = 64)
    private String escalationId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 256)
    private String userEmail;

    @Column(name = "user_role", nullable = false, length = 64)
    private String userRole;

    @Column(name = "company_id", length = 128)
    private String companyId;

    @Column(name = "source_type", nullable = false, length = 64)
    private String sourceType;

    @Column(name = "selected_category", nullable = false, length = 128)
    private String selectedCategory;

    @Column(name = "feature_context", length = 128)
    private String featureContext;

    @Column(name = "viewed_article_ids_json", columnDefinition = "TEXT")
    private String viewedArticleIdsJson;

    @Column(name = "troubleshooting_session_id", length = 64)
    private String troubleshootingSessionId;

    @Column(name = "flow_id", length = 64)
    private String flowId;

    @Column(name = "flow_version")
    private Integer flowVersion;

    @Column(name = "answers_snapshot_json", columnDefinition = "TEXT")
    private String answersSnapshotJson;

    @Column(name = "confirmed_observations", columnDefinition = "TEXT")
    private String confirmedObservations;

    @Column(name = "steps_attempted", columnDefinition = "TEXT")
    private String stepsAttempted;

    @Column(name = "user_confirmed_outcome", nullable = false, length = 64)
    @Builder.Default
    private String userConfirmedOutcome = "UNRESOLVED";

    @Column(name = "concise_problem_summary", nullable = false, columnDefinition = "TEXT")
    private String conciseProblemSummary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

