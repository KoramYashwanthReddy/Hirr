package com.hyrrapp.modules.fraudgovernance.dto;

import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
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
public class CreateRuleRequest {

    @NotBlank(message = "Rule code is required")
    private String ruleCode;

    @NotBlank(message = "Rule name is required")
    private String ruleName;

    private String description;

    @NotNull(message = "Rule category is required")
    private RuleCategory category;

    @NotBlank(message = "Source module is required")
    private String sourceModule;

    @Builder.Default
    private String ownerTeam = "FRAUD_OPERATIONS";

    @Builder.Default
    private Boolean platformWide = true;

    private Long companyId;

    @NotBlank(message = "Initial config JSON is required")
    private String initialConfigJson;

    @NotBlank(message = "Initial change rationale is required")
    private String initialChangeRationale;
}

