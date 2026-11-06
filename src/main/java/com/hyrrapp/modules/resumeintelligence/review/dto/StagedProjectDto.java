package com.hyrrapp.modules.resumeintelligence.review.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedProjectDto {
    private Long id;

    @Size(max = 120, message = "Project title cannot exceed 120 characters")
    private String title;

    @Size(max = 2000, message = "Description cannot exceed 2000 characters")
    private String description;

    @Size(max = 100, message = "Role cannot exceed 100 characters")
    private String role;

    @Size(max = 500, message = "Technologies cannot exceed 500 characters")
    private String technologies;

    @Size(max = 500, message = "Project URL cannot exceed 500 characters")
    private String projectUrl;

    private Integer startYear;
    private Integer endYear;
}

