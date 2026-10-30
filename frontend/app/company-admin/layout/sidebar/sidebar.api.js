// Company Admin Sidebar API Helper
export const sidebarApi = {
    getUserFromStorage() {
        try {
            const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            if (userStr) {
                const user = JSON.parse(userStr);
                const name = user.name || user.fullName || user.email || 'Koram Yashwanth';
                const role = user.role || 'Company Admin';
                const initials = name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'KY';
                return { name, role: 'Company Admin', initials };
            }
        } catch (e) {
            console.warn('Error reading user from storage', e);
        }
        return { name: 'Koram Yashwanth', role: 'Company Admin', initials: 'KY' };
    }
};
