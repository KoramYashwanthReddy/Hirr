package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateJobRequest {

    @NotBlank(message = "Job title is required")
    private String title;

    private String subtitle;

    @NotBlank(message = "Company is required")
    private String company;

    private String companyDomain;

    @NotBlank(message = "Location is required")
    private String location;

    private String employmentType;
    private String department;
    private String experienceLevel;
    private String applicationDeadline;
    private String status;
    private String description;
    private String salaryRange;
    private String responsibilities;
    private String postedBy;
    private Integer openingsCount;
    private String contactEmail;
    private String skills;
    private String notificationEmail;

    @Builder.Default
    private Boolean requireResume = true;

    @Builder.Default
    private Boolean autoReply = true;
}
