package com.hyrrapp.modules.resumeintelligence.timeline.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimelineGapRecordDto {
    private String prevRoleRecordId;
    private String nextRoleRecordId;
    private String prevCompany;
    private String nextCompany;
    private LocalDate gapStart;
    private LocalDate gapEnd;
    private int gapMonths;
    private String durationDisplay;
    private String explanation;
}

