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
public class TimelineCoverageInterval {
    private LocalDate startDate;
    private LocalDate endDate;
    private int durationMonths;
    private String primaryRoleRecordId;
}

