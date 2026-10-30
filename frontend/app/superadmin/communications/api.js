/**
 * HYRR Super Admin - Communications API Layer
 * Feature: static/app/superadmin/communications/
 */
window.CommunicationsAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    const defaultTemplates = [
        { id: 1, templateKey: 'ADMIN_INVITATION', subject: 'You are invited to join Hyrr Admin Portal', category: 'User Management', status: 'Active', updatedAt: '22/09/2026 10:45 PM' },
        { id: 2, templateKey: 'ACCOUNT_ACTIVATION', subject: 'Your Hyrr Account is Active', category: 'User Management', status: 'Active', updatedAt: '21/09/2026 03:20 PM' },
        { id: 3, templateKey: 'SUSPENSION_NOTICE', subject: 'Important: Notice Regarding Your Hyrr Account', category: 'Moderation', status: 'Active', updatedAt: '21/09/2026 11:12 AM' },
        { id: 4, templateKey: 'OTP_VERIFICATION', subject: 'Your Hyrr Verification Code: {{otp_code}}', category: 'Security', status: 'Active', updatedAt: '20/09/2026 06:30 PM' },
        { id: 5, templateKey: 'PASSWORD_RESET', subject: 'Reset Your Hyrr Account Password', category: 'User Management', status: 'Active', updatedAt: '19/09/2026 01:15 PM' },
        { id: 6, templateKey: 'WELCOME_EMAIL', subject: 'Welcome to Hyrr Platform, {{user_name}}!', category: 'Onboarding', status: 'Active', updatedAt: '19/09/2026 10:05 AM' },
        { id: 7, templateKey: 'INTERVIEW_SCHEDULED', subject: 'Your Interview is Scheduled', category: 'Interviews', status: 'Active', updatedAt: '18/09/2026 04:22 PM' },
        { id: 8, templateKey: 'APPLICATION_RECEIVED', subject: 'Application Received - {{job_title}}', category: 'Applications', status: 'Active', updatedAt: '18/09/2026 02:18 PM' },
        { id: 9, templateKey: 'APPLICATION_STATUS', subject: 'Your Application Status Has Been Updated', category: 'Applications', status: 'Draft', updatedAt: '17/09/2026 11:05 AM' },
        { id: 10, templateKey: 'JOB_OFFER', subject: 'You\'ve Received a Job Offer!', category: 'Jobs', status: 'Active', updatedAt: '16/09/2026 09:40 AM' }
    ];

    return {
        async fetchTemplates() {
            try {
                const res = await fetch(`${BASE_URL}/email-templates`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch templates');
                const data = await res.json();
                return data.data || defaultTemplates;
            } catch (err) {
                return defaultTemplates;
            }
        }
    };
})();
