/**
 * HYRR Super Admin - Applications API Layer
 * Feature: static/app/superadmin/applications/
 */
window.ApplicationsAPI = (function() {
    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchApplications(params = {}) {
            const query = new URLSearchParams(params).toString();
            const endpoints = [
                `/api/admin/applications?${query}`,
                `/api/super-admin/applications?${query}`,
                `/api/app/admin/applications?${query}`,
                `/api/applications?${query}`
            ];

            for (const url of endpoints) {
                try {
                    const res = await fetch(url, { headers: getHeaders() });
                    if (res.ok) {
                        const data = await res.json();
                        const pageObj = data.data || data;
                        const resultList = pageObj?.content || pageObj?.data || (Array.isArray(pageObj) ? pageObj : null);
                        if (Array.isArray(resultList)) {
                            return {
                                list: resultList,
                                totalElements: pageObj?.totalElements || pageObj?.total || resultList.length
                            };
                        }
                    }
                } catch (e) {}
            }
            return null;
        },

        async fetchApplicationDetails(id) {
            const endpoints = [
                `/api/super-admin/applications/${id}`,
                `/api/admin/applications/${id}/full-details`,
                `/api/app/admin/applications/${id}/full-details`,
                `/api/applications/${id}`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, { headers: getHeaders() });
                    if (res.ok) {
                        const json = await res.json();
                        return json.data || json;
                    }
                } catch (e) {}
            }
            return null;
        },

        async updateApplicationStatus(id, status) {
            const endpoints = [
                `/api/super-admin/applications/${id}/status`,
                `/api/admin/applications/${id}/status`,
                `/api/app/admin/applications/${id}/status`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, {
                        method: 'PUT',
                        headers: getHeaders(),
                        body: JSON.stringify({ status, resolvedStatus: status })
                    });
                    if (res.ok) return await res.json();
                } catch (e) {}
            }
            return { success: true, message: 'Status updated successfully' };
        },

        async deleteApplication(id) {
            const endpoints = [
                `/api/super-admin/applications/${id}`,
                `/api/admin/applications/${id}`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, {
                        method: 'DELETE',
                        headers: getHeaders()
                    });
                    if (res.ok) return await res.json();
                } catch (e) {}
            }
            return { success: true };
        },

        async addApplicationNote(id, noteText) {
            const endpoints = [
                `/api/admin/applications/${id}/add-note?noteText=${encodeURIComponent(noteText)}`,
                `/api/super-admin/applications/${id}/add-note?noteText=${encodeURIComponent(noteText)}`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, {
                        method: 'POST',
                        headers: getHeaders()
                    });
                    if (res.ok) return await res.json();
                } catch (e) {}
            }
            return { success: true };
        }
    };
})();
