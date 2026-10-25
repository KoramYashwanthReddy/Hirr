package com.hyrrapp.profile.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPreferenceDto {
    private Long id;
    private Long userId;
    private String jobCategory;
    private Set<String> desiredJobTitles;
    private Set<String> workModes;
    private Set<String> preferredLocations;
    private Set<String> employmentTypes;
    private BigDecimal salaryMin;
    private BigDecimal salaryMax;
    private String salaryCurrency;
    private Boolean preferNotToSpecifySalary;
    private String noticePeriod;
    private String expectedSalary;
    private String startDate;
    private String visibility;
    private String careerObjective;
    private String targetIndustry;
    private String preferredSeniority;
    private Boolean willingToRelocate;
    private String workAuthorization;
    private String compensationPeriod;
    private String recruiterAvailability;
    private String preferredContactMethod;
    private String availableTimeWindow;
    private String timeZone;
    private String contactPhone;
    private String availabilityNotes;
}
