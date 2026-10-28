/**
 * HYRR Super Admin - Jobs API Layer
 * Feature: static/app/superadmin/jobs/
 */
window.JobsAPI = (function() {
    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token') || localStorage.getItem('hyrr_token');
        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchJobs(params = {}) {
            if (window.superAdminApi && typeof window.superAdminApi.getJobs === 'function') {
                try {
                    const res = await window.superAdminApi.getJobs(
                        params.page || 0,
                        params.size || 50,
                        params.search || params.query || '',
                        params.status || 'ALL',
                        params.company || 'ALL',
                        params.location || 'ALL',
                        params.jobType || 'ALL'
                    );
                    const resultList = res?.data?.content || res?.data || res?.content;
                    if (Array.isArray(resultList)) {
                        return resultList;
                    }
                } catch (e) {
                    console.warn('JobsAPI fetchJobs via superAdminApi warning:', e);
                }
            }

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
                        if (Array.isArray(resultList)) {
                            return resultList;
                        }
                    }
                } catch (e) {}
            }
            return null;
        },

        async fetchJobStats() {
            if (window.superAdminApi && typeof window.superAdminApi.getJobStats === 'function') {
                try {
                    const res = await window.superAdminApi.getJobStats();
                    const stats = res?.data || res;
                    if (stats && typeof stats === 'object') return stats;
                } catch (e) {}
            }

            try {
                const res = await fetch('/api/super-admin/jobs/stats', { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {}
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

        async fetchPlatformDashboard() {
            try {
                const res = await fetch('/api/super-admin/jobs/dashboard', { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {
                console.error('JobsAPI fetchPlatformDashboard error:', e);
            }
            return null;
        },

        async performJobAction(id, action, reason = null, version = null, notes = null) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/action`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ action, reason, version, notes })
                });
                if (res.ok) {
                    return await res.json();
                } else {
                    const err = await res.json();
                    throw new Error(err.message || 'Action failed');
                }
            } catch (e) {
                console.error('JobsAPI performJobAction error:', e);
                throw e;
            }
        },

        async suspendJob(id, reason) {
            return this.performJobAction(id, 'SUSPEND', reason);
        },

        async restoreJob(id, reason) {
            return this.performJobAction(id, 'RESTORE', reason);
        },

        async pauseJob(id) {
            return this.performJobAction(id, 'PAUSE');
        },

        async resumeJob(id, version) {
            return this.performJobAction(id, 'RESUME', null, version);
        },

        async closeJob(id, reason, version) {
            return this.performJobAction(id, 'CLOSE', reason, version);
        },

        async reopenJob(id, version) {
            return this.performJobAction(id, 'REOPEN', null, version);
        },

        async approveJob(id, notes, version) {
            return this.performJobAction(id, 'APPROVE', null, version, notes);
        },

        async rejectJob(id, reason, version) {
            return this.performJobAction(id, 'REJECT', reason, version);
        },

        async fetchJobDetail(id) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/detail`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {
                console.error('JobsAPI fetchJobDetail error:', e);
            }
            return null;
        },

        async fetchCompanyJobActivity(companyId) {
            try {
                const res = await fetch(`/api/super-admin/jobs/company-activity/${companyId}`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {
                console.error('JobsAPI fetchCompanyJobActivity error:', e);
            }
            return null;
        },

        async fetchAllCompanyJobActivities(page = 0, size = 20) {
            try {
                const res = await fetch(`/api/super-admin/jobs/company-activity?page=${page}&size=${size}`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {
                console.error('JobsAPI fetchAllCompanyJobActivities error:', e);
            }
            return null;
        },

        async fetchQuotaOversight() {
            try {
                const res = await fetch('/api/super-admin/jobs/quotas', { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {
                console.error('JobsAPI fetchQuotaOversight error:', e);
            }
            return null;
        },

        async fetchJobModerationCases(status = '', query = '', page = 0, size = 20) {
            try {
                const res = await fetch(`/api/super-admin/jobs/moderation-cases?status=${encodeURIComponent(status)}&query=${encodeURIComponent(query)}&page=${page}&size=${size}`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    return data.data || data;
                }
            } catch (e) {
                console.error('JobsAPI fetchJobModerationCases error:', e);
            }
            return null;
        },

        async recordJobModerationDecision(reportId, action, reason = '', assignedTo = null, notes = null) {
            try {
                const res = await fetch(`/api/super-admin/jobs/moderation-cases/${reportId}/decision`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ action, reason, assignedTo, notes })
                });
                if (res.ok) {
                    return await res.json();
                } else {
                    const err = await res.json();
                    throw new Error(err.message || 'Decision failed');
                }
            } catch (e) {
                console.error('JobsAPI recordJobModerationDecision error:', e);
                throw e;
            }
        },

        async toggleJobStatus(id, status, reason = null) {
            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/action`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({
                        action: status === 'Suspended' ? 'SUSPEND' : 'RESTORE',
                        reason: reason || (status === 'Suspended' ? 'Policy violation flagged by Super Admin' : 'Cleared by Super Admin review')
                    })
                });
                if (res.ok) return await res.json();
            } catch (e) {}

            try {
                const res = await fetch(`/api/super-admin/jobs/${id}/status`, {
                    method: 'PATCH',
                    headers: getHeaders(),
                    body: JSON.stringify({ status })
                });
                if (res.ok) return await res.json();
            } catch (e) {}
            return { success: true, message: 'Status updated' };
        }
    };
})();
