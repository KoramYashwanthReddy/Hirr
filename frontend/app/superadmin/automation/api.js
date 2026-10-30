/**
 * HYRR Super Admin - Automation API Layer
 * Feature: static/app/superadmin/automation/
 */
window.AutomationAPI = (function() {
    const BASE_URLS = [
        '/api/super-admin/automation',
        '/api/super-admin/automations',
        '/api/admin/automation',
        '/api/admin/automations'
    ];

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchAutomationRules() {
            for (const url of BASE_URLS) {
                try {
                    const res = await fetch(url, { headers: getHeaders() });
                    if (res.ok) {
                        const data = await res.json();
                        const resultList = data.data?.content || data.data || data.content || data;
                        if (Array.isArray(resultList)) {
                            return resultList;
                        }
                    }
                } catch (err) {
                    console.warn(`Fetch automation rules failed for ${url}:`, err);
                }
            }
            return null;
        },

        async fetchStats() {
            for (const baseUrl of BASE_URLS) {
                try {
                    const res = await fetch(`${baseUrl}/stats`, { headers: getHeaders() });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                } catch (err) {
                    console.warn(`Fetch stats failed for ${baseUrl}:`, err);
                }
            }
            return null;
        },

        async toggleRule(id) {
            for (const baseUrl of BASE_URLS) {
                try {
                    const res = await fetch(`${baseUrl}/${id}/toggle`, {
                        method: 'POST',
                        headers: getHeaders()
                    });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                } catch (err) {
                    console.warn(`Toggle rule failed for ${baseUrl}:`, err);
                }
            }
            throw new Error('Failed to toggle rule via API');
        },

        async createRule(ruleData) {
            for (const baseUrl of BASE_URLS) {
                try {
                    const res = await fetch(baseUrl, {
                        method: 'POST',
                        headers: getHeaders(),
                        body: JSON.stringify(ruleData)
                    });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                } catch (err) {
                    console.warn(`Create rule failed for ${baseUrl}:`, err);
                }
            }
            throw new Error('Failed to create rule via API');
        },

        async updateRule(id, ruleData) {
            for (const baseUrl of BASE_URLS) {
                try {
                    const res = await fetch(`${baseUrl}/${id}`, {
                        method: 'PUT',
                        headers: getHeaders(),
                        body: JSON.stringify(ruleData)
                    });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                } catch (err) {
                    console.warn(`Update rule failed for ${baseUrl}:`, err);
                }
            }
            throw new Error('Failed to update rule via API');
        },

        async deleteRule(id) {
            for (const baseUrl of BASE_URLS) {
                try {
                    const res = await fetch(`${baseUrl}/${id}`, {
                        method: 'DELETE',
                        headers: getHeaders()
                    });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                } catch (err) {
                    console.warn(`Delete rule failed for ${baseUrl}:`, err);
                }
            }
            throw new Error('Failed to delete rule via API');
        }
    };
})();
