package com.hyrrapp.modules.resumeintelligence.timeline.dto;

import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineOverallStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeEmploymentTimelineProfileDto {
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private TimelineOverallStatus status;

    private int grossDurationMonths;
    private String grossDurationDisplay;

    private int distinctDurationMonths;
    private String distinctDurationDisplay;

    private int rolesCount;
    private int overlapsCount;
    private int gapsCount;
    private int excludedRolesCount;

    @Builder.Default
    private List<TimelineRoleRecordDto> roles = new ArrayList<>();

    @Builder.Default
    private List<TimelineOverlapRecordDto> overlaps = new ArrayList<>();

    @Builder.Default
    private List<TimelineGapRecordDto> gaps = new ArrayList<>();

    @Builder.Default
    private List<TimelineRoleRecordDto> excludedRoles = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private LocalDate referenceDate;
    private LocalDateTime calculatedAt;
    private long durationMs;
}

