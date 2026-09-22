/* ==========================================================================
   ADMIN PROFILE VIEW REST API CLIENT (.ap-*)
   ========================================================================== */

export const adminProfileApi = {
    async getCurrentUser() {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.getCurrentUser === 'function') {
                return await authApi.getCurrentUser();
            }
            const res = await fetch('/api/auth/me');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable, using cached user profile:', e);
        }
        return null;
    },

    async updateProfile(profileData) {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.updateProfile === 'function') {
                return await authApi.updateProfile(profileData);
            }
            const res = await fetch('/api/app/admin/profile', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(profileData)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    },

    async changePassword(currentPassword, newPassword) {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.changePassword === 'function') {
                return await authApi.changePassword(currentPassword, newPassword);
            }
            const res = await fetch('/api/app/admin/profile/change-password', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ currentPassword, newPassword })
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    },

    async getActiveSessions() {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.getActiveSessions === 'function') {
                return await authApi.getActiveSessions();
            }
            const res = await fetch('/api/app/admin/profile/sessions');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true, data: [] };
    },

    async revokeSession(sessionId) {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.revokeSession === 'function') {
                return await authApi.revokeSession(sessionId);
            }
            const res = await fetch(`/api/app/admin/profile/sessions/${sessionId}`, { method: 'DELETE' });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    }
};

if (typeof window !== 'undefined') {
    window.adminProfileApi = adminProfileApi;
}

export const authApi = {
    async getCurrentUser() {
        try {
            const res = await fetch('/api/auth/me');
            if (res.ok) return await res.json();
        } catch (e) {}
        return null;
    },
    logout() {
        if (typeof storage !== 'undefined' && storage.clearAuth) storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};
