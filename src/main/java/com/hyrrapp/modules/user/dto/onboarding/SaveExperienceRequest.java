package com.hyrrapp.modules.user.dto.onboarding;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveExperienceRequest {

    @NotBlank(message = "Experience level is required")
    private String experienceLevel;

    @Size(max = 100, message = "Job title must not exceed 100 characters")
    private String currentJobTitle;

    @Size(max = 100, message = "Company name must not exceed 100 characters")
    private String currentCompany;

    private BigDecimal yearsOfExperience;
}
