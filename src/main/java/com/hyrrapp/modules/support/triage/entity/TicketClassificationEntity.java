package com.hyrrapp.modules.support.triage.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ticket_classifications",
        indexes = {
                @Index(name = "idx_stc_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_stc_ticket_id", columnList = "ticket_id"),
                @Index(name = "idx_stc_company_id", columnList = "company_id"),
                @Index(name = "idx_stc_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketClassificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "suggested_category_id")
    private Long suggestedCategoryId;

    @Column(name = "suggested_category_code", length = 64)
    private String suggestedCategoryCode;

    @Column(name = "suggested_category_name", length = 128)
    private String suggestedCategoryName;

    @Column(name = "suggested_subcategory_id")
    private Long suggestedSubcategoryId;

    @Column(name = "suggested_subcategory_code", length = 64)
    private String suggestedSubcategoryCode;

    @Column(name = "suggested_subcategory_name", length = 128)
    private String suggestedSubcategoryName;

    @Column(name = "suggested_priority", length = 32)
    private String suggestedPriority;

    @Column(name = "suggested_urgency", length = 32)
    private String suggestedUrgency;

    @Column(name = "suggested_impact", length = 32)
    private String suggestedImpact;

    @Column(name = "confidence_score", precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    @Column(name = "classification_method", nullable = false, length = 64)
    private String classificationMethod; // AI_ASSISTED, RULE_BASED_FALLBACK

    @Column(name = "rationale", columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "evidence_extracted", columnDefinition = "TEXT")
    private String evidenceExtracted;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "SUGGESTED"; // SUGGESTED, ACCEPTED, CORRECTED, REJECTED

    @Column(name = "reviewed_by_user_id", length = 64)
    private String reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

