/**
 * HirrApp Candidate Application Planner API Client
 * Module 51 — Candidate Application Priority, Follow-Up & Deadline Planner
 */

import { apiConfig } from '/js/api/api-config.js';
import { HttpClient } from '/js/api/http-client.js';

class CandidatePlannerApi {
    constructor() {
        this.http = new HttpClient();
        this.baseUrl = '/api/v1/candidates/planner';
    }

    async getDashboard() {
        const res = await this.http.request(`${this.baseUrl}/dashboard`);
        return res.data;
    }

    async getApplications(priorityFilter = null) {
        const params = priorityFilter ? { priority: priorityFilter } : {};
        const res = await this.http.request(`${this.baseUrl}/applications`, { params });
        return res.data || [];
    }

    async setApplicationPriority(applicationId, data) {
        const res = await this.http.request(`${this.baseUrl}/applications/${applicationId}/priority`, {
            method: 'PUT',
            body: data
        });
        return res.data;
    }

    async removeApplicationPriority(applicationId) {
        const res = await this.http.request(`${this.baseUrl}/applications/${applicationId}/priority`, {
            method: 'DELETE'
        });
        return res.data;
    }

    async getTasks(filters = {}) {
        const params = {};
        if (filters.isCompleted !== undefined && filters.isCompleted !== null && filters.isCompleted !== '') {
            params.isCompleted = filters.isCompleted;
        }
        if (filters.category) params.category = filters.category;
        if (filters.priority) params.priority = filters.priority;
        if (filters.applicationId) params.applicationId = filters.applicationId;
        if (filters.isOverdue !== undefined && filters.isOverdue !== null && filters.isOverdue !== '') {
            params.isOverdue = filters.isOverdue;
        }
        if (filters.page !== undefined) params.page = filters.page;
        if (filters.size !== undefined) params.size = filters.size;

        const res = await this.http.request(`${this.baseUrl}/tasks`, { params });
        return res.data;
    }

    async getTask(taskId) {
        const res = await this.http.request(`${this.baseUrl}/tasks/${taskId}`);
        return res.data;
    }

    async createTask(data) {
        const res = await this.http.request(`${this.baseUrl}/tasks`, {
            method: 'POST',
            body: data
        });
        return res.data;
    }

    async updateTask(taskId, data) {
        const res = await this.http.request(`${this.baseUrl}/tasks/${taskId}`, {
            method: 'PUT',
            body: data
        });
        return res.data;
    }

    async toggleTaskComplete(taskId, completed = true) {
        const res = await this.http.request(`${this.baseUrl}/tasks/${taskId}/complete?completed=${completed}`, {
            method: 'PATCH'
        });
        return res.data;
    }

    async deleteTask(taskId) {
        const res = await this.http.request(`${this.baseUrl}/tasks/${taskId}`, {
            method: 'DELETE'
        });
        return res.data;
    }

    async addReminder(taskId, data) {
        const res = await this.http.request(`${this.baseUrl}/tasks/${taskId}/reminders`, {
            method: 'POST',
            body: data
        });
        return res.data;
    }

    async deleteReminder(reminderId) {
        const res = await this.http.request(`${this.baseUrl}/reminders/${reminderId}`, {
            method: 'DELETE'
        });
        return res.data;
    }

    async getUpcomingInterviews() {
        const res = await this.http.request(`${this.baseUrl}/interviews`);
        return res.data || [];
    }

    async getEntitlements() {
        const res = await this.http.request(`${this.baseUrl}/entitlements`);
        return res.data;
    }
}

export const plannerApi = new CandidatePlannerApi();

