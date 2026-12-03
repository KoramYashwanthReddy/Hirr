// ============================================================
// COMPANY ADMIN ROLE SESSION & AUTHENTICATION API HELPER
// ============================================================

export const profileMenuApi = {
    getUserFromStorage() {
        try {
            const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            if (userStr) {
                const user = JSON.parse(userStr);
                const name = user.name || user.fullName || (user.firstName ? `${user.firstName} ${user.lastName || ''}`.trim() : null) || user.email || 'Koram Yashwanth';
                const role = 'Company Admin';
                const email = user.email || 'koram.yashwanth@company.com';
                const initials = name.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase() || 'KY';
                return { name, role, email, initials };
            }
        } catch (e) {
            console.warn('Error reading user from storage:', e);
        }
        return {
            name: 'Koram Yashwanth',
            role: 'Company Admin',
            email: 'koram.yashwanth@company.com',
            initials: 'KY'
        };
    },

    async fetchUserProfile() {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            if (!token) return null;

            const res = await fetch('/api/company/owner-profile', {
                headers: { 'Authorization': `Bearer ${token}` }
            });

            if (res.ok) {
                const json = await res.json();
                if (json && json.data) {
                    const u = json.data;
                    const userData = {
                        name: u.fullName || u.name || u.email || 'Koram Yashwanth',
                        email: u.email || 'koram.yashwanth@company.com',
                        companyId: u.companyId || null,
                        role: 'Company Admin'
                    };
                    localStorage.setItem('hyrr_user', JSON.stringify(userData));
                    return this.getUserFromStorage();
                }
            }
        } catch (e) {
            console.warn('Backend user profile fetch warning:', e);
        }
        return this.getUserFromStorage();
    },

    async logout() {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            if (token) {
                const csrfResponse = await fetch('/api/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
                const csrfBody = await csrfResponse.json();
                const csrfToken = csrfBody && csrfBody.data && csrfBody.data.token;
                if (!csrfResponse.ok || typeof csrfToken !== 'string') throw new Error('Secure logout could not be initialized.');
                fetch('/api/auth/logout', {
                    method: 'POST',
                    headers: { 'Authorization': `Bearer ${token}`, 'X-XSRF-TOKEN': csrfToken },
                    credentials: 'same-origin'
                }).catch(() => {});
            }
        } catch (e) {}

        // Revoke all session keys from local and session storage
        localStorage.removeItem('hyrr_access_token');
        localStorage.removeItem('hyrr_auth_token');
        localStorage.removeItem('auth_token');
        localStorage.removeItem('token');
        localStorage.removeItem('careertrack_token');
        localStorage.removeItem('hyrr_user');
        localStorage.removeItem('user');
        sessionStorage.clear();

        // Redirect to login screen
        window.location.replace('/auth/login/');
    }
};
