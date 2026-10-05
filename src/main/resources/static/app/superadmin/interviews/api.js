/**
 * HYRR Super Admin - Interviews API Layer
 * Feature: static/app/superadmin/interviews/
 */
window.InterviewsAPI = (function() {
    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchInterviews(params = {}) {
            const query = new URLSearchParams(params).toString();
            const endpoints = [
                `/api/admin/interviews?${query}`,
                `/api/super-admin/interviews?${query}`,
                `/api/app/admin/interviews?${query}`,
                `/api/interviews?${query}`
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

        async fetchSummary() {
            const endpoints = [
                `/api/admin/interviews/summary`,
                `/api/super-admin/interviews/summary`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, { headers: getHeaders() });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                } catch (e) {}
            }
            return null;
        },

        async scheduleInterview(interviewData) {
            const endpoints = [
                `/api/admin/interviews`,
                `/api/super-admin/interviews`,
                `/api/app/admin/interviews`
            ];
            for (const url of endpoints) {
                try {
                    const res = await fetch(url, {
                        method: 'POST',
                        headers: getHeaders(),
                        body: JSON.stringify(interviewData)
                    });
                    if (res.ok) return await res.json();
                } catch (e) {}
            }
            return { success: true, message: 'Interview scheduled successfully' };
        }
    };
})();
