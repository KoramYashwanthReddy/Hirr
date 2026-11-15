// frontend/app/support-experience-analytics/dashboard.api.js
// API client for HirrApp Module 89 - Customer Satisfaction, Customer Effort & Repeat-Contact Analytics

const BASE_PATH = '/api/v1/support/experience';

async function fetchJson(url, options = {}) {
    const defaultHeaders = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };

    const token = localStorage.getItem('token') || sessionStorage.getItem('token');
    if (token) {
        defaultHeaders['Authorization'] = `Bearer ${token}`;
    }

    const response = await fetch(url, {
        ...options,
        headers: {
            ...defaultHeaders,
            ...options.headers
        }
    });

    if (!response.ok) {
        let errorDetails;
        try {
            errorDetails = await response.json();
        } catch (e) {
            errorDetails = { message: response.statusText };
        }
        const error = new Error(errorDetails.message || `HTTP error ${response.status}`);
        error.status = response.status;
        error.details = errorDetails;
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    return response.json();
}

export const CustomerExperienceApi = {
    // Executive Dashboard
    async getDashboard(params = {}) {
        const query = new URLSearchParams();
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.category) query.set('category', params.category);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/dashboard${qs ? '?' + qs : ''}`);
    },

    // Surveys & Rubrics
    async listSurveys() {
        return fetchJson(`${BASE_PATH}/surveys`);
    },

    async getSurvey(surveyId) {
        return fetchJson(`${BASE_PATH}/surveys/${surveyId}`);
    },

    async createSurvey(payload) {
        return fetchJson(`${BASE_PATH}/surveys`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateSurvey(surveyId, payload) {
        return fetchJson(`${BASE_PATH}/surveys/${surveyId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async publishSurvey(surveyId) {
        return fetchJson(`${BASE_PATH}/surveys/${surveyId}/publish`, {
            method: 'POST'
        });
    },

    async retireSurvey(surveyId) {
        return fetchJson(`${BASE_PATH}/surveys/${surveyId}/retire`, {
            method: 'POST'
        });
    },

    // Invitations
    async createInvitation(payload) {
        return fetchJson(`${BASE_PATH}/invitations`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getInvitation(invitationId) {
        return fetchJson(`${BASE_PATH}/invitations/${invitationId}`);
    },

    async cancelInvitation(invitationId, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return fetchJson(`${BASE_PATH}/invitations/${invitationId}/cancel${query}`, {
            method: 'POST'
        });
    },

    async searchInvitations(params = {}) {
        const query = new URLSearchParams();
        if (params.ticketReference) query.set('ticketReference', params.ticketReference);
        if (params.customerEmail) query.set('customerEmail', params.customerEmail);
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.status) query.set('status', params.status);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/invitations${qs ? '?' + qs : ''}`);
    },

    // Feedback Responses
    async submitFeedback(payload) {
        return fetchJson(`${BASE_PATH}/responses`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getFeedbackForTicket(ticketReference) {
        return fetchJson(`${BASE_PATH}/responses/ticket/${ticketReference}`);
    },

    async searchResponses(params = {}) {
        const query = new URLSearchParams();
        if (params.ticketReference) query.set('ticketReference', params.ticketReference);
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.sentiment) query.set('sentiment', params.sentiment);
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/responses${qs ? '?' + qs : ''}`);
    },

    // Repeat Contacts
    async searchRepeatContacts(params = {}) {
        const query = new URLSearchParams();
        if (params.ticketReference) query.set('ticketReference', params.ticketReference);
        if (params.customerEmail) query.set('customerEmail', params.customerEmail);
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.confidence) query.set('confidence', params.confidence);
        if (params.resolutionFailure !== undefined) query.set('resolutionFailure', params.resolutionFailure);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/repeat-contacts${qs ? '?' + qs : ''}`);
    },

    async getRepeatContact(repeatContactId) {
        return fetchJson(`${BASE_PATH}/repeat-contacts/${repeatContactId}`);
    },

    async correctRepeatContact(repeatContactId, payload) {
        return fetchJson(`${BASE_PATH}/repeat-contacts/${repeatContactId}/correct`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    // Analytics Breakdown & Trends
    async getCsatSummary(params = {}) {
        const query = new URLSearchParams();
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/analytics/csat${qs ? '?' + qs : ''}`);
    },

    async getEffortAnalytics(params = {}) {
        const query = new URLSearchParams();
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/analytics/effort${qs ? '?' + qs : ''}`);
    },

    async getRepeatContactAnalytics(params = {}) {
        const query = new URLSearchParams();
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/analytics/repeat-contacts${qs ? '?' + qs : ''}`);
    },

    async getTrends(params = {}) {
        const query = new URLSearchParams();
        if (params.period) query.set('period', params.period);
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/analytics/trends${qs ? '?' + qs : ''}`);
    },

    async getCategoryBreakdowns(params = {}) {
        const query = new URLSearchParams();
        if (params.startDate) query.set('startDate', params.startDate);
        if (params.endDate) query.set('endDate', params.endDate);
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/analytics/categories${qs ? '?' + qs : ''}`);
    }
};

