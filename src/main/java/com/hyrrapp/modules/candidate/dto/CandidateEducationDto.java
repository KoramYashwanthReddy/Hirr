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
public class CandidateEducationDto {

    private Long id;

    @NotBlank(message = "Institution is required")
    @Size(max = 100, message = "Institution cannot exceed 100 characters")
    private String institution;

    @NotBlank(message = "Degree or qualification is required")
    @Size(max = 100, message = "Degree cannot exceed 100 characters")
    private String degree;

    @Size(max = 100, message = "Field of study cannot exceed 100 characters")
    private String fieldOfStudy;

    private Integer startYear;
    private Integer endYear;

    @Size(max = 50, message = "Grade cannot exceed 50 characters")
    private String grade;

    @Size(max = 2000, message = "Description cannot exceed 2000 characters")
    private String description;

    private Integer displayOrder;
}
