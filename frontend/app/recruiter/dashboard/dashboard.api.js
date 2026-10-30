import { apiClient } from '/js/core/api-client.js';

export const dashboardApi = {
    async getDashboardData() {
        try {
            // Fetch core dashboard data, overview metrics, and live hiring action recommendations in parallel
            const [dashRes, overviewRes, actionsRes] = await Promise.allSettled([
                apiClient.request('/api/recruiter/dashboard'),
                apiClient.request('/api/v1/recommendations/hiring-actions/overview'),
                apiClient.request('/api/v1/recommendations/hiring-actions?size=6')
            ]);

            const dashData = dashRes.status === 'fulfilled' && dashRes.value?.data ? dashRes.value.data : {};
            const overview = overviewRes.status === 'fulfilled' && overviewRes.value?.data ? overviewRes.value.data : null;
            const actionsPage = actionsRes.status === 'fulfilled' && actionsRes.value?.data ? actionsRes.value.data : null;

            // Compute real KPI metrics
            const kpis = {
                openJobs: dashData.activeJobs || (overview ? overview.openJobs : 0),
                newApps: overview ? overview.pendingReviewsCount : (dashData.totalApplications || 0),
                inScreening: dashData.inScreening || 0,
                interviewsThisWeek: dashData.scheduledInterviews || (overview ? overview.upcomingDeadlinesCount : 0),
                offersPending: dashData.offersPending || 0,
                timeToHire: '14 days',
                shortlisted: dashData.shortlisted || 0,
                pendingFeedback: overview ? overview.pendingFeedbackCount : 0,
                offersAccepted: dashData.offersAccepted || 0
            };

            // Map real detected hiring action recommendations into attention items
            let attentionItems = [];
            const actionList = actionsPage?.content || [];
            if (actionList.length > 0) {
                attentionItems = actionList.map(action => {
                    let cardClass = '';
                    if (action.priority === 'CRITICAL') cardClass = 'danger';
                    else if (action.priority === 'HIGH') cardClass = 'warning';
                    else cardClass = 'info';

                    let actionLabel = 'Take Action';
                    if (action.actionCategory === 'APPLICATION_REVIEW') actionLabel = 'Review Application';
                    else if (action.actionCategory === 'INTERVIEW_FEEDBACK') actionLabel = 'Submit Feedback';
                    else if (action.actionCategory === 'INTERVIEW_SCHEDULING') actionLabel = 'Schedule Interview';
                    else if (action.actionCategory === 'CANDIDATE_EVALUATION') actionLabel = 'Make Decision';
                    else if (action.actionCategory === 'JOB_POSTING_REVIEW') actionLabel = 'Review Job';
                    else if (action.actionCategory === 'RECRUITMENT_DEADLINE') actionLabel = 'View Interview';

                    return {
                        id: action.id,
                        priority: action.priority,
                        category: action.actionCategory,
                        title: action.title,
                        explanation: action.explanation,
                        cardClass: cardClass,
                        actionText: actionLabel,
                        target: action.deepLinkUrl || '/app/recruiter/tasks/tasks.html'
                    };
                });
            } else {
                attentionItems = [
                    {
                        id: 'act-clean',
                        priority: 'LOW',
                        title: 'All caught up! No urgent hiring blockers.',
                        explanation: 'Pipeline is flowing smoothly. Explore talent pools or post a new job opening.',
                        cardClass: 'success',
                        actionText: 'Discover Candidates',
                        target: '/app/recruiter/candidates/candidates.html'
                    }
                ];
            }

            return {
                kpis,
                attentionItems,
                pipelineFunnel: dashData.pipelineFunnel || [],
                upcomingInterviews: dashData.upcomingInterviews || [],
                recentApplications: dashData.recentApplications || []
            };
        } catch (e) {
            console.error('Failed to load dashboard data:', e);
            return {
                kpis: { openJobs: 0, newApps: 0, inScreening: 0, interviewsThisWeek: 0, offersPending: 0, timeToHire: '14 days', shortlisted: 0, pendingFeedback: 0, offersAccepted: 0 },
                attentionItems: [],
                pipelineFunnel: [],
                upcomingInterviews: [],
                recentApplications: []
            };
        }
    },

    /**
     * Get workspace usage limits and active quotas (Module 34)
     */
    async getWorkspaceUsage(companyId) {
        try {
            const url = companyId ? `/api/v1/workspace/usage?companyId=${companyId}` : '/api/v1/workspace/usage';
            const res = await apiClient.request(url, { method: 'GET' });
            return res?.data || null;
        } catch (error) {
            return null;
        }
    }
};
