import { apiClient } from '/js/core/api-client.js';

export const recruitmentDocumentsApi = {

    async getApplicationDocuments(applicationId, companyId = null) {
        let url = `/api/recruitment/documents/applications/${applicationId}`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res?.data || (Array.isArray(res) ? res : []);
    },

    async getDocumentMetadata(documentId, companyId = null) {
        let url = `/api/recruitment/documents/${documentId}`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res?.data || res;
    },

    async downloadDocument(documentId, companyId = null) {
        let url = `/api/recruitment/documents/${documentId}/download`;
        if (companyId) url += `?companyId=${companyId}`;
        window.open(url, '_blank');
    },

    async previewDocument(documentId, companyId = null) {
        let url = `/api/recruitment/documents/${documentId}/preview`;
        if (companyId) url += `?companyId=${companyId}`;
        window.open(url, '_blank');
    },

    async verifyDocument(documentId, companyId = null, notes = '') {
        let url = `/api/recruitment/documents/${documentId}/verify`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, {
            method: 'POST',
            body: { notes }
        });
        return res?.data || res;
    },

    async rejectDocument(documentId, companyId = null, reason = '') {
        let url = `/api/recruitment/documents/${documentId}/reject`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, {
            method: 'POST',
            body: { reason }
        });
        return res?.data || res;
    },

    async deactivateDocument(documentId, companyId = null) {
        let url = `/api/recruitment/documents/${documentId}`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, { method: 'DELETE' });
        return res?.data || res;
    },

    // Candidate Application Document APIs
    async uploadCandidateApplicationDocument(applicationId, file, category = 'APPLICATION_ATTACHMENT', notes = '') {
        const formData = new FormData();
        formData.append('file', file);
        if (category) formData.append('category', category);
        if (notes) formData.append('notes', notes);

        const res = await apiClient.request(`/api/v1/candidates/applications/${applicationId}/documents`, {
            method: 'POST',
            body: formData
        });
        return res?.data || res;
    },

    async attachCandidateDocument(applicationId, userDocumentId, category = 'RESUME') {
        const res = await apiClient.request(`/api/v1/candidates/applications/${applicationId}/documents/attach?userDocumentId=${userDocumentId}&category=${category}`, {
            method: 'POST'
        });
        return res?.data || res;
    },

    async getMyApplicationDocuments(applicationId) {
        const res = await apiClient.request(`/api/v1/candidates/applications/${applicationId}/documents`);
        return res?.data || (Array.isArray(res) ? res : []);
    }
};

