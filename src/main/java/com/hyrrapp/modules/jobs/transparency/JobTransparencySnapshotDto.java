package com.hyrrapp.modules.jobs.transparency;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.compensation.JobCompensationDto;
import com.hyrrapp.modules.jobs.information.JobInformationHandlingDto;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsDto;
import com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized Consolidated Transparency Snapshot for Module 20.
 * Harmonizes salary, employment conditions, requirements, and quality states
 * across Search Cards, Recommendation Feeds, and Job Details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobTransparencySnapshotDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String title;
    private String company;

    // Canonical sub-domain transparency models
    private JobCompensationDto compensation;
    private JobWorkplaceArrangementDto workplaceArrangement;
    private JobRequirementsDto requirementsSummary;
    private JobInformationHandlingDto informationHandling;

    // Unified public presentation labels (identical across cards and details)
    private String publicSalaryLabel;
    private String publicWorkplaceLabel;
    private String publicEmploymentTypeLabel;
    private String publicExperienceLabel;

    private Boolean isCrossSurfaceConsistent;
    private String policyVersion;
}

