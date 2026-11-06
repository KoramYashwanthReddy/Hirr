package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 22: Brief summary of an active job eligible for resume alignment analysis.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EligibleJobSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String title;
    private String company;
    private String location;
    private String employmentType;
    private String experienceLevel;
    private String requiredSkillsPreview;
}

