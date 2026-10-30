/**
 * HirrApp Interview Scheduling & Feedback Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 */

import { httpClient } from '../http-client.js';

export const interviewsAdapter = {
    async getInterviews(params = {}) {
        return await httpClient.get('/api/interviews', { params });
    },

    async getInterviewById(interviewId) {
        return await httpClient.get(`/api/interviews/${interviewId}`);
    },

    async scheduleInterview(interviewData) {
        return await httpClient.post('/api/interviews', interviewData, {
            idempotent: false,
            retries: 0
        });
    },

    async updateInterview(interviewId, data) {
        return await httpClient.put(`/api/interviews/${interviewId}`, data);
    },

    async submitFeedback(interviewId, feedbackData) {
        return await httpClient.post(`/api/interviews/${interviewId}/feedback`, feedbackData);
    }
};
