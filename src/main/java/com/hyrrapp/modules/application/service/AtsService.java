package com.hyrrapp.modules.application.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.*;

/**
 * Service contract for Module 15: Applicant Tracking System (ATS) & Recruitment Pipeline Management.
 * Provides query, search, filtering, operational metrics, recruiter assignment, and bulk operations
 * over canonical application records with strict multi-tenant isolation.
 */
public interface AtsService {

    /**
     * Search, filter, and paginate applications for authorized recruiters and hiring managers.
     */
    PageResponse<JobApplicationResponse> searchApplications(AtsApplicationSearchCriteria criteria, String userEmail);

    /**
     * Retrieves detailed canonical application record for a recruiter with tenant verification.
     */
    JobApplicationResponse getApplicationDetails(Long id, String userEmail);

    /**
     * Retrieves operational pipeline metrics based on real canonical database records.
     */
    AtsPipelineMetricsResponse getPipelineMetrics(Long companyId, Long jobId, String userEmail);

    /**
     * Executes bulk status transitions on multiple applications through the Module 14 Lifecycle Engine.
     */
    AtsBulkOperationResponse executeBulkStatusTransition(AtsBulkStatusTransitionRequest request, String userEmail);

    /**
     * Executes bulk recruiter assignments across multiple applications with tenant validation.
     */
    AtsBulkOperationResponse executeBulkRecruiterAssignment(AtsBulkAssignmentRequest request, String userEmail);

    /**
     * Assigns a single application to an authorized recruiter.
     */
    JobApplicationResponse assignRecruiter(Long id, RecruiterAssignmentRequest request, String userEmail);

    /**
     * Removes recruiter assignment from an application.
     */
    JobApplicationResponse unassignRecruiter(Long id, String notes, String userEmail);
}

