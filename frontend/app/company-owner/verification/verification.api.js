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
    async respondToCorrection(companyId, correctionId, responseText) {
        return request(`/corrections/${encodeURIComponent(correctionId)}/respond?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: { response: responseText }
        });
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
    async saveStage(companyId, stageKey, dataMap, version = null) {
        const path = `/workflow/stages/${encodeURIComponent(stageKey)}/save?companyId=${encodeURIComponent(companyId)}`;
        const body = { stageKey, dataMap };
        if (version != null) body.version = version;
        return apiClient.request(`/api/company-verification${path}`, { method: 'PUT', body });
    },
    async getStageDraft(companyId, stageKey) {
        const path = `/workflow/stages/${encodeURIComponent(stageKey)}?companyId=${encodeURIComponent(companyId)}`;
        return apiClient.request(`/api/company-verification${path}`, { method: 'GET' });
    },
    async submitStage(companyId, stageKey, dataMap, declarationAccepted, submissionNotes = null) {
        const path = `/stages/${encodeURIComponent(stageKey)}/submit?companyId=${encodeURIComponent(companyId)}`;
        const body = { stageKey, declarationAccepted, stageData: dataMap };
        if (submissionNotes) body.submissionNotes = submissionNotes;
        return request(path, { method: 'POST', body });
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
    },
    async previewDocument(documentId) {
        const token = apiClientToken();
        const response = await fetch(`/api/company-verification/documents/${encodeURIComponent(documentId)}/preview`, {
            headers: token ? { Authorization: `Bearer ${token}` } : {}
        });
        if (!response.ok) {
            const payload = await response.json().catch(() => null);
            throw Object.assign(new Error(payload?.message || `Preview failed (${response.status})`), { status: response.status });
        }
        const blob = await response.blob();
        return {
            url: URL.createObjectURL(blob),
            mimeType: response.headers.get('content-type') || blob.type || 'application/pdf'
        };
    },
    async archiveDocument(documentId) {
        const token = apiClientToken();
        const response = await fetch(`/api/company-verification/documents/${encodeURIComponent(documentId)}`, {
            method: 'DELETE',
            headers: token ? { Authorization: `Bearer ${token}`, Accept: 'application/json' } : { Accept: 'application/json' }
        });
        const payload = await response.json().catch(() => null);
        if (!response.ok) throw Object.assign(new Error(payload?.message || `Archival failed (${response.status})`), { status: response.status });
        return payload?.data ?? payload;
    },
    async restoreDocument(documentId) {
        const token = apiClientToken();
        const response = await fetch(`/api/company-verification/documents/${encodeURIComponent(documentId)}/restore`, {
            method: 'POST',
            headers: token ? { Authorization: `Bearer ${token}`, Accept: 'application/json' } : { Accept: 'application/json' }
        });
        const payload = await response.json().catch(() => null);
        if (!response.ok) throw Object.assign(new Error(payload?.message || `Restore failed (${response.status})`), { status: response.status });
        return payload?.data ?? payload;
    },
    async replaceDocument(documentId, file) {
        const token = apiClientToken();
        const form = new FormData();
        form.append('file', file);
        const response = await fetch(`/api/company-verification/documents/${encodeURIComponent(documentId)}/replace`, {
            method: 'POST',
            headers: token ? { Authorization: `Bearer ${token}`, Accept: 'application/json' } : { Accept: 'application/json' },
            body: form
        });
        const payload = await response.json().catch(() => null);
        if (!response.ok) throw Object.assign(new Error(payload?.message || `Replacement failed (${response.status})`), { status: response.status });
        return payload?.data ?? payload;
    },
    async getCommunicationOverview(companyId) {
        return request(`/communications/overview?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getConversations(companyId, params = {}) {
        const query = new URLSearchParams({ companyId, ...params }).toString();
        return request(`/communications/conversations?${query}`, { method: 'GET' });
    },
    async getConversation(companyId, conversationId) {
        return request(`/communications/conversations/${encodeURIComponent(conversationId)}?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async createConversation(companyId, data) {
        return request(`/communications/conversations?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: data
        });
    },
    async getConversationMessages(companyId, conversationId, page = 0, size = 50) {
        return request(`/communications/conversations/${encodeURIComponent(conversationId)}/messages?companyId=${encodeURIComponent(companyId)}&page=${page}&size=${size}`, { method: 'GET' });
    },
    async sendMessage(companyId, conversationId, data) {
        return request(`/communications/conversations/${encodeURIComponent(conversationId)}/messages?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: data
        });
    },
    async markConversationRead(companyId, conversationId) {
        return request(`/communications/conversations/${encodeURIComponent(conversationId)}/read?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST'
        });
    },
    async getUnreadCount(companyId) {
        return request(`/communications/unread-count?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async checkDuplicates(payload) {
        return request('/check-duplicates', {
            method: 'POST',
            body: payload
        });
    },
    async getEffectivePermissions(companyId = null) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        return request(`/permissions/effective${query}`, { method: 'GET' });
    },
    async getPermissionMatrix() {
        return request('/permissions/matrix', { method: 'GET' });
    },
    async getAuditTimeline(companyId = null, category = null, page = 0, size = 20) {
        const params = new URLSearchParams();
        if (companyId) params.set('companyId', companyId);
        if (category) params.set('category', category);
        params.set('page', page);
        params.set('size', size);
        return request(`/timeline?${params.toString()}`, { method: 'GET' });
    },
    async getDocumentEvidenceHistory(caseId, documentId) {
        return request(`/cases/${encodeURIComponent(caseId)}/evidence-history?documentId=${encodeURIComponent(documentId)}`, { method: 'GET' });
    },
    async getSyncStatus(caseId) {
        return request(`/cases/${encodeURIComponent(caseId)}/sync-status`, { method: 'GET' });
    },
    async reconcileStatus(companyId) {
        return request(`/sync/reconcile?companyId=${encodeURIComponent(companyId)}`, { method: 'POST' });
    },
    async getBackgroundJobs(companyId) {
        return request(`/jobs?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },
    async getVerificationAnalytics(companyId = null, startDate = null, endDate = null) {
        const params = new URLSearchParams();
        if (companyId) params.set('companyId', companyId);
        if (startDate) params.set('startDate', startDate);
        if (endDate) params.set('endDate', endDate);
        return request(`/reports/analytics?${params.toString()}`, { method: 'GET' });
    },
    exportVerificationCasesUrl(companyId = null, startDate = null, endDate = null) {
        const params = new URLSearchParams();
        if (companyId) params.set('companyId', companyId);
        if (startDate) params.set('startDate', startDate);
        if (endDate) params.set('endDate', endDate);
        return `${BASE}/reports/export/cases?${params.toString()}`;
    }
};

function apiClientToken() {
    try {
        return localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token') || null;
    } catch {
        return null;
    }
}
