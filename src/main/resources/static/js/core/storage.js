import { CONFIG } from '../config.js';

export const storage = {
    getToken() {
        try {
            return localStorage.getItem(CONFIG.TOKEN_KEY) || 
                   localStorage.getItem('auth_token') || 
                   localStorage.getItem('token') || 
                   localStorage.getItem('hyrr_auth_token') || 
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
            } else {
                localStorage.removeItem(CONFIG.TOKEN_KEY);
                localStorage.removeItem('auth_token');
                localStorage.removeItem('token');
                localStorage.removeItem('hyrr_auth_token');
                sessionStorage.removeItem('token');
            }
        } catch {}
    },

    getUser() {
        try {
            const raw = localStorage.getItem(CONFIG.USER_KEY);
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
            }
        } catch {}
    },

    setAuth({ token, user } = {}) {
        if (token !== undefined) this.setToken(token);
        if (user !== undefined) this.setUser(user);
    },

    clearAuth() {
        this.setToken(null);
        this.setUser(null);
    }
};