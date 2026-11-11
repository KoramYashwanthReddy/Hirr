package com.hyrrapp.modules.fraudgovernance.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRuleVersionRequest {

    @NotBlank(message = "Config JSON is required")
    private String configJson;

    @NotBlank(message = "Change summary is required")
    private String changeSummary;

    @NotBlank(message = "Change rationale is required")
    private String changeRationale;

    private Long parentVersionId;
}

