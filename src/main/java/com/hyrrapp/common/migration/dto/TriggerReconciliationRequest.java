package com.hyrrapp.common.migration.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerReconciliationRequest {
    @NotBlank
    private String migrationId;
    private Boolean checkFinancialDecimals;
    private String executedBy;
}

