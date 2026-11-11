package com.hyrrapp.modules.fraudqueue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationCaseDetailDto {
    private InvestigationCaseDto investigationCase;
    private List<CaseAlertDto> alerts;
    private List<CaseNoteDto> notes;
    private List<CaseDecisionDto> decisions;
    private List<EnforcementActionDto> enforcementActions;
}

