/**
 * HirrApp Interview Evaluation, Scorecards & Structured Feedback API Client Adapter
 * Module 23 - Vanilla JavaScript (Zero build step, fetch API)
 */
(function (global) {
    'use strict';

    const BASE_EVAL_URL = '/api/v1/interviews';
    const BASE_SCORECARD_URL = '/api/v1/scorecards';

    function getAuthHeaders(companyId) {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = 'Bearer ' + token;
        }
        if (companyId) {
            headers['X-Company-Id'] = companyId;
        }
        return headers;
    }

    async function handleResponse(response) {
        if (response.status === 204) {
            return null;
        }
        const data = await response.json();
        if (!response.ok) {
            const errorMsg = (data && data.message) ? data.message : `HTTP error ${response.status}`;
            throw new Error(errorMsg);
        }
        return data.data !== undefined ? data.data : data;
    }

    const InterviewEvaluationApi = {
        /**
         * Fetch applicable evaluation scorecard for an interview
         */
        async getScorecard(interviewId) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/scorecard`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Fetch current interviewer's evaluation (draft or submitted)
         */
        async getMyEvaluation(interviewId) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/my`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Save evaluation progress as a draft
         */
        async saveDraft(interviewId, draftData) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/draft`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(draftData)
            });
            return handleResponse(res);
        },

        /**
         * Submit final structured interview evaluation
         */
        async submitEvaluation(interviewId, submissionData) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/submit`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(submissionData)
            });
            return handleResponse(res);
        },

        /**
         * Reopen a submitted evaluation for authorized revision
         */
        async reopenEvaluation(interviewId, interviewerId, reason) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/${interviewerId}/reopen`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ reason })
            });
            return handleResponse(res);
        },

        /**
         * Get evaluation completeness across assigned panel
         */
        async getCompleteness(interviewId) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/completeness`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Get evaluation summary for Module 24 hiring decision
         */
        async getSummary(interviewId) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations/summary`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * List all submitted evaluations for interview (blind review enforced)
         */
        async listEvaluations(interviewId) {
            const res = await fetch(`${BASE_EVAL_URL}/${interviewId}/evaluations`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * List scorecards for company
         */
        async listScorecards(companyId, status, roundType) {
            const params = new URLSearchParams();
            if (status) params.append('status', status);
            if (roundType) params.append('roundType', roundType);
            const url = `${BASE_SCORECARD_URL}${params.toString() ? '?' + params.toString() : ''}`;

            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Create a new draft scorecard
         */
        async createScorecard(companyId, scorecardData) {
            const res = await fetch(BASE_SCORECARD_URL, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify(scorecardData)
            });
            return handleResponse(res);
        },

        /**
         * Publish a draft scorecard
         */
        async publishScorecard(companyId, scorecardId) {
            const res = await fetch(`${BASE_SCORECARD_URL}/${scorecardId}/publish`, {
                method: 'POST',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Archive a scorecard
         */
        async archiveScorecard(companyId, scorecardId) {
            const res = await fetch(`${BASE_SCORECARD_URL}/${scorecardId}/archive`, {
                method: 'POST',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        }
    };

    global.InterviewEvaluationApi = InterviewEvaluationApi;

})(typeof window !== 'undefined' ? window : this);

