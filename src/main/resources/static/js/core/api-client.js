/**
 * HirrApp Core API Client (Compatibility Bridge)
 * Module 34 — Delegates to the centralized, production-grade HttpClient
 */

import { httpClient } from '../api/http-client.js';
import { storage } from './storage.js';

export const apiClient = {
    async request(endpoint, options = {}) {
        return await httpClient.request(endpoint, options);
    },

    get(endpoint, options = {}) {
        return httpClient.get(endpoint, options);
    },

    post(endpoint, body, options = {}) {
        return httpClient.post(endpoint, body, options);
    },

    put(endpoint, body, options = {}) {
        return httpClient.put(endpoint, body, options);
    },

    patch(endpoint, body, options = {}) {
        return httpClient.patch(endpoint, body, options);
    },

    delete(endpoint, options = {}) {
        return httpClient.delete(endpoint, options);
    },

    upload(endpoint, formData, options = {}) {
        return httpClient.upload(endpoint, formData, options);
    },

    download(endpoint, options = {}) {
        return httpClient.download(endpoint, options);
    }
};

if (typeof window !== 'undefined') {
    window.apiClient = apiClient;
}