package com.hyrrapp.modules.messaging.reliability.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationTriggerRequest {

    @Builder.Default
    private String scope = "GLOBAL"; // GLOBAL, OUTBOX, INBOX, TENANT

    private String tenantId;

    @Builder.Default
    private int lookbackMinutes = 1440; // Default 24 hours

    @Builder.Default
    private int batchLimit = 500;

    @Builder.Default
    private boolean autoRepair = true;

    @NotBlank(message = "Operational justification is required to execute event reconciliation")
    private String justification;
}

