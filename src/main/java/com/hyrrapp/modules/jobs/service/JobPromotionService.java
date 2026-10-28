package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.jobs.dto.JobPromotionEligibilityDto;
import com.hyrrapp.modules.jobs.dto.JobPromotionRequest;
import com.hyrrapp.modules.jobs.dto.JobPromotionResponse;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Authoritative Centralized Job Promotion & Visibility Service (Module 18).
 * Single source of truth for:
 * - Promotion eligibility and subscription plan validation
 * - Promotion lifecycle management (activation, scheduling, cancellation, expiration)
 * - Featured search discovery priority synchronization
 * - Engagement and impression tracking
 */
public interface JobPromotionService {

    /**
     * Checks whether a job and poster are currently eligible to activate or schedule a promotion.
     */
    JobPromotionEligibilityDto checkEligibility(Long jobId, Long userId, Long companyId, String actorUsername);

    /**
     * Atomically creates and activates or schedules a job promotion.
     */
    JobPromotionResponse activatePromotion(Long jobId, JobPromotionRequest request, Long userId, Long companyId, String actorUsername);

    /**
     * Cancels an active or scheduled promotion.
     */
    JobPromotionResponse cancelPromotion(Long jobId, Long promotionId, String reason, String actorUsername, Long userId, Long companyId);

    /**
     * Gets a specific promotion record.
     */
    JobPromotionResponse getPromotion(Long jobId, Long promotionId, String actorUsername, Long userId, Long companyId);

    /**
     * Lists all promotion history for a job.
     */
    List<JobPromotionResponse> getJobPromotions(Long jobId, String actorUsername, Long userId, Long companyId);

    /**
     * Background processing: activates due scheduled promotions whose start time has arrived.
     */
    int processDuePromotions(LocalDateTime now);

    /**
     * Background processing: sweeps and marks expired promotions whose end time has passed.
     */
    int processExpiredPromotions(LocalDateTime now);

    /**
     * Deactivates promotions when the underlying job is closed, expired, archived, or suspended.
     */
    void handleJobClosedOrExpired(Long jobId, String reason, String actorUsername);

    /**
     * Records a candidate view/impression on a promoted job.
     */
    void recordImpression(Long promotionId);

    /**
     * Records candidate engagement/clicks on a promoted job.
     */
    void recordClick(Long promotionId);
}
