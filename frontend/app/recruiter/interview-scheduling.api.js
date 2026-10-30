import { apiClient } from '/js/core/api-client.js';

export const interviewSchedulingApi = {

    /**
     * Check for scheduling conflicts (interviewer, working hours, exceptions, candidate)
     */
    async checkConflicts(conflictCheckData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request('/api/recruitment/interviews/scheduling/conflicts/check', {
            method: 'POST',
            headers,
            body: conflictCheckData
        });
        return res?.data || res;
    },

    /**
     * Schedule an interview instance
     */
    async scheduleInterview(interviewId, scheduleData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/schedule`, {
            method: 'POST',
            headers,
            body: scheduleData
        });
        return res?.data || res;
    },

    /**
     * Reschedule an existing interview instance
     */
    async rescheduleInterview(interviewId, rescheduleData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/reschedule`, {
            method: 'POST',
            headers,
            body: rescheduleData
        });
        return res?.data || res;
    },

    /**
     * Cancel an interview instance
     */
    async cancelInterview(interviewId, reason, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/cancel`, {
            method: 'POST',
            headers,
            body: { reason }
        });
        return res?.data || res;
    },

    /**
     * Get detailed interview schedule with localized participant times
     */
    async getInterviewSchedule(interviewId, targetTimezone = 'UTC', companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        let url = `/api/recruitment/interviews/scheduling/${interviewId}/schedule`;
        if (targetTimezone) url += `?targetTimezone=${encodeURIComponent(targetTimezone)}`;
        const res = await apiClient.request(url, {
            method: 'GET',
            headers
        });
        return res?.data || res;
    },

    /**
     * Find available slots for an interview based on assigned interviewers
     */
    async findAvailableSlots(interviewId, slotSearchData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/${interviewId}/available-slots`, {
            method: 'POST',
            headers,
            body: slotSearchData
        });
        return res?.data || (Array.isArray(res) ? res : []);
    },

    /**
     * Get interviewer availability (working hours + exceptions)
     */
    async getInterviewerAvailability(interviewerId, fromDate = null, toDate = null, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        let url = `/api/recruitment/interviews/scheduling/interviewers/${interviewerId}/availability`;
        const params = [];
        if (fromDate) params.push(`fromDate=${fromDate}`);
        if (toDate) params.push(`toDate=${toDate}`);
        if (params.length > 0) url += `?${params.join('&')}`;

        const res = await apiClient.request(url, {
            method: 'GET',
            headers
        });
        return res?.data || res;
    },

    /**
     * Update interviewer working hours
     */
    async updateInterviewerWorkingHours(interviewerId, workingHoursData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/interviewers/${interviewerId}/working-hours`, {
            method: 'PUT',
            headers,
            body: workingHoursData
        });
        return res?.data || res;
    },

    /**
     * Create an availability exception (e.g. marking date unavailable)
     */
    async createInterviewerException(interviewerId, exceptionData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/interviewers/${interviewerId}/exceptions`, {
            method: 'POST',
            headers,
            body: exceptionData
        });
        return res?.data || res;
    },

    /**
     * Delete an availability exception
     */
    async deleteInterviewerException(interviewerId, exceptionId, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/scheduling/interviewers/${interviewerId}/exceptions/${exceptionId}`, {
            method: 'DELETE',
            headers
        });
        return res?.data || res;
    },

    /**
     * Candidate-facing: get own interview schedule
     */
    async getCandidateSchedule(interviewId, timezone = 'UTC') {
        let url = `/api/candidate/interviews/${interviewId}`;
        if (timezone) url += `?timezone=${encodeURIComponent(timezone)}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    /**
     * Candidate-facing: list own interviews for application
     */
    async listCandidateInterviews(applicationId) {
        const res = await apiClient.request(`/api/candidate/interviews/applications/${applicationId}`, { method: 'GET' });
        return res?.data || (Array.isArray(res) ? res : []);
    }
};

