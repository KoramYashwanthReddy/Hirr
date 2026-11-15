/**
 * Module 50: Trusted Job Search Governance & Continuous Improvement Dashboard.
 * Powers administrative post-launch operational metrics, active alerts,
 * defect lifecycle remediation, and continuous improvement approvals.
 */

(function (window, document) {
    'use strict';

    function getBaseUrl() {
        if (window.HIRR_CONFIG && window.HIRR_CONFIG.API_BASE_URL) {
            return window.HIRR_CONFIG.API_BASE_URL;
        }
        const meta = document.querySelector('meta[name="hyrr-api-base-url"]');
        if (meta && meta.content) {
            return meta.content.replace(/\/+$/, '');
        }
        return '';
    }

    function getAuthHeaders() {
        const token = localStorage.getItem('token') || localStorage.getItem('jwt');
        const headers = { 'Content-Type': 'application/json' };
        if (token) headers['Authorization'] = `Bearer ${token}`;
        return headers;
    }

    const JobSearchGovernance = {
        async fetchMetricsSummary(windowParam = 'LAST_24_HOURS') {
            const res = await fetch(`${getBaseUrl()}/api/v1/jobs/metrics/summary?window=${encodeURIComponent(windowParam)}`, {
                headers: getAuthHeaders()
            });
            if (!res.ok) throw new Error('Failed to load metrics summary');
            const data = await res.json();
            return data.data;
        },

        async fetchActiveSignals() {
            const res = await fetch(`${getBaseUrl()}/api/v1/jobs/metrics/signals`, {
                headers: getAuthHeaders()
            });
            if (!res.ok) throw new Error('Failed to load improvement signals');
            const data = await res.json();
            return data.data;
        },

        async createDefect(payload) {
            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/defects`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            const data = await res.json();
            if (!res.ok || !data.success) throw new Error(data.message || 'Failed to record defect');
            return data.data;
        },

        async fetchDefects(status = null, severity = null, page = 0, size = 20) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (status) params.set('status', status);
            if (severity) params.set('severity', severity);

            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/defects?${params.toString()}`, {
                headers: getAuthHeaders()
            });
            if (!res.ok) throw new Error('Failed to load defects');
            const data = await res.json();
            return data.data;
        },

        async updateDefectStatus(defectRef, targetStatus, resolutionDetails, verificationNotes) {
            const payload = {
                targetStatus: targetStatus,
                resolutionDetails: resolutionDetails || null,
                verificationNotes: verificationNotes || null
            };

            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/defects/${encodeURIComponent(defectRef)}/status`, {
                method: 'PATCH',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            const data = await res.json();
            if (!res.ok || !data.success) throw new Error(data.message || 'Failed to update defect status');
            return data.data;
        },

        async submitProposal(payload) {
            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/proposals`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            const data = await res.json();
            if (!res.ok || !data.success) throw new Error(data.message || 'Failed to submit proposal');
            return data.data;
        },

        async fetchProposals(status = null, page = 0, size = 20) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (status) params.set('status', status);

            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/proposals?${params.toString()}`, {
                headers: getAuthHeaders()
            });
            if (!res.ok) throw new Error('Failed to load proposals');
            const data = await res.json();
            return data.data;
        },

        async reviewProposal(proposalRef, targetStatus, decisionRationale) {
            const payload = {
                targetStatus: targetStatus,
                decisionRationale: decisionRationale
            };

            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/proposals/${encodeURIComponent(proposalRef)}/review`, {
                method: 'PATCH',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            const data = await res.json();
            if (!res.ok || !data.success) throw new Error(data.message || 'Failed to review proposal');
            return data.data;
        },

        async updateProposalProgress(proposalRef, targetStatus, implementationReference, validationOutcome) {
            const payload = {
                targetStatus: targetStatus,
                implementationReference: implementationReference || null,
                validationOutcome: validationOutcome || null
            };

            const res = await fetch(`${getBaseUrl()}/api/v1/admin/jobs/proposals/${encodeURIComponent(proposalRef)}/progress`, {
                method: 'PATCH',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            const data = await res.json();
            if (!res.ok || !data.success) throw new Error(data.message || 'Failed to update proposal progress');
            return data.data;
        }
    };

    window.JobSearchGovernance = JobSearchGovernance;
})(window, document);

