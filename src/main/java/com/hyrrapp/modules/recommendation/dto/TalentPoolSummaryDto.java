package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Summary DTO describing an available or dynamically derived talent pool (Module 18).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TalentPoolSummaryDto {

    private String poolId;
    private String poolName;
    private String category;
    private String description;

    @Builder.Default
    private List<String> primarySkills = new ArrayList<>();

    private Long candidateCount;
    private Double avgExperienceYears;
    private Long activeApplicantsCount;
    private String icon;
}
