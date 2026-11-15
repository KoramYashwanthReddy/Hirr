package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SatisfactionTrendDto {
    private String periodLabel; // e.g. "2026-11-10", "Week 45"
    private Double averageCsat;
    private Double averageCes;
    private Double responseRate;
    private Long responseCount;
    private Long repeatContactCount;
}

