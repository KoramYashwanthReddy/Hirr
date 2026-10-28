/**
 * HirrApp Analytics & Reporting Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Integrates:
 * - Module 33 Company Analytics Dashboard (/api/v1/analytics/company/dashboard)
 * - Module 33 Report Exports (CSV/XLSX Blob download handling)
 * - Module 33 SuperAdmin Analytics & Usage Aggregation
 * - Legacy SuperAdmin overview fallback
 */

import { httpClient } from '../http-client.js';

export const analyticsAdapter = {
    /**
     * Retrieves company analytics dashboard data.
     * Route: GET /api/v1/analytics/company/dashboard
     */
    async getCompanyDashboard() {
        return await httpClient.get('/api/v1/analytics/company/dashboard');
    },

    /**
     * Downloads an exported report as a Blob (CSV / XLSX).
     * Route: GET /api/v1/analytics/company/reports/export
     */
    async exportCompanyReport(reportType = 'HIRING_FUNNEL', format = 'CSV') {
        const blob = await httpClient.download('/api/v1/analytics/company/reports/export', {
            params: { reportType, format }
        });

        // Trigger browser file download if running in browser window
        if (typeof window !== 'undefined' && typeof document !== 'undefined' && window.URL && window.URL.createObjectURL) {
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.style.display = 'none';
            a.href = url;
            const ext = format.toLowerCase() === 'xlsx' ? 'xlsx' : 'csv';
            a.download = blob.filename || `${reportType.toLowerCase()}-report.${ext}`;
            document.body.appendChild(a);
            a.click();
            setTimeout(() => {
                window.URL.revokeObjectURL(url);
                document.body.removeChild(a);
            }, 100);
        }

        return blob;
    },

    /**
     * Retrieves SuperAdmin platform analytics.
     * Route: GET /api/v1/analytics/superadmin/dashboard
     */
    async getSuperAdminDashboard(timeRange = '30d') {
        try {
            return await httpClient.get('/api/v1/analytics/superadmin/dashboard', {
                params: { timeRange }
            });
        } catch (err) {
            // Fallback to legacy endpoint if v1 dashboard route not ready
            if (err.status === 404) {
                return await httpClient.get('/api/super-admin/analytics/overview', {
                    params: { timeRange }
                });
            }
            throw err;
        }
    },

    /**
     * Retrieves platform-wide aggregated tenant usage.
     * Route: GET /api/v1/analytics/superadmin/usage/aggregate
     */
    async getAggregatedUsage(page = 0, size = 20, status = 'ACTIVE') {
        return await httpClient.get('/api/v1/analytics/superadmin/usage/aggregate', {
            params: { page, size, status }
        });
    },

    /**
     * Retrieves recruiter and hiring team workload metrics.
     * Route: GET /api/v1/analytics/recruiters/workload
     */
    async getRecruiterWorkload(recruiterId = null, period = '30d', from = null, to = null) {
        const params = { period };
        if (recruiterId) params.recruiterId = recruiterId;
        if (from) params.from = from;
        if (to) params.to = to;
        return await httpClient.get('/api/v1/analytics/recruiters/workload', { params });
    },

    /**
     * Retrieves individual job performance metrics (views, saves, conversion rates).
     * Route: GET /api/v1/analytics/recruitment/jobs/{jobId}
     */
    async getJobPerformance(jobId) {
        return await httpClient.get(`/api/v1/analytics/recruitment/jobs/${encodeURIComponent(jobId)}`);
    },

    /**
     * Retrieves recruitment overview metrics.
     * Route: GET /api/v1/analytics/recruitment/overview
     */
    async getRecruitmentOverview(period = '30d', from = null, to = null) {
        const params = { period };
        if (from) params.from = from;
        if (to) params.to = to;
        return await httpClient.get('/api/v1/analytics/recruitment/overview', { params });
    }
};
