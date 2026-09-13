import { CONFIG } from '../config.js';
import { storage } from './storage.js';

export const apiClient = {
    async request(endpoint, options = {}) {
        const url = `${CONFIG.API_BASE_URL}${endpoint}`;
        
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...options.headers
        };

        const token = storage.getToken();
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const config = {
            ...options,
            headers
        };

        if (options.body && typeof options.body === 'object') {
            config.body = JSON.stringify(options.body);
        }

        try {
            const response = await fetch(url, config);
            const data = await response.json().catch(() => null);

            if (!response.ok) {
                const errorMessage = (data && data.message) 
                    ? data.message 
                    : `Request failed with status ${response.status}`;
                
                if (response.status === 401) {
                    storage.clearAuth();
                }

                throw {
                    status: response.status,
                    message: errorMessage,
                    data: data
                };
            }

            return data;
        } catch (error) {
            if (error.status) throw error;
            throw {
                status: 0,
                message: 'Unable to connect to server. Please ensure the backend is running.'
            };
        }
    }
};