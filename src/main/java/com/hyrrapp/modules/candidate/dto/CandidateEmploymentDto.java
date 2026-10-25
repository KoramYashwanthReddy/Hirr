package com.hyrrapp.modules.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEmploymentDto {

    private Long id;

    @NotBlank(message = "Company name is required")
    @Size(max = 100, message = "Company name cannot exceed 100 characters")
    private String companyName;

    @NotBlank(message = "Job title is required")
    @Size(max = 100, message = "Job title cannot exceed 100 characters")
    private String jobTitle;

    @Size(max = 50, message = "Employment type cannot exceed 50 characters")
    private String employmentType;

    @Size(max = 100, message = "Location cannot exceed 100 characters")
    private String location;

    private LocalDate startDate;
    private LocalDate endDate;

    @Builder.Default
    private Boolean current = false;

    @Size(max = 2000, message = "Description cannot exceed 2000 characters")
    private String description;

    @Size(max = 1000, message = "Achievements cannot exceed 1000 characters")
    private String achievements;

    private Integer displayOrder;
}
