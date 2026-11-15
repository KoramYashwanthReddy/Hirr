package com.hyrrapp.modules.support.ticket.priority.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassificationOptionsDto {
    private List<PriorityDefinitionDto> priorities;
    private List<SeverityDefinitionDto> severities;
    private List<UrgencyDefinitionDto> urgencies;
    private List<ImpactDefinitionDto> impacts;
}

