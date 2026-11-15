package com.hyrrapp.modules.support.sla.dto;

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
public class UpdateSlaPolicyRequest {

    private String name;
    private String description;
    private boolean isDefault;

    @Builder.Default
    private SlaMatchingConditionsDto matchingConditions = new SlaMatchingConditionsDto();

    @Builder.Default
    private List<SlaCommitmentDto> commitments = new ArrayList<>();

    private String changeReason;
}

