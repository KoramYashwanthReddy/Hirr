package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IndividualPosterEligibilityServiceImpl implements IndividualPosterEligibilityService {

    private final IndividualPosterVerificationRepository verificationRepository;
    private final UserRepository userRepository;
    private final JobPostingQuotaRepository jobPostingQuotaRepository;
    private final ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;
    private final ObjectProvider<RedisTemplate<String, Object>> redisTemplateProvider;
    private final ObjectProvider<CacheManager> cacheManagerProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.service.JobEntitlementService jobEntitlementService;

    public void setJobEntitlementService(com.hyrrapp.modules.jobs.service.JobEntitlementService jobEntitlementService) {
        this.jobEntitlementService = jobEntitlementService;
    }

    @Override
    @Transactional
    public PosterEligibilityDto getEligibility(Long userId, String email) {
        User user = resolveUser(userId, email);
        if (user == null) {
            throw new ResourceNotFoundException("User not found");
        }

        IndividualPosterVerification record = verificationRepository.findByUserId(user.getId())
                .orElse(null);

        // Check time-based expiration
        if (record != null && record.isExpired() && record.getStatus() == PosterVerificationStatus.VERIFIED) {
            record.setStatus(PosterVerificationStatus.EXPIRED);
            record = verificationRepository.save(record);
            invalidateEligibilityCache(user.getId());
        }

        PosterVerificationStatus status = record != null ? record.getStatus() : PosterVerificationStatus.NOT_REQUESTED;

        // Query Quota summary using authoritative JobEntitlementService if available
        String planTier;
        int totalAllocated;
        int postsConsumed;
        int maxActive;
        int activeCount;
        int remaining;
        boolean canPostNew;

        if (jobEntitlementService != null) {
            com.hyrrapp.modules.jobs.dto.JobPostingEntitlementDto entitlement = jobEntitlementService.resolvePostingEntitlements(user.getId(), null, user.getEmail());
            planTier = entitlement.getPlanTier();
            totalAllocated = entitlement.getTotalPostsAllocated();
            postsConsumed = entitlement.getPostsConsumed();
            maxActive = entitlement.getMaxActiveJobs();
            activeCount = entitlement.getActiveJobsCount();
            remaining = entitlement.getRemainingPostingCredits();
            canPostNew = entitlement.isCanCreateJob();
        } else {
            JobPostingQuota quota = jobPostingQuotaRepository.findActiveQuotaByUserId(user.getId(), LocalDateTime.now())
                    .orElse(null);

            planTier = quota != null ? quota.getPlanTier() : "FREE";
            totalAllocated = quota != null ? quota.getTotalPostsAllocated() : 1;
            postsConsumed = quota != null ? quota.getPostsConsumed() : 0;
            maxActive = quota != null ? quota.getMaxActiveJobs() : 1;
            activeCount = quota != null ? quota.getActiveJobsCount() : 0;
            remaining = Math.max(0, totalAllocated - postsConsumed);
            canPostNew = quota != null ? quota.canPostNewJob() : (postsConsumed < totalAllocated && activeCount < maxActive);
        }

        boolean accountActive = user.isEnabled();
        boolean verified = (record != null && record.isEligibleToPublish());
        boolean canDraft = accountActive && (record == null || record.isEligibleToDraft());
        boolean canPublish = accountActive && verified && canPostNew;

        String message = resolveMessage(status, record);
        String nextStep = resolveNextStep(status);

        return PosterEligibilityDto.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .accountActive(accountActive)
                .verificationStatus(status)
                .verificationStatusDisplayName(status.getDisplayName())
                .verified(verified)
                .canDraft(canDraft)
                .canPublish(canPublish)
                .message(message)
                .nextStep(nextStep)
                .expiresAt(record != null ? record.getExpiresAt() : null)
                .rejectionReason(record != null ? record.getRejectionReason() : null)
                .planTier(planTier)
                .totalPostsAllocated(totalAllocated)
                .postsConsumed(postsConsumed)
                .maxActiveJobs(maxActive)
                .activeJobsCount(activeCount)
                .remainingPosts(remaining)
                .canPostNewJob(canPostNew)
                .build();
    }

    @Override
    @Transactional
    public PosterVerificationResponse submitVerificationRequest(Long userId, String email, PosterVerificationRequest request) {
        User user = resolveUser(userId, email);
        if (user == null) {
            throw new ResourceNotFoundException("User not found");
        }
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Account is inactive or disabled");
        }

        IndividualPosterVerification record = verificationRepository.findByUserId(user.getId())
                .orElseGet(() -> IndividualPosterVerification.builder()
                        .userId(user.getId())
                        .status(PosterVerificationStatus.NOT_REQUESTED)
                        .build());

        if (record.getStatus() == PosterVerificationStatus.SUSPENDED || record.getStatus() == PosterVerificationStatus.REVOKED) {
            throw new BadRequestException("Cannot submit verification while account posting privileges are " + record.getStatus().name());
        }

        record.setProfessionalTitle(request.getProfessionalTitle() != null ? request.getProfessionalTitle().trim() : null);
        record.setOrganizationOrBusinessName(request.getOrganizationOrBusinessName() != null ? request.getOrganizationOrBusinessName().trim() : null);
        record.setWebsiteUrl(request.getWebsiteUrl() != null ? request.getWebsiteUrl().trim() : null);
        record.setLinkedinUrl(request.getLinkedinUrl() != null ? request.getLinkedinUrl().trim() : null);
        record.setVerificationMethod(request.getVerificationMethod() != null ? request.getVerificationMethod().trim() : "WORK_EMAIL");
        record.setWorkEmail(request.getWorkEmail() != null ? request.getWorkEmail().trim().toLowerCase() : null);
        record.setIdentityProofReference(request.getIdentityProofReference() != null ? request.getIdentityProofReference().trim() : null);
        record.setSubmissionNotes(request.getSubmissionNotes() != null ? request.getSubmissionNotes().trim() : null);
        record.setSubmittedAt(LocalDateTime.now());
        record.setStatus(PosterVerificationStatus.PENDING_REVIEW);
        record.setRejectionReason(null); // Clear previous rejection note

        IndividualPosterVerification saved = verificationRepository.save(record);
        invalidateEligibilityCache(user.getId());

        auditLog(user.getId(), user.getEmail(), saved.getId(), "POSTER_VERIFICATION_SUBMITTED",
                "Submitted individual job poster verification request", AuditSeverity.MEDIUM, "SUCCESS");

        log.info("Individual job poster verification request submitted for userId={}", user.getId());
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PosterVerificationResponse getVerificationDetails(Long userId) {
        if (userId == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        IndividualPosterVerification record = verificationRepository.findByUserId(userId)
                .orElse(null);

        if (record == null) {
            return PosterVerificationResponse.builder()
                    .userId(userId)
                    .status(PosterVerificationStatus.NOT_REQUESTED)
                    .statusDisplayName(PosterVerificationStatus.NOT_REQUESTED.getDisplayName())
                    .canDraft(true)
                    .canPublish(false)
                    .nextStep(resolveNextStep(PosterVerificationStatus.NOT_REQUESTED))
                    .build();
        }

        return mapToResponse(record);
    }

    @Override
    @Transactional
    public void enforcePostingEligibility(Long userId, String action) {
        if (userId == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!user.isEnabled()) {
            throw new UnauthorizedException("Access denied: User account is inactive or disabled");
        }

        IndividualPosterVerification record = verificationRepository.findByUserId(userId).orElse(null);

        // Check expiration
        if (record != null && record.isExpired() && record.getStatus() == PosterVerificationStatus.VERIFIED) {
            record.setStatus(PosterVerificationStatus.EXPIRED);
            verificationRepository.save(record);
            invalidateEligibilityCache(userId);
        }

        PosterVerificationStatus status = record != null ? record.getStatus() : PosterVerificationStatus.NOT_REQUESTED;

        // Draft operations: allowed for NOT_REQUESTED, PENDING, VERIFIED, REJECTED, EXPIRED; blocked ONLY for SUSPENDED and REVOKED
        if ("CREATE_DRAFT".equalsIgnoreCase(action) || "SAVE_DRAFT".equalsIgnoreCase(action) || "VIEW_DRAFTS".equalsIgnoreCase(action)) {
            if (status == PosterVerificationStatus.SUSPENDED) {
                throw new UnauthorizedException("Access denied: Job poster privileges are suspended. Reason: " +
                        (record.getRejectionReason() != null ? record.getRejectionReason() : "Administrator action"));
            }
            if (status == PosterVerificationStatus.REVOKED) {
                throw new UnauthorizedException("Access denied: Individual job poster privileges have been permanently revoked.");
            }
            return;
        }

        // Publishing operations: strictly require VERIFIED state
        if ("PUBLISH_JOB".equalsIgnoreCase(action) || "SCHEDULE_JOB".equalsIgnoreCase(action) || "REOPEN_JOB".equalsIgnoreCase(action)) {
            switch (status) {
                case VERIFIED -> {
                    // Eligible
                    return;
                }
                case NOT_REQUESTED -> throw new BadRequestException(
                        "Verification required: Individual job poster verification is required before publishing jobs. Please submit verification onboarding.");
                case PENDING_VERIFICATION, PENDING_REVIEW -> throw new BadRequestException(
                        "Verification pending: Your individual job poster application is currently under review. Public publishing requires approved verification.");
                case REJECTED -> throw new BadRequestException(
                        "Verification rejected: Your job poster application was rejected (" +
                                (record != null && record.getRejectionReason() != null ? record.getRejectionReason() : "Requirements not satisfied") +
                                "). Please resubmit your verification before publishing.");
                case SUSPENDED -> throw new UnauthorizedException(
                        "Posting privileges suspended: Your account's posting privileges are temporarily suspended. Reason: " +
                                (record != null && record.getRejectionReason() != null ? record.getRejectionReason() : "Policy violation"));
                case REVOKED -> throw new UnauthorizedException(
                        "Posting privileges revoked: Individual job posting access has been permanently revoked for this account.");
                case EXPIRED -> throw new BadRequestException(
                        "Verification expired: Your job poster verification expired on " +
                                (record != null ? record.getExpiresAt() : "prior date") + ". Please renew verification to resume publishing.");
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEligibleToPublish(Long userId) {
        if (userId == null) return false;
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || !user.isEnabled()) return false;

        IndividualPosterVerification record = verificationRepository.findByUserId(userId).orElse(null);
        return record != null && record.isEligibleToPublish();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEligibleToDraft(Long userId) {
        if (userId == null) return false;
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || !user.isEnabled()) return false;

        IndividualPosterVerification record = verificationRepository.findByUserId(userId).orElse(null);
        return record == null || record.isEligibleToDraft();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PosterVerificationResponse> getVerificationQueue(String statusStr, Pageable pageable) {
        Page<IndividualPosterVerification> page;
        if (statusStr != null && !statusStr.isBlank()) {
            try {
                PosterVerificationStatus status = PosterVerificationStatus.valueOf(statusStr.trim().toUpperCase());
                page = verificationRepository.findByStatus(status, pageable);
            } catch (IllegalArgumentException e) {
                page = verificationRepository.findAll(pageable);
            }
        } else {
            page = verificationRepository.findAll(pageable);
        }

        List<PosterVerificationResponse> list = page.getContent().stream()
                .map(this::mapToResponse)
                .toList();

        return PageResponse.<PosterVerificationResponse>builder()
                .content(list)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional
    public PosterVerificationResponse reviewVerification(Long verificationId, AdminPosterDecisionRequest request, Long adminUserId, String adminEmail) {
        IndividualPosterVerification record = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Poster verification record not found with id: " + verificationId));

        String decision = request.getDecision().trim().toUpperCase();
        LocalDateTime now = LocalDateTime.now();

        switch (decision) {
            case "APPROVE" -> {
                record.setStatus(PosterVerificationStatus.VERIFIED);
                record.setReviewedByUserId(adminUserId);
                record.setReviewedAt(now);
                record.setRejectionReason(null);
                record.setAdminNotes(request.getAdminNotes());
                int months = request.getValidityMonths() != null && request.getValidityMonths() > 0 ? request.getValidityMonths() : 12;
                record.setExpiresAt(now.plusMonths(months));
                auditLog(adminUserId, adminEmail, record.getId(), "POSTER_VERIFICATION_APPROVED",
                        "Approved individual poster verification until " + record.getExpiresAt(), AuditSeverity.HIGH, "APPROVED");
            }
            case "REJECT" -> {
                record.setStatus(PosterVerificationStatus.REJECTED);
                record.setReviewedByUserId(adminUserId);
                record.setReviewedAt(now);
                record.setRejectionReason(request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim() : "Application did not meet verification criteria.");
                record.setAdminNotes(request.getAdminNotes());
                auditLog(adminUserId, adminEmail, record.getId(), "POSTER_VERIFICATION_REJECTED",
                        "Rejected individual poster verification: " + record.getRejectionReason(), AuditSeverity.HIGH, "REJECTED");
            }
            case "SUSPEND" -> {
                record.setStatus(PosterVerificationStatus.SUSPENDED);
                record.setReviewedByUserId(adminUserId);
                record.setReviewedAt(now);
                record.setRejectionReason(request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim() : "Posting privileges suspended by administrator.");
                record.setAdminNotes(request.getAdminNotes());
                auditLog(adminUserId, adminEmail, record.getId(), "POSTER_PRIVILEGES_SUSPENDED",
                        "Suspended individual poster privileges: " + record.getRejectionReason(), AuditSeverity.CRITICAL, "SUSPENDED");
            }
            case "REINSTATE" -> {
                record.setStatus(PosterVerificationStatus.VERIFIED);
                record.setReviewedByUserId(adminUserId);
                record.setReviewedAt(now);
                record.setRejectionReason(null);
                record.setAdminNotes(request.getAdminNotes());
                int months = request.getValidityMonths() != null && request.getValidityMonths() > 0 ? request.getValidityMonths() : 12;
                record.setExpiresAt(now.plusMonths(months));
                auditLog(adminUserId, adminEmail, record.getId(), "POSTER_PRIVILEGES_REINSTATED",
                        "Reinstated individual poster privileges until " + record.getExpiresAt(), AuditSeverity.HIGH, "REINSTATED");
            }
            case "REVOKE" -> {
                record.setStatus(PosterVerificationStatus.REVOKED);
                record.setReviewedByUserId(adminUserId);
                record.setReviewedAt(now);
                record.setRejectionReason(request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim() : "Posting privileges permanently revoked.");
                record.setAdminNotes(request.getAdminNotes());
                auditLog(adminUserId, adminEmail, record.getId(), "POSTER_PRIVILEGES_REVOKED",
                        "Permanently revoked individual poster privileges: " + record.getRejectionReason(), AuditSeverity.CRITICAL, "REVOKED");
            }
            default -> throw new BadRequestException("Unknown review decision: " + decision);
        }

        IndividualPosterVerification saved = verificationRepository.save(record);
        invalidateEligibilityCache(record.getUserId());
        log.info("Poster verification {} reviewed with decision={} by admin={}", verificationId, decision, adminEmail);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PosterVerificationResponse suspendPoster(Long targetUserId, String reason, Long adminUserId, String adminEmail) {
        IndividualPosterVerification record = verificationRepository.findByUserId(targetUserId)
                .orElseGet(() -> IndividualPosterVerification.builder()
                        .userId(targetUserId)
                        .status(PosterVerificationStatus.NOT_REQUESTED)
                        .build());

        record.setStatus(PosterVerificationStatus.SUSPENDED);
        record.setReviewedByUserId(adminUserId);
        record.setReviewedAt(LocalDateTime.now());
        record.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "Administrative suspension");

        IndividualPosterVerification saved = verificationRepository.save(record);
        invalidateEligibilityCache(targetUserId);

        auditLog(adminUserId, adminEmail, saved.getId(), "POSTER_PRIVILEGES_SUSPENDED",
                "Suspended poster privileges for userId=" + targetUserId + ": " + record.getRejectionReason(),
                AuditSeverity.CRITICAL, "SUSPENDED");

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PosterVerificationResponse reinstatePoster(Long targetUserId, Long adminUserId, String adminEmail) {
        IndividualPosterVerification record = verificationRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("No verification record found for userId: " + targetUserId));

        record.setStatus(PosterVerificationStatus.VERIFIED);
        record.setReviewedByUserId(adminUserId);
        record.setReviewedAt(LocalDateTime.now());
        record.setRejectionReason(null);
        record.setExpiresAt(LocalDateTime.now().plusMonths(12));

        IndividualPosterVerification saved = verificationRepository.save(record);
        invalidateEligibilityCache(targetUserId);

        auditLog(adminUserId, adminEmail, saved.getId(), "POSTER_PRIVILEGES_REINSTATED",
                "Reinstated poster privileges for userId=" + targetUserId, AuditSeverity.HIGH, "REINSTATED");

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public PosterVerificationResponse revokePoster(Long targetUserId, String reason, Long adminUserId, String adminEmail) {
        IndividualPosterVerification record = verificationRepository.findByUserId(targetUserId)
                .orElseGet(() -> IndividualPosterVerification.builder()
                        .userId(targetUserId)
                        .status(PosterVerificationStatus.NOT_REQUESTED)
                        .build());

        record.setStatus(PosterVerificationStatus.REVOKED);
        record.setReviewedByUserId(adminUserId);
        record.setReviewedAt(LocalDateTime.now());
        record.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "Posting privileges permanently revoked");

        IndividualPosterVerification saved = verificationRepository.save(record);
        invalidateEligibilityCache(targetUserId);

        auditLog(adminUserId, adminEmail, saved.getId(), "POSTER_PRIVILEGES_REVOKED",
                "Revoked poster privileges for userId=" + targetUserId + ": " + record.getRejectionReason(),
                AuditSeverity.CRITICAL, "REVOKED");

        return mapToResponse(saved);
    }

    private User resolveUser(Long userId, String email) {
        if (userId != null) {
            return userRepository.findById(userId).orElse(null);
        }
        if (email != null && !email.isBlank()) {
            return userRepository.findByEmail(email.trim().toLowerCase()).orElse(null);
        }
        return null;
    }

    private PosterVerificationResponse mapToResponse(IndividualPosterVerification entity) {
        PosterVerificationStatus status = entity.getStatus();
        return PosterVerificationResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .status(status)
                .statusDisplayName(status.getDisplayName())
                .professionalTitle(entity.getProfessionalTitle())
                .organizationOrBusinessName(entity.getOrganizationOrBusinessName())
                .websiteUrl(entity.getWebsiteUrl())
                .linkedinUrl(entity.getLinkedinUrl())
                .verificationMethod(entity.getVerificationMethod())
                .workEmail(entity.getWorkEmail())
                .workEmailVerified(entity.isWorkEmailVerified())
                .submissionNotes(entity.getSubmissionNotes())
                .rejectionReason(entity.getRejectionReason())
                .adminNotes(entity.getAdminNotes())
                .submittedAt(entity.getSubmittedAt())
                .reviewedByUserId(entity.getReviewedByUserId())
                .reviewedAt(entity.getReviewedAt())
                .expiresAt(entity.getExpiresAt())
                .canDraft(entity.isEligibleToDraft())
                .canPublish(entity.isEligibleToPublish())
                .nextStep(resolveNextStep(status))
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String resolveMessage(PosterVerificationStatus status, IndividualPosterVerification record) {
        return switch (status) {
            case NOT_REQUESTED -> "You have not requested individual job poster verification. Complete onboarding to post public jobs.";
            case PENDING_VERIFICATION -> "Your verification details have been received and are pending automated verification.";
            case PENDING_REVIEW -> "Your individual job poster application is currently under administrative review.";
            case VERIFIED -> "Your individual job poster account is active and verified.";
            case REJECTED -> "Your verification request was rejected. Reason: " +
                    (record != null && record.getRejectionReason() != null ? record.getRejectionReason() : "Submission requirements not met.");
            case SUSPENDED -> "Posting privileges have been temporarily suspended. Reason: " +
                    (record != null && record.getRejectionReason() != null ? record.getRejectionReason() : "Administrative review.");
            case REVOKED -> "Individual job posting privileges are permanently revoked for this account.";
            case EXPIRED -> "Your job poster verification expired on " +
                    (record != null ? record.getExpiresAt() : "prior date") + ". Please renew your verification to post jobs.";
        };
    }

    private String resolveNextStep(PosterVerificationStatus status) {
        return switch (status) {
            case NOT_REQUESTED -> "Submit the individual job poster onboarding form to request posting privileges.";
            case PENDING_VERIFICATION -> "Verify your work email or complete required validation steps.";
            case PENDING_REVIEW -> "Our compliance team will review your application within 1 business day.";
            case VERIFIED -> "You can create and publish jobs according to your active subscription quota.";
            case REJECTED -> "Correct the highlighted issues and resubmit your verification request.";
            case SUSPENDED -> "Contact support or system administrators to request reinstatement.";
            case REVOKED -> "Posting privileges are permanently withdrawn.";
            case EXPIRED -> "Submit a renewal verification request to reactivate your publishing capabilities.";
        };
    }

    private void invalidateEligibilityCache(Long userId) {
        if (userId == null) return;
        try {
            CacheManager cacheManager = cacheManagerProvider.getIfAvailable();
            if (cacheManager != null) {
                var cache = cacheManager.getCache("poster_eligibility");
                if (cache != null) {
                    cache.evict(userId);
                }
            }
            RedisTemplate<String, Object> redisTemplate = redisTemplateProvider.getIfAvailable();
            if (redisTemplate != null) {
                redisTemplate.delete("poster:eligibility:" + userId);
                redisTemplate.delete("poster:verification:" + userId);
            }
        } catch (Exception e) {
            log.warn("Cache eviction failed for poster eligibility userId={}: {}", userId, e.getMessage());
        }
    }

    private void auditLog(Long actorId, String actorEmail, Long targetId, String action, String details, AuditSeverity severity, String outcome) {
        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        actorId, actorEmail, targetId, null,
                        action, details, "POSTER_ELIGIBILITY", severity, outcome, null,
                        "{\"targetVerificationId\":" + targetId + ",\"action\":\"" + action + "\"}"
                );
            } catch (Exception ex) {
                log.warn("Failed to persist poster audit log: {}", ex.getMessage());
            }
        }
    }
}
