package com.hyrrapp.modules.jobs.security;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

/**
 * Authoritative single source of truth for Jobs-domain authorization, RBAC,
 * tenant isolation, and resource ownership enforcement.
 */
public interface JobAuthorizationService {

    /**
     * Determines whether the actor can view this specific job posting.
     * Public active jobs are visible to anyone.
     * Non-public jobs require ownership, company membership, or admin role.
     */
    boolean canViewJob(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can view the job; throws UnauthorizedException or ResourceNotFoundException.
     */
    void checkCanViewJob(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can create a job for the specified company (or individual).
     */
    void checkCanCreateJob(Long targetCompanyId, UserPrincipal principal);

    /**
     * Asserts that the actor can edit or update this job posting.
     */
    void checkCanEditJob(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can submit this job for approval.
     */
    void checkCanSubmitForApproval(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can approve or reject this job requisition.
     * Only Company Owner, Company Admin, or Platform Admin can approve.
     */
    void checkCanApproveOrRejectJob(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can publish or schedule publication for this job.
     */
    void checkCanPublishOrScheduleJob(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can pause, resume, close, or reopen this job.
     */
    void checkCanManageLifecycle(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can delete or archive this job.
     */
    void checkCanDeleteJob(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor belongs to the specified companyId (or is admin/superadmin).
     */
    void enforceCompanyAccess(Long companyId, UserPrincipal principal, String capability);

    /**
     * Asserts that the actor can view applications for this job.
     */
    void checkCanViewApplications(JobPosting job, UserPrincipal principal);

    /**
     * Asserts that the actor can view internal analytics/stats for this company or user.
     */
    void checkCanViewAnalytics(Long targetCompanyId, Long targetUserId, UserPrincipal principal);

    /**
     * Asserts that the actor can activate, schedule, or cancel promotions for this job.
     */
    void checkCanPromoteJob(JobPosting job, UserPrincipal principal);
}
