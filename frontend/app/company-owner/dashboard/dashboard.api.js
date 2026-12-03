// ==================================================
// COMPANY OWNER DASHBOARD API
// Location: company-owner/dashboard/dashboard.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const dashboardApi = {
    async getActiveContext() {
        return await apiClient.request('/api/company/active-context', { method: 'GET' });
    },

    /**
     * Get user memberships to determine company context
     */
    async getMyMemberships() {
        return await apiClient.request('/api/company/my-memberships', { method: 'GET' });
    },

    /**
     * Get dashboard metrics and recent summaries for the company
     */
    async getDashboardMetrics(companyId) {
        if (!Number.isSafeInteger(Number(companyId)) || Number(companyId) <= 0) {
            throw new Error('A valid active company context is required.');
        }
        return await apiClient.request(`/api/company/${Number(companyId)}/dashboard`, { method: 'GET' });
    },

    /**
     * Get current user details from storage
     */
    getCurrentUser() {
        try {
            const user = storage.getUser();
            if (user) {
                return typeof user === 'string' ? JSON.parse(user) : user;
            }
            const rawUser = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
            if (rawUser) {
                return JSON.parse(rawUser);
            }
            return { name: 'Company Owner', role: 'COMPANY_OWNER' };
        } catch (e) {
            return { name: 'Company Owner', role: 'COMPANY_OWNER' };
        }
    },

    /**
     * Get trend SVG coordinate data for specified timeframe
     */
    getTrendsData(range = '30d') {
        const datasets = {
            '7d': {
                totalApps: '312',
                totalInterviews: '14',
                peakCallout: 'Peak: 58 applications on Sep 24',
                appsPathArea: 'M 30,180 C 120,170 200,120 350,110 C 450,105 520,70 580,65 C 640,60 680,100 720,95 L 720,200 L 30,200 Z',
                appsPathLine: 'M 30,180 C 120,170 200,120 350,110 C 450,105 520,70 580,65 C 640,60 680,100 720,95',
                interviewsPathArea: 'M 30,195 Q 150,190 300,180 T 520,165 T 720,150 L 720,200 L 30,200 Z',
                interviewsPathLine: 'M 30,195 Q 150,190 300,180 T 520,165 T 720,150',
                peakX: 580,
                peakY: 65,
                xAxis: ['SEP 22', 'SEP 23', 'SEP 24', 'SEP 26', 'TODAY']
            },
            '30d': {
                totalApps: '1,248',
                totalInterviews: '32',
                peakCallout: 'Peak: 142 applications on Sep 18',
                appsPathArea: 'M 30,170 C 90,165 140,145 190,145 C 240,145 280,120 330,115 C 380,110 420,70 470,60 C 520,50 560,130 610,125 C 660,120 690,85 720,75 L 720,200 L 30,200 Z',
                appsPathLine: 'M 30,170 C 90,165 140,145 190,145 C 240,145 280,120 330,115 C 380,110 420,70 470,60 C 520,50 560,130 610,125 C 660,120 690,85 720,75',
                interviewsPathArea: 'M 30,195 Q 120,185 220,175 T 410,160 T 560,145 T 720,135 L 720,200 L 30,200 Z',
                interviewsPathLine: 'M 30,195 Q 120,185 220,175 T 410,160 T 560,145 T 720,135',
                peakX: 470,
                peakY: 60,
                xAxis: ['SEP 1', 'SEP 8', 'SEP 15', 'SEP 18 (PEAK)', 'TODAY']
            },
            '90d': {
                totalApps: '3,890',
                totalInterviews: '94',
                peakCallout: 'Peak: 210 applications on Aug 12',
                appsPathArea: 'M 30,180 C 100,160 200,130 300,90 C 400,60 480,50 540,75 C 600,100 660,80 720,70 L 720,200 L 30,200 Z',
                appsPathLine: 'M 30,180 C 100,160 200,130 300,90 C 400,60 480,50 540,75 C 600,100 660,80 720,70',
                interviewsPathArea: 'M 30,195 Q 180,180 340,170 T 540,150 T 720,130 L 720,200 L 30,200 Z',
                interviewsPathLine: 'M 30,195 Q 180,180 340,170 T 540,150 T 720,130',
                peakX: 480,
                peakY: 50,
                xAxis: ['JUL 1', 'JUL 28', 'AUG 12 (PEAK)', 'SEP 5', 'TODAY']
            }
        };

        return datasets[range] || datasets['30d'];
    }
};
