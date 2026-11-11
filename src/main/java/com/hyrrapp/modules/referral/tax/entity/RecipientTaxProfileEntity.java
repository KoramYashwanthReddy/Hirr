package com.hyrrapp.modules.referral.tax.entity;

import com.hyrrapp.modules.referral.tax.enums.RecipientTaxCategory;
import com.hyrrapp.modules.referral.tax.enums.TaxDocumentationStatus;
import com.hyrrapp.modules.referral.tax.enums.TaxDocumentationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recipient_tax_profiles",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_recip_tax_prof_user_comp", columnNames = {"user_id", "company_id"})
        },
        indexes = {
                @Index(name = "idx_recip_tax_prof_user", columnList = "user_id"),
                @Index(name = "idx_recip_tax_prof_comp", columnList = "company_id"),
                @Index(name = "idx_recip_tax_prof_status", columnList = "documentation_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecipientTaxProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_category", nullable = false, length = 32)
    @Builder.Default
    private RecipientTaxCategory recipientCategory = RecipientTaxCategory.INDIVIDUAL;

    @Column(name = "tax_residency_country", nullable = false, length = 64)
    private String taxResidencyCountry;

    @Column(name = "tax_id_provided", nullable = false)
    @Builder.Default
    private Boolean taxIdProvided = false;

    @Column(name = "tax_id_masked", length = 32)
    private String taxIdMasked;

    @Enumerated(EnumType.STRING)
    @Column(name = "documentation_status", nullable = false, length = 32)
    @Builder.Default
    private TaxDocumentationStatus documentationStatus = TaxDocumentationStatus.NONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "documentation_type", nullable = false, length = 32)
    @Builder.Default
    private TaxDocumentationType documentationType = TaxDocumentationType.NONE;

    @Column(name = "documentation_reference", length = 128)
    private String documentationReference;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verified_by_user_id")
    private Long verifiedByUserId;

    @Column(name = "verification_notes", columnDefinition = "TEXT")
    private String verificationNotes;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (recipientCategory == null) recipientCategory = RecipientTaxCategory.INDIVIDUAL;
        if (documentationStatus == null) documentationStatus = TaxDocumentationStatus.NONE;
        if (documentationType == null) documentationType = TaxDocumentationType.NONE;
        if (taxIdProvided == null) taxIdProvided = false;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
