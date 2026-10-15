package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "verification_bulk_operations",
        indexes = {
                @Index(name = "idx_verif_bulk_op_id", columnList = "operation_id", unique = true),
                @Index(name = "idx_verif_bulk_op_status", columnList = "status"),
                @Index(name = "idx_verif_bulk_op_user", columnList = "initiated_by_user_id"),
                @Index(name = "idx_verif_bulk_op_idemp", columnList = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationBulkOperation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operation_id", nullable = false, unique = true, length = 64)
    private String operationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 50)
    private VerificationBulkActionType action;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "initiated_by_user_id", nullable = false)
    private User initiatedBy;

    @Column(name = "initiated_by_email", nullable = false, length = 150)
    private String initiatedByEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private VerificationBulkOperationStatus status = VerificationBulkOperationStatus.PROCESSING;

    @Column(name = "total_items", nullable = false)
    @Builder.Default
    private int totalItems = 0;

    @Column(name = "processed_items", nullable = false)
    @Builder.Default
    private int processedItems = 0;

    @Column(name = "successful_items", nullable = false)
    @Builder.Default
    private int successfulItems = 0;

    @Column(name = "failed_items", nullable = false)
    @Builder.Default
    private int failedItems = 0;

    @Column(name = "skipped_items", nullable = false)
    @Builder.Default
    private int skippedItems = 0;

    @Column(name = "action_params_json", columnDefinition = "TEXT")
    private String actionParamsJson;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "bulkOperation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @Builder.Default
    private List<VerificationBulkItemResult> itemResults = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
