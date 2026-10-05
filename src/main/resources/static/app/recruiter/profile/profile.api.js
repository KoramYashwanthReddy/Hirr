import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getProfile() {
        try {
            return await apiClient.request('/api/recruiter/profile');
        } catch (e) {
            return {
                name: 'Koram Yashwanth Reddy',
                role: 'Senior Enterprise Recruiter',
                email: 'koram@hirrapp.com',
                phone: '+91 98765 00000',
                department: 'Talent Acquisition — Engineering & Tech',
                assignedJobsCount: 24,
                candidatesManaged: 184
            };
        }
    }
};
