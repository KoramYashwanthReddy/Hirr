package com.hyrrapp.modules.support.escalation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationPolicyValidationResultDto {

    private boolean valid;
    private String policyId;

    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

