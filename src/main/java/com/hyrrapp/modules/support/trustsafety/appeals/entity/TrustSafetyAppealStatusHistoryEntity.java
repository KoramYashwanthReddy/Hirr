package com.hyrrapp.modules.support.trustsafety.appeals.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_appeal_status_history", indexes = {
        @Index(name = "idx_tsash_appeal_id", columnList = "appeal_id"),
        @Index(name = "idx_tsash_appeal_ref", columnList = "appeal_reference"),
        @Index(name = "idx_tsash_recorded_at", columnList = "recorded_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyAppealStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appeal_id", nullable = false)
    private Long appealId;

    @Column(name = "appeal_reference", nullable = false, length = 64)
    private String appealReference;

    @Column(name = "from_status", length = 64)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, length = 64)
    private String toStatus;

    @Column(name = "transition_reason", nullable = false, columnDefinition = "TEXT")
    private String transitionReason;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 255)
    private String actorName;

    @Column(name = "actor_role", nullable = false, length = 64)
    private String actorRole;

    @Column(name = "recorded_at", nullable = false)
    @Builder.Default
    private LocalDateTime recordedAt = LocalDateTime.now();
}

