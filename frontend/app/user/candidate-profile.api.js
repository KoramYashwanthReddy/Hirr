/**
 * Candidate Profile & Recruitment Records API Client
 * Canonical frontend integration client for Module 12 (/api/v1/candidates/*).
 *
 * File: src/main/resources/static/app/user/candidate-profile.api.js
 */
import { apiClient } from '/js/core/api-client.js';

export const candidateProfileApi = {
    /**
     * Retrieve the authenticated candidate's canonical profile.
     */
    async getMyProfile() {
        const res = await apiClient.request('/api/v1/candidates/me/profile');
        return res?.data || res;
    },

    /**
     * Initialize profile defaults for a newly registered candidate.
     */
    async initializeProfile() {
        const res = await apiClient.request('/api/v1/candidates/me/profile/initialize', {
            method: 'POST'
        });
        return res?.data || res;
    },

    /**
     * Update permitted candidate profile fields.
     */
    async updateProfile(profileData) {
        const res = await apiClient.request('/api/v1/candidates/me/profile', {
            method: 'PUT',
            body: profileData
        });
        return res?.data || res;
    },

    /**
     * Retrieve deterministic profile completeness metrics.
     */
    async getCompleteness() {
        const res = await apiClient.request('/api/v1/candidates/me/completeness');
        return res?.data || res;
    },

    /**
     * Update candidate profile visibility mode (PUBLIC, AUTHENTICATED, PRIVATE).
     */
    async updateVisibility(visibilityMode) {
        const res = await apiClient.request('/api/v1/candidates/me/visibility', {
            method: 'PUT',
            body: { visibilityMode }
        });
        return res?.data || res;
    },

    /**
     * Retrieve candidate privacy settings.
     */
    async getPrivacySettings() {
        const res = await apiClient.request('/api/v1/candidates/me/privacy');
        return res?.data || res;
    },

    /**
     * Update candidate privacy settings.
     */
    async updatePrivacySettings(settings) {
        const res = await apiClient.request('/api/v1/candidates/me/privacy', {
            method: 'PUT',
            body: settings
        });
        return res?.data || res;
    },

    /**
     * Candidate recruitment records: applications and non-confidential milestone stages (REC-008).
     */
    async getMyApplications() {
        const res = await apiClient.request('/api/v1/candidates/me/applications');
        return res?.data || res;
    },

    /**
     * Candidate recruitment records: detailed sanitized application status.
     */
    async getMyApplicationById(applicationId) {
        const res = await apiClient.request(`/api/v1/candidates/me/applications/${applicationId}`);
        return res?.data || res;
    },

    // --- Skills Management ---
    async getSkills() {
        const res = await apiClient.request('/api/v1/candidates/me/skills');
        return res?.data || res;
    },
    async addSkill(skillDto) {
        const res = await apiClient.request('/api/v1/candidates/me/skills', {
            method: 'POST',
            body: skillDto
        });
        return res?.data || res;
    },
    async updateSkill(id, skillDto) {
        const res = await apiClient.request(`/api/v1/candidates/me/skills/${id}`, {
            method: 'PUT',
            body: skillDto
        });
        return res?.data || res;
    },
    async deleteSkill(id) {
        const res = await apiClient.request(`/api/v1/candidates/me/skills/${id}`, {
            method: 'DELETE'
        });
        return res?.data || res;
    },

    // --- Employment History Management ---
    async getEmployment() {
        const res = await apiClient.request('/api/v1/candidates/me/employment');
        return res?.data || res;
    },
    async addEmployment(employmentDto) {
        const res = await apiClient.request('/api/v1/candidates/me/employment', {
            method: 'POST',
            body: employmentDto
        });
        return res?.data || res;
    },
    async updateEmployment(id, employmentDto) {
        const res = await apiClient.request(`/api/v1/candidates/me/employment/${id}`, {
            method: 'PUT',
            body: employmentDto
        });
        return res?.data || res;
    },
    async deleteEmployment(id) {
        const res = await apiClient.request(`/api/v1/candidates/me/employment/${id}`, {
            method: 'DELETE'
        });
        return res?.data || res;
    },

    // --- Education Management ---
    async getEducation() {
        const res = await apiClient.request('/api/v1/candidates/me/education');
        return res?.data || res;
    },
    async addEducation(educationDto) {
        const res = await apiClient.request('/api/v1/candidates/me/education', {
            method: 'POST',
            body: educationDto
        });
        return res?.data || res;
    },
    async updateEducation(id, educationDto) {
        const res = await apiClient.request(`/api/v1/candidates/me/education/${id}`, {
            method: 'PUT',
            body: educationDto
        });
        return res?.data || res;
    },
    async deleteEducation(id) {
        const res = await apiClient.request(`/api/v1/candidates/me/education/${id}`, {
            method: 'DELETE'
        });
        return res?.data || res;
    },

    // --- Certifications Management ---
    async getCertifications() {
        const res = await apiClient.request('/api/v1/candidates/me/certifications');
        return res?.data || res;
    },
    async addCertification(certDto) {
        const res = await apiClient.request('/api/v1/candidates/me/certifications', {
            method: 'POST',
            body: certDto
        });
        return res?.data || res;
    },
    async updateCertification(id, certDto) {
        const res = await apiClient.request(`/api/v1/candidates/me/certifications/${id}`, {
            method: 'PUT',
            body: certDto
        });
        return res?.data || res;
    },
    async deleteCertification(id) {
        const res = await apiClient.request(`/api/v1/candidates/me/certifications/${id}`, {
            method: 'DELETE'
        });
        return res?.data || res;
    }
};

