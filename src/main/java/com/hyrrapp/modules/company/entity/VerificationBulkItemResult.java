package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_bulk_item_results",
        indexes = {
                @Index(name = "idx_verif_bulk_item_op", columnList = "bulk_operation_id"),
                @Index(name = "idx_verif_bulk_item_case", columnList = "case_id"),
                @Index(name = "idx_verif_bulk_item_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationBulkItemResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bulk_operation_id", nullable = false)
    private VerificationBulkOperation bulkOperation;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "case_number", length = 50)
    private String caseNumber;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private VerificationBulkItemStatus status;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "retry_eligible", nullable = false)
    @Builder.Default
    private boolean retryEligible = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
