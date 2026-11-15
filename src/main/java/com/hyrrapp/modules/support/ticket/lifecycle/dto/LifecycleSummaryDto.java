package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LifecycleSummaryDto {
    private int totalStatuses;
    private int totalTransitions;
    private int terminalStatuses;
    private int activeStatuses;
    private int activeTransitions;
    private List<StatusDefinitionDto> statuses;
    private List<AllowedTransitionDto> transitions;
    private List<String> securityInvariants;
}

