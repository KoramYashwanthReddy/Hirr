package com.hyrrapp.modules.hiringmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionUpdateRequest {

    @NotBlank(message = "Job title is required")
    @Size(max = 255, message = "Job title cannot exceed 255 characters")
    private String title;

    @NotBlank(message = "Department is required")
    @Size(max = 100, message = "Department cannot exceed 100 characters")
    private String department;

    @NotBlank(message = "Hiring justification is required")
    private String justification;

    private String employmentType;

    private String workArrangement;

    private String location;

    @Positive(message = "Openings count must be at least 1")
    private Integer openingsCount;

    private String experienceLevel;

    private String salaryRange;

    private String requiredSkills;

    private String preferredQualifications;

    private LocalDate targetHiringDate;

    private String priority;

    private String approvalPolicy;

    private Long assignedRecruiterId;

    private String assignedRecruiterName;

    private Long version;
}
