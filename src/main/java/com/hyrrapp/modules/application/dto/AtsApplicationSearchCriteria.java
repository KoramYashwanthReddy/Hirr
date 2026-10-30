package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Filter, search, and pagination criteria for the Recruiter Applicant Tracking System (ATS).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtsApplicationSearchCriteria {

    private String search;
    private Long companyId;
    private Long jobId;
    private ApplicationStatus status;
    private Long assignedRecruiterId;
    private Long assignedHiringManagerId;
    private Boolean unassignedOnly;
    private String tag;
    private Boolean overdueOnly;
    private Boolean hasPendingReview;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate updatedFromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate updatedToDate;

    @Builder.Default
    private Integer page = 0;

    @Builder.Default
    private Integer size = 20;

    @Builder.Default
    private String sortBy = "createdAt";

    @Builder.Default
    private String sortDirection = "desc";
}

