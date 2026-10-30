package com.hyrrapp.modules.jobs.eligibility.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.eligibility.JobEligibilityEngine;
import com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobEligibilityEngineImpl implements JobEligibilityEngine {

    public static final int REAPPLICATION_COOLDOWN_DAYS = 90;

    private static final Set<ApplicationStatus> TERMINAL_STATUSES = Set.of(
            ApplicationStatus.WITHDRAWN,
            ApplicationStatus.REJECTED,
            ApplicationStatus.HIRED
    );

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final ObjectProvider<UserDocumentRepository> userDocumentRepositoryProvider;
    private final ObjectProvider<DynamicJobFormService> dynamicJobFormServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public ApplicationEligibilityResponse evaluateEligibility(Long jobId, String candidateEmail) {
        User user = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", candidateEmail));
        return evaluateEligibility(jobId, user);
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationEligibilityResponse evaluateEligibility(Long jobId, User candidateUser) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));
        return evaluateEligibility(job, candidateUser);
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationEligibilityResponse evaluateEligibility(JobPosting job, User candidateUser) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();
        Long jobId = job != null ? job.getId() : null;

        List<String> reasonCodes = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        List<String> requirements = new ArrayList<>();

        if (job == null) {
            throw new ResourceNotFoundException("JobPosting", "id", "null");
        }

        String jobStatus = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "ACTIVE";
        if ("DELETED".equals(jobStatus)) {
            throw new ResourceNotFoundException("JobPosting", "id", jobId);
        }

        // 1. Candidate Account Status
        if (candidateUser == null || !candidateUser.isEnabled() || candidateUser.isDeleted() || !candidateUser.isActive()) {
            reasonCodes.add("CANDIDATE_ACCOUNT_INACTIVE");
            messages.add("Candidate account is inactive, suspended, or locked.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        // 2. Job Lifecycle State Checks
        if ("SUSPENDED".equals(jobStatus)) {
            reasonCodes.add("JOB_SUSPENDED");
            messages.add("Job is suspended and not accepting applications.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        if ("CLOSED".equals(jobStatus) || (job.getClosedAt() != null && !job.getClosedAt().isAfter(now))) {
            reasonCodes.add("JOB_CLOSED");
            messages.add("Job is currently closed and not accepting applications.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        if (!"ACTIVE".equals(jobStatus) && !"PUBLISHED".equals(jobStatus)) {
            reasonCodes.add("JOB_NOT_ACCEPTING_APPLICATIONS");
            messages.add("Job is currently " + jobStatus.toLowerCase() + " and not accepting applications.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        if (job.getApprovalStatus() != null && !"APPROVED".equalsIgnoreCase(job.getApprovalStatus())) {
            reasonCodes.add("JOB_NOT_APPROVED");
            messages.add("Job is not approved and not accepting applications.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        // 3. Publication Window & Deadlines
        if (job.getScheduledPublishAt() != null && job.getScheduledPublishAt().isAfter(now)) {
            reasonCodes.add("JOB_NOT_PUBLISHED_SCHEDULED");
            messages.add("This job is scheduled for future publication and is not yet open for applications.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(now)) {
            reasonCodes.add("JOB_EXPIRED");
            messages.add("This job listing has expired and is no longer accepting applications.");
            return buildResponse(jobId, false, false, false, null, null, false, null, null,
                    job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
        }

        if (job.getApplicationDeadline() != null && !job.getApplicationDeadline().isBlank()) {
            try {
                LocalDate deadline = LocalDate.parse(job.getApplicationDeadline().trim());
                if (deadline.isBefore(today)) {
                    reasonCodes.add("APPLICATION_DEADLINE_PASSED");
                    messages.add("The application deadline (" + deadline + ") for this job has passed.");
                    return buildResponse(jobId, false, false, false, null, null, false, null, null,
                            job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
                }
            } catch (DateTimeParseException ignored) {
                // Free-text deadline (e.g. "Rolling" or "ASAP")
            }
        }

        // 4. Duplicate Application & 90-Day Reapplication Policy Enforcement (REC-001)
        List<JobApplication> existingApps = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(jobId, candidateUser.getId());
        if (existingApps != null && !existingApps.isEmpty()) {
            // Check for active application
            for (JobApplication existing : existingApps) {
                ApplicationStatus existingStatus = existing.getStatus() != null ? existing.getStatus() : ApplicationStatus.APPLIED;
                if (!TERMINAL_STATUSES.contains(existingStatus)) {
                    reasonCodes.add("ACTIVE_APPLICATION_EXISTS");
                    messages.add("You currently have an active application for this job (" + job.getTitle() + ") in status " + existingStatus + ".");
                    return buildResponse(jobId, false, false, true, existing.getId(), existingStatus, false, null, null,
                            job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
                }
            }

            // Check for prior HIRED status
            boolean alreadyHired = existingApps.stream().anyMatch(a -> a.getStatus() == ApplicationStatus.HIRED);
            if (alreadyHired) {
                reasonCodes.add("ALREADY_HIRED");
                messages.add("You have already been hired for this position and cannot reapply.");
                return buildResponse(jobId, false, false, false, null, null, false, null, null,
                        job.getRequireResume(), false, null, reasonCodes, messages, requirements, null, false);
            }

            // Check 90-day cooldown policy for rejected applications (REC-001)
            Optional<JobApplication> latestRejected = existingApps.stream()
                    .filter(a -> a.getStatus() == ApplicationStatus.REJECTED)
                    .findFirst();
            if (latestRejected.isPresent()) {
                JobApplication rej = latestRejected.get();
                LocalDateTime rejectionTime = rej.getRejectedAt() != null
                        ? rej.getRejectedAt()
                        : (rej.getUpdatedAt() != null ? rej.getUpdatedAt() : rej.getCreatedAt());
                if (rejectionTime != null) {
                    LocalDate eligibleDate = rejectionTime.toLocalDate().plusDays(REAPPLICATION_COOLDOWN_DAYS);
                    if (today.isBefore(eligibleDate)) {
                        long remainingDays = ChronoUnit.DAYS.between(today, eligibleDate);
                        reasonCodes.add("REAPPLICATION_COOLDOWN_ACTIVE");
                        messages.add("Reapplication policy: You cannot reapply until the 90-day cooldown period expires. You may reapply on "
                                + eligibleDate + " (" + remainingDays + " day" + (remainingDays == 1 ? "" : "s") + " remaining).");
                        return buildResponse(jobId, false, false, false, rej.getId(), ApplicationStatus.REJECTED,
                                true, remainingDays, eligibleDate, job.getRequireResume(), false, null,
                                reasonCodes, messages, requirements, null, false);
                    }
                }
            }
        }

        // 5. Resume Requirements
        UserDocumentRepository docRepo = userDocumentRepositoryProvider != null ? userDocumentRepositoryProvider.getIfAvailable() : null;
        Long primaryResumeId = null;
        boolean candidateHasResume = false;
        if (docRepo != null) {
            Optional<UserDocument> primaryDoc = docRepo.findByUserIdAndPrimaryTrueAndActiveTrue(candidateUser.getId());
            if (primaryDoc.isPresent()) {
                primaryResumeId = primaryDoc.get().getId();
                candidateHasResume = true;
            } else {
                candidateHasResume = !docRepo.findByUserIdAndActiveTrueOrderByCreatedAtDesc(candidateUser.getId()).isEmpty();
            }
        }

        boolean requireResume = Boolean.TRUE.equals(job.getRequireResume());
        if (requireResume && !candidateHasResume) {
            requirements.add("Upload or select a primary resume document");
        }

        // 6. Dynamic Job Form Integration
        DynamicJobFormService formService = dynamicJobFormServiceProvider != null ? dynamicJobFormServiceProvider.getIfAvailable() : null;
        Long formVersionId = null;
        boolean hasDynamicForm = false;
        if (formService != null) {
            JobFormVersionDto publishedVersion = formService.getPublishedVersionForJob(jobId);
            if (publishedVersion != null) {
                hasDynamicForm = true;
                formVersionId = publishedVersion.getId();
                if (publishedVersion.getFields() != null && !publishedVersion.getFields().isEmpty()) {
                    requirements.add("Complete job-specific screening questions");
                }
            }
        }

        reasonCodes.add("ELIGIBLE");
        messages.add("Eligible to apply");

        return buildResponse(jobId, true, true, false, null, null, false, null, null,
                requireResume, candidateHasResume, primaryResumeId, reasonCodes, messages, requirements,
                formVersionId, hasDynamicForm);
    }

    private ApplicationEligibilityResponse buildResponse(
            Long jobId, boolean eligible, boolean canReapply, boolean hasActiveApp,
            Long existingAppId, ApplicationStatus existingAppStatus,
            boolean cooldownActive, Long cooldownRemaining, LocalDate cooldownExpires,
            Boolean requireResume, Boolean candidateHasResume, Long primaryResumeId,
            List<String> reasonCodes, List<String> messages, List<String> requirements,
            Long formVersionId, boolean hasDynamicForm) {

        String primaryReason = messages.isEmpty() ? (eligible ? "Eligible to apply" : "Ineligible") : messages.get(0);

        return ApplicationEligibilityResponse.builder()
                .jobId(jobId)
                .eligible(eligible)
                .canReapply(canReapply)
                .hasActiveApplication(hasActiveApp)
                .existingApplicationId(existingAppId)
                .existingApplicationStatus(existingAppStatus)
                .cooldownActive(cooldownActive)
                .cooldownRemainingDays(cooldownRemaining)
                .cooldownExpiresAt(cooldownExpires)
                .requireResume(requireResume)
                .candidateHasResume(candidateHasResume)
                .candidatePrimaryResumeId(primaryResumeId)
                .reason(primaryReason)
                .reasonCodes(reasonCodes)
                .messages(messages)
                .checkedAt(LocalDateTime.now())
                .requirements(requirements)
                .formVersionId(formVersionId)
                .hasDynamicForm(hasDynamicForm)
                .build();
    }
}

