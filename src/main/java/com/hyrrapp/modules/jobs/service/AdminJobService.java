package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Authoritative Application Service for Module 15:
 * Admin Job Operations & Company-Scoped Controls.
 */
public interface AdminJobService {

    /**
     * Retrieves aggregated KPIs and recent jobs scoped strictly to the Admin's authorized companies.
     */
    AdminJobDashboardDto getDashboard(UserPrincipal principal, Long requestedCompanyId);

    /**
     * Returns the list of companies the Admin is explicitly authorized to view/manage.
     */
    List<CompanyScopeDto> getAuthorizedCompanies(UserPrincipal principal);

    /**
     * Company-scoped search, multi-filter, and pagination across authorized job postings.
     */
    PageResponse<AdminJobSummaryDto> searchJobs(UserPrincipal principal, Long requestedCompanyId, String query,
                                               String status, String department, String location, String jobType,
                                               Pageable pageable);

    /**
     * Comprehensive inspection of a job posting, ensuring company-scope tenant isolation.
     */
    AdminJobDetailDto getJobDetail(Long jobId, UserPrincipal principal);

    /**
     * Executes authorized lifecycle or administrative moderation action (e.g., publish, pause, resume,
     * close, reopen, approve, reject, suspend, restore) with strict state transition validation and audit logging.
     */
    AdminJobDetailDto performLifecycleAction(Long jobId, AdminJobActionRequest request, UserPrincipal principal);

    /**
     * Retrieves moderation reports associated with a specific authorized job.
     */
    List<ModerationReportResponse> getJobModerationReports(Long jobId, UserPrincipal principal);

    /**
     * Retrieves the company-scoped moderation queue of jobs requiring review or action.
     */
    PageResponse<ModerationReportResponse> getModerationQueue(UserPrincipal principal, Long requestedCompanyId,
                                                             String status, String query, Pageable pageable);

    /**
     * Records a formal moderation decision on a reported job (under review, resolved, dismissed, suspend, escalate).
     */
    ModerationReportResponse takeModerationDecision(Long reportId, AdminJobModerationDecisionRequest request,
                                                    UserPrincipal principal);

    /**
     * Retrieves administrative audit history for the authorized company's job.
     */
    PageResponse<AuditLogResponse> getJobAuditLogs(Long jobId, UserPrincipal principal, Pageable pageable);
}
