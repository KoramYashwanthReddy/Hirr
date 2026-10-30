package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "job_offers",
        indexes = {
                @Index(name = "idx_job_offers_app_id", columnList = "application_id"),
                @Index(name = "idx_job_offers_job_id", columnList = "job_id"),
                @Index(name = "idx_job_offers_company_id", columnList = "company_id"),
                @Index(name = "idx_job_offers_candidate_id", columnList = "candidate_id"),
                @Index(name = "idx_job_offers_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_job_offers_comp_exp", columnList = "company_id, expiration_date"),
                @Index(name = "idx_job_offers_is_superseded", columnList = "is_superseded")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "decision_id")
    private Long decisionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private OfferStatus status = OfferStatus.DRAFT;

    @Column(name = "base_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseSalary;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "pay_period", length = 30)
    @Builder.Default
    private String payPeriod = "ANNUAL";

    @Column(name = "variable_compensation", precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal variableCompensation = BigDecimal.ZERO;

    @Column(name = "equity_grant_details", length = 1000)
    private String equityGrantDetails;

    @Column(name = "sign_on_bonus", precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal signOnBonus = BigDecimal.ZERO;

    @Column(name = "benefits_summary", columnDefinition = "TEXT")
    private String benefitsSummary;

    @Column(name = "special_conditions", columnDefinition = "TEXT")
    private String specialConditions;

    @Column(name = "proposed_start_date")
    private LocalDateTime proposedStartDate;

    @Column(name = "employment_type", length = 50)
    @Builder.Default
    private String employmentType = "FULL_TIME";

    @Column(name = "offer_letter_document_id")
    private Long offerLetterDocumentId;

    @Column(name = "extended_at")
    private LocalDateTime extendedAt;

    @Column(name = "expiration_date")
    private LocalDateTime expirationDate;

    @Column(name = "decision_date")
    private LocalDateTime decisionDate;

    // ─── MODULE 26 DELIVERY, NEGOTIATION & ACCEPTANCE EXTENSIONS ───

    @Column(name = "candidate_viewed_at")
    private LocalDateTime candidateViewedAt;

    @Column(name = "candidate_view_count")
    @Builder.Default
    private Integer candidateViewCount = 0;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "decline_reason", length = 1000)
    private String declineReason;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "withdrawn_by_user_id")
    private Long withdrawnByUserId;

    @Column(name = "withdrawn_reason", length = 1000)
    private String withdrawnReason;

    @Column(name = "extension_reason", length = 1000)
    private String extensionReason;

    @Column(name = "extended_by_user_id")
    private Long extendedByUserId;

    // ─── MODULE 25 APPROVAL & EXCEPTION EXTENSIONS ───

    @Column(name = "requires_approval", nullable = false)
    @Builder.Default
    private Boolean requiresApproval = true;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approver_name", length = 150)
    private String approverName;

    @Column(name = "approval_notes", length = 1000)
    private String approvalNotes;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "requires_compensation_exception", nullable = false)
    @Builder.Default
    private Boolean requiresCompensationException = false;

    @Column(name = "compensation_exception_reason", length = 1000)
    private String compensationExceptionReason;

    @Column(name = "is_compensation_exception_approved", nullable = false)
    @Builder.Default
    private Boolean isCompensationExceptionApproved = false;

    @Column(name = "is_superseded", nullable = false)
    @Builder.Default
    private Boolean isSuperseded = false;

    @Column(name = "superseded_by_id")
    private Long supersededById;

    @Column(name = "superseded_offer_id")
    private Long supersededOfferId;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "submitted_by_user_id")
    private Long submittedByUserId;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = OfferStatus.DRAFT;
        }
        if (this.currency == null || this.currency.isBlank()) {
            this.currency = "USD";
        }
        if (this.payPeriod == null || this.payPeriod.isBlank()) {
            this.payPeriod = "ANNUAL";
        }
        if (this.employmentType == null || this.employmentType.isBlank()) {
            this.employmentType = "FULL_TIME";
        }
        if (this.variableCompensation == null) {
            this.variableCompensation = BigDecimal.ZERO;
        }
        if (this.signOnBonus == null) {
            this.signOnBonus = BigDecimal.ZERO;
        }
        if (this.requiresApproval == null) {
            this.requiresApproval = true;
        }
        if (this.requiresCompensationException == null) {
            this.requiresCompensationException = false;
        }
        if (this.isCompensationExceptionApproved == null) {
            this.isCompensationExceptionApproved = false;
        }
        if (this.isSuperseded == null) {
            this.isSuperseded = false;
        }
        if (this.candidateViewCount == null) {
            this.candidateViewCount = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return this.expirationDate != null && LocalDateTime.now().isAfter(this.expirationDate);
    }
}
