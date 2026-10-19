package com.hyrrapp.modules.billing.idempotency;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Public/tenant-safe representation of an operation's state.
 * Redacts sensitive provider tokens and internal concurrency fencing tokens.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationStatusResponseDto {
    private Long id;
    private String idempotencyKey;
    private String scope;
    private Long billingAccountId;
    private IdempotencyOperationType operationType;
    private IdempotencyRecordStatus status;
    private String resourceId;
    private Integer attemptCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;
    private String errorCategory;
    private String errorMessage;
    private String responsePayload;
}
