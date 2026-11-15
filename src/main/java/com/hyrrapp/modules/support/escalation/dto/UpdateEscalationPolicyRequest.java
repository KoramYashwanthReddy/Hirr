package com.hyrrapp.modules.support.escalation.dto;

import com.hyrrapp.modules.support.sla.dto.SlaPolicyScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class UpdateEscalationPolicyRequest {

    @NotBlank(message = "Policy name is required")
    private String name;

    private String description;

    @NotNull(message = "Policy scope is required")
    private SlaPolicyScope scope;

    private String companyId;

    @Builder.Default
    private List<String> matchingPriorities = new ArrayList<>();

    @Builder.Default
    private List<String> matchingSeverities = new ArrayList<>();

    @Builder.Default
    private List<String> matchingCategories = new ArrayList<>();

    @Builder.Default
    private List<EscalationTriggerType> matchingTriggerTypes = new ArrayList<>();

    @NotEmpty(message = "At least one escalation level is required")
    @Builder.Default
    private List<EscalationLevelDto> levels = new ArrayList<>();

    private String updateReason;
}

