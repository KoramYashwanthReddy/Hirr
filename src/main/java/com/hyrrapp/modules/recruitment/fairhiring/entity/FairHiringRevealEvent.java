package com.hyrrapp.modules.recruitment.fairhiring.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "fair_hiring_reveal_events",
        indexes = {
                @Index(name = "idx_fair_hiring_reveal_app", columnList = "application_id, revealed_at"),
                @Index(name = "idx_fair_hiring_reveal_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FairHiringRevealEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "revealed_by_user_id")
    private Long revealedByUserId;

    @Column(name = "revealed_by_email", length = 150)
    private String revealedByEmail;

    @Column(name = "revealed_at_stage", nullable = false, length = 50)
    private String revealedAtStage;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "revealed_fields", nullable = false, length = 255)
    @Builder.Default
    private String revealedFields = "ALL";

    @Column(name = "revealed_at", nullable = false, updatable = false)
    private LocalDateTime revealedAt;

    @PrePersist
    protected void onCreate() {
        if (revealedAt == null) {
            revealedAt = LocalDateTime.now();
        }
    }
}
