import { apiClient } from '/js/core/api-client.js';

export const dashboardApi = {
    async getDashboardData() {
        try {
            return await apiClient.request('/api/recruiter/dashboard');
        } catch (e) {
            return {
                kpis: {
                    openJobs: 24,
                    newApps: 86,
                    inScreening: 42,
                    interviewsThisWeek: 18,
                    offersPending: 5,
                    timeToHire: '18 days',
                    shortlisted: 27,
                    pendingFeedback: 6,
                    offersAccepted: 12
                },
                attentionItems: [
                    { id: 1, type: 'apps', title: '48 applications waiting for review', count: 48, actionText: 'Review Applications', target: '/app/recruiter/applications/applications.html?filter=needs_review' },
                    { id: 2, type: 'feedback', title: '6 interviews missing feedback', count: 6, actionText: 'View Feedback', target: '/app/recruiter/feedback/feedback.html?tab=pending' },
                    { id: 3, type: 'scheduling', title: '3 candidates awaiting scheduling', count: 3, actionText: 'Schedule Interviews', target: '/app/recruiter/interview-scheduling/interview-scheduling.html' },
                    { id: 4, type: 'offers', title: '5 offers awaiting response', count: 5, actionText: 'Review Offers', target: '/app/recruiter/offers/offers.html?tab=pending' }
                ],
                pipelineFunnel: [
                    { stage: 'Applications', count: 184, conversion: '100%' },
                    { stage: 'Screening', count: 86, conversion: '46.7%' },
                    { stage: 'Shortlisted', count: 42, conversion: '48.8%' },
                    { stage: 'Interview', count: 24, conversion: '57.1%' },
                    { stage: 'Offer', count: 8, conversion: '33.3%' },
                    { stage: 'Hired', count: 5, conversion: '62.5%' }
                ],
                upcomingInterviews: [
                    { id: 'int-101', time: '10:00 AM Today', candidate: 'Rahul Kumar', job: 'Java Backend Developer', round: 'Technical Round', link: '/app/recruiter/interview-details/interview-details.html?id=int-101' },
                    { id: 'int-102', time: '11:30 AM Today', candidate: 'Priya Sharma', job: 'Backend Developer', round: 'System Design', link: '/app/recruiter/interview-details/interview-details.html?id=int-102' },
                    { id: 'int-103', time: '02:00 PM Tomorrow', candidate: 'Amit Patel', job: 'Senior Frontend Engineer', round: 'Culture Fit', link: '/app/recruiter/interview-details/interview-details.html?id=int-103' }
                ],
                recentApplications: [
                    { id: 'HIR-10291', candidate: 'Rahul Kumar', job: 'Java Backend Developer', applied: '2 hours ago', stage: 'Screening', status: 'In Review' },
                    { id: 'HIR-10292', candidate: 'Ananya Verma', job: 'Product Designer', applied: '4 hours ago', stage: 'Shortlisted', status: 'Shortlisted' },
                    { id: 'HIR-10293', candidate: 'Vikram Singh', job: 'DevOps Specialist', applied: 'Yesterday', stage: 'Interview', status: 'Scheduled' },
                    { id: 'HIR-10294', candidate: 'Sneha Reddy', job: 'QA Engineer', applied: '2 days ago', stage: 'New', status: 'Unreviewed' }
                ]
            };
        }
    }
};
