/**
 * HYRR Super Admin - Companies API Layer
 * Feature: static/app/superadmin/companies/api.js
 */
window.CompaniesAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        let token = localStorage.getItem('hyrr_access_token') || 
                    localStorage.getItem('auth_token') || 
                    localStorage.getItem('token') || 
                    localStorage.getItem('jwt');
        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchCompanies(params = {}) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getCompanies === 'function') {
                    const res = await window.superAdminApi.getCompanies(params.page || 0, params.size || 50, params.search || '');
                    if (res) return res?.data?.content || res?.data || res?.content || res;
                }
                const query = new URLSearchParams(params).toString();
                const res = await fetch(`${BASE_URL}/companies?${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`Failed to fetch companies: ${res.statusText}`);
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch companies notice:', err);
                return null;
            }
        },

        async fetchCompanyDetails(companyId) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${companyId}`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`Failed to fetch company detail: ${res.statusText}`);
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company detail notice:', err);
                return null;
            }
        },

        async fetchCompanyStats() {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getCompanyStats === 'function') {
                    const res = await window.superAdminApi.getCompanyStats();
                    if (res) return res?.data || res;
                }
                const res = await fetch(`${BASE_URL}/companies/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`Failed to fetch company stats: ${res.statusText}`);
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company stats notice:', err);
                return null;
            }
        },

        async fetchCompanyActivity(companyId) {
            try {
                if (companyId) {
                    const res = await fetch(`${BASE_URL}/companies/${companyId}/activity`, { headers: getHeaders() });
                    if (res.ok) {
                        const data = await res.json();
                        return data.data || data;
                    }
                }
                let res = await fetch(`${BASE_URL}/audit-logs?query=company&page=0&size=15`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`${BASE_URL}/audit-logs?type=COMPANY&page=0&size=15`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error(`Failed to fetch company activity: ${res.statusText}`);
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch company activity notice:', err);
                return null;
            }
        },

        async createCompany(companyData) {
            try {
                const res = await fetch(`${BASE_URL}/companies`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify(companyData)
                });
                if (!res.ok) throw new Error('Failed to create company');
                return await res.json();
            } catch (e) {
                console.warn('Create company notice:', e);
                return null;
            }
        },

        async updateCompany(id, companyData) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${id}`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify(companyData)
                });
                if (!res.ok) throw new Error('Failed to update company');
                return await res.json();
            } catch (e) {
                console.warn('Update company notice:', e);
                return null;
            }
        },

        async deleteCompany(id) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${id}`, {
                    method: 'DELETE',
                    headers: getHeaders()
                });
                return res.ok;
            } catch (e) {
                console.warn('Delete company notice:', e);
                return false;
            }
        },

        async restoreCompany(id) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${id}/restore`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                return res.ok;
            } catch (e) {
                console.warn('Restore company notice:', e);
                return false;
            }
        },

        async purgeCompany(id) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${id}/purge`, {
                    method: 'DELETE',
                    headers: getHeaders()
                });
                return res.ok;
            } catch (e) {
                console.warn('Purge company notice:', e);
                return false;
            }
        },

        async fetchDeletedCompanies(params = {}) {
            try {
                const query = new URLSearchParams(params).toString();
                const res = await fetch(`${BASE_URL}/companies/deleted?${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error(`Failed to fetch deleted companies: ${res.statusText}`);
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch deleted companies notice:', err);
                return null;
            }
        },

        async toggleCompanyStatus(id, newStatus) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${id}/status`, {
                    method: 'PATCH',
                    headers: getHeaders(),
                    body: JSON.stringify({ resolvedStatus: newStatus, status: newStatus })
                });
                if (!res.ok) throw new Error('Failed to update status');
                return await res.json();
            } catch (e) {
                console.warn('Toggle status notice:', e);
                return null;
            }
        },

        async fetchCompanyJobs(companyId, page = 0, size = 50) {
            try {
                let res = await fetch(`${BASE_URL}/companies/${companyId}/jobs?page=${page}&size=${size}`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`${BASE_URL}/jobs?companyId=${companyId}&page=${page}&size=${size}`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error('Failed to fetch company jobs');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company jobs notice:', err);
                return null;
            }
        },

        async fetchCompanyApplications(companyId, page = 0, size = 50) {
            try {
                let res = await fetch(`${BASE_URL}/companies/${companyId}/applications?page=${page}&size=${size}`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`/api/admin/applications?companyId=${companyId}&page=${page}&size=${size}`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error('Failed to fetch company applications');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company apps notice:', err);
                return null;
            }
        },

        async fetchCompanyTeam(companyId, page = 0, size = 50) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${companyId}/team?page=${page}&size=${size}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch company team');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company team notice:', err);
                return null;
            }
        },

        async fetchCompanyInterviews(companyId) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${companyId}/interviews`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch company interviews');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company interviews notice:', err);
                return null;
            }
        },

        async fetchCompanyDocuments(companyId) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${companyId}/documents`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch company documents');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company documents notice:', err);
                return null;
            }
        },

        async fetchCompanySubscription(companyId) {
            try {
                const res = await fetch(`${BASE_URL}/companies/${companyId}/subscription`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch company subscription');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch company subscription notice:', err);
                return null;
            }
        }
    };
})();

