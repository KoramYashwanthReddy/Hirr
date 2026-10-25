/**
 * HYRR Super Admin - Analytics API Layer (Compatibility Adapter)
 * Feature: static/app/superadmin/analytics/
 * Module 34 — Routes through centralized analyticsAdapter
 */
import { analyticsAdapter } from '/js/api/adapters/analytics.adapter.js';

window.AnalyticsAPI = (function() {
    return {
        async fetchOverview(range = '30d') {
            try {
                const data = await analyticsAdapter.getSuperAdminDashboard(range);
                return (data && data.data) ? data.data : data;
            } catch (err) {
                console.warn('SuperAdmin analytics API error, returning zero-state:', err);
                return {
                    metrics: {
                        totalUsers: "0",
                        usersGrowth: "0.0%",
                        newUsers: "0",
                        newUsersGrowth: "0.0%",
                        activeUsers: "0",
                        activeUsersGrowth: "0.0%",
                        totalCompanies: "0",
                        companiesGrowth: "0.0%",
                        verifiedCompanies: "0",
                        verifiedGrowth: "0.0%",
                        activeJobs: "0",
                        jobsGrowth: "0.0%",
                        applications: "0",
                        applicationsGrowth: "0.0%",
                        interviews: "0",
                        interviewsGrowth: "0.0%",
                        offers: "0",
                        offersGrowth: "0.0%",
                        conversion: "0.0%",
                        conversionGrowth: "0.0 pp"
                    },
                    topCompanies: []
                };
            }
        }
    };
})();
