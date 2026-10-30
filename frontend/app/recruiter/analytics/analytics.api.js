import { apiClient } from '/js/core/api-client.js';

export const analyticsApi = {
    async getSummary(period = '30d', companyId = null) {
        let url = `/api/recruiter/analytics?period=${encodeURIComponent(period)}`;
        if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
        return await apiClient.request(url);
    },

    async getFunnel(companyId = null, jobId = null, startDate = null, endDate = null) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (jobId) params.append('jobId', jobId);
        if (startDate) params.append('startDate', startDate);
        if (endDate) params.append('endDate', endDate);
        return await apiClient.request(`/api/v1/recruitment/analytics/funnel?${params.toString()}`);
    },

    async getDurations(companyId = null, startDate = null, endDate = null) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (startDate) params.append('startDate', startDate);
        if (endDate) params.append('endDate', endDate);
        return await apiClient.request(`/api/v1/recruitment/analytics/durations?${params.toString()}`);
    },

    async getOperations(companyId = null) {
        let url = '/api/v1/recruitment/analytics/operations';
        if (companyId) url += `?companyId=${encodeURIComponent(companyId)}`;
        return await apiClient.request(url);
    },

    async getOffers(companyId = null, startDate = null, endDate = null) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (startDate) params.append('startDate', startDate);
        if (endDate) params.append('endDate', endDate);
        return await apiClient.request(`/api/v1/recruitment/analytics/offers?${params.toString()}`);
    },

    async getInterviews(companyId = null, jobId = null, startDate = null, endDate = null) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (jobId) params.append('jobId', jobId);
        if (startDate) params.append('startDate', startDate);
        if (endDate) params.append('endDate', endDate);
        return await apiClient.request(`/api/v1/recruitment/analytics/interviews?${params.toString()}`);
    },

    async getJobs(companyId = null) {
        try {
            let url = '/api/v1/recruiter/jobs?size=100';
            if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
            const res = await apiClient.request(url);
            return res?.content || res || [];
        } catch (e) {
            return [];
        }
    },

    async exportReport(reportType = 'FUNNEL', startDate = null, endDate = null, companyId = null) {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const params = new URLSearchParams();
        params.append('reportType', reportType);
        if (companyId) params.append('companyId', companyId);
        if (startDate) params.append('startDate', startDate);
        if (endDate) params.append('endDate', endDate);

        const response = await fetch(`/api/v1/recruitment/analytics/export?${params.toString()}`, {
            method: 'GET',
            headers: {
                'Authorization': `Bearer ${token}`
            }
        });

        if (!response.ok) {
            const errData = await response.json().catch(() => ({}));
            const err = new Error(errData.message || 'Report export failed');
            err.status = response.status;
            err.code = errData.errorCode || errData.code;
            throw err;
        }

        return await response.blob();
    }
};
