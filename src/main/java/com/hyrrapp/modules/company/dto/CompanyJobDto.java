package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyJobDto {

    private Long id;
    private String reqCode;
    @NotBlank(message = "Job title is required")
    @Size(max = 160, message = "Job title must be 160 characters or fewer")
    private String title;
    private String department;
    private String location;
    private String workMode;
    private String employmentType;
    private String experienceLevel;
    @Min(value = 1, message = "Openings count must be at least 1")
    private Integer openingsCount;
    private Integer applicationsCount;
    private String status;
    private String createdOnFormatted;
    private LocalDateTime createdAt;
    private String salaryRange;
    private String currency;
    private Double salaryMin;
    private Double salaryMax;
    private Boolean displaySalary;
    private Boolean allowOnline;
    private Boolean allowReferrals;
    private String description;
    private String responsibilities;
    private String requirements;
    private String postedBy;
    private String contactEmail;
    private Long dynamicFormId;
    private Integer formVersion;
    private Long version;
    private Map<String, Integer> statusBreakdown;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long assignedHiringManagerId;
    private String assignedHiringManagerName;
    private LocalDateTime publishedAt;
    private LocalDateTime expiresAt;
    private String approvalStatus;
    private Boolean isExpiringSoon;
}
