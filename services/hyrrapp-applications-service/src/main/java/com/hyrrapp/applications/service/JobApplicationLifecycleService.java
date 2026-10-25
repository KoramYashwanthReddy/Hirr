package com.hyrrapp.applications.service;

import com.hyrrapp.applications.dto.*;
import com.hyrrapp.applications.model.ApplicationStatus;
import com.hyrrapp.common.api.PageResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobApplicationLifecycleService {

    JobApplicationResponse submitApplication(Long jobId,
                                             JobApplicationSubmissionRequest request,
                                             Long candidateUserId,
                                             String candidateEmail,
                                             String candidateName,
                                             String idempotencyKey);

    PageResponse<JobApplicationResponse> getMyApplications(Long candidateUserId, Pageable pageable);

    JobApplicationResponse getMyApplicationById(Long id, Long candidateUserId);

    JobApplicationResponse withdrawApplication(Long id,
                                               ApplicationWithdrawalRequest request,
                                               Long candidateUserId,
                                               String candidateEmail);

    PageResponse<JobApplicationResponse> getApplicationsForRecruiter(Long companyId,
                                                                   Long jobId,
                                                                   ApplicationStatus status,
                                                                   Pageable pageable,
                                                                   Long recruiterId,
                                                                   String recruiterRole);

    JobApplicationResponse getRecruiterApplicationById(Long id,
                                                      Long companyId,
                                                      Long recruiterId,
                                                      String recruiterRole);

    JobApplicationResponse updateStatusByRecruiter(Long id,
                                                   ApplicationStatusTransitionRequest request,
                                                   Long recruiterId,
                                                   String recruiterEmail,
                                                   Long companyId,
                                                   String recruiterRole);

    List<ApplicationStatusHistoryDto> getApplicationHistory(Long id,
                                                            Long companyId,
                                                            Long actorId,
                                                            String actorRole);

    long getApplicationCountForJob(Long jobId);

    boolean hasCandidateApplied(Long userId, Long jobId);
}
