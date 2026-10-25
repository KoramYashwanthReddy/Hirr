package com.hyrrapp.applications.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.applications.dto.*;
import com.hyrrapp.applications.exception.BadRequestException;
import com.hyrrapp.applications.exception.IdempotencyConflictException;
import com.hyrrapp.applications.exception.ResourceNotFoundException;
import com.hyrrapp.applications.model.*;
import com.hyrrapp.applications.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.applications.repository.JobApplicationRepository;
import com.hyrrapp.applications.repository.JobApplicationSubmissionLedgerRepository;
import com.hyrrapp.applications.service.ApplicationOutboxService;
import com.hyrrapp.applications.service.JobApplicationLifecycleService;
import com.hyrrapp.applications.service.JobsServiceClient;
import com.hyrrapp.common.api.PageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobApplicationLifecycleServiceImpl implements JobApplicationLifecycleService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final JobApplicationSubmissionLedgerRepository submissionLedgerRepository;
    private final JobsServiceClient jobsServiceClient;
    private final ApplicationOutboxService outboxService;
    private final ObjectMapper objectMapper;

    // Concurrency lock map to serialize concurrent duplicate submissions for same job & candidate
    private final ConcurrentHashMap<String, Object> submissionLocks = new ConcurrentHashMap<>();

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> ALLOWED_RECRUITER_TRANSITIONS = Map.of(
            ApplicationStatus.APPLIED, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.SCREENING, Set.of(
                    ApplicationStatus.APPLIED,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.SHORTLISTED, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.INTERVIEW, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.OFFER, Set.of(
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.HIRED,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.HIRED, Set.of(
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.REJECTED, Set.of(),
            ApplicationStatus.WITHDRAWN, Set.of()
    );

    @Override
    @Transactional
    public JobApplicationResponse submitApplication(Long jobId,
                                                   JobApplicationSubmissionRequest request,
                                                   Long candidateUserId,
                                                   String candidateEmail,
                                                   String candidateName,
                                                   String idempotencyKey) {
        if (candidateUserId == null) {
            throw new BadRequestException("Candidate user ID is required to submit an application");
        }
        if (jobId == null) {
            throw new BadRequestException("Job ID is required");
        }

        String cleanIdempotencyKey = idempotencyKey != null ? idempotencyKey.trim() : null;
        if (cleanIdempotencyKey != null && cleanIdempotencyKey.isEmpty()) {
            cleanIdempotencyKey = null;
        }
        if (cleanIdempotencyKey != null && cleanIdempotencyKey.length() > 255) {
            throw new BadRequestException("Idempotency-Key must not exceed 255 characters");
        }

        String requestHash = fingerprintSubmission(jobId, request);
        String idempotencyKeyHash = cleanIdempotencyKey != null ? sha256(cleanIdempotencyKey) : null;

        // Check if previous submission with this key exists before locking
        if (idempotencyKeyHash != null) {
            JobApplicationResponse replay = replaySubmission(jobId, candidateUserId, idempotencyKeyHash, requestHash);
            if (replay != null) {
                return replay;
            }
        }

        // Lock on composite key: jobId + ":" + candidateUserId
        String lockKey = jobId + ":" + candidateUserId;
        Object lock = submissionLocks.computeIfAbsent(lockKey, k -> new Object());

        synchronized (lock) {
            try {
                // Double-check replay inside lock
                if (idempotencyKeyHash != null) {
                    JobApplicationResponse replay = replaySubmission(jobId, candidateUserId, idempotencyKeyHash, requestHash);
                    if (replay != null) {
                        return replay;
                    }
                }

                // 1. Authoritative Job State Verification via Jobs Service
                JobSummaryDto job = jobsServiceClient.getJobSummary(jobId);
                if (job == null) {
                    throw new ResourceNotFoundException("JobPosting", "id", jobId);
                }

                String jobStatus = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "ACTIVE";
                if (!"ACTIVE".equals(jobStatus) && !"PUBLISHED".equals(jobStatus)) {
                    throw new BadRequestException("Job is currently " + jobStatus.toLowerCase() + " and not accepting applications");
                }

                // Check application deadline
                if (job.getApplicationDeadline() != null && !job.getApplicationDeadline().isBlank()) {
                    try {
                        LocalDate deadline = LocalDate.parse(job.getApplicationDeadline().trim());
                        if (deadline.isBefore(LocalDate.now())) {
                            throw new BadRequestException("The application deadline (" + deadline + ") for this job has passed");
                        }
                    } catch (java.time.format.DateTimeParseException ignored) {
                        // free-text deadline string allowed
                    }
                }

                // 2. Duplicate Application Prevention (active applications cannot be re-submitted)
                boolean alreadyApplied = jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                        jobId, candidateUserId, List.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.REJECTED));
                if (alreadyApplied) {
                    throw new BadRequestException("You have already submitted an active application for this job (" + job.getTitle() + ")");
                }

                // 3. Dynamic Form Answer Validation (Module 43 contract)
                Long formVersionId = request != null ? request.getFormVersionId() : null;
                if (formVersionId == null && job.getDynamicFormId() != null && job.getFormVersion() != null) {
                    formVersionId = job.getDynamicFormId();
                }

                String sanitizedAnswersJson = null;
                if (formVersionId != null) {
                    Map<String, Object> answers = (request != null && request.getFormAnswers() != null)
                            ? request.getFormAnswers() : Collections.emptyMap();

                    FormValidationResultDto valResult = jobsServiceClient.validateFormSubmission(jobId, formVersionId, answers);
                    if (valResult != null && !valResult.isValid()) {
                        throw new BadRequestException("Application form validation failed: " + valResult.getErrors());
                    }
                    if (valResult != null && valResult.getSanitizedAnswers() != null) {
                        try {
                            sanitizedAnswersJson = objectMapper.writeValueAsString(valResult.getSanitizedAnswers());
                        } catch (Exception e) {
                            sanitizedAnswersJson = "{}";
                        }
                    }
                }

                // 4. Resume Validation
                Long resumeDocId = request != null ? request.getResumeDocumentId() : null;
                if (resumeDocId == null && Boolean.TRUE.equals(job.getRequireResume())) {
                    throw new BadRequestException("A resume is required to apply for this job. Please upload or attach a resume.");
                }

                // 5. Construct & Persist Application
                String notes = (request != null && request.getNotes() != null && !request.getNotes().isBlank())
                        ? request.getNotes().trim()
                        : (request != null && request.getCoverLetter() != null ? request.getCoverLetter().trim() : null);

                JobApplication app = JobApplication.builder()
                        .userId(candidateUserId)
                        .candidateEmail(candidateEmail)
                        .candidateName(candidateName)
                        .jobId(job.getId())
                        .companyId(job.getCompanyId())
                        .companyName(job.getCompanyName())
                        .jobTitle(job.getTitle())
                        .appliedDate(LocalDate.now())
                        .status(ApplicationStatus.APPLIED)
                        .notes(notes)
                        .resumeDocumentId(resumeDocId)
                        .formVersionId(formVersionId)
                        .formAnswersJson(sanitizedAnswersJson)
                        .version(0L)
                        .build();

                JobApplication savedApp = jobApplicationRepository.save(app);

                // 6. Record Status History
                ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                        .applicationId(savedApp.getId())
                        .previousStatus(null)
                        .newStatus(ApplicationStatus.APPLIED)
                        .changedByUserId(candidateUserId)
                        .changedByEmail(candidateEmail)
                        .actorRole("CANDIDATE")
                        .reason("Candidate initial application submission")
                        .changedAt(Instant.now())
                        .build();
                statusHistoryRepository.save(history);

                // 7. Record Cumulative Idempotency Ledger
                JobApplicationSubmissionLedger ledger = JobApplicationSubmissionLedger.builder()
                        .jobId(jobId)
                        .applicantUserId(candidateUserId)
                        .applicationId(savedApp.getId())
                        .idempotencyKeyHash(idempotencyKeyHash)
                        .requestHash(idempotencyKeyHash != null ? requestHash : null)
                        .recordType("SUBMISSION")
                        .submissionCount(1L)
                        .submittedAt(Instant.now())
                        .build();
                submissionLedgerRepository.save(ledger);

                // 8. Outbox Event
                outboxService.publishApplicationEvent("job_application.submitted", savedApp, candidateUserId, candidateEmail, "CANDIDATE");

                log.info("Candidate {} (ID: {}) successfully submitted application ID: {} for job ID: {}",
                        candidateEmail, candidateUserId, savedApp.getId(), jobId);

                return JobApplicationResponse.fromEntity(savedApp);
            } finally {
                submissionLocks.remove(lockKey);
            }
        }
    }

    private JobApplicationResponse replaySubmission(Long jobId, Long userId, String keyHash, String requestHash) {
        return submissionLedgerRepository.findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(jobId, userId, keyHash)
                .map(ledger -> {
                    if (ledger.getRequestHash() != null && !ledger.getRequestHash().equals(requestHash)) {
                        throw new IdempotencyConflictException(
                                "This Idempotency-Key has already been used with a different application request payload.");
                    }
                    JobApplication previous = jobApplicationRepository.findById(ledger.getApplicationId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "The application previously created with this Idempotency-Key has been removed."));
                    log.info("Idempotent replay: Returning existing application ID {} for keyHash {}", previous.getId(), keyHash);
                    return JobApplicationResponse.fromEntity(previous);
                })
                .orElse(null);
    }

    private String fingerprintSubmission(Long jobId, JobApplicationSubmissionRequest request) {
        try {
            return sha256(jobId + ":" + (request != null ? objectMapper.writeValueAsString(request) : "{}"));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Could not fingerprint application submission", e);
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> getMyApplications(Long candidateUserId, Pageable pageable) {
        Page<JobApplication> page = jobApplicationRepository.findByUserId(candidateUserId, pageable);
        return PageResponse.of(page, JobApplicationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse getMyApplicationById(Long id, Long candidateUserId) {
        JobApplication app = jobApplicationRepository.findByIdAndUserId(id, candidateUserId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        return JobApplicationResponse.fromEntity(app);
    }

    @Override
    @Transactional
    public JobApplicationResponse withdrawApplication(Long id,
                                                     ApplicationWithdrawalRequest request,
                                                     Long candidateUserId,
                                                     String candidateEmail) {
        JobApplication app = jobApplicationRepository.findByIdAndUserId(id, candidateUserId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        ApplicationStatus currentStatus = app.getStatus();
        if (currentStatus == ApplicationStatus.WITHDRAWN) {
            throw new BadRequestException("Application is already withdrawn");
        }
        if (currentStatus == ApplicationStatus.REJECTED) {
            throw new BadRequestException("Cannot withdraw an application that has already been rejected");
        }
        if (currentStatus == ApplicationStatus.HIRED) {
            throw new BadRequestException("Cannot withdraw an application that has reached hired status");
        }

        app.setStatus(ApplicationStatus.WITHDRAWN);
        app.setWithdrawnAt(Instant.now());
        JobApplication saved = jobApplicationRepository.save(app);

        String reason = (request != null && request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim()
                : "Withdrawn by candidate";

        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .applicationId(saved.getId())
                .previousStatus(currentStatus)
                .newStatus(ApplicationStatus.WITHDRAWN)
                .changedByUserId(candidateUserId)
                .changedByEmail(candidateEmail)
                .actorRole("CANDIDATE")
                .reason(reason)
                .changedAt(Instant.now())
                .build();
        statusHistoryRepository.save(history);

        outboxService.publishApplicationEvent("job_application.withdrawn", saved, candidateUserId, candidateEmail, "CANDIDATE");
        log.info("Candidate {} successfully withdrew application ID: {}", candidateEmail, id);

        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> getApplicationsForRecruiter(Long companyId,
                                                                          Long jobId,
                                                                          ApplicationStatus status,
                                                                          Pageable pageable,
                                                                          Long recruiterId,
                                                                          String recruiterRole) {
        Page<JobApplication> page;
        if (jobId != null && status != null) {
            page = jobApplicationRepository.findByJobIdAndStatus(jobId, status, pageable);
        } else if (jobId != null) {
            page = jobApplicationRepository.findByJobId(jobId, pageable);
        } else if (companyId != null && status != null) {
            page = jobApplicationRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else if (companyId != null) {
            page = jobApplicationRepository.findByCompanyId(companyId, pageable);
        } else {
            if (!"ADMIN".equalsIgnoreCase(recruiterRole) && !"SUPER_ADMIN".equalsIgnoreCase(recruiterRole)) {
                throw new AccessDeniedException("Company ID parameter is required for recruiter application search");
            }
            page = jobApplicationRepository.findAll(pageable);
        }

        // Validate each item belongs to recruiter company unless ADMIN
        if (!"ADMIN".equalsIgnoreCase(recruiterRole) && !"SUPER_ADMIN".equalsIgnoreCase(recruiterRole)) {
            for (JobApplication item : page.getContent()) {
                if (companyId != null && !Objects.equals(item.getCompanyId(), companyId)) {
                    throw new AccessDeniedException("Application does not belong to the requested company");
                }
            }
        }

        return PageResponse.of(page, JobApplicationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse getRecruiterApplicationById(Long id,
                                                             Long companyId,
                                                             Long recruiterId,
                                                             String recruiterRole) {
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        if (!"ADMIN".equalsIgnoreCase(recruiterRole) && !"SUPER_ADMIN".equalsIgnoreCase(recruiterRole)) {
            if (companyId != null && !Objects.equals(app.getCompanyId(), companyId)) {
                throw new AccessDeniedException("Application ID " + id + " does not belong to company ID " + companyId);
            }
        }

        return JobApplicationResponse.fromEntity(app);
    }

    @Override
    @Transactional
    public JobApplicationResponse updateStatusByRecruiter(Long id,
                                                          ApplicationStatusTransitionRequest request,
                                                          Long recruiterId,
                                                          String recruiterEmail,
                                                          Long companyId,
                                                          String recruiterRole) {
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        // Company isolation check
        if (!"ADMIN".equalsIgnoreCase(recruiterRole) && !"SUPER_ADMIN".equalsIgnoreCase(recruiterRole)) {
            if (companyId != null && !Objects.equals(app.getCompanyId(), companyId)) {
                throw new AccessDeniedException("Recruiter cannot modify application belonging to another company");
            }
        }

        ApplicationStatus currentStatus = app.getStatus();
        ApplicationStatus targetStatus = request != null ? request.getStatus() : null;

        if (targetStatus == null) {
            throw new BadRequestException("Target application status is required");
        }
        if (currentStatus == targetStatus) {
            throw new BadRequestException("Application is already in status " + targetStatus);
        }

        Set<ApplicationStatus> allowed = ALLOWED_RECRUITER_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(targetStatus)) {
            throw new BadRequestException("Invalid status transition: Cannot move from " + currentStatus + " to " + targetStatus);
        }

        app.setStatus(targetStatus);
        if (targetStatus == ApplicationStatus.REJECTED && request.getReason() != null) {
            app.setRejectionReason(request.getReason().trim());
        }
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            String prev = app.getNotes() != null ? app.getNotes() : "";
            app.setNotes((prev + "\n[" + recruiterEmail + "]: " + request.getNotes().trim()).trim());
        }

        JobApplication saved = jobApplicationRepository.save(app);

        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .applicationId(saved.getId())
                .previousStatus(currentStatus)
                .newStatus(targetStatus)
                .changedByUserId(recruiterId)
                .changedByEmail(recruiterEmail)
                .actorRole(recruiterRole != null ? recruiterRole : "RECRUITER")
                .reason(request.getReason() != null ? request.getReason().trim() : "Status updated by recruiter")
                .notes(request.getNotes() != null ? request.getNotes().trim() : null)
                .changedAt(Instant.now())
                .build();
        statusHistoryRepository.save(history);

        outboxService.publishApplicationEvent("job_application.status_changed", saved, recruiterId, recruiterEmail, recruiterRole);
        log.info("Recruiter {} transitioned application ID {} from {} to {}", recruiterEmail, id, currentStatus, targetStatus);

        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationStatusHistoryDto> getApplicationHistory(Long id, Long companyId, Long actorId, String actorRole) {
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        // Authorization check: must be owner candidate, or recruiter of matching company, or admin
        boolean isOwner = Objects.equals(app.getUserId(), actorId);
        boolean isCompanyRecruiter = companyId != null && Objects.equals(app.getCompanyId(), companyId);
        boolean isAdmin = "ADMIN".equalsIgnoreCase(actorRole) || "SUPER_ADMIN".equalsIgnoreCase(actorRole);

        if (!isOwner && !isCompanyRecruiter && !isAdmin) {
            throw new AccessDeniedException("User is not authorized to view history for application ID " + id);
        }

        List<ApplicationStatusHistory> historyList = statusHistoryRepository.findByApplicationIdOrderByChangedAtDesc(id);
        return historyList.stream()
                .map(ApplicationStatusHistoryDto::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long getApplicationCountForJob(Long jobId) {
        if (jobId == null) return 0L;
        return jobApplicationRepository.countByJobId(jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasCandidateApplied(Long userId, Long jobId) {
        if (userId == null || jobId == null) return false;
        return jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                jobId, userId, List.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.REJECTED));
    }
}
