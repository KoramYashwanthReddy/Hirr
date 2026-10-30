package com.hyrrapp.modules.hiringmanager.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionResponse {

    private Long id;
    private String requisitionNumber;
    private Long companyId;
    private String companyName;
    private String department;
    private Long hiringManagerId;
    private String hiringManagerName;
    private String hiringManagerEmail;
    private String title;
    private String justification;
    private String employmentType;
    private String workArrangement;
    private String location;
    private Integer openingsCount;
    private Integer headcountApproved;
    private Integer headcountFilled;
    private Integer remainingHeadcount;
    private BigDecimal allocatedBudget;
    private String currency;
    private BigDecimal minSalary;
    private BigDecimal maxSalary;
    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private String educationRequirements;
    private String team;
    private Integer currentApprovalStage;
    private Integer totalApprovalStages;
    private String experienceLevel;
    private String salaryRange;
    private String requiredSkills;
    private String preferredQualifications;
    private LocalDate targetHiringDate;
    private String priority;
    private String status;
    private String approvalPolicy;
    private Long jobPostingId;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long reviewerId;
    private String reviewerName;
    private String reviewerNotes;
    private String changesFeedback;
    private LocalDateTime submittedAt;
    private LocalDateTime decisionAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;

    private List<RequisitionApprovalStageDto> approvalStages;

    /**
     * Set of actions that the authenticated caller is permitted to perform on this requisition.
     */
    private List<String> allowedActions;
}
