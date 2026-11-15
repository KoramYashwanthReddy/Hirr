package com.hyrrapp.modules.jobs.workplace;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized Working Conditions DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WorkingConditionsDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String workingHours;        // e.g. "40 hrs/week", "Flexible"
    private String shiftArrangement;    // e.g. "Day shift", "Rotational", "US Shift"
    private String travelRequirement;   // e.g. "No travel", "Up to 20%", "Frequent"
    private String onCallExpectation;   // e.g. "Not required", "Weekend rotation"
    private String hybridAttendance;    // e.g. "3 days in office", "Flexible attendance"
    private String contractDuration;    // e.g. "6 months", "1 year"
}

