package com.hyrrapp.modules.candidate.dto;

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
public class CandidateProjectDto {

    private Long id;

    @NotBlank(message = "Project title is required")
    @Size(max = 100, message = "Project title cannot exceed 100 characters")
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
