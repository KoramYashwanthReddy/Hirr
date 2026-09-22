import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const landingApi = {
    getCurrentUser() { return storage.getUser(); },
    isAuthenticated() { return !!storage.getToken(); }
};
