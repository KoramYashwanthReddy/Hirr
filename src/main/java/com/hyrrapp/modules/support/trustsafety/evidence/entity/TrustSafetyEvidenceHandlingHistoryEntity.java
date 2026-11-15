package com.hyrrapp.modules.support.trustsafety.evidence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_evidence_handling_history", indexes = {
        @Index(name = "idx_tsehh_evidence_id", columnList = "evidence_id"),
        @Index(name = "idx_tsehh_evidence_ref", columnList = "evidence_reference"),
        @Index(name = "idx_tsehh_action_type", columnList = "action_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyEvidenceHandlingHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false)
    private Long evidenceId;

    @Column(name = "evidence_reference", nullable = false, length = 64)
    private String evidenceReference;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 255)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "previous_value", columnDefinition = "TEXT")
    private String previousValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

