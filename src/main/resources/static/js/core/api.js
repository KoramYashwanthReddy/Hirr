import { apiClient } from './api-client.js';
import { storage } from './storage.js';

/**
 * Global authenticated fetch wrapper for HirrApp portal pages.
 * Seamlessly injects Bearer token from local storage and handles standard headers.
 */
export async function fetchWithAuth(url, options = {}) {
    const token = storage.getToken();
    const headers = {
        'Accept': 'application/json',
        ...options.headers
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return await fetch(url, { ...options, headers });
}

export { apiClient, storage };
