import { CONFIG } from '../config.js';

export const storage = {
    getToken() {
        try {
            return localStorage.getItem(CONFIG.TOKEN_KEY) || 
                   localStorage.getItem('auth_token') || 
                   localStorage.getItem('token') || 
                   localStorage.getItem('hyrr_auth_token') || 
                   localStorage.getItem('hyrr_token') || 
                   localStorage.getItem('careertrack_token') || 
                   localStorage.getItem('jwt') || 
                   sessionStorage.getItem('token') || null;
        } catch {
            return null;
        }
    },

    setToken(token) {
        try {
            if (token) {
                localStorage.setItem(CONFIG.TOKEN_KEY, token);
                localStorage.setItem('auth_token', token);
                localStorage.setItem('token', token);
                localStorage.setItem('hyrr_access_token', token);
                localStorage.setItem('hyrr_token', token);
            } else {
                localStorage.removeItem(CONFIG.TOKEN_KEY);
                localStorage.removeItem('auth_token');
                localStorage.removeItem('token');
                localStorage.removeItem('hyrr_access_token');
                localStorage.removeItem('hyrr_token');
                localStorage.removeItem('hyrr_auth_token');
                localStorage.removeItem('careertrack_token');
                localStorage.removeItem('jwt');
                sessionStorage.removeItem('token');
            }
        } catch {}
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
            return localStorage.getItem('hyrr_refresh_token') ||
                   localStorage.getItem('refresh_token') || null;
        } catch {
            return null;
        }
    },

    setRefreshToken(token) {
        try {
            if (token) {
                localStorage.setItem('hyrr_refresh_token', token);
                localStorage.setItem('refresh_token', token);
            } else {
                localStorage.removeItem('hyrr_refresh_token');
                localStorage.removeItem('refresh_token');
            }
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