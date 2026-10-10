import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getProfile() {
        return await apiClient.request('/api/profile', { method: 'GET' });
    },
    async updateProfile(profileData) {
        return await apiClient.request('/api/profile/header-intro', {
            method: 'PUT',
            body: profileData
        });
    },
    async updateHeaderIntro(data) {
        return await apiClient.request('/api/profile/header-intro', { method: 'PUT', body: data });
    },
    async updateAbout(data) {
        return await apiClient.request('/api/profile/about', { method: 'PUT', body: data });
    },
    async updateContactInfo(data) {
        return await apiClient.request('/api/profile/contact-info', { method: 'PUT', body: data });
    },
    async updatePreferences(data) {
        return await apiClient.request('/api/profile/preferences', { method: 'PUT', body: data });
    },
    async updateCustomUrl(data) {
        return await apiClient.request('/api/profile/custom-url', { method: 'PUT', body: data });
    },
    async updateCauses(causesList) {
        return await apiClient.request('/api/profile/causes', { method: 'PUT', body: { causes: causesList } });
    },
    // Experiences
    async saveExperience(data) {
        return await apiClient.request('/api/profile/experiences', { method: 'POST', body: data });
    },
    async deleteExperience(id) {
        return await apiClient.request(`/api/profile/experiences/${id}`, { method: 'DELETE' });
    },
    // Educations
    async saveEducation(data) {
        return await apiClient.request('/api/profile/educations', { method: 'POST', body: data });
    },
    async deleteEducation(id) {
        return await apiClient.request(`/api/profile/educations/${id}`, { method: 'DELETE' });
    },
    // Certifications
    async saveCertification(data) {
        return await apiClient.request('/api/profile/certifications', { method: 'POST', body: data });
    },
    async deleteCertification(id) {
        return await apiClient.request(`/api/profile/certifications/${id}`, { method: 'DELETE' });
    },
    // Projects
    async saveProject(data) {
        return await apiClient.request('/api/profile/projects', { method: 'POST', body: data });
    },
    async deleteProject(id) {
        return await apiClient.request(`/api/profile/projects/${id}`, { method: 'DELETE' });
    },
    // Skills
    async saveSkill(data) {
        return await apiClient.request('/api/profile/skills', { method: 'POST', body: data });
    },
    async deleteSkill(id) {
        return await apiClient.request(`/api/profile/skills/${id}`, { method: 'DELETE' });
    },
    // Volunteers
    async saveVolunteer(data) {
        return await apiClient.request('/api/profile/volunteers', { method: 'POST', body: data });
    },
    async deleteVolunteer(id) {
        return await apiClient.request(`/api/profile/volunteers/${id}`, { method: 'DELETE' });
    },
    // Honors
    async saveHonor(data) {
        return await apiClient.request('/api/profile/honors', { method: 'POST', body: data });
    },
    async deleteHonor(id) {
        return await apiClient.request(`/api/profile/honors/${id}`, { method: 'DELETE' });
    },
    // Publications
    async savePublication(data) {
        return await apiClient.request('/api/profile/publications', { method: 'POST', body: data });
    },
    async deletePublication(id) {
        return await apiClient.request(`/api/profile/publications/${id}`, { method: 'DELETE' });
    },
    // Patents
    async savePatent(data) {
        return await apiClient.request('/api/profile/patents', { method: 'POST', body: data });
    },
    async deletePatent(id) {
        return await apiClient.request(`/api/profile/patents/${id}`, { method: 'DELETE' });
    },
    // Test Scores
    async saveTestScore(data) {
        return await apiClient.request('/api/profile/test-scores', { method: 'POST', body: data });
    },
    async deleteTestScore(id) {
        return await apiClient.request(`/api/profile/test-scores/${id}`, { method: 'DELETE' });
    },
    // Courses
    async saveCourse(data) {
        return await apiClient.request('/api/profile/courses', { method: 'POST', body: data });
    },
    async deleteCourse(id) {
        return await apiClient.request(`/api/profile/courses/${id}`, { method: 'DELETE' });
    },
    // Organizations
    async saveOrganization(data) {
        return await apiClient.request('/api/profile/organizations', { method: 'POST', body: data });
    },
    async deleteOrganization(id) {
        return await apiClient.request(`/api/profile/organizations/${id}`, { method: 'DELETE' });
    },
    // Career Breaks
    async saveCareerBreak(data) {
        return await apiClient.request('/api/profile/career-breaks', { method: 'POST', body: data });
    },
    async deleteCareerBreak(id) {
        return await apiClient.request(`/api/profile/career-breaks/${id}`, { method: 'DELETE' });
    },
    // Photos
    async updateProfilePhoto(photoUrl) {
        return await apiClient.request('/api/profile/photo', { method: 'PUT', body: { photoUrl } });
    },
    async deleteProfilePhoto() {
        return await apiClient.request('/api/profile/photo', { method: 'DELETE' });
    },
    async updateCoverPhoto(coverPhotoUrl) {
        return await apiClient.request('/api/profile/cover-photo', { method: 'PUT', body: { coverPhotoUrl } });
    },
    async deleteCoverPhoto() {
        return await apiClient.request('/api/profile/cover-photo', { method: 'DELETE' });
    }
};
