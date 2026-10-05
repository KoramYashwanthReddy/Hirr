/**
 * HYRR Super Admin - Features API Layer
 * Feature: static/app/superadmin/features/
 */
window.FeaturesAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    const defaultFlags = [
        { id: 1, name: 'AI Resume Parser', flagKey: 'AI_RESUME_PARSER', desc: 'Enable AI-powered resume parsing, skills extraction, and candidate profile enrichment.', env: 'Production', scope: 'All Tenants', rollout: 100, status: 'Enabled', updatedAt: '22/09/2026, 10:45 PM', updatedBy: 'System Admin', owner: 'System Admin', created: '12/08/2026, 09:30 AM', targetAudience: 'All organizations and users', dependencies: 'None', category: 'AI & Automation' },
        { id: 2, name: 'Google Meet Auto-Scheduling', flagKey: 'GOOGLE_MEET_INTEGRATION', desc: 'Automatic scheduling for interview calendar invites.', env: 'Production', scope: 'All Tenants', rollout: 100, status: 'Enabled', updatedAt: '21/09/2026, 03:20 PM', updatedBy: 'System Admin', owner: 'System Admin', created: '15/08/2026, 11:00 AM', targetAudience: 'Recruiters and Interviewers', dependencies: 'Google Workspace API', category: 'Integrations' },
        { id: 3, name: 'Advanced Platform Analytics V2', flagKey: 'ADVANCED_ANALYTICS_V2', desc: 'Next-gen analytics and custom dashboard widgets.', env: 'Staging', scope: 'Enterprise', rollout: 0, status: 'Disabled', updatedAt: '21/09/2026, 11:12 AM', updatedBy: 'System Admin', owner: 'System Admin', created: '20/08/2026, 02:15 PM', targetAudience: 'Enterprise Admins', dependencies: 'Analytics Engine V2', category: 'Analytics & Reporting' },
        { id: 4, name: 'Smart Job Matching', flagKey: 'SMART_JOB_MATCHING', desc: 'AI-based job matching algorithm for candidate recommendations.', env: 'Production', scope: 'All Tenants', rollout: 75, status: 'Enabled', updatedAt: '20/09/2026, 06:30 PM', updatedBy: 'Product Team', owner: 'Product Team', created: '01/09/2026, 10:00 AM', targetAudience: 'All Candidates', dependencies: 'Vector DB Index', category: 'AI & Automation' },
        { id: 5, name: 'Resume Builder V2', flagKey: 'RESUME_BUILDER_V2', desc: 'Enhanced resume builder tool with template export.', env: 'Production', scope: 'All Tenants', rollout: 50, status: 'Enabled', updatedAt: '19/09/2026, 01:15 PM', updatedBy: 'System Admin', owner: 'System Admin', created: '05/09/2026, 04:30 PM', targetAudience: 'Candidate Users', dependencies: 'PDF Rendering Service', category: 'Candidate Tools' },
        { id: 6, name: 'Interview Auto-Reminders', flagKey: 'INTERVIEW_REMINDERS', desc: 'Automated email & SMS reminders for interview schedules.', env: 'Production', scope: 'All Tenants', rollout: 100, status: 'Enabled', updatedAt: '18/09/2026, 04:22 PM', updatedBy: 'System Admin', owner: 'System Admin', created: '10/09/2026, 08:45 AM', targetAudience: 'All Participants', dependencies: 'Twilio SMS & SendGrid', category: 'Communications' },
        { id: 7, name: 'Company Verification V2', flagKey: 'COMPANY_VERIFICATION_V2', desc: 'Enhanced company verification workflow with automated document OCR.', env: 'Staging', scope: 'Selective', rollout: 25, status: 'Scheduled', updatedAt: '18/09/2026, 02:18 PM', updatedBy: 'Compliance', owner: 'Compliance', created: '12/09/2026, 01:20 PM', targetAudience: 'New Employers', dependencies: 'OCR Service V1', category: 'Security & Verification' },
        { id: 8, name: 'AI Job Recommendations', flagKey: 'AI_JOB_RECOMMENDATIONS', desc: 'Personalized job recommendations for active job seekers.', env: 'Production', scope: 'All Tenants', rollout: 60, status: 'Enabled', updatedAt: '17/09/2026, 11:05 AM', updatedBy: 'Product Team', owner: 'Product Team', created: '14/09/2026, 03:10 PM', targetAudience: 'Job Seekers', dependencies: 'Recommendation Model 3', category: 'AI & Automation' }
    ];

    return {
        async fetchFeatureFlags() {
            try {
                const res = await fetch(`${BASE_URL}/features`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch feature flags');
                const data = await res.json();
                return data.data || defaultFlags;
            } catch (err) {
                return defaultFlags;
            }
        },

        async toggleFlag(id, status) {
            try {
                const res = await fetch(`${BASE_URL}/features/${id}/toggle`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify({ status })
                });
                if (!res.ok) throw new Error('Failed to toggle flag');
                return await res.json();
            } catch (err) {
                return { success: true };
            }
        },

        async createFeatureFlag(flagData) {
            try {
                const res = await fetch(`${BASE_URL}/features`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify(flagData)
                });
                if (!res.ok) throw new Error('Failed to create feature flag');
                const data = await res.json();
                return data.data;
            } catch (err) {
                const newFlag = {
                    id: Date.now(),
                    ...flagData,
                    updatedAt: new Date().toLocaleString(),
                    created: new Date().toLocaleString(),
                    updatedBy: 'System Admin',
                    owner: 'System Admin',
                    scope: flagData.scope || 'All Tenants',
                    rollout: flagData.rollout || 100
                };
                defaultFlags.unshift(newFlag);
                return newFlag;
            }
        }
    };
})();
