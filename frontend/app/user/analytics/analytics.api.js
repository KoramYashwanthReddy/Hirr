/**
 * HirrApp Candidate Career Analytics API Client
 * Module 53: Candidate Application Outcome & Career Progress Analytics
 */

import { apiClient } from '/js/core/api-client.js';

const BASE_URL = '/api/v1/candidates/analytics';

export const analyticsApi = {
    /**
     * Get aggregate overview metrics
     * @param {string} window - LAST_30_DAYS | LAST_90_DAYS | LAST_6_MONTHS | LAST_YEAR | ALL_TIME | CUSTOM
     * @param {string} [customStart] - ISO string
     * @param {string} [customEnd] - ISO string
     */
    async getOverview(window = '', customStart = '', customEnd = '') {
        let url = `${BASE_URL}/overview?`;
        if (window) url += `window=${encodeURIComponent(window)}&`;
        if (customStart) url += `customStart=${encodeURIComponent(customStart)}&`;
        if (customEnd) url += `customEnd=${encodeURIComponent(customEnd)}&`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Get 5-stage recruitment funnel progression
     */
    async getFunnel(window = '', customStart = '', customEnd = '') {
        let url = `${BASE_URL}/funnel?`;
        if (window) url += `window=${encodeURIComponent(window)}&`;
        if (customStart) url += `customStart=${encodeURIComponent(customStart)}&`;
        if (customEnd) url += `customEnd=${encodeURIComponent(customEnd)}&`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Get interview breakdown and completion stats
     */
    async getInterviews(window = '', customStart = '', customEnd = '') {
        let url = `${BASE_URL}/interviews?`;
        if (window) url += `window=${encodeURIComponent(window)}&`;
        if (customStart) url += `customStart=${encodeURIComponent(customStart)}&`;
        if (customEnd) url += `customEnd=${encodeURIComponent(customEnd)}&`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Get response time statistics and distribution buckets
     */
    async getResponseTimes(window = '', customStart = '', customEnd = '') {
        let url = `${BASE_URL}/response-times?`;
        if (window) url += `window=${encodeURIComponent(window)}&`;
        if (customStart) url += `customStart=${encodeURIComponent(customStart)}&`;
        if (customEnd) url += `customEnd=${encodeURIComponent(customEnd)}&`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Get time-series monthly activity points
     */
    async getTimeSeries(lookbackMonths = 6) {
        const res = await apiClient.request(`${BASE_URL}/time-series?lookbackMonths=${lookbackMonths}`, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Compare two historical periods
     */
    async comparePeriods(periodA = 'CURRENT_MONTH', periodB = 'PREVIOUS_MONTH') {
        const url = `${BASE_URL}/comparison?periodA=${encodeURIComponent(periodA)}&periodB=${encodeURIComponent(periodB)}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Get paginated drill-down applications for a stage or status
     */
    async getDrillDown(stageOrStatus = 'ALL', page = 0, size = 10) {
        const url = `${BASE_URL}/drill-down?stageOrStatus=${encodeURIComponent(stageOrStatus)}&page=${page}&size=${size}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Download server-generated CSV export
     */
    async downloadCsv(window = '', customStart = '', customEnd = '') {
        let url = `${BASE_URL}/export/csv?`;
        if (window) url += `window=${encodeURIComponent(window)}&`;
        if (customStart) url += `customStart=${encodeURIComponent(customStart)}&`;
        if (customEnd) url += `customEnd=${encodeURIComponent(customEnd)}&`;

        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {};
        if (token) headers['Authorization'] = `Bearer ${token}`;

        const response = await fetch(url, { credentials: 'include', headers });
        if (!response.ok) {
            const errJson = await response.json().catch(() => null);
            throw new Error(errJson?.message || `Export failed with status ${response.status}`);
        }

        const blob = await response.blob();
        const downloadUrl = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = downloadUrl;
        a.download = `career-analytics-${new Date().toISOString().slice(0, 10)}.csv`;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(downloadUrl);
        a.remove();
    },

    /**
     * Preferences
     */
    async getPreferences() {
        const res = await apiClient.request(`${BASE_URL}/preferences`, { method: 'GET' });
        return res?.data || res;
    },

    async updatePreferences(dto) {
        const res = await apiClient.request(`${BASE_URL}/preferences`, {
            method: 'PUT',
            body: JSON.stringify(dto),
            headers: { 'Content-Type': 'application/json' }
        });
        return res?.data || res;
    },

    /**
     * Subscription Entitlements
     */
    async getEntitlements() {
        const res = await apiClient.request(`${BASE_URL}/entitlements`, { method: 'GET' });
        return res?.data || res;
    }
};

