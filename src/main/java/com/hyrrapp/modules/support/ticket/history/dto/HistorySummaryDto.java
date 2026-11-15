package com.hyrrapp.modules.support.ticket.history.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistorySummaryDto {
    private int totalHistoryRecords;
    private int totalResolutions;
    private int customerVisibleRecords;
    private int internalOnlyRecords;
    private List<ActivityTypeDefinitionDto> activityTypes;
    private List<String> resolutionCategories;
    private List<String> resolutionMethods;
    private List<String> securityInvariants;
}

