/**
 * HirrApp Job Authenticity, Risk Assessment, Fraud Reporting & Compliance Adapter
 * Module 29 — Frontend API Integration Layer
 */

import { httpClient } from '../http-client.js';

export const jobAuthenticityAdapter = {
    /**
     * Submit a job fraud report as an authenticated job seeker.
     */
    async submitFraudReport(jobId, reportData) {
        return await httpClient.post(`/api/v1/jobs/${jobId}/reports`, reportData, {
            idempotent: false,
            retries: 0
        });
    },

    /**
     * Retrieve authenticated user's submitted job fraud reports.
     */
    async getMyReports(page = 0, size = 15) {
        return await httpClient.get('/api/v1/my/job-reports/paginated', {
            params: { page, size }
        });
    },

    /**
     * Get employer verification status.
     */
    async getEmployerVerification(companyId = null) {
        const params = {};
        if (companyId) params.companyId = companyId;
        return await httpClient.get('/api/v1/employer/verification', { params });
    },

    /**
     * Submit employer verification request with evidence documents.
     */
    async submitEmployerVerification(submissionData) {
        return await httpClient.post('/api/v1/employer/verification', submissionData, {
            idempotent: false,
            retries: 0
        });
    },

    /**
     * Admin: Retrieve paginated job risk assessments queue.
     */
    async getJobRiskAssessments(params = {}) {
        return await httpClient.get('/api/v1/admin/job-risk-assessments', { params });
    },

    /**
     * Admin: Get latest risk assessment details for a specific job.
     */
    async getJobRiskAssessment(jobId) {
        return await httpClient.get(`/api/v1/admin/job-risk-assessments/job/${jobId}`);
    },

    /**
     * Admin: Override automated risk assessment with documented reason.
     */
    async overrideRiskAssessment(assessmentId, reason) {
        return await httpClient.post(`/api/v1/admin/job-risk-assessments/${assessmentId}/override`, { reason });
    },

    /**
     * Admin: Trigger on-demand deterministic risk evaluation for a job.
     */
    async assessJobRisk(jobId, triggerReason = 'MANUAL_ADMIN_TRIGGER') {
        return await httpClient.post(`/api/v1/admin/jobs/${jobId}/assess-risk`, null, {
            params: { triggerReason }
        });
    },

    /**
     * Admin: Retrieve paginated fraud reports queue with filters.
     */
    async getFraudReportsQueue(params = {}) {
        return await httpClient.get('/api/v1/admin/job-reports', { params });
    },

    /**
     * Admin: Get single fraud report details.
     */
    async getFraudReportDetail(reportId) {
        return await httpClient.get(`/api/v1/admin/job-reports/${reportId}`);
    },

    /**
     * Admin: Update status of a fraud report.
     */
    async updateFraudReportStatus(reportId, statusData) {
        return await httpClient.patch(`/api/v1/admin/job-reports/${reportId}/status`, statusData);
    },

    /**
     * Admin: Retrieve employer verification queue.
     */
    async getVerificationQueue(params = {}) {
        return await httpClient.get('/api/v1/admin/job-verification-requests', { params });
    },

    /**
     * Admin: Record decision on an employer verification request.
     */
    async decideVerification(requestId, decision, notes = '') {
        return await httpClient.post(`/api/v1/admin/job-verification-requests/${requestId}/decision`, null, {
            params: { decision, notes }
        });
    },

    /**
     * Admin: Apply moderation action on a job listing (APPROVE, PAUSE, REJECT, REMOVE, RESTORE).
     */
    async takeModerationDecision(jobId, decisionData) {
        return await httpClient.post(`/api/v1/admin/moderation/jobs/${jobId}/decision`, decisionData);
    }
};

if (typeof window !== 'undefined') {
    window.jobAuthenticityAdapter = jobAuthenticityAdapter;
}
