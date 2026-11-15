package com.hyrrapp.modules.jobs.workplace;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Canonical aggregate employment arrangement & workplace conditions DTO for Module 17.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobWorkplaceArrangementDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private EmploymentType employmentType;
    private String employmentTypeDisplay; // e.g. "Full-time"
    private WorkMode workMode;
    private String workModeDisplay;       // e.g. "Remote", "Hybrid", "On-site"
    private WorkplaceLocationDto location;
    private WorkingConditionsDto workingConditions;
    private String policyVersion;
}

