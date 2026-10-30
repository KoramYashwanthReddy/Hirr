/**
 * HirrApp Individual Job Poster API Adapter
 * Module 34 — Complete Role-Based UI Integration
 *
 * Direct integration with authoritative backend endpoints:
 * - /api/v1/jobs/poster/eligibility
 * - /api/v1/jobs/poster/verify
 * - /api/v1/jobs/poster/verification
 * - /api/v1/jobs/manage/mine
 * - /api/v1/jobs/manage/drafts
 * - /api/v1/jobs/manage/stats
 * - /api/v1/jobs/manage/entitlements
 * - /api/v1/jobs/manage/entitlements/preflight
 */

import { httpClient } from '/js/api/http-client.js';
import { jobsAdapter } from '/js/api/adapters/jobs.adapter.js';

export const individualPosterApi = {
    /**
     * Retrieve individual poster verification and eligibility status.
     */
    async getEligibility() {
        return await jobsAdapter.getPosterEligibility();
    },

    /**
     * Submit individual poster verification application.
     */
    async submitVerification(payload) {
        return await jobsAdapter.submitPosterVerification(payload);
    },

    /**
     * Retrieve submitted verification details.
     */
    async getVerificationDetails() {
        return await jobsAdapter.getPosterVerification();
    },

    /**
     * Retrieve authenticated individual poster's jobs with pagination.
     */
    async getMyJobs(page = 0, size = 20) {
        return await jobsAdapter.getMyIndividualJobs(page, size);
    },

    /**
     * Retrieve individual user's draft requisitions.
     */
    async getDrafts(page = 0, size = 20) {
        return await jobsAdapter.getDrafts(null, page, size);
    },

    /**
     * Retrieve individual job statistics summary.
     */
    async getStats() {
        return await jobsAdapter.getJobManagementStats(null);
    },

    /**
     * Retrieve authoritative job posting entitlements, quotas, and subscription plan.
     */
    async getEntitlements() {
        return await jobsAdapter.getJobEntitlements(null);
    },

    /**
     * Preflight validate a proposed job operation (e.g. 'PUBLISH_JOB', 'CREATE_DRAFT').
     */
    async preflight(operation, jobId = null) {
        return await jobsAdapter.preflightJobOperation(operation, null, jobId);
    },

    /**
     * Publish a draft or existing job.
     */
    async publishJob(jobId) {
        return await jobsAdapter.publishJob(jobId, null);
    },

    /**
     * Schedule job for future publication.
     */
    async scheduleJob(jobId, scheduledPublishAt, version = null) {
        return await jobsAdapter.scheduleJob(jobId, scheduledPublishAt, version);
    },

    /**
     * Cancel scheduled publication, reverting back to DRAFT.
     */
    async cancelScheduledJob(jobId, version = null) {
        return await jobsAdapter.cancelScheduledJob(jobId, version);
    },

    /**
     * Close an active job listing with reason.
     */
    async closeJob(jobId, reason = '', version = null) {
        return await jobsAdapter.closeJob(jobId, reason, version);
    },

    /**
     * Reopen an expired or closed job listing.
     */
    async reopenJob(jobId, version = null) {
        return await jobsAdapter.reopenJob(jobId, version);
    },

    /**
     * Archive job requisition.
     */
    async archiveJob(jobId, version = null) {
        return await jobsAdapter.archiveJob(jobId, version);
    },

    /**
     * Delete or soft-archive job requisition.
     */
    async deleteJob(jobId) {
        return await jobsAdapter.deleteJob(jobId);
    },

    /**
     * Duplicate job into a clean new DRAFT requisition.
     */
    async duplicateJob(jobId) {
        return await jobsAdapter.duplicateJob(jobId);
    },

    /**
     * Module 06 / Module 18: Check promotion eligibility for an individual poster job.
     */
    async getPromotionEligibility(jobId) {
        return await jobsAdapter.getPromotionEligibility(jobId, null);
    },

    /**
     * Module 06 / Module 18: Activate or schedule a job promotion.
     */
    async promoteJob(jobId, payload) {
        return await jobsAdapter.promoteJob(jobId, payload, null);
    },

    /**
     * Module 06 / Module 18: List promotion history for an individual poster job.
     */
    async listJobPromotions(jobId) {
        return await jobsAdapter.listJobPromotions(jobId, null);
    },

    /**
     * Module 06 / Module 18: Cancel an active or scheduled job promotion.
     */
    async cancelJobPromotion(jobId, promotionId, reason = '') {
        return await jobsAdapter.cancelJobPromotion(jobId, promotionId, reason, null);
    }
};
