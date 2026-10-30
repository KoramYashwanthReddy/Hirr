/**
 * HirrApp Interview Preparation API Client
 * Module 52: Interview Preparation, Resource Library & Practice Tracker
 */

import { apiClient } from '/js/core/api-client.js';

const BASE_URL = '/api/v1/candidates/interview-prep';

export const interviewsPrepApi = {
    // Dashboard & Entitlements
    async getDashboard() {
        const res = await apiClient.request(`${BASE_URL}/dashboard`, { method: 'GET' });
        return res?.data || res;
    },

    async getEntitlements() {
        const res = await apiClient.request(`${BASE_URL}/entitlements`, { method: 'GET' });
        return res?.data || res;
    },

    // Preparation Plans
    async listPlans(status = '', page = 0, size = 20) {
        let url = `${BASE_URL}/plans?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    async getPlan(id) {
        const res = await apiClient.request(`${BASE_URL}/plans/${id}`, { method: 'GET' });
        return res?.data || res;
    },

    async createPlan(data) {
        const res = await apiClient.request(`${BASE_URL}/plans`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async updatePlan(id, data) {
        const res = await apiClient.request(`${BASE_URL}/plans/${id}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async completePlan(id, completed = true) {
        const res = await apiClient.request(`${BASE_URL}/plans/${id}/complete?completed=${completed}`, {
            method: 'PATCH'
        });
        return res?.data || res;
    },

    async duplicatePlan(id) {
        const res = await apiClient.request(`${BASE_URL}/plans/${id}/duplicate`, {
            method: 'POST'
        });
        return res?.data || res;
    },

    async deletePlan(id) {
        const res = await apiClient.request(`${BASE_URL}/plans/${id}`, {
            method: 'DELETE'
        });
        return res?.data || res;
    },

    // Checklist Items
    async addChecklistItem(planId, data) {
        const res = await apiClient.request(`${BASE_URL}/plans/${planId}/items`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async updateChecklistItem(itemId, data) {
        const res = await apiClient.request(`${BASE_URL}/items/${itemId}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async deleteChecklistItem(itemId) {
        const res = await apiClient.request(`${BASE_URL}/items/${itemId}`, {
            method: 'DELETE'
        });
        return res?.data || res;
    },

    // Resource Library
    async listResources(category = '', resourceType = '', search = '', page = 0, size = 15) {
        let url = `${BASE_URL}/resources?page=${page}&size=${size}`;
        if (category) url += `&category=${encodeURIComponent(category)}`;
        if (resourceType) url += `&resourceType=${encodeURIComponent(resourceType)}`;
        if (search) url += `&search=${encodeURIComponent(search)}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    async bookmarkResource(resourceId, bookmark = true) {
        const res = await apiClient.request(`${BASE_URL}/resources/${resourceId}/bookmark?bookmark=${bookmark}`, {
            method: 'POST'
        });
        return res?.data || res;
    },

    // Practice Sessions
    async logPracticeSession(data) {
        const res = await apiClient.request(`${BASE_URL}/practice-sessions`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async listPracticeSessions(category = '', page = 0, size = 20) {
        let url = `${BASE_URL}/practice-sessions?page=${page}&size=${size}`;
        if (category) url += `&category=${encodeURIComponent(category)}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    async getPracticeSummary() {
        const res = await apiClient.request(`${BASE_URL}/practice-sessions/summary`, { method: 'GET' });
        return res?.data || res;
    },

    async deletePracticeSession(id) {
        const res = await apiClient.request(`${BASE_URL}/practice-sessions/${id}`, { method: 'DELETE' });
        return res?.data || res;
    },

    // Notes
    async listNotes(planId = null, interviewId = null, applicationId = null) {
        let url = `${BASE_URL}/notes?`;
        if (planId) url += `planId=${planId}&`;
        if (interviewId) url += `interviewId=${interviewId}&`;
        if (applicationId) url += `applicationId=${applicationId}&`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || res;
    },

    async createNote(data) {
        const res = await apiClient.request(`${BASE_URL}/notes`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async updateNote(id, data) {
        const res = await apiClient.request(`${BASE_URL}/notes/${id}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    async deleteNote(id) {
        const res = await apiClient.request(`${BASE_URL}/notes/${id}`, { method: 'DELETE' });
        return res?.data || res;
    },

    // Templates
    async listTemplates() {
        const res = await apiClient.request(`${BASE_URL}/templates`, { method: 'GET' });
        return res?.data || res;
    },

    async applyTemplate(data) {
        const res = await apiClient.request(`${BASE_URL}/templates/apply`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res?.data || res;
    },

    // Canonical Applications & Interviews Context (from planner context API)
    async getApplications() {
        try {
            const res = await apiClient.request('/api/v1/candidates/planner/context/applications', { method: 'GET' });
            return res?.data || [];
        } catch (e) {
            return [];
        }
    },

    async getUpcomingInterviews() {
        try {
            const res = await apiClient.request('/api/v1/candidates/planner/context/interviews', { method: 'GET' });
            return res?.data || [];
        } catch (e) {
            return [];
        }
    }
};
