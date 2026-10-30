package com.hyrrapp.modules.hiringmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionCreateRequest {

    private Long companyId;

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
    @Builder.Default
    private Integer openingsCount = 1;

    private Integer headcountApproved;

    private BigDecimal allocatedBudget;

    @Builder.Default
    private String currency = "USD";

    private BigDecimal minSalary;

    private BigDecimal maxSalary;

    private Integer minExperienceYears;

    private Integer maxExperienceYears;

    private String educationRequirements;

    private String team;

    private String experienceLevel;

    private String salaryRange;

    private String requiredSkills;

    private String preferredQualifications;

    private LocalDate targetHiringDate;

    @Builder.Default
    private String priority = "MEDIUM";

    @Builder.Default
    private String approvalPolicy = "STANDARD";

    private Long assignedRecruiterId;

    private String assignedRecruiterName;

    private Long workflowTemplateId;

    private List<RequisitionApprovalStageDto> customStages;
}
