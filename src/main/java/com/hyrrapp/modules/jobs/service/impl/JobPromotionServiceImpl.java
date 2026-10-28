package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.jobs.service.JobEntitlementService;
import com.hyrrapp.modules.jobs.service.JobPromotionService;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Production-Grade Implementation of JobPromotionService (Module 18).
 * Enforces subscription-based promotion quotas, lifecycle transitions, search priority,
 * transparent badges, and thread-safe persistence.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobPromotionServiceImpl implements JobPromotionService {

    private final JobPromotionRepository jobPromotionRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobEntitlementService jobEntitlementService;

    @Autowired(required = false)
    private JobSearchService jobSearchService;

    private Clock clock = Clock.systemDefaultZone();

    public void setClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public JobPromotionEligibilityDto checkEligibility(Long jobId, Long userId, Long companyId, String actorUsername) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        validateJobOwnership(job, userId, companyId);

        // Resolve subscription entitlements via Module 17 authoritative service
        JobPostingEntitlementDto entitlement = jobEntitlementService.resolvePostingEntitlements(userId, companyId, actorUsername);
        String planTier = entitlement.getPlanTier() != null ? entitlement.getPlanTier().toUpperCase() : "FREE";
        String ownerType = entitlement.getOwnerType() != null ? entitlement.getOwnerType() : (companyId != null ? "COMPANY" : "INDIVIDUAL");

        PromotionPlanConfig planConfig = resolvePlanConfig(ownerType, planTier);

        long activePromotions = "COMPANY".equalsIgnoreCase(ownerType)
                ? jobPromotionRepository.countByCompanyIdAndStatus(companyId, JobPromotionStatus.ACTIVE)
                : jobPromotionRepository.countByUserIdAndStatus(userId, JobPromotionStatus.ACTIVE);

        int remainingSlots = Math.max(0, planConfig.maxPromotions - (int) activePromotions);

        // Check if job is currently promoted
        Optional<JobPromotion> activePromoOpt = jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE);
        boolean isPromoted = activePromoOpt.isPresent();
        Long currentPromotionId = activePromoOpt.map(JobPromotion::getId).orElse(null);

        boolean eligible = true;
        String blockCode = null;
        String blockMsg = null;

        if (planConfig.maxPromotions <= 0) {
            eligible = false;
            blockCode = "FEATURE_NOT_INCLUDED_IN_PLAN";
            blockMsg = "Job promotions and featured listings are not included in your current " + entitlement.getPlanName() + ". Upgrade to Premium or Pro to feature jobs.";
        } else if (!job.isPubliclyDiscoverable()) {
            eligible = false;
            blockCode = "JOB_NOT_PUBLICLY_ACTIVE";
            blockMsg = "Only active and approved jobs can be promoted. Current job status: " + job.getStatus();
        } else if (isPromoted) {
            eligible = false;
            blockCode = "JOB_ALREADY_PROMOTED";
            blockMsg = "This job already has an active promotion running until " + activePromoOpt.get().getExpiresAt();
        } else if (remainingSlots <= 0) {
            eligible = false;
            blockCode = "PROMOTION_QUOTA_EXHAUSTED";
            blockMsg = "You have reached the maximum active promotions (" + planConfig.maxPromotions + ") allowed for your current subscription plan.";
        }

        List<String> availableTiers = new ArrayList<>();
        for (JobPromotionTier tier : JobPromotionTier.values()) {
            availableTiers.add(tier.name());
        }

        return JobPromotionEligibilityDto.builder()
                .jobId(jobId)
                .eligible(eligible)
                .ownerType(ownerType)
                .userId(userId)
                .companyId(companyId)
                .planTier(planTier)
                .planName(entitlement.getPlanName())
                .subscriptionStatus(entitlement.getSubscriptionStatus())
                .activePromotionsCount((int) activePromotions)
                .maxPromotionsAllowed(planConfig.maxPromotions)
                .remainingPromotionSlots(remainingSlots)
                .maxDurationDays(planConfig.maxDurationDays)
                .availableTiers(availableTiers)
                .blockReasonCode(blockCode)
                .blockReasonMessage(blockMsg)
                .jobCurrentlyPromoted(isPromoted)
                .currentPromotionId(currentPromotionId)
                .build();
    }

    @Override
    @Transactional
    public JobPromotionResponse activatePromotion(Long jobId, JobPromotionRequest request, Long userId, Long companyId, String actorUsername) {
        if (request == null) {
            request = new JobPromotionRequest();
        }

        // Idempotency guard: return previous promotion if key matches
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<JobPromotion> existing = jobPromotionRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                JobPosting job = jobPostingRepository.findById(existing.get().getJobId()).orElse(null);
                log.info("Idempotent promotion request hit for key={}. Returning existing promotion id={}",
                        request.getIdempotencyKey(), existing.get().getId());
                return JobDtoMapper.toPromotionResponse(existing.get(), job != null ? job.getTitle() : "");
            }
        }

        // 1. Fetch & lock job
        JobPosting job = jobPostingRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        validateJobOwnership(job, userId, companyId);

        if (!job.isPubliclyDiscoverable()) {
            throw new BadRequestException("Job id=" + jobId + " is not currently active and publicly discoverable. Only approved active jobs can be promoted.");
        }

        // 2. Verify no active promotion already exists for this job
        Optional<JobPromotion> activeOpt = jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE);
        if (activeOpt.isPresent()) {
            throw new DuplicateResourceException("Job id=" + jobId + " already has an active promotion (id=" + activeOpt.get().getId() + "). Cannot activate duplicate promotion.");
        }

        // 3. Subscription & entitlement enforcement via Module 17
        JobPostingEntitlementDto entitlement = jobEntitlementService.resolvePostingEntitlements(userId, companyId, actorUsername);
        String planTier = entitlement.getPlanTier() != null ? entitlement.getPlanTier().toUpperCase() : "FREE";
        String ownerType = entitlement.getOwnerType() != null ? entitlement.getOwnerType() : (companyId != null ? "COMPANY" : "INDIVIDUAL");

        PromotionPlanConfig planConfig = resolvePlanConfig(ownerType, planTier);

        if (planConfig.maxPromotions <= 0) {
            throw new UsageLimitExceededException("FEATURED_JOB_PROMOTIONS", 0, 0,
                    "Job promotions are not included in your current subscription plan (" + entitlement.getPlanName() + "). Please upgrade to Premium or Pro.");
        }

        long activePromotions = "COMPANY".equalsIgnoreCase(ownerType)
                ? jobPromotionRepository.countByCompanyIdAndStatus(companyId, JobPromotionStatus.ACTIVE)
                : jobPromotionRepository.countByUserIdAndStatus(userId, JobPromotionStatus.ACTIVE);

        if (activePromotions >= planConfig.maxPromotions) {
            throw new UsageLimitExceededException("FEATURED_JOB_PROMOTIONS", (int) activePromotions, planConfig.maxPromotions,
                    "Active promotion limit reached (" + activePromotions + "/" + planConfig.maxPromotions + ") for plan " + entitlement.getPlanName());
        }

        // 4. Validate duration
        int durationDays = (request.getDurationDays() != null && request.getDurationDays() > 0)
                ? request.getDurationDays() : 14;

        if (durationDays > planConfig.maxDurationDays) {
            throw new BadRequestException("Requested promotion duration of " + durationDays + " days exceeds the maximum allowed duration of "
                    + planConfig.maxDurationDays + " days for your current plan.");
        }

        // 5. Determine scheduling vs immediate activation
        LocalDateTime now = LocalDateTime.now(clock);
        boolean isScheduled = request.getScheduledStartAt() != null && request.getScheduledStartAt().isAfter(now);

        JobPromotionStatus initialStatus;
        LocalDateTime startAt;
        LocalDateTime expiresAt;

        if (isScheduled) {
            initialStatus = JobPromotionStatus.SCHEDULED;
            startAt = request.getScheduledStartAt();
            expiresAt = startAt.plusDays(durationDays);
        } else {
            initialStatus = JobPromotionStatus.ACTIVE;
            startAt = now;
            expiresAt = now.plusDays(durationDays);
        }

        JobPromotionTier tier = JobPromotionTier.fromStringOrDefault(request.getPromotionTier());

        // 6. Persist JobPromotion entity
        JobPromotion promotion = JobPromotion.builder()
                .jobId(jobId)
                .accountType(ownerType)
                .userId(job.getUserId())
                .companyId(job.getCompanyId())
                .promotionTier(tier)
                .status(initialStatus)
                .scheduledStartAt(isScheduled ? startAt : null)
                .activatedAt(isScheduled ? null : startAt)
                .expiresAt(expiresAt)
                .idempotencyKey(request.getIdempotencyKey())
                .createdBy(actorUsername)
                .impressionsCount(0)
                .clicksCount(0)
                .applicationsCount(0)
                .build();

        JobPromotion savedPromotion = jobPromotionRepository.save(promotion);

        // 7. Update JobPosting entity if activated immediately
        if (initialStatus == JobPromotionStatus.ACTIVE) {
            job.setIsFeatured(true);
            job.setPromotionTier(tier.name());
            job.setPromotionExpiresAt(expiresAt);
            jobPostingRepository.save(job);

            evictSearchCaches();
        }

        log.info("Successfully created {} promotion id={} for job id={} tier={} expiresAt={}",
                initialStatus, savedPromotion.getId(), jobId, tier, expiresAt);

        return JobDtoMapper.toPromotionResponse(savedPromotion, job.getTitle());
    }

    @Override
    @Transactional
    public JobPromotionResponse cancelPromotion(Long jobId, Long promotionId, String reason, String actorUsername, Long userId, Long companyId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        validateJobOwnership(job, userId, companyId);

        JobPromotion promotion = jobPromotionRepository.findByIdForUpdate(promotionId)
                .orElseThrow(() -> new ResourceNotFoundException("Job promotion not found with id: " + promotionId));

        if (!promotion.getJobId().equals(jobId)) {
            throw new BadRequestException("Promotion id=" + promotionId + " does not belong to job id=" + jobId);
        }

        if (promotion.getStatus() != JobPromotionStatus.ACTIVE && promotion.getStatus() != JobPromotionStatus.SCHEDULED) {
            throw new BadRequestException("Promotion id=" + promotionId + " cannot be cancelled because it is in status " + promotion.getStatus());
        }

        LocalDateTime now = LocalDateTime.now(clock);
        promotion.setStatus(JobPromotionStatus.CANCELLED);
        promotion.setCancelledAt(now);
        promotion.setCancelledBy(actorUsername);
        promotion.setCancelReason(reason != null && !reason.isBlank() ? reason.trim() : "Cancelled by user");

        JobPromotion updated = jobPromotionRepository.save(promotion);

        // Reset JobPosting featured flags if this promotion was active
        if (Boolean.TRUE.equals(job.getIsFeatured())) {
            job.setIsFeatured(false);
            job.setPromotionTier(null);
            job.setPromotionExpiresAt(null);
            jobPostingRepository.save(job);

            evictSearchCaches();
        }

        log.info("Promotion id={} for job id={} was cancelled by {}", promotionId, jobId, actorUsername);
        return JobDtoMapper.toPromotionResponse(updated, job.getTitle());
    }

    @Override
    @Transactional(readOnly = true)
    public JobPromotionResponse getPromotion(Long jobId, Long promotionId, String actorUsername, Long userId, Long companyId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        validateJobOwnership(job, userId, companyId);

        JobPromotion promo = jobPromotionRepository.findById(promotionId)
                .orElseThrow(() -> new ResourceNotFoundException("Promotion not found with id: " + promotionId));

        if (!promo.getJobId().equals(jobId)) {
            throw new BadRequestException("Promotion does not belong to job id=" + jobId);
        }

        return JobDtoMapper.toPromotionResponse(promo, job.getTitle());
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPromotionResponse> getJobPromotions(Long jobId, String actorUsername, Long userId, Long companyId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        validateJobOwnership(job, userId, companyId);

        List<JobPromotion> promos = jobPromotionRepository.findByJobIdOrderByCreatedAtDesc(jobId);
        List<JobPromotionResponse> results = new ArrayList<>();
        for (JobPromotion p : promos) {
            results.add(JobDtoMapper.toPromotionResponse(p, job.getTitle()));
        }
        return results;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int processDuePromotions(LocalDateTime now) {
        List<JobPromotion> duePromotions = jobPromotionRepository.findDueScheduledPromotions(now);
        if (duePromotions.isEmpty()) {
            return 0;
        }

        int activatedCount = 0;
        for (JobPromotion promo : duePromotions) {
            try {
                JobPosting job = jobPostingRepository.findByIdForUpdate(promo.getJobId()).orElse(null);
                if (job == null || !job.isPubliclyDiscoverable()) {
                    log.warn("Scheduled promotion id={} target job id={} is no longer discoverable. Rejecting promotion.",
                            promo.getId(), promo.getJobId());
                    promo.setStatus(JobPromotionStatus.REJECTED);
                    promo.setCancelReason("Target job is no longer active or publicly discoverable");
                    jobPromotionRepository.save(promo);
                    continue;
                }

                promo.setStatus(JobPromotionStatus.ACTIVE);
                promo.setActivatedAt(now);
                jobPromotionRepository.save(promo);

                job.setIsFeatured(true);
                job.setPromotionTier(promo.getPromotionTier().name());
                job.setPromotionExpiresAt(promo.getExpiresAt());
                jobPostingRepository.save(job);

                activatedCount++;
                log.info("Scheduler successfully activated scheduled promotion id={} for job id={}", promo.getId(), job.getId());
            } catch (Exception e) {
                log.error("Failed to activate scheduled promotion id={}: {}", promo.getId(), e.getMessage());
            }
        }

        if (activatedCount > 0) {
            evictSearchCaches();
        }
        return activatedCount;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int processExpiredPromotions(LocalDateTime now) {
        List<JobPromotion> expiredPromotions = jobPromotionRepository.findExpiredPromotions(now);
        if (expiredPromotions.isEmpty()) {
            return 0;
        }

        int expiredCount = 0;
        for (JobPromotion promo : expiredPromotions) {
            try {
                promo.setStatus(JobPromotionStatus.EXPIRED);
                jobPromotionRepository.save(promo);

                JobPosting job = jobPostingRepository.findByIdForUpdate(promo.getJobId()).orElse(null);
                if (job != null && Boolean.TRUE.equals(job.getIsFeatured())) {
                    // Check if another active promotion exists
                    Optional<JobPromotion> anotherActive = jobPromotionRepository.findFirstByJobIdAndStatus(job.getId(), JobPromotionStatus.ACTIVE);
                    if (anotherActive.isEmpty()) {
                        job.setIsFeatured(false);
                        job.setPromotionTier(null);
                        job.setPromotionExpiresAt(null);
                        jobPostingRepository.save(job);
                    }
                }

                expiredCount++;
                log.info("Scheduler expired promotion id={} for job id={}", promo.getId(), promo.getJobId());
            } catch (Exception e) {
                log.error("Failed to expire promotion id={}: {}", promo.getId(), e.getMessage());
            }
        }

        if (expiredCount > 0) {
            evictSearchCaches();
        }
        return expiredCount;
    }

    @Override
    @Transactional
    public void handleJobClosedOrExpired(Long jobId, String reason, String actorUsername) {
        List<JobPromotion> activeOrScheduled = jobPromotionRepository.findActiveOrScheduledByJobId(jobId);
        LocalDateTime now = LocalDateTime.now(clock);

        for (JobPromotion promo : activeOrScheduled) {
            promo.setStatus(JobPromotionStatus.COMPLETED);
            promo.setCancelledAt(now);
            promo.setCancelledBy(actorUsername);
            promo.setCancelReason(reason != null ? reason : "Job listing closed or expired");
            jobPromotionRepository.save(promo);
        }

        jobPostingRepository.findById(jobId).ifPresent(job -> {
            if (Boolean.TRUE.equals(job.getIsFeatured())) {
                job.setIsFeatured(false);
                job.setPromotionTier(null);
                job.setPromotionExpiresAt(null);
                jobPostingRepository.save(job);
            }
        });

        if (!activeOrScheduled.isEmpty()) {
            evictSearchCaches();
        }
    }

    @Override
    @Transactional
    public void recordImpression(Long promotionId) {
        if (promotionId == null) return;
        jobPromotionRepository.findById(promotionId).ifPresent(p -> {
            p.setImpressionsCount(p.getImpressionsCount() != null ? p.getImpressionsCount() + 1 : 1);
            jobPromotionRepository.save(p);
        });
    }

    @Override
    @Transactional
    public void recordClick(Long promotionId) {
        if (promotionId == null) return;
        jobPromotionRepository.findById(promotionId).ifPresent(p -> {
            p.setClicksCount(p.getClicksCount() != null ? p.getClicksCount() + 1 : 1);
            jobPromotionRepository.save(p);
        });
    }

    // --- Private Helper Methods ---

    private void validateJobOwnership(JobPosting job, Long userId, Long companyId) {
        if (job.getCompanyId() != null) {
            if (companyId != null && !job.getCompanyId().equals(companyId)) {
                throw new UnauthorizedException("Access denied: job id=" + job.getId() + " belongs to company " + job.getCompanyId());
            }
        } else if (job.getUserId() != null) {
            if (userId != null && !job.getUserId().equals(userId)) {
                throw new UnauthorizedException("Access denied: you do not own job posting id=" + job.getId());
            }
        }
    }

    private PromotionPlanConfig resolvePlanConfig(String ownerType, String planTier) {
        String tier = planTier != null ? planTier.toUpperCase() : "FREE";
        if ("COMPANY".equalsIgnoreCase(ownerType)) {
            if (tier.contains("ENTERPRISE") || tier.contains("BUSINESS")) {
                return new PromotionPlanConfig(9999, 90);
            } else if (tier.contains("PRO")) {
                return new PromotionPlanConfig(5, 30);
            } else if (tier.contains("PREMIUM")) {
                return new PromotionPlanConfig(3, 30);
            } else if (tier.contains("STARTER") || tier.contains("BASIC")) {
                return new PromotionPlanConfig(1, 14);
            } else {
                return new PromotionPlanConfig(0, 0); // Free/Unsubscribed company
            }
        } else {
            // Individual Poster
            if (tier.contains("PRO")) {
                return new PromotionPlanConfig(3, 30);
            } else if (tier.contains("PREMIUM")) {
                return new PromotionPlanConfig(1, 14);
            } else {
                return new PromotionPlanConfig(0, 0); // Free Individual
            }
        }
    }

    private void evictSearchCaches() {
        if (jobSearchService != null) {
            try {
                jobSearchService.evictSearchCache();
            } catch (Exception e) {
                log.debug("Search cache eviction failed: {}", e.getMessage());
            }
        }
    }

    private record PromotionPlanConfig(int maxPromotions, int maxDurationDays) {}
}
