import { analyticsAdapter } from '/js/api/adapters/analytics.adapter.js';

export const reportsApi = {
    async getAnalytics() {
        const body = await analyticsAdapter.getCompanyDashboard();
        const data = (body && body.data) ? body.data : (body || {});
        const ov = data.overview || {};
        return {
            timeToHire: `${ov.averageTimeToHireDays || 0} Days`,
            timeToHireSub: 'Average duration based on verified hires',
            acceptanceRate: `${ov.offerAcceptanceRate || 0}%`,
            acceptanceRateSub: `${ov.hiredCount || 0} of ${ov.offerCount || 0} offers accepted`,
            activeJobs: `${ov.activeJobs || 0}`,
            activeJobsSub: `${ov.totalJobs || 0} total postings created`,
            totalApps: `${ov.totalApplications || 0}`,
            totalAppsSub: `${ov.interviewCount || 0} interviews conducted`,
            costPerHire: 'Standard Plan',
            costPerHireSub: data.usageSummary ? `${data.usageSummary.planName} (${data.usageSummary.activeJobsRemaining} quota remaining)` : 'Active entitlement'
        };
    }
};
