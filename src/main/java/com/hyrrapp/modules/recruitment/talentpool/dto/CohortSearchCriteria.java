package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CohortSearchCriteria {

    private String keywords;
    private List<String> skills;
    private String location;
    private String workMode;
    private Integer minYearsExperience;
    private Integer maxYearsExperience;
    private Integer appliedBeforeDays;
    private String pastApplicationOutcome;
    private String tag;
}

