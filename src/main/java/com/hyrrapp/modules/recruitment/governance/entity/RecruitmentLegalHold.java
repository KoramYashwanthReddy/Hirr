package com.hyrrapp.modules.recruitment.governance.entity;

import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldScopeType;
import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Legal hold entity protecting recruitment records from deletion or retention expiry (Module 33).
 */
@Entity
@Table(name = "recruitment_legal_holds", indexes = {
        @Index(name = "idx_rec_legal_hold_scope_target", columnList = "scope_type, target_id, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentLegalHold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hold_ref", nullable = false, unique = true, length = 64)
    private String holdRef;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "reason_code", nullable = false, length = 64)
    private String reasonCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private LegalHoldScopeType scopeType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private LegalHoldStatus status = LegalHoldStatus.ACTIVE;

    @Column(name = "placed_by_email", nullable = false, length = 120)
    private String placedByEmail;

    @Column(name = "released_by_email", length = 120)
    private String releasedByEmail;

    @Column(name = "placed_at", nullable = false)
    @Builder.Default
    private LocalDateTime placedAt = LocalDateTime.now();

    @Column(name = "released_at")
    private LocalDateTime releasedAt;
}

