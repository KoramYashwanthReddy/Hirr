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
public class ProjectDto {
    private Long id;

    @NotBlank(message = "Project title is required")
    @Size(max = 150, message = "Title must not exceed 150 characters")
    private String title;

    @Size(max = 4000, message = "Description must not exceed 4000 characters")
    private String description;

    @Size(max = 255, message = "Project URL must not exceed 255 characters")
    private String projectUrl;

    @Size(max = 20, message = "Start month must not exceed 20 characters")
    private String startMonth;

    private Integer startYear;

    @Size(max = 20, message = "End month must not exceed 20 characters")
    private String endMonth;

    private Integer endYear;

    private Boolean currentlyWorking;

    @Size(max = 500, message = "Skills must not exceed 500 characters")
    private String skills;
}
