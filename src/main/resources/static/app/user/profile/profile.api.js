import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const profileApi = {
    async getProfile() {
        return await apiClient.request('/api/profile', { method: 'GET' });
    },
    async getProfileCompletion() {
        return await apiClient.request('/api/profile/completion', { method: 'GET' });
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
    async getJobPreferences() {
        return await apiClient.request('/api/profile/preferences', { method: 'GET' });
    },
    async updateJobPreferences(data) {
        return await apiClient.request('/api/profile/preferences/jobs', { method: 'PUT', body: data });
    },
    async updateCareerPreferences(data) {
        return await apiClient.request('/api/profile/preferences/career', { method: 'PUT', body: data });
    },
    async updateCompensationPreferences(data) {
        return await apiClient.request('/api/profile/preferences/compensation', { method: 'PUT', body: data });
    },
    async updateAvailabilityPreferences(data) {
        return await apiClient.request('/api/profile/preferences/availability', { method: 'PUT', body: data });
    },
    async updateRecruiterContactPreferences(data) {
        return await apiClient.request('/api/profile/preferences/contact', { method: 'PUT', body: data });
    },
    async getCareerGoals() {
        return await apiClient.request('/api/profile/preferences/goals', { method: 'GET' });
    },
    async updateCareerGoals(goals) {
        return await apiClient.request('/api/profile/preferences/goals', { method: 'PUT', body: goals });
    },
    async updateCustomUrl(data) {
        return await apiClient.request('/api/profile/custom-url', { method: 'PUT', body: data });
    },
    async updateCauses(causesList) {
        return await apiClient.request('/api/profile/causes', { method: 'PUT', body: { causes: causesList } });
    },
    // Experiences
    async getExperiences() {
        return await apiClient.request('/api/profile/experiences', { method: 'GET' });
    },
    async getExperienceById(id) {
        return await apiClient.request(`/api/profile/experiences/${id}`, { method: 'GET' });
    },
    async saveExperience(data) {
        return await apiClient.request('/api/profile/experiences', { method: 'POST', body: data });
    },
    async updateExperience(id, data) {
        return await apiClient.request(`/api/profile/experiences/${id}`, { method: 'PUT', body: data });
    },
    async deleteExperience(id) {
        return await apiClient.request(`/api/profile/experiences/${id}`, { method: 'DELETE' });
    },
    // Educations
    async getEducations() {
        return await apiClient.request('/api/profile/educations', { method: 'GET' });
    },
    async getEducationById(id) {
        return await apiClient.request(`/api/profile/educations/${id}`, { method: 'GET' });
    },
    async saveEducation(data) {
        return await apiClient.request('/api/profile/educations', { method: 'POST', body: data });
    },
    async updateEducation(id, data) {
        return await apiClient.request(`/api/profile/educations/${id}`, { method: 'PUT', body: data });
    },
    async deleteEducation(id) {
        return await apiClient.request(`/api/profile/educations/${id}`, { method: 'DELETE' });
    },
    // Certifications
    async getCertifications() {
        return await apiClient.request('/api/profile/certifications', { method: 'GET' });
    },
    async getCertificationById(id) {
        return await apiClient.request(`/api/profile/certifications/${id}`, { method: 'GET' });
    },
    async saveCertification(data) {
        return await apiClient.request('/api/profile/certifications', { method: 'POST', body: data });
    },
    async updateCertification(id, data) {
        return await apiClient.request(`/api/profile/certifications/${id}`, { method: 'PUT', body: data });
    },
    async deleteCertification(id) {
        return await apiClient.request(`/api/profile/certifications/${id}`, { method: 'DELETE' });
    },
    // Projects
    async getProjects() {
        return await apiClient.request('/api/profile/projects', { method: 'GET' });
    },
    async getProjectById(id) {
        return await apiClient.request(`/api/profile/projects/${id}`, { method: 'GET' });
    },
    async saveProject(data) {
        return await apiClient.request('/api/profile/projects', { method: 'POST', body: data });
    },
    async updateProject(id, data) {
        return await apiClient.request(`/api/profile/projects/${id}`, { method: 'PUT', body: data });
    },
    async deleteProject(id) {
        return await apiClient.request(`/api/profile/projects/${id}`, { method: 'DELETE' });
    },
    // Skills
    async getSkills() {
        return await apiClient.request('/api/profile/skills', { method: 'GET' });
    },
    async getSkillById(id) {
        return await apiClient.request(`/api/profile/skills/${id}`, { method: 'GET' });
    },
    async saveSkill(data) {
        return await apiClient.request('/api/profile/skills', { method: 'POST', body: data });
    },
    async updateSkill(id, data) {
        return await apiClient.request(`/api/profile/skills/${id}`, { method: 'PUT', body: data });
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
    async getHonors() {
        return await apiClient.request('/api/profile/honors', { method: 'GET' });
    },
    async getHonorById(id) {
        return await apiClient.request(`/api/profile/honors/${id}`, { method: 'GET' });
    },
    async saveHonor(data) {
        return await apiClient.request('/api/profile/honors', { method: 'POST', body: data });
    },
    async updateHonor(id, data) {
        return await apiClient.request(`/api/profile/honors/${id}`, { method: 'PUT', body: data });
    },
    async deleteHonor(id) {
        return await apiClient.request(`/api/profile/honors/${id}`, { method: 'DELETE' });
    },
    // Publications
    async getPublications() {
        return await apiClient.request('/api/profile/publications', { method: 'GET' });
    },
    async getPublicationById(id) {
        return await apiClient.request(`/api/profile/publications/${id}`, { method: 'GET' });
    },
    async savePublication(data) {
        return await apiClient.request('/api/profile/publications', { method: 'POST', body: data });
    },
    async updatePublication(id, data) {
        return await apiClient.request(`/api/profile/publications/${id}`, { method: 'PUT', body: data });
    },
    async deletePublication(id) {
        return await apiClient.request(`/api/profile/publications/${id}`, { method: 'DELETE' });
    },
    // Patents
    async getPatents() {
        return await apiClient.request('/api/profile/patents', { method: 'GET' });
    },
    async getPatentById(id) {
        return await apiClient.request(`/api/profile/patents/${id}`, { method: 'GET' });
    },
    async savePatent(data) {
        return await apiClient.request('/api/profile/patents', { method: 'POST', body: data });
    },
    async updatePatent(id, data) {
        return await apiClient.request(`/api/profile/patents/${id}`, { method: 'PUT', body: data });
    },
    async deletePatent(id) {
        return await apiClient.request(`/api/profile/patents/${id}`, { method: 'DELETE' });
    },
    // Test Scores
    async getTestScores() {
        return await apiClient.request('/api/profile/test-scores', { method: 'GET' });
    },
    async getTestScoreById(id) {
        return await apiClient.request(`/api/profile/test-scores/${id}`, { method: 'GET' });
    },
    async saveTestScore(data) {
        return await apiClient.request('/api/profile/test-scores', { method: 'POST', body: data });
    },
    async updateTestScore(id, data) {
        return await apiClient.request(`/api/profile/test-scores/${id}`, { method: 'PUT', body: data });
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
    },
    // Documents (Resumes, CVs, Portfolio Docs) - Module 08
    async getDocuments() {
        return await apiClient.request('/api/profile/documents', { method: 'GET' });
    },
    async getDocumentById(id) {
        return await apiClient.request(`/api/profile/documents/${id}`, { method: 'GET' });
    },
    async uploadDocument(formData) {
        return await apiClient.request('/api/profile/documents', {
            method: 'POST',
            body: formData
        });
    },
    async updateDocumentMetadata(id, description, isPrimary) {
        const queryParams = new URLSearchParams();
        if (description !== undefined && description !== null) queryParams.append('description', description);
        if (isPrimary !== undefined && isPrimary !== null) queryParams.append('isPrimary', isPrimary);
        const queryStr = queryParams.toString() ? `?${queryParams.toString()}` : '';
        return await apiClient.request(`/api/profile/documents/${id}${queryStr}`, { method: 'PATCH' });
    },
    async setPrimaryResume(id) {
        return await apiClient.request(`/api/profile/documents/${id}/primary`, { method: 'PUT' });
    },
    async downloadDocument(id) {
        const token = storage.getToken() || localStorage.getItem('token') || sessionStorage.getItem('token') || '';
        const headers = token ? { 'Authorization': `Bearer ${token}` } : {};
        const response = await fetch(`/api/profile/documents/${id}/download`, {
            method: 'GET',
            headers: headers
        });
        if (!response.ok) {
            throw new Error(`Failed to download document: ${response.statusText}`);
        }
        return await response.blob();
    },
    async deleteDocument(id) {
        return await apiClient.request(`/api/profile/documents/${id}`, { method: 'DELETE' });
    },
    // Module 33: Premium Profile Insights & Optimization
    async getProfileHealth(userId) {
        const query = userId ? `?userId=${userId}` : '';
        return await apiClient.request(`/api/v1/profile/analytics/health${query}`, { method: 'GET' });
    },
    async getProfileCompleteness(userId) {
        const query = userId ? `?userId=${userId}` : '';
        return await apiClient.request(`/api/v1/profile/analytics/completeness${query}`, { method: 'GET' });
    },
    async getOptimizationRecommendations(userId) {
        const query = userId ? `?userId=${userId}` : '';
        return await apiClient.request(`/api/v1/profile/analytics/optimization${query}`, { method: 'GET' });
    },
    async getResumeConsistency(userId) {
        const query = userId ? `?userId=${userId}` : '';
        return await apiClient.request(`/api/v1/profile/analytics/resume-consistency${query}`, { method: 'GET' });
    },
    async getProfileViewsAnalytics(userId) {
        const query = userId ? `?userId=${userId}` : '';
        return await apiClient.request(`/api/v1/profile/analytics/views${query}`, { method: 'GET' });
    },
    async getProfileHistoricalTrends(days = 30, userId) {
        const queryParams = new URLSearchParams({ days: days.toString() });
        if (userId) queryParams.append('userId', userId.toString());
        return await apiClient.request(`/api/v1/profile/analytics/history?${queryParams.toString()}`, { method: 'GET' });
    },
    async updateRecommendationStatus(code, status, userId) {
        const query = userId ? `?userId=${userId}` : '';
        return await apiClient.request(`/api/v1/profile/analytics/recommendations/${encodeURIComponent(code)}/status${query}`, {
            method: 'POST',
            body: { status }
        });
    },
    // Module 20: Candidate Domain Methods
    async getCandidateProfile() {
        return await apiClient.request('/api/v1/candidates/me/profile', { method: 'GET' });
    },
    async updateCandidateProfile(data) {
        return await apiClient.request('/api/v1/candidates/me/profile', { method: 'PUT', body: data });
    },
    async getCandidateCompleteness() {
        return await apiClient.request('/api/v1/candidates/me/completeness', { method: 'GET' });
    },
    async updateCandidateVisibility(mode) {
        return await apiClient.request('/api/v1/candidates/me/visibility', {
            method: 'PUT',
            body: { visibilityMode: mode }
        });
    },
    async getCandidateResumes() {
        return await apiClient.request('/api/v1/candidates/me/resumes', { method: 'GET' });
    },
    async uploadCandidateResume(formData) {
        return await apiClient.upload('/api/v1/candidates/me/resumes', formData);
    },
    async uploadCandidateResumeVersion(parentResumeId, formData) {
        return await apiClient.upload(`/api/v1/candidates/me/resumes/${parentResumeId}/version`, formData);
    },
    async getCandidateResumeVersions(resumeId) {
        return await apiClient.request(`/api/v1/candidates/me/resumes/${resumeId}/versions`, { method: 'GET' });
    },
    async setDefaultCandidateResume(resumeId) {
        return await apiClient.request(`/api/v1/candidates/me/resumes/${resumeId}/default`, { method: 'PUT' });
    },
    async deactivateCandidateResume(resumeId) {
        return await apiClient.request(`/api/v1/candidates/me/resumes/${resumeId}`, { method: 'DELETE' });
    },
    async updateCandidateResume(resumeId, data) {
        return await apiClient.request(`/api/v1/candidates/me/resumes/${resumeId}`, { method: 'PATCH', body: data });
    },
    async createResumeShareToken(resumeId, durationMinutes = 60) {
        return await apiClient.request(`/api/v1/candidates/me/resumes/${resumeId}/share?durationMinutes=${durationMinutes}`, { method: 'POST' });
    },
    getResumePreviewUrl(resumeId) {
        return `/api/v1/candidates/me/resumes/${resumeId}/preview`;
    },
    getResumeDownloadUrl(resumeId) {
        return `/api/v1/candidates/me/resumes/${resumeId}/download`;
    }
};
