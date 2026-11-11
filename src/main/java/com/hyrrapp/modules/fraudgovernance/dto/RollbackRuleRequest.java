package com.hyrrapp.modules.fraudgovernance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RollbackRuleRequest {

    @NotNull(message = "Target version number to restore is required")
    private Integer targetVersionNumber;

    @NotBlank(message = "Rollback reason is required")
    private String rollbackReason;
}

