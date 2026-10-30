package com.hyrrapp.modules.application.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobApplicationService {

    JobApplicationResponse createApplication(JobApplicationCreateRequest request, String userEmail);

    PageResponse<JobApplicationResponse> getMyApplications(String userEmail, Pageable pageable);

    JobApplicationResponse getMyApplicationById(Long id, String userEmail);

    JobApplicationResponse updateMyApplication(Long id, JobApplicationUpdateRequest request, String userEmail);

    void deleteMyApplication(Long id, String userEmail);

    PageResponse<JobApplicationResponse> getAllApplicationsForAdmin(Pageable pageable);

    PageResponse<JobApplicationResponse> getAllApplicationsForAdmin(Long jobId, Pageable pageable);

    // ─── ADMIN APPLICATIONS AUDIT & DETAILS API BACKEND ───
    ApplicationAuditSummaryResponse getAuditSummary();

    ApplicationsAuditAnalyticsResponse getAuditAnalytics();

    ApplicationFullDetailsResponse getFullDetails(Long id);

    List<ContactTemplateResponse> getContactTemplates();

    void contactCandidate(Long id, ContactCandidateRequest request, String senderEmail);

    ApplicationFullDetailsResponse advanceStage(Long id, String username);

    ApplicationFullDetailsResponse rejectApplication(Long id, String username);

    ApplicationFullDetailsResponse addNote(Long id, String noteText, String username);

    ApplicationFullDetailsResponse updateStatusAdmin(Long id, ApplicationStatus status, String username);

    void deleteApplicationAdmin(Long id, String username);

    // ─── MODULE 21 JOB APPLICATION LIFECYCLE CONTRACTS ───
    JobApplicationResponse applyForJob(Long jobId, JobApplicationSubmissionRequest request, String userEmail);

    default JobApplicationResponse applyForJob(Long jobId, JobApplicationSubmissionRequest request,
                                                String userEmail, String idempotencyKey) {
        return applyForJob(jobId, request, userEmail);
    }

    ApplicationEligibilityResponse checkEligibility(Long jobId, String userEmail);

    JobApplicationResponse withdrawApplication(Long id, ApplicationWithdrawalRequest request, String userEmail);

    PageResponse<JobApplicationResponse> getApplicationsForRecruiter(Long companyId, Long jobId, ApplicationStatus status, Pageable pageable, String userEmail);

    JobApplicationResponse getRecruiterApplicationById(Long id, String userEmail);

    JobApplicationResponse updateStatusByRecruiter(Long id, ApplicationStatusTransitionRequest request, String userEmail);
}

