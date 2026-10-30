package com.hyrrapp.modules.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "offer_terms",
        indexes = {
                @Index(name = "idx_offer_terms_offer_id", columnList = "offer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(name = "term_category", nullable = false, length = 50)
    private String termCategory;

    @Column(name = "term_key", nullable = false, length = 100)
    private String termKey;

    @Column(name = "term_value", nullable = false, columnDefinition = "TEXT")
    private String termValue;

    @Column(name = "is_taxable")
    @Builder.Default
    private Boolean isTaxable = true;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.isTaxable == null) {
            this.isTaxable = true;
        }
        if (this.displayOrder == null) {
            this.displayOrder = 0;
        }
    }
}

