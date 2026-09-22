package com.hyrrapp.modules.user.dto.onboarding;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveJobPreferencesRequest {

    @NotEmpty(message = "At least one desired job title is required")
    @Size(max = 5, message = "You can select up to 5 desired job titles")
    private List<String> desiredJobTitles;

    @NotBlank(message = "Job category is required")
    private String jobCategory;

    @NotEmpty(message = "At least one work mode must be selected")
    private List<String> workModes;

    @NotEmpty(message = "At least one preferred location must be selected")
    private List<String> preferredLocations;

    @NotEmpty(message = "At least one employment type must be selected")
    private List<String> employmentTypes;

    private BigDecimal salaryMin;
    private BigDecimal salaryMax;
    private String salaryCurrency;
    private Boolean preferNotToSpecifySalary;
}
