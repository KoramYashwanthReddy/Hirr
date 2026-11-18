/**
 * HYRR Super Admin - Users API Layer
 * Feature: static/app/superadmin/users/
 */
window.UsersAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        let token = null;
        try {
            if (window.storage && typeof window.storage.getToken === 'function') {
                token = window.storage.getToken();
            }
        } catch (e) {}

        if (!token) {
            token = localStorage.getItem('hyrr_token') || 
                    localStorage.getItem('hyrr_auth_token') || 
                    localStorage.getItem('hyrr_access_token') || 
                    localStorage.getItem('auth_token') || 
                    localStorage.getItem('token') || 
                    localStorage.getItem('careertrack_token') || 
                    localStorage.getItem('jwt') || 
                    sessionStorage.getItem('token');
        }

        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

        async fetchCompanies(search = '') {
            try {
                const query = new URLSearchParams({ search: search, status: 'ACTIVE', verification: 'VERIFIED', page: 0, size: 100 }).toString();
                const res = await fetch(`${BASE_URL}/companies?${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch companies');
                const data = await res.json();
                return data.data?.content || data.data || data || [];
            } catch (err) {
                console.warn('Backend fetch companies notice:', err);
                return null;
            }
        },

        async fetchUsers(params = {}) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getUsers === 'function') {
                    const res = await window.superAdminApi.getUsers(params.page || 0, params.size || 20, params.query || '');
                    return res?.data?.content || res?.data || res?.content || res;
                }
                const query = new URLSearchParams(params).toString();
                const res = await fetch(`${BASE_URL}/users?${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch users');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch users notice:', err);
                return null;
            }
        },

        async toggleUserStatus(id, newStatus) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.toggleUserStatus === 'function') {
                    return await window.superAdminApi.toggleUserStatus(id, newStatus === 'ACTIVE');
                }
                const res = await fetch(`${BASE_URL}/users/${id}/status`, {
                    method: 'PATCH',
                    headers: getHeaders(),
                    body: JSON.stringify({ active: newStatus === 'ACTIVE' })
                });
                if (!res.ok) throw new Error('Failed to update user status');
                return await res.json();
            } catch (e) {
                console.warn('Toggle user status notice:', e);
                return null;
            }
        },

        async fetchDeletedUsers(params = {}) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.getDeletedUsers === 'function') {
                    const res = await window.superAdminApi.getDeletedUsers(params.page || 0, params.size || 20, params.query || '');
                    return res?.data?.content || res?.data || res?.content || res;
                }
                const query = new URLSearchParams(params).toString();
                const res = await fetch(`${BASE_URL}/users/deleted?${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch deleted users');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch deleted users notice:', err);
                return null;
            }
        },

        async deleteUser(id) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.deleteUser === 'function') {
                    return await window.superAdminApi.deleteUser(id);
                }
                const res = await fetch(`${BASE_URL}/users/${id}`, {
                    method: 'DELETE',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error('Failed to delete user');
                return await res.json();
            } catch (e) {
                console.warn('Delete user notice:', e);
                return null;
            }
        },

        async restoreUser(id) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.restoreUser === 'function') {
                    return await window.superAdminApi.restoreUser(id);
                }
                const res = await fetch(`${BASE_URL}/users/${id}/restore`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error(`Failed to restore user (HTTP ${res.status})`);
                return await res.json();
            } catch (e) {
                console.warn('Restore user notice:', e);
                throw e;
            }
        },

        async purgeUser(id) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.purgeUser === 'function') {
                    return await window.superAdminApi.purgeUser(id);
                }
                const res = await fetch(`${BASE_URL}/users/${id}/permanent`, {
                    method: 'DELETE',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error(`Failed to permanently delete user (HTTP ${res.status})`);
                return await res.json();
            } catch (e) {
                console.warn('Purge user notice:', e);
                throw e;
            }
        },

        async restoreCompany(id) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.restoreCompany === 'function') {
                    return await window.superAdminApi.restoreCompany(id);
                }
                const res = await fetch(`${BASE_URL}/companies/${id}/restore`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error(`Failed to restore company (HTTP ${res.status})`);
                return await res.json();
            } catch (e) {
                console.warn('Restore company notice:', e);
                throw e;
            }
        },

        async purgeCompany(id) {
            try {
                if (window.superAdminApi && typeof window.superAdminApi.purgeCompany === 'function') {
                    return await window.superAdminApi.purgeCompany(id);
                }
                const res = await fetch(`${BASE_URL}/companies/${id}/permanent`, {
                    method: 'DELETE',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error(`Failed to permanently purge company (HTTP ${res.status})`);
                return await res.json();
            } catch (e) {
                console.warn('Purge company notice:', e);
                throw e;
            }
        },

        async fetchUserById(id) {
            try {
                let res = await fetch(`${BASE_URL}/users/${id}`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`/api/users/${id}`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error('Failed to fetch user by id');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('Backend fetch user details notice:', err);
                return null;
            }
        },

        async fetchUserApplications(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/applications`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`/api/admin/applications?userId=${userId}&page=0&size=50`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error('Failed to fetch user applications');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch user applications notice:', err);
                return null;
            }
        },

        async fetchUserInterviews(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/interviews`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`/api/admin/interviews?userId=${userId}&page=0&size=50`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error('Failed to fetch user interviews');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch user interviews notice:', err);
                return null;
            }
        },

        async fetchUserSavedJobs(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/saved-jobs`, { headers: getHeaders() });
                if (!res.ok) {
                    res = await fetch(`/api/users/${userId}/saved-jobs`, { headers: getHeaders() });
                }
                if (!res.ok) throw new Error('Failed to fetch saved jobs');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch saved jobs notice:', err);
                return null;
            }
        },

        async fetchUserEducation(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/education`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch education');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch user education notice:', err);
                return null;
            }
        },

        async fetchUserExperience(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/experience`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch experience');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch user experience notice:', err);
                return null;
            }
        },

        async fetchUserDocuments(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/documents`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch documents');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch user documents notice:', err);
                return null;
            }
        },

        async fetchUserActivityLogs(userId) {
            try {
                let res = await fetch(`${BASE_URL}/users/${userId}/activity`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch activity logs');
                const data = await res.json();
                return data.data?.content || data.data || data;
            } catch (err) {
                console.warn('Backend fetch user activity logs notice:', err);
                return null;
            }
        },

        async createUser(userPayload) {
            try {
                const res = await fetch(`${BASE_URL}/users`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify(userPayload)
                });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    throw new Error(errData.message || 'Failed to create user account');
                }
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.error('Backend create user error:', err);
                throw err;
            }
        }
    };
})();
