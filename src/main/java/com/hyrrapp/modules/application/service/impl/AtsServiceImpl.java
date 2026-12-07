package com.hyrrapp.modules.application.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.service.AtsService;
import com.hyrrapp.modules.application.service.RecruitmentPipelineService;
import com.hyrrapp.modules.application.specification.AtsApplicationSpecification;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AtsServiceImpl implements AtsService {

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.of(
            "createdat", "createdAt",
            "updatedat", "updatedAt",
            "applieddate", "appliedDate",
            "status", "status",
            "jobtitle", "jobTitle",
            "candidatename", "candidateNameSnapshot",
            "candidatenamefirst", "candidateNameSnapshot",
            "candidatename_snapshot", "candidateNameSnapshot"
    );

    private static final Set<ApplicationStatus> ACTIVE_STATUSES = Set.of(
            ApplicationStatus.APPLIED,
            ApplicationStatus.SCREENING,
            ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.OFFER
    );

    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final ApplicationLifecycleEngine applicationLifecycleEngine;
    private final RecruitmentPipelineService recruitmentPipelineService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService fairHiringService;

    public void setFairHiringService(com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService fairHiringService) {
        this.fairHiringService = fairHiringService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> searchApplications(AtsApplicationSearchCriteria criteria, String userEmail) {
        User recruiter = resolveUser(userEmail);
        if (criteria == null) {
            criteria = new AtsApplicationSearchCriteria();
        }

        Long targetCompanyId = criteria.getJobId() != null
                ? applicationRecruiterAuthorization.resolveJobCompanyId(criteria.getJobId(), criteria.getCompanyId())
                : resolveAuthoritativeCompanyId(criteria.getCompanyId(), recruiter);

        applicationRecruiterAuthorization.authorizeCompany(targetCompanyId, userEmail, "VIEW_APPLICATIONS");

        Pageable pageable = buildPageable(criteria);
        Long recruiterScope = applicationRecruiterAuthorization.assignedRecruiterScope(targetCompanyId, userEmail);
        Specification<JobApplication> spec = AtsApplicationSpecification.build(targetCompanyId, criteria, recruiterScope);

        Page<JobApplication> page = jobApplicationRepository.findAll(spec, pageable);
        log.debug("ATS retrieved {} applications for company ID {} on page {}",
                page.getNumberOfElements(), targetCompanyId, page.getNumber());

        org.springframework.data.domain.Page<JobApplicationResponse> mappedPage = page.map(app -> {
            JobApplicationResponse resp = JobApplicationResponse.fromEntity(app);
            return fairHiringService != null ? fairHiringService.maskApplicationResponse(resp, app, userEmail) : resp;
        });
        return PageResponse.of(mappedPage);
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse getApplicationDetails(Long id, String userEmail) {
        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "VIEW_APPLICATIONS");
        JobApplicationResponse response = JobApplicationResponse.fromEntity(application);
        return fairHiringService != null ? fairHiringService.maskApplicationResponse(response, application, userEmail) : response;
    }

    @Override
    @Transactional(readOnly = true)
    public AtsPipelineMetricsResponse getPipelineMetrics(Long companyId, Long jobId, String userEmail) {
        User recruiter = resolveUser(userEmail);
        Long targetCompanyId = jobId != null
                ? applicationRecruiterAuthorization.resolveJobCompanyId(jobId, companyId)
                : resolveAuthoritativeCompanyId(companyId, recruiter);

        applicationRecruiterAuthorization.authorizeCompany(targetCompanyId, userEmail, "VIEW_APPLICATIONS");
        if (applicationRecruiterAuthorization.assignedRecruiterScope(targetCompanyId, userEmail) != null) {
            throw new AccessDeniedException("Company-wide application metrics require broader recruitment authority");
        }

        long total;
        Map<String, Long> statusDist = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusDist.put(status.name(), 0L);
        }

        List<Object[]> rows;
        long unassigned;
        long overdue;
        long recentlySubmitted;

        LocalDateTime fourteenDaysAgo = LocalDateTime.now().minusDays(14);
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);

        if (jobId != null) {
            total = jobApplicationRepository.countByJobId(jobId);
            rows = jobApplicationRepository.findStatusDistributionByJobId(jobId);
            unassigned = jobApplicationRepository.countByJobIdAndAssignedRecruiterIdIsNull(jobId);
            overdue = jobApplicationRepository.countByJobIdAndStatusInAndUpdatedAtBefore(jobId, ACTIVE_STATUSES, fourteenDaysAgo);
            recentlySubmitted = jobApplicationRepository.countByJobIdAndCreatedAtAfter(jobId, sevenDaysAgo);
        } else {
            total = jobApplicationRepository.countByCompanyId(targetCompanyId);
            rows = jobApplicationRepository.findStatusDistributionByCompanyId(targetCompanyId);
            unassigned = jobApplicationRepository.countByCompanyIdAndAssignedRecruiterIdIsNull(targetCompanyId);
            overdue = jobApplicationRepository.countByCompanyIdAndStatusInAndUpdatedAtBefore(targetCompanyId, ACTIVE_STATUSES, fourteenDaysAgo);
            recentlySubmitted = jobApplicationRepository.countByCompanyIdAndCreatedAtAfter(targetCompanyId, sevenDaysAgo);
        }

        if (rows != null) {
            for (Object[] row : rows) {
                if (row.length >= 2 && row[0] != null) {
                    String statusName = row[0] instanceof ApplicationStatus
                            ? ((ApplicationStatus) row[0]).name()
                            : String.valueOf(row[0]);
                    long count = ((Number) row[1]).longValue();
                    statusDist.put(statusName, count);
                }
            }
        }

        long appliedCount = statusDist.getOrDefault(ApplicationStatus.APPLIED.name(), 0L);
        long screeningCount = statusDist.getOrDefault(ApplicationStatus.SCREENING.name(), 0L);
        long shortlistedCount = statusDist.getOrDefault(ApplicationStatus.SHORTLISTED.name(), 0L);
        long interviewCount = statusDist.getOrDefault(ApplicationStatus.INTERVIEW.name(), 0L);
        long offerCount = statusDist.getOrDefault(ApplicationStatus.OFFER.name(), 0L);
        long hiredCount = statusDist.getOrDefault(ApplicationStatus.HIRED.name(), 0L);
        long rejectedCount = statusDist.getOrDefault(ApplicationStatus.REJECTED.name(), 0L);
        long withdrawnCount = statusDist.getOrDefault(ApplicationStatus.WITHDRAWN.name(), 0L);

        long active = appliedCount + screeningCount + shortlistedCount + interviewCount + offerCount;
        long terminal = hiredCount + rejectedCount + withdrawnCount;

        return AtsPipelineMetricsResponse.builder()
                .totalApplications(total)
                .activeApplications(active)
                .terminalApplications(terminal)
                .statusDistribution(statusDist)
                .awaitingReviewCount(appliedCount + screeningCount)
                .shortlistedCount(shortlistedCount)
                .interviewStageCount(interviewCount)
                .offerStageCount(offerCount)
                .hiredCount(hiredCount)
                .rejectedCount(rejectedCount)
                .withdrawnCount(withdrawnCount)
                .unassignedCount(unassigned)
                .overdueCount(overdue)
                .recentlySubmittedCount(recentlySubmitted)
                .recruiterDistribution(List.of())
                .build();
    }

    @Override
    @Transactional
    public AtsBulkOperationResponse executeBulkStatusTransition(AtsBulkStatusTransitionRequest request, String userEmail) {
        if (request == null || request.getApplicationIds() == null || request.getApplicationIds().isEmpty()) {
            throw new BadRequestException("At least one application ID must be provided");
        }
        if (request.getTargetStatus() == null) {
            throw new BadRequestException("Target status is required");
        }

        int total = request.getApplicationIds().size();
        int success = 0;
        int failure = 0;
        List<AtsBulkItemResult> items = new ArrayList<>();

        for (Long appId : request.getApplicationIds()) {
            try {
                JobApplication application = jobApplicationRepository.findById(appId)
                        .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", appId));

                applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "MANAGE_APPLICATIONS");

                ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                        .applicationId(appId)
                        .targetStatus(request.getTargetStatus())
                        .reason(request.getReason() != null ? request.getReason() : "Bulk transition to " + request.getTargetStatus())
                        .notes(request.getNotes())
                        .actorEmail(userEmail)
                        .build();

                applicationLifecycleEngine.executeTransition(cmd);

                items.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(true)
                        .status(request.getTargetStatus())
                        .build());
                success++;
            } catch (Exception ex) {
                log.warn("Bulk status transition failed for application ID {}: {}", appId, ex.getMessage());
                items.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .build());
                failure++;
            }
        }

        return AtsBulkOperationResponse.builder()
                .totalRequested(total)
                .successCount(success)
                .failureCount(failure)
                .results(items)
                .build();
    }

    @Override
    @Transactional
    public AtsBulkOperationResponse executeBulkRecruiterAssignment(AtsBulkAssignmentRequest request, String userEmail) {
        if (request == null || request.getApplicationIds() == null || request.getApplicationIds().isEmpty()) {
            throw new BadRequestException("At least one application ID must be provided");
        }
        if (request.getRecruiterUserId() == null) {
            throw new BadRequestException("Recruiter user ID is required");
        }

        int total = request.getApplicationIds().size();
        int success = 0;
        int failure = 0;
        List<AtsBulkItemResult> items = new ArrayList<>();

        RecruiterAssignmentRequest assignRequest = RecruiterAssignmentRequest.builder()
                .recruiterUserId(request.getRecruiterUserId())
                .notes(request.getNotes())
                .build();

        for (Long appId : request.getApplicationIds()) {
            try {
                recruitmentPipelineService.assignRecruiter(appId, assignRequest, userEmail);

                items.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(true)
                        .assignedRecruiterId(request.getRecruiterUserId())
                        .build());
                success++;
            } catch (Exception ex) {
                log.warn("Bulk assignment failed for application ID {}: {}", appId, ex.getMessage());
                items.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .build());
                failure++;
            }
        }

        return AtsBulkOperationResponse.builder()
                .totalRequested(total)
                .successCount(success)
                .failureCount(failure)
                .results(items)
                .build();
    }

    @Override
    @Transactional
    public JobApplicationResponse assignRecruiter(Long id, RecruiterAssignmentRequest request, String userEmail) {
        return recruitmentPipelineService.assignRecruiter(id, request, userEmail);
    }

    @Override
    @Transactional
    public JobApplicationResponse unassignRecruiter(Long id, String notes, String userEmail) {
        return recruitmentPipelineService.unassignRecruiter(id, notes, userEmail);
    }

    private User resolveUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private Long resolveAuthoritativeCompanyId(Long companyId, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return companyId;
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        if (memberships.isEmpty()) {
            throw new AccessDeniedException("User is not affiliated with any company or recruitment tenant");
        }

        if (companyId != null) {
            boolean matches = memberships.stream().anyMatch(m -> m.getCompany().getId().equals(companyId));
            if (!matches) {
                throw new AccessDeniedException("User does not have recruiter authorization for company ID " + companyId);
            }
            return companyId;
        }

        return memberships.get(0).getCompany().getId();
    }

    private Pageable buildPageable(AtsApplicationSearchCriteria criteria) {
        int page = criteria.getPage() != null && criteria.getPage() >= 0 ? criteria.getPage() : 0;
        int size = criteria.getSize() != null && criteria.getSize() >= 1 ? Math.min(criteria.getSize(), 100) : 20;

        String rawSort = criteria.getSortBy() != null ? criteria.getSortBy().trim().toLowerCase() : "createdat";
        String sortProperty = ALLOWED_SORT_FIELDS.getOrDefault(rawSort, "createdAt");

        Sort.Direction direction = "asc".equalsIgnoreCase(criteria.getSortDirection())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        // Stable secondary sort on ID
        return PageRequest.of(page, size, Sort.by(direction, sortProperty).and(Sort.by(Sort.Direction.DESC, "id")));
    }
}

