import { apiClient } from '/js/core/api-client.js';

/**
 * HirrApp Messaging & InMail API Client
 * Module 35 — Messaging Microservice API Integration
 */
export const messagingApi = {
    async getConversations(page = 0, size = 20) {
        return await apiClient.get(`/api/v1/conversations?page=${page}&size=${size}`);
    },

    async getConversation(conversationId) {
        return await apiClient.get(`/api/v1/conversations/${conversationId}`);
    },

    async createConversation(data) {
        return await apiClient.post('/api/v1/conversations', data);
    },

    async getMessages(conversationId, page = 0, size = 50) {
        return await apiClient.get(`/api/v1/conversations/${conversationId}/messages?page=${page}&size=${size}`);
    },

    async sendMessage(conversationId, data) {
        return await apiClient.post(`/api/v1/conversations/${conversationId}/messages`, data);
    },

    async editMessage(messageId, data) {
        return await apiClient.put(`/api/v1/messages/${messageId}`, data);
    },

    async deleteMessage(messageId) {
        return await apiClient.delete(`/api/v1/messages/${messageId}`);
    },

    async markAsRead(conversationId, messageId) {
        return await apiClient.post(`/api/v1/messages/${messageId}/read?conversationId=${conversationId}`, {});
    },

    async getUnreadCount() {
        return await apiClient.get('/api/v1/messages/unread-count');
    },

    async sendInMail(data) {
        return await apiClient.post('/api/v1/inmail/send', data);
    },

    async respondInMail(inMailId, data) {
        return await apiClient.post(`/api/v1/inmail/${inMailId}/respond`, data);
    },

    async getInMailQuota() {
        return await apiClient.get('/api/v1/inmail/quota');
    }
};
