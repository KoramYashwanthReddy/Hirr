import { apiClient } from '../../../js/core/api-client.js';

const BASE = '/api/v1/company-verification';

async function request(path, options = {}) {
    return apiClient.request(`${BASE}${path}`, options);
}

export const verificationApi = {
    async getMemberships() {
        return apiClient.request('/api/company/my-memberships', { method: 'GET' });
    },
    async getAccessPolicy(companyId) {
        return request(`/access-policy?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getWorkflow(companyId) {
        return apiClient.request(`/api/company-verification/workflow?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getOverview(companyId) {
        return request(`/overview?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getCompanyInfo(companyId) {
        return request(`/company-info?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async updateCompanyInfo(companyId, body) {
        return request(`/company-info?companyId=${encodeURIComponent(companyId)}`, { method: 'PUT', body });
    },
    async getCorrections(companyId) {
        return request(`/corrections?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getEvidence(companyId) {
        return request(`/evidence?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getHistory(companyId) {
        return request(`/history?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async startStage(companyId, stageKey) {
        const path = `/workflow/stages/${encodeURIComponent(stageKey)}/start?companyId=${encodeURIComponent(companyId)}`;
        return apiClient.request(`/api/company-verification${path}`, { method: 'POST' });
    },
    async saveStage(companyId, stageKey, dataMap) {
        const path = `/workflow/stages/${encodeURIComponent(stageKey)}/save?companyId=${encodeURIComponent(companyId)}`;
        return apiClient.request(`/api/company-verification${path}`, { method: 'PUT', body: { stageKey, dataMap } });
    },
    async submitStage(companyId, stageKey, dataMap, declarationAccepted) {
        const path = `/stages/${encodeURIComponent(stageKey)}/submit?companyId=${encodeURIComponent(companyId)}`;
        return request(path, { method: 'POST', body: { stageKey, declarationAccepted, stageData: dataMap } });
    },
    async uploadDocument(caseId, documentType, file, stageKey = null) {
        const token = apiClientToken();
        const form = new FormData();
        form.append('caseId', caseId);
        form.append('documentType', documentType);
        form.append('file', file);
        if (stageKey) form.append('stageKey', stageKey);
        const response = await fetch('/api/company-verification/documents', {
            method: 'POST',
            headers: token ? { Authorization: `Bearer ${token}`, Accept: 'application/json' } : { Accept: 'application/json' },
            body: form
        });
        const payload = await response.json().catch(() => null);
        if (!response.ok) throw Object.assign(new Error(payload?.message || `Upload failed (${response.status})`), { status: response.status, data: payload });
        return payload?.data ?? payload;
    },
    async downloadDocument(documentId, fileName) {
        const token = apiClientToken();
        const response = await fetch(`/api/company-verification/documents/${encodeURIComponent(documentId)}/download`, {
            headers: token ? { Authorization: `Bearer ${token}` } : {}
        });
        if (!response.ok) {
            const payload = await response.json().catch(() => null);
            throw Object.assign(new Error(payload?.message || `Download failed (${response.status})`), { status: response.status });
        }
        const blobUrl = URL.createObjectURL(await response.blob());
        const link = document.createElement('a');
        link.href = blobUrl;
        link.download = fileName || 'verification-evidence';
        document.body.append(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(blobUrl);
    },
    async getDocumentMetadata(documentId) {
        return apiClient.request(`/api/company-verification/documents/${encodeURIComponent(documentId)}`, { method: 'GET' });
    },
    async getDocumentVersions(caseId, documentType) {
        return apiClient.request(`/api/company-verification/cases/${encodeURIComponent(caseId)}/documents/${encodeURIComponent(documentType)}/versions`, { method: 'GET' });
    }
};

function apiClientToken() {
    try {
        return localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token') || null;
    } catch {
        return null;
    }
}
