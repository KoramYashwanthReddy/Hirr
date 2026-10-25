package com.hyrrapp.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperienceDto {
    private Long id;

    @NotBlank(message = "Job title is required")
    @Size(max = 150, message = "Title must not exceed 150 characters")
    private String title;

    @Size(max = 50, message = "Employment type must not exceed 50 characters")
    private String employmentType;

    @NotBlank(message = "Company name is required")
    @Size(max = 150, message = "Company name must not exceed 150 characters")
    private String companyName;

    @Size(max = 100, message = "Location must not exceed 100 characters")
    private String location;

    @Size(max = 50, message = "Location type must not exceed 50 characters")
    private String locationType;

    private Boolean currentlyWorking;

    @Size(max = 20, message = "Start month must not exceed 20 characters")
    private String startMonth;

    private Integer startYear;

    @Size(max = 20, message = "End month must not exceed 20 characters")
    private String endMonth;

    private Integer endYear;

    @Size(max = 4000, message = "Description must not exceed 4000 characters")
    private String description;

    @Size(max = 500, message = "Skills must not exceed 500 characters")
    private String skills;
}
