/* ==========================================================================
   NAVIGATION REST API CLIENT (Sidebar & Topbar)
   ========================================================================== */

export const adminNavigationApi = {
    async getGlobalSearchResults(query) {
        if (!query || query.trim().length === 0) return [];
        try {
            const res = await fetch(`/api/app/admin/search?q=${encodeURIComponent(query.trim())}`);
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend search API unavailable, using client-side index:', e);
        }
        return null;
    },

    async getCurrentUser() {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.getCurrentUser === 'function') {
                return await authApi.getCurrentUser();
            }
            const res = await fetch('/api/auth/me');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend me API call error:', e);
        }
        return null;
    },

    async logout() {
        try {
            if (typeof authApi !== 'undefined' && typeof authApi.logout === 'function') {
                await authApi.logout();
            }
            const res = await fetch('/api/auth/logout', { method: 'POST' });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend logout API call error:', e);
        }
        return { success: true };
    }
};

if (typeof window !== 'undefined') {
    window.adminNavigationApi = adminNavigationApi;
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
