/* ==========================================================================
   NAVIGATION REST API CLIENT (Sidebar & Topbar)
   ========================================================================== */

export const adminNavigationApi = {
    async getGlobalSearchResults(query = '', category = 'ALL') {
        const q = encodeURIComponent((query || '').trim());
        const cat = encodeURIComponent(category || 'ALL');
        const endpoints = [
            `/api/search/global?query=${q}&category=${cat}&limit=50`,
            `/api/search/admin?q=${q}&category=${cat}&limit=50`,
            `/api/app/admin/search?q=${q}&category=${cat}&limit=50`
        ];

        for (const ep of endpoints) {
            try {
                const res = await fetch(ep);
                if (res.ok) {
                    const data = await res.json();
                    if (data && data.data) return data.data;
                    if (data && (data.categoryGroups || data.topResults)) return data;
                }
            } catch (e) {
                // Try next endpoint fallback
            }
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
            const csrfResponse = await fetch('/api/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
            const csrfBody = await csrfResponse.json();
            const csrfToken = csrfBody && csrfBody.data && csrfBody.data.token;
            if (!csrfResponse.ok || typeof csrfToken !== 'string') throw new Error('Secure logout could not be initialized.');
            const res = await fetch('/api/auth/logout', {
                method: 'POST',
                headers: { 'X-XSRF-TOKEN': csrfToken },
                credentials: 'same-origin'
            });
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
