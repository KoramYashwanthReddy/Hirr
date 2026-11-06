package com.hyrrapp.modules.resumeintelligence.timeline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimelineGapRecord {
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

