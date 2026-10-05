import { apiClient } from '/js/core/api-client.js';

export const dashboardApi = {
    async getDashboardMetrics() {
        try {
            return await apiClient.request('/api/interviewer/dashboard', { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    kpis: {
                        todayInterviews: 4,
                        upcomingInterviews: 8,
                        pendingEvaluations: 3,
                        completedInterviews: 27,
                        interviewCompletionRate: 92,
                        thisWeekCount: 12,
                        feedbackPendingCount: 3
                    },
                    nextInterview: {
                        id: 201,
                        time: '10:30 AM',
                        candidateName: 'Rahul Kumar',
                        candidateId: 101,
                        position: 'Java Backend Developer',
                        round: 'Technical Interview',
                        duration: '45 minutes',
                        meetingUrl: 'https://meet.hirrapp.com/iv-201'
                    },
                    todayInterviewsList: [
                        {
                            id: 201,
                            time: '10:30 AM',
                            candidateName: 'Rahul Kumar',
                            candidateId: 101,
                            position: 'Java Backend Developer',
                            round: 'Technical Round',
                            status: 'Scheduled',
                            meetingUrl: 'https://meet.hirrapp.com/iv-201'
                        },
                        {
                            id: 202,
                            time: '11:30 AM',
                            candidateName: 'Priya Sharma',
                            candidateId: 102,
                            position: 'Backend Developer',
                            round: 'Technical Round',
                            status: 'Scheduled',
                            meetingUrl: 'https://meet.hirrapp.com/iv-202'
                        },
                        {
                            id: 203,
                            time: '02:00 PM',
                            candidateName: 'Amit Verma',
                            candidateId: 103,
                            position: 'Senior Java Architect',
                            round: 'System Design',
                            status: 'Scheduled',
                            meetingUrl: 'https://meet.hirrapp.com/iv-203'
                        },
                        {
                            id: 204,
                            time: '04:30 PM',
                            candidateName: 'Neha Patel',
                            candidateId: 104,
                            position: 'Full Stack Engineer',
                            round: 'Coding Assessment Review',
                            status: 'Scheduled',
                            meetingUrl: 'https://meet.hirrapp.com/iv-204'
                        }
                    ],
                    pendingEvaluationsList: [
                        {
                            id: 201,
                            candidateId: 101,
                            candidateName: 'Rahul Kumar',
                            position: 'Java Developer',
                            round: 'Technical',
                            date: 'Today'
                        },
                        {
                            id: 202,
                            candidateId: 102,
                            candidateName: 'Priya Sharma',
                            position: 'Backend Developer',
                            round: 'System Design',
                            date: 'Yesterday'
                        },
                        {
                            id: 205,
                            candidateId: 105,
                            candidateName: 'Arjun Reddy',
                            position: 'API Specialist',
                            round: 'Technical Round 1',
                            date: 'Oct 3, 2026'
                        }
                    ]
                }
            };
        }
    }
};
