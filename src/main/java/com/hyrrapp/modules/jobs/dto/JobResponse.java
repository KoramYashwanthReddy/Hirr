package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standardized Canonical Response DTO for recruitment job postings across all workspaces.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobResponse {

    private Long id;

    private String reqCode;

    private Long companyId;

    private String company;

    private String companyDomain;

    private String title;

    private String subtitle;

    private String department;

    private String location;

    private String workMode;

    private String employmentType;

    private String experienceLevel;

    private String salaryRange;

    private String currency;

    private Double salaryMin;

    private Double salaryMax;

    private String status;

    private Integer openingsCount;

    private Integer applicationsCount;

    private Integer viewsCount;

    private Integer savedCount;

    private String description;

    private String responsibilities;

    private String skills;

    private String requirements;

    private String postedBy;

    private String contactEmail;

    private String notificationEmail;

    private String applicationDeadline;

    private Boolean requireResume;

    private Boolean autoReply;

    private Long dynamicFormId;

    private Integer formVersion;

    private Long version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private String createdOnFormatted;
}
