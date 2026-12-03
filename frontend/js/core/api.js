import { apiClient } from './api-client.js';
import { authManager } from '../api/auth-manager.js';
import { storage } from './storage.js';

/**
 * Global authenticated fetch wrapper for HirrApp portal pages.
 * Seamlessly injects Bearer token from local storage and handles standard headers.
 */
export async function fetchWithAuth(url, options = {}) {
    const headers = { 'Accept': 'application/json', ...options.headers };
    return authManager.authenticatedFetch(url, { ...options, headers });
}

export { apiClient, storage };
