import { userApi, authApi } from './api.js';
import { storage } from '/js/core/storage.js';
import '/js/core/logout-guard.js';

export function verifyAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

if (!verifyAuth()) {
    throw new Error("Unauthenticated: redirecting to login");
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        verifyAuth();
    }
});

async function initUserModule() {
    if (!verifyAuth()) return;
    const user = storage.getUser();
    const userInfoEl = document.getElementById('user-info');
    if (user && userInfoEl) {
        userInfoEl.innerText = `${user.fullName || user.email} (${user.role || 'USER'})`;
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initUserModule);
} else {
    initUserModule();
}
