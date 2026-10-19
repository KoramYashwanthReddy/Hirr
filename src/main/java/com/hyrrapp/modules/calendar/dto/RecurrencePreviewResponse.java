package com.hyrrapp.modules.calendar.dto;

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
public class RecurrencePreviewResponse {

    @Builder.Default
    private List<OccurrencePreviewDto> occurrences = new ArrayList<>();

    private int totalOccurrences;
    private int holidayAdjustmentsCount;
    private String rrule;
    private String description;
}
