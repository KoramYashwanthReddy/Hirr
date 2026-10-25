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
public class EducationDto {
    private Long id;

    @NotBlank(message = "School name is required")
    @Size(max = 150, message = "School name must not exceed 150 characters")
    private String school;

    @Size(max = 100, message = "Degree must not exceed 100 characters")
    private String degree;

    @Size(max = 100, message = "Field of study must not exceed 100 characters")
    private String fieldOfStudy;

    private Integer startYear;
    private Integer endYear;

    @Size(max = 50, message = "Grade must not exceed 50 characters")
    private String grade;

    @Size(max = 1000, message = "Activities must not exceed 1000 characters")
    private String activities;

    @Size(max = 4000, message = "Description must not exceed 4000 characters")
    private String description;
}
