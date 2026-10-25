package com.hyrrapp.modules.billing.workspace.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsumeWorkspaceQuotaResponse {
    private String featureCode;
    private Long quantityConsumed;
    private Long newTotalUsed;
    private Long remaining;
    private boolean unlimited;
    private boolean success;
    private boolean idempotent;
    private LocalDateTime consumedAt;
    private String message;
}
