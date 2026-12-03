import { CONFIG } from '../config.js';

let accessToken = null;
const ACCESS_TOKEN_KEYS = [CONFIG.TOKEN_KEY, 'auth_token', 'token', 'hyrr_access_token', 'hyrr_auth_token', 'hyrr_token', 'careertrack_token', 'jwt'];

function purgePersistedAccessTokens() {
    try { ACCESS_TOKEN_KEYS.forEach((key) => localStorage.removeItem(key)); } catch {}
    try { sessionStorage.removeItem('token'); } catch {}
}

purgePersistedAccessTokens();

export const storage = {
    getToken() {
        return accessToken;
    },

    setToken(token) {
        accessToken = token || null;
        purgePersistedAccessTokens();
    },

    getUser() {
        try {
            const raw = localStorage.getItem(CONFIG.USER_KEY) || 
                        localStorage.getItem('user') || 
                        localStorage.getItem('hyrr_user') || 
                        localStorage.getItem('user_info');
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    },

    setUser(user) {
        try {
            if (user) {
                localStorage.setItem(CONFIG.USER_KEY, JSON.stringify(user));
            } else {
                localStorage.removeItem(CONFIG.USER_KEY);
                localStorage.removeItem('user');
                localStorage.removeItem('hyrr_user');
                localStorage.removeItem('user_info');
            }
        } catch {}
    },

    setAuth({ token, user, refreshToken } = {}) {
        if (token !== undefined) this.setToken(token);
        if (user !== undefined) this.setUser(user);
        if (refreshToken !== undefined) this.setRefreshToken(refreshToken);
    },

    getRefreshToken() {
        try {
            localStorage.removeItem('hyrr_refresh_token');
            localStorage.removeItem('refresh_token');
            return null;
        } catch {
            return null;
        }
    },

    setRefreshToken(token) {
        try {
            // Refresh secrets are stored only in the server's HttpOnly cookie.
            localStorage.removeItem('hyrr_refresh_token');
            localStorage.removeItem('refresh_token');
        } catch {}
    },

    getActiveCompanyId() {
        try {
            const raw = localStorage.getItem('current_company_id') ||
                        localStorage.getItem('active_company_id') ||
                        localStorage.getItem('company_id');
            return raw ? parseInt(raw, 10) : null;
        } catch {
            return null;
        }
    },

    setActiveCompanyId(companyId) {
        try {
            if (companyId) {
                localStorage.setItem('current_company_id', String(companyId));
                localStorage.setItem('active_company_id', String(companyId));
                localStorage.setItem('company_id', String(companyId));
            } else {
                this.clearActiveCompany();
            }
        } catch {}
    },

    clearActiveCompany() {
        try {
            localStorage.removeItem('current_company_id');
            localStorage.removeItem('active_company_id');
            localStorage.removeItem('company_id');
            localStorage.removeItem('current_company_name');
            localStorage.removeItem('company_name');
            localStorage.removeItem('current_company_role');
        } catch {}
    },

    clearAuth() {
        try {
            this.setToken(null);
            this.setRefreshToken(null);
            this.setUser(null);
            this.clearActiveCompany();
            localStorage.removeItem('user_email');
            localStorage.removeItem('user_role');
            sessionStorage.clear();
        } catch {}
    }
};

if (typeof window !== 'undefined') {
    window.storage = storage;
}
