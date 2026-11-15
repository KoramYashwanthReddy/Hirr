package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaPolicyDto {

    private String id;
    private String name;
    private String description;
    private SlaPolicyStatus status;
    private SlaPolicyScope scope;
    private String tenantId;
    private int version;
    private boolean isDefault;

    @Builder.Default
    private SlaMatchingConditionsDto matchingConditions = new SlaMatchingConditionsDto();

    @Builder.Default
    private List<SlaCommitmentDto> commitments = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;
    private Instant activatedAt;
    private Instant deactivatedAt;
    private String createdBy;
    private String lastUpdatedBy;
}

