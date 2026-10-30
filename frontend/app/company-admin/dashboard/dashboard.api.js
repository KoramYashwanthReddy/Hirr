// Company Admin Dashboard API Helper
export const dashboardApi = {
    async getDashboardMetrics(range = '30d') {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
            const response = await fetch(`/api/analytics/dashboard?range=${range}`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (response.ok) {
                const json = await response.json();
                if (json && json.data) return json.data;
            }
        } catch (e) {
            console.warn('Dashboard API fetch failed, using internal model:', e);
        }

        // Multipliers for interactive date range simulation
        let multiplier = 1;
        let trendSuffix = 'vs last month';
        if (range === 'today') { multiplier = 0.08; trendSuffix = 'vs yesterday'; }
        else if (range === '7d') { multiplier = 0.28; trendSuffix = 'vs last week'; }
        else if (range === '30d') { multiplier = 1; trendSuffix = 'vs last month'; }
        else if (range === '90d') { multiplier = 2.7; trendSuffix = 'vs last quarter'; }
        else if (range === '12m') { multiplier = 10.5; trendSuffix = 'vs last year'; }

        const totalApps = Math.round(1248 * multiplier);

        return {
            stats: {
                totalApplications: totalApps,
                totalApplicationsTrend: `+18% ${trendSuffix}`,
                activeJobs: 24,
                activeJobsTrend: `+9% ${trendSuffix}`,
                totalHires: Math.round(36 * multiplier),
                totalHiresTrend: `+20% ${trendSuffix}`,
                interviewsScheduled: Math.round(87 * multiplier),
                interviewsScheduledTrend: `+12% ${trendSuffix}`
            },
            hiringOverview: {
                months: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                applications: [120, 140, 135, 175, 150, 160],
                interviews: [45, 55, 50, 65, 58, 62],
                hires: [18, 22, 20, 28, 24, 26]
            },
            applicationsByStatus: {
                total: 1248,
                statuses: [
                    { name: 'New', count: 420, percentage: '34%', color: '#3B82F6' },
                    { name: 'Screening', count: 312, percentage: '25%', color: '#14B8A6' },
                    { name: 'Interview', count: 256, percentage: '21%', color: '#8B5CF6' },
                    { name: 'Offer', count: 116, percentage: '9%', color: '#10B981' },
                    { name: 'Hired', count: 72, percentage: '6%', color: '#60A5FA' },
                    { name: 'Rejected', count: 72, percentage: '6%', color: '#64748B' }
                ]
            },
            topDepartments: [
                { name: 'Engineering', count: 320, percentage: 90 },
                { name: 'Product', count: 210, percentage: 60 },
                { name: 'Design', count: 156, percentage: 45 },
                { name: 'Marketing', count: 98, percentage: 28 },
                { name: 'Sales', count: 76, percentage: 22 },
                { name: 'HR', count: 48, percentage: 14 }
            ],
            recentJobs: [
                {
                    id: 1,
                    title: 'Frontend Developer',
                    department: 'Engineering',
                    applications: 124,
                    status: 'Active',
                    date: 'Sep 28, 2026',
                    iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>`,
                    iconBg: '#EFF6FF',
                    iconColor: '#2563EB'
                },
                {
                    id: 2,
                    title: 'Product Manager',
                    department: 'Product',
                    applications: 86,
                    status: 'Active',
                    date: 'Sep 26, 2026',
                    iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>`,
                    iconBg: '#F5F3FF',
                    iconColor: '#8B5CF6'
                },
                {
                    id: 3,
                    title: 'UI/UX Designer',
                    department: 'Design',
                    applications: 72,
                    status: 'Active',
                    date: 'Sep 24, 2026',
                    iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="13.5" cy="6.5" r=".5"/><circle cx="17.5" cy="10.5" r=".5"/><circle cx="8.5" cy="7.5" r=".5"/><circle cx="6.5" cy="12.5" r=".5"/><path d="M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.92 0 1.5-.72 1.5-1.5 0-.4-.15-.78-.42-1.07-.27-.29-.42-.68-.42-1.07 0-.83.67-1.5 1.5-1.5H16c3.31 0 6-2.69 6-6 0-4.97-4.48-9-10-9z"/></svg>`,
                    iconBg: '#FCE7F3',
                    iconColor: '#EC4899'
                },
                {
                    id: 4,
                    title: 'Digital Marketing Specialist',
                    department: 'Marketing',
                    applications: 54,
                    status: 'Active',
                    date: 'Sep 22, 2026',
                    iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 12h-4l-3 9L9 3l-3 9H2"/></svg>`,
                    iconBg: '#FEF3C7',
                    iconColor: '#D97706'
                },
                {
                    id: 5,
                    title: 'HR Executive',
                    department: 'HR',
                    applications: 38,
                    status: 'Active',
                    date: 'Sep 20, 2026',
                    iconSvg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>`,
                    iconBg: '#ECFDF5',
                    iconColor: '#10B981'
                }
            ],
            upcomingInterviews: [
                { id: 1, dateMonth: 'SEP', dateDay: '30', candidate: 'Ananya Rao', role: 'Frontend Developer', time: '10:00 AM', stage: 'Technical', stageClass: 'badge-tech', avatar: 'AR' },
                { id: 2, dateMonth: 'SEP', dateDay: '30', candidate: 'Rahul Mehta', role: 'Product Manager', time: '11:30 AM', stage: 'HR Round', stageClass: 'badge-hr', avatar: 'RM' },
                { id: 3, dateMonth: 'OCT', dateDay: '01', candidate: 'Priya Sharma', role: 'UI/UX Designer', time: '02:00 PM', stage: 'Technical', stageClass: 'badge-tech', avatar: 'PS' },
                { id: 4, dateMonth: 'OCT', dateDay: '01', candidate: 'Vikram Singh', role: 'Backend Developer', time: '03:30 PM', stage: 'Manager Round', stageClass: 'badge-mgr', avatar: 'VS' },
                { id: 5, dateMonth: 'OCT', dateDay: '02', candidate: 'Arjun Kumar', role: 'Marketing Specialist', time: '11:00 AM', stage: 'HR Round', stageClass: 'badge-hr', avatar: 'AK' }
            ],
            latestApplications: [
                { id: 1, candidate: 'Sneha Kapoor', position: 'Frontend Developer', appliedOn: 'Sep 29, 2026', status: 'New', statusClass: 'badge-new', avatar: 'SK' },
                { id: 2, candidate: 'Aman Verma', position: 'Product Manager', appliedOn: 'Sep 29, 2026', status: 'Screening', statusClass: 'badge-screening', avatar: 'AV' },
                { id: 3, candidate: 'Kavya Nair', position: 'UI/UX Designer', appliedOn: 'Sep 28, 2026', status: 'Interview', statusClass: 'badge-interview', avatar: 'KN' },
                { id: 4, candidate: 'Rohit Sharma', position: 'Backend Developer', appliedOn: 'Sep 28, 2026', status: 'New', statusClass: 'badge-new', avatar: 'RS' }
            ],
            teamMembers: [
                { role: 'Recruiters', count: 18 },
                { role: 'Hiring Managers', count: 9 },
                { role: 'Interviewers', count: 12 }
            ],
            totalTeamMembers: 48,
            recentActivity: [
                {
                    id: 1,
                    title: 'New application received',
                    text: 'for Frontend Developer',
                    time: '2 minutes ago',
                    iconSvg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>`,
                    bg: '#EFF6FF',
                    color: '#2563EB'
                },
                {
                    id: 2,
                    title: 'Interview scheduled',
                    text: 'with Ananya Rao',
                    time: '15 minutes ago',
                    iconSvg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`,
                    bg: '#F5F3FF',
                    color: '#8B5CF6'
                },
                {
                    id: 3,
                    title: 'Job published',
                    text: 'for Product Manager',
                    time: '1 hour ago',
                    iconSvg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>`,
                    bg: '#FEF3C7',
                    color: '#D97706'
                },
                {
                    id: 4,
                    title: 'Rahul Mehta moved',
                    text: 'to Interview stage',
                    time: '2 hours ago',
                    iconSvg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>`,
                    bg: '#CCFBF1',
                    color: '#0D9488'
                },
                {
                    id: 5,
                    title: 'New team member',
                    text: 'Priya Sharma added',
                    time: '3 hours ago',
                    iconSvg: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="17" y1="11" x2="23" y2="11"/></svg>`,
                    bg: '#E0F2FE',
                    color: '#0284C7'
                }
            ]
        };
    },

    /**
     * Get company workspace usage and plan quotas (Module 34 & 35)
     */
    async getWorkspaceUsage(companyId) {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
            const url = companyId
                ? `/api/v1/workspace/usage?companyId=${encodeURIComponent(companyId)}`
                : '/api/v1/workspace/usage';
            const res = await fetch(url, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (res.ok) {
                const json = await res.json();
                return json.data || null;
            }
            return null;
        } catch (e) {
            console.warn('[CompanyAdminDashboardApi] getWorkspaceUsage error:', e);
            return null;
        }
    }
};
