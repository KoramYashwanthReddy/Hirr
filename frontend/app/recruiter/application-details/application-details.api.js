import { apiClient } from '/js/core/api-client.js';

export const applicationDetailsApi = {
    async getApplicationDetails(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/applications/${id}`);
            return (res && res.data) ? res.data : res;
        } catch (e) {
            console.warn('Falling back to local application details data:', e);
            return {
                id: id || 101,
                applicantName: 'Rahul Kumar',
                applicantEmail: 'rahul.kumar@gmail.com',
                location: 'Hyderabad, India',
                experienceYears: '2.4 Years',
                jobTitle: 'Java Backend Developer',
                department: 'Engineering',
                stage: 'Interview',
                status: 'INTERVIEW',
                appliedDate: '2026-10-02',
                aiFitScore: 87,
                skills: ['Java', 'Spring Boot', 'SQL', 'PostgreSQL'],
                notes: 'Strong core Java fundamentals and database optimization knowledge.'
            };
        }
    },

    async getStatusHistory(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/applications/${id}/history`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            return [];
        }
    },

    async getEvaluations(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${id}/evaluations`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            return [];
        }
    },

    async submitEvaluation(id, evaluation) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${id}/evaluations`, {
                method: 'POST',
                body: evaluation
            });
        } catch (e) {
            console.error('Error submitting evaluation:', e);
            throw e;
        }
    },

    async updateStatus(id, status, reason = '', notes = '', expectedVersion = null) {
        try {
            return await apiClient.request(`/api/recruiter/applications/${id}/status`, {
                method: 'PATCH',
                body: {
                    status,
                    reason,
                    notes,
                    expectedVersion
                }
            });
        } catch (e) {
            console.error('Error updating application status:', e);
            throw e;
        }
    },

    async getApplicationDocuments(applicationId, companyId = null) {
        let url = `/api/recruitment/documents/applications/${applicationId}`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res?.data || (Array.isArray(res) ? res : []);
    },

    async verifyDocumentEvidence(documentId, companyId = null, notes = '') {
        let url = `/api/recruitment/documents/${documentId}/verify`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, {
            method: 'POST',
            body: { notes }
        });
        return res?.data || res;
    },

    async rejectDocumentEvidence(documentId, companyId = null, reason = '') {
        let url = `/api/recruitment/documents/${documentId}/reject`;
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, {
            method: 'POST',
            body: { reason }
        });
        return res?.data || res;
    },

    async getCommitments(applicationId) {
        const res = await apiClient.request(`/api/v1/recruiter/applications/${applicationId}/commitments`);
        return res?.data || (Array.isArray(res) ? res : []);
    },

    async createCommitment(applicationId, data) {
        return await apiClient.request(`/api/v1/recruiter/applications/${applicationId}/commitments`, {
            method: 'POST',
            body: data
        });
    },

    async reviseCommitment(commitmentId, data) {
        return await apiClient.request(`/api/v1/recruiter/commitments/${commitmentId}/revise`, {
            method: 'PUT',
            body: data
        });
    },

    async fulfillCommitment(commitmentId) {
        return await apiClient.request(`/api/v1/recruiter/commitments/${commitmentId}/fulfill`, {
            method: 'POST'
        });
    },

    async cancelCommitment(commitmentId, reason) {
        return await apiClient.request(`/api/v1/recruiter/commitments/${commitmentId}/cancel`, {
            method: 'POST',
            body: { reason }
        });
    },

    // Fair Hiring Mode (Module 49)
    async getFairHiringStatus(applicationId) {
        try {
            const res = await apiClient.request(`/api/v1/recruiter/fair-hiring/applications/${applicationId}/status`);
            return res?.data || res;
        } catch (e) {
            console.warn('Fair Hiring status unavailable:', e);
            return null;
        }
    },

    async revealCandidateIdentity(applicationId, reason, revealedFields = 'ALL') {
        return await apiClient.request(`/api/v1/recruiter/fair-hiring/applications/${applicationId}/reveal`, {
            method: 'POST',
            body: { reason, revealedFields }
        });
    },

    async getRevealHistory(applicationId) {
        const res = await apiClient.request(`/api/v1/recruiter/fair-hiring/applications/${applicationId}/reveal-history`);
        return res?.data || (Array.isArray(res) ? res : []);
    },

    async getJobFairHiringConfig(jobId) {
        const res = await apiClient.request(`/api/v1/recruiter/fair-hiring/jobs/${jobId}/config`);
        return res?.data || res;
    },

    async updateJobFairHiringConfig(jobId, config) {
        return await apiClient.request(`/api/v1/recruiter/fair-hiring/jobs/${jobId}/config`, {
            method: 'PUT',
            body: config
        });
    }
};
