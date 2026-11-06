package com.hyrrapp.modules.resumeintelligence.quota.dto;

import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingQuotaStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReserveQuotaResponse {
    private boolean reserved;
    private Long operationId;
    private String idempotencyKey;
    private ParsingQuotaStatus status;
    private int remainingQuota;
    private String message;
    private LocalDateTime expiresAt;
}

