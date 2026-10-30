import { apiConfig } from './api/api-config.js';

export const CONFIG = {
    get API_BASE_URL() {
        return apiConfig.getBaseUrl();
    },
    set API_BASE_URL(val) {
        apiConfig.setBaseUrl(val);
    },
    TOKEN_KEY: 'hyrr_access_token',
    USER_KEY: 'hyrr_user_data'
};