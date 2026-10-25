package com.hyrrapp.modules.billing.workspace.dto;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsumeWorkspaceQuotaRequest {
    @Builder.Default
    @Min(1)
    private Long quantity = 1L;

    private String idempotencyKey;
    private Long companyId;
    private String resourceId;
    private String sourceEventId;
    private String description;
}
