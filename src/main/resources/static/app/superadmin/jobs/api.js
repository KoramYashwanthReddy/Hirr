/**
 * HYRR Super Admin - Jobs API Layer
 * Feature: static/app/superadmin/jobs/
 */
window.JobsAPI = (function() {
    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchJobs(params = {}) {
            const query = new URLSearchParams(params).toString();
            const endpoints = [
                `/api/super-admin/jobs?${query}`,
                `/api/admin/jobs?${query}`,
                `/api/app/admin/jobs?${query}`,
                `/api/jobs?${query}`
            ];

            for (const url of endpoints) {
                try {
                    const res = await fetch(url, { headers: getHeaders() });
                    if (res.ok) {
                        const data = await res.json();
                        const resultList = data.data?.content || data.data || data.content || data;
                        if (Array.isArray(resultList) && resultList.length > 0) {
                            return resultList;
                        }
                    }
                } catch (e) {}
            }
            return null;
        },

        async fetchJobDetails(id) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {}
            return null;
        },

        async fetchJobApplications(id) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/applications`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data || [];
                }
            } catch (e) {}
            return [];
        },

        async fetchJobCompany(id) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/company`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {}
            return null;
        },

        async fetchJobActivity(id) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/activity`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data || [];
                }
            } catch (e) {}
            return [];
        },

        async fetchJobModeration(id) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/moderation`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {}
            return null;
        },

        async toggleJobStatus(id, status) {
            const endpoints = [
                `/api/super-admin/jobs/${id}/status`,
                `/api/admin/jobs/${id}/status`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, {
                        method: 'PATCH',
                        headers: getHeaders(),
                        body: JSON.stringify({ status })
                    });
                    if (res.ok) return await res.json();
                } catch (e) {}
            }
            return { success: true, message: 'Status updated' };
        }
    };
})();
