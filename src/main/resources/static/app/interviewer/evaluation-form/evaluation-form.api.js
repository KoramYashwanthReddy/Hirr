import { apiClient } from '/js/core/api-client.js';

export const evaluationFormApi = {
    async getEvaluationDetails(interviewId) {
        try {
            const [ivRes, draftRes] = await Promise.all([
                apiClient.request(`/api/interviewer/interviews/${interviewId}`, { method: 'GET' }),
                apiClient.request(`/api/interviewer/evaluations/${interviewId}/draft`, { method: 'GET' }).catch(() => ({ data: null }))
            ]);

            if (ivRes && ivRes.data) {
                const iv = ivRes.data;
                const candName = iv.candidateName || (iv.candidate ? iv.candidate.name : 'Candidate');
                const candId = iv.candidateId || (iv.candidate ? iv.candidate.id : '');
                const jobTitle = iv.jobTitle || 'Role';
                const roundStr = iv.round ? String(iv.round).replace(/_/g, ' ') : 'Interview';

                let dateStr = iv.date || '-';
                if (iv.scheduledAt) {
                    try {
                        const d = new Date(iv.scheduledAt);
                        dateStr = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
                    } catch (ignored) {}
                }

                return {
                    success: true,
                    data: {
                        interviewId: iv.id,
                        candidateId: candId,
                        candidateName: candName,
                        position: jobTitle,
                        round: roundStr,
                        date: dateStr,
                        draft: draftRes && draftRes.data ? draftRes.data : null
                    }
                };
            }

            return {
                success: false,
                data: null,
                error: 'Interview not found'
            };
        } catch (e) {
            console.error('Failed to load evaluation details:', e);
            return {
                success: false,
                data: null,
                error: e.message || 'Failed to load evaluation form'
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
            console.error('Failed to save draft:', e);
            return {
                success: false,
                error: e.message || 'Failed to save evaluation draft'
            };
        }
    },

    async submitEvaluation(interviewId, evaluationData) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, {
                method: 'POST',
                body: evaluationData
            });
        } catch (e) {
            console.error('Failed to submit evaluation:', e);
            return {
                success: false,
                error: e.message || 'Failed to submit evaluation'
            };
        }
    }
};
