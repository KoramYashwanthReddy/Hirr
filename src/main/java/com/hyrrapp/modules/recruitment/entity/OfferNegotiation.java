package com.hyrrapp.modules.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "offer_negotiations",
        indexes = {
                @Index(name = "idx_offer_neg_offer_id", columnList = "offer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferNegotiation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(name = "round_number", nullable = false)
    @Builder.Default
    private Integer roundNumber = 1;

    @Column(name = "counter_base_salary", precision = 15, scale = 2)
    private BigDecimal counterBaseSalary;

    @Column(name = "counter_currency", length = 10)
    private String counterCurrency;

    @Column(name = "counter_pay_period", length = 30)
    private String counterPayPeriod;

    @Column(name = "counter_variable_compensation", precision = 15, scale = 2)
    private BigDecimal counterVariableCompensation;

    @Column(name = "counter_sign_on_bonus", precision = 15, scale = 2)
    private BigDecimal counterSignOnBonus;

    @Column(name = "counter_proposed_start_date")
    private LocalDateTime counterProposedStartDate;

    @Column(name = "candidate_notes", columnDefinition = "TEXT")
    private String candidateNotes;

    @Column(name = "employer_response", columnDefinition = "TEXT")
    private String employerResponse;

    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private String status = "PENDING_REVIEW";

    @Column(name = "submitted_by_user_id", nullable = false)
    private Long submittedByUserId;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "superseded_offer_id")
    private Long supersededOfferId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.roundNumber == null) {
            this.roundNumber = 1;
        }
        if (this.status == null) {
            this.status = "PENDING_REVIEW";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

