package com.hyrrapp.modules.resumeintelligence.timeline.dto;

import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineCalculationStatus;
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
public class TimelineRoleRecordDto {
    private String recordId;
    private int orderIndex;
    private String companyName;
    private String jobTitle;
    private String rawDateRange;
    private ParsedTimelineDateDto startDate;
    private ParsedTimelineDateDto endDate;
    private int durationMonths;
    private String durationDisplay;
    private boolean isCurrent;
    private TimelineCalculationStatus status;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

