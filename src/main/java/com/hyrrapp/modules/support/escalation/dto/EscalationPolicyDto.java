package com.hyrrapp.modules.support.escalation.dto;

import com.hyrrapp.modules.support.sla.dto.SlaPolicyScope;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class EscalationPolicyDto {

    private String id;
    private String name;
    private String description;
    private SlaPolicyScope scope;
    private String companyId;
    private SlaPolicyStatus status;
    private int version;

    @Builder.Default
    private List<String> matchingPriorities = new ArrayList<>();

    @Builder.Default
    private List<String> matchingSeverities = new ArrayList<>();

    @Builder.Default
    private List<String> matchingCategories = new ArrayList<>();

    @Builder.Default
    private List<EscalationTriggerType> matchingTriggerTypes = new ArrayList<>();

    @Builder.Default
    private List<EscalationLevelDto> levels = new ArrayList<>();

    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;
}

