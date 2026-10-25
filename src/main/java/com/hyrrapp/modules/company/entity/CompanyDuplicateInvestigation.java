package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_duplicate_investigations",
        indexes = {
                @Index(name = "idx_dup_inv_number", columnList = "investigation_number", unique = true),
                @Index(name = "idx_dup_inv_case_id", columnList = "verification_case_id"),
                @Index(name = "idx_dup_inv_candidate_comp", columnList = "candidate_company_id"),
                @Index(name = "idx_dup_inv_matched_comp", columnList = "matched_company_id"),
                @Index(name = "idx_dup_inv_status", columnList = "status"),
                @Index(name = "idx_dup_inv_confidence", columnList = "confidence")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyDuplicateInvestigation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_number", nullable = false, unique = true, length = 64)
    private String investigationNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verification_case_id")
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.SET_NULL)
    private CompanyVerificationCase verificationCase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_company_id", nullable = false)
    private Company candidateCompany;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matched_company_id", nullable = false)
    private Company matchedCompany;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "matched_case_id")
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.SET_NULL)
    private CompanyVerificationCase matchedCase;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence", nullable = false, length = 40)
    private DuplicateMatchConfidence confidence;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private DuplicateInvestigationStatus status = DuplicateInvestigationStatus.DETECTED;

    @Column(name = "match_score", nullable = false)
    @Builder.Default
    private Double matchScore = 0.0;

    @Column(name = "matched_identifiers", length = 500)
    private String matchedIdentifiers;

    @Column(name = "match_reasons", columnDefinition = "TEXT")
    private String matchReasons;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_reviewer_id")
    private User assignedReviewer;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_action", length = 40)
    private DuplicateResolutionAction resolutionAction;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_id")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
