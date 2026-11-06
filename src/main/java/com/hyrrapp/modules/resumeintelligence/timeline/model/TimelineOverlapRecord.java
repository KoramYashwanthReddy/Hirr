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
public class TimelineOverlapRecord {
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

