package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Encapsulates an individual employment history interval on a candidate profile (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmploymentPeriodDto {
    private String title;
    private String companyName;
    private String employmentType; // FULL_TIME, CONTRACT, PART_TIME, INTERNSHIP
    private Integer startYear;
    private Integer startMonth; // 1 - 12
    private Integer endYear;
    private Integer endMonth; // 1 - 12
    @Builder.Default
    private Boolean currentlyWorking = false;
    @Builder.Default
    private List<String> skillsUsed = new ArrayList<>();
    private String description;
}

