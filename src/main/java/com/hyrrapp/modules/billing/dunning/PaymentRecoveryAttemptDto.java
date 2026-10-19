package com.hyrrapp.modules.billing.dunning;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRecoveryAttemptDto {

    private Long id;
    private Long recoveryCaseId;
    private int attemptNumber;
    private String attemptType;
    private String idempotencyKey;
    private String provider;
    private String providerPaymentId;
    private String status;
    private String failureCategory;
    private String failureReason;
    private LocalDateTime executedAt;
    private Long durationMs;
    private String actor;
    private LocalDateTime createdAt;

    public static PaymentRecoveryAttemptDto fromEntity(PaymentRecoveryAttemptEntity entity) {
        if (entity == null) return null;
        return PaymentRecoveryAttemptDto.builder()
                .id(entity.getId())
                .recoveryCaseId(entity.getRecoveryCaseId())
                .attemptNumber(entity.getAttemptNumber())
                .attemptType(entity.getAttemptType() != null ? entity.getAttemptType().name() : null)
                .idempotencyKey(entity.getIdempotencyKey())
                .provider(entity.getProvider() != null ? entity.getProvider().name() : null)
                .providerPaymentId(entity.getProviderPaymentId())
                .status(entity.getStatus())
                .failureCategory(entity.getFailureCategory() != null ? entity.getFailureCategory().name() : null)
                .failureReason(entity.getFailureReason())
                .executedAt(entity.getExecutedAt())
                .durationMs(entity.getDurationMs())
                .actor(entity.getActor())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
