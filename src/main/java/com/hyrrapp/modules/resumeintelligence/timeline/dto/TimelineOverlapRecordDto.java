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
public class TimelineOverlapRecordDto {
    private String roleAId;
    private String roleBId;
    private String companyA;
    private String companyB;
    private String titleA;
    private String titleB;
    private LocalDate overlapStart;
    private LocalDate overlapEnd;
    private int overlapMonths;
    private String durationDisplay;
    private String explanation;
}

