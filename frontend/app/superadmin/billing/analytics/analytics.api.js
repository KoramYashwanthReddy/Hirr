/**
 * Super Admin Revenue Analytics, MRR & ARR API Client (Module 53)
 */
const RevenueAnalyticsApi = (function() {
    'use strict';

    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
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
            let url = `/api/super-admin/billing/analytics/summary?period=${encodeURIComponent(period)}&currency=${encodeURIComponent(currency)}`;
            if (startDate) url += `&startDate=${encodeURIComponent(startDate)}`;
            if (endDate) url += `&endDate=${encodeURIComponent(endDate)}`;
            return request(url);
        },

        getTrends: (currency = 'INR', months = 6) => {
            return request(`/api/super-admin/billing/analytics/trends?currency=${encodeURIComponent(currency)}&months=${months}`);
        },

        getByPlan: (currency = 'INR') => {
            return request(`/api/super-admin/billing/analytics/by-plan?currency=${encodeURIComponent(currency)}`);
        },

        getByInterval: (currency = 'INR') => {
            return request(`/api/super-admin/billing/analytics/by-interval?currency=${encodeURIComponent(currency)}`);
        },

        getBySegment: (currency = 'INR') => {
            return request(`/api/super-admin/billing/analytics/by-segment?currency=${encodeURIComponent(currency)}`);
        },

        getDrilldown: (currency = 'INR', planId = null, status = null, page = 0, size = 20) => {
            let url = `/api/super-admin/billing/analytics/drilldown?currency=${encodeURIComponent(currency)}&page=${page}&size=${size}`;
            if (planId) url += `&planId=${planId}`;
            if (status) url += `&status=${encodeURIComponent(status)}`;
            return request(url);
        },

        getSnapshots: (currency = 'INR') => {
            return request(`/api/super-admin/billing/analytics/snapshots?currency=${encodeURIComponent(currency)}`);
        },

        generateSnapshot: (payload) => {
            return request('/api/super-admin/billing/analytics/snapshots/generate', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        exportReport: (period = 'current_month', currency = 'INR') => {
            return request(`/api/super-admin/billing/analytics/export?period=${encodeURIComponent(period)}&currency=${encodeURIComponent(currency)}`, {
                isBlob: true
            });
        }
    };
})();
