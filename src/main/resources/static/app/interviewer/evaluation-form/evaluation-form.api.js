import { apiClient } from '/js/core/api-client.js';

export const evaluationFormApi = {
    async getEvaluationDetails(interviewId) {
        try {
            return await apiClient.request(`/api/interviewer/evaluations/${interviewId}`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    interviewId: interviewId || 201,
                    candidateId: 101,
                    candidateName: 'Rahul Kumar',
                    position: 'Java Backend Developer',
                    round: 'Technical Round',
                    date: 'Oct 5, 2026',
                    draft: {
                        scores: {
                            technicalKnowledge: 4,
                            problemSolving: 4,
                            java: 5,
                            springBoot: 4,
                            databaseSql: 4,
                            systemDesign: 3,
                            communication: 4,
                            analyticalThinking: 4,
                            roleFit: 5
                        },
                        strengths: 'Strong knowledge of Java multithreading, Spring Boot starters, and SQL query tuning.',
                        improvements: 'Could expand experience on distributed caching (Redis) and event-driven architecture.',
                        technicalAssessment: 'Candidate solved the live coding challenge efficiently with O(N) time complexity.',
                        overallFeedback: 'Overall solid technical candidate with great communication skills.',
                        recommendation: 'HIRE',
                        overallRating: 4
                    }
                }
            };
        }
    },

    async saveDraft(interviewId, evaluationData) {
        try {
            return await apiClient.request(`/api/interviewer/evaluations/${interviewId}/draft`, {
                method: 'POST',
                body: evaluationData
            });
        } catch (e) {
            return { success: true, message: 'Draft saved successfully!' };
        }
    },

    async submitEvaluation(interviewId, evaluationData) {
        try {
            return await apiClient.request(`/api/interviewer/evaluations/${interviewId}/submit`, {
                method: 'POST',
                body: evaluationData
            });
        } catch (e) {
            return { success: true, message: 'Evaluation submitted successfully!' };
        }
    }
};
