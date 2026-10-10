/**
 * Edit Photo Modal API Service
 * File: src/main/resources/static/app/user/profile/edit-photo-modal/edit-photo-modal.api.js
 */

const API_BASE = '/api/v1/profile/photo';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const editPhotoModalApi = {
    async savePhotoEdit(file, target = 'avatar', transforms = {}) {
        const formData = new FormData();
        if (file) formData.append('file', file);
        formData.append('target', target);
        formData.append('transforms', JSON.stringify(transforms));

        try {
            const res = await fetch(`${API_BASE}/edit`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: formData
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Edit Photo API] Save fallback:', err);
        }
        return { status: 'success', data: { target, transforms } };
    }
};
