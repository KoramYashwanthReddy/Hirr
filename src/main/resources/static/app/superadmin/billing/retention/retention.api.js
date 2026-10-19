/**
 * Super Admin Churn, Retention, Renewal & Cohort Analytics API Client (Module 54)
 */
const RetentionAnalyticsApi = (function() {
    'use strict';

    function getAuthHeaders() {
        const token = localStorage.getItem('hyrrapp_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    }

    async function request(url, options = {}) {
        const finalOptions = {
            ...options,
            headers: {
                ...getAuthHeaders(),
                ...(options.headers || {})
            }
        };

        const res = await fetch(url, finalOptions);
        if (options.isBlob) {
            if (!res.ok) throw new Error(`HTTP ${res.status}: ${res.statusText}`);
            return res.blob();
        }

        const data = await res.json().catch(() => null);
        if (!res.ok) {
            const errorMsg = data && (data.message || data.error) ? (data.message || data.error) : `HTTP ${res.status}: ${res.statusText}`;
            const error = new Error(errorMsg);
            error.status = res.status;
            error.data = data;
            throw error;
        }

        return data ? (data.data !== undefined ? data.data : data) : null;
    }

    return {
        getSummary: (period = 'current_month', currency = 'INR', startDate = null, endDate = null) => {
            let url = `/api/super-admin/billing/retention/summary?period=${encodeURIComponent(period)}&currency=${encodeURIComponent(currency)}`;
            if (startDate) url += `&startDate=${encodeURIComponent(startDate)}`;
            if (endDate) url += `&endDate=${encodeURIComponent(endDate)}`;
            return request(url);
        },

        getCohorts: (cohortType = 'FIRST_PAID', lookbackMonths = 6) => {
            return request(`/api/super-admin/billing/retention/cohorts?cohortType=${encodeURIComponent(cohortType)}&lookbackMonths=${lookbackMonths}`);
        },

        getRenewals: (period = 'current_month') => {
            return request(`/api/super-admin/billing/retention/renewals?period=${encodeURIComponent(period)}`);
        },

        getByPlan: (currency = 'INR') => {
            return request(`/api/super-admin/billing/retention/by-plan?currency=${encodeURIComponent(currency)}`);
        },

        getBySegment: (currency = 'INR') => {
            return request(`/api/super-admin/billing/retention/by-segment?currency=${encodeURIComponent(currency)}`);
        },

        getDrilldown: (status = null, page = 0, size = 20) => {
            let url = `/api/super-admin/billing/retention/drilldown?page=${page}&size=${size}`;
            if (status) url += `&status=${encodeURIComponent(status)}`;
            return request(url);
        },

        getSnapshots: () => {
            return request('/api/super-admin/billing/retention/snapshots');
        },

        generateSnapshot: (payload) => {
            return request('/api/super-admin/billing/retention/snapshots/generate', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        exportReport: (period = 'current_month', currency = 'INR') => {
            return request(`/api/super-admin/billing/retention/export?period=${encodeURIComponent(period)}&currency=${encodeURIComponent(currency)}`, {
                isBlob: true
            });
        }
    };
})();
