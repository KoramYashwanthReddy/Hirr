package com.hyrrapp.modules.resumeintelligence.timeline.model;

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
public class TimelineRoleRecord {
    private String recordId;
    private int orderIndex;
    private String companyName;
    private String jobTitle;
    private String rawDateRange;
    private ParsedTimelineDate startDate;
    private ParsedTimelineDate endDate;
    private int durationMonths;
    private String durationDisplay;
    private boolean isCurrent;
    private TimelineCalculationStatus status;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

