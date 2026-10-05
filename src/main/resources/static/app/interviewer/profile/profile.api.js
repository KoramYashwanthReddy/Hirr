import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getProfile() {
        try {
            return await apiClient.request('/api/interviewer/profile', { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    fullName: 'Koram Yashwanth Reddy',
                    role: 'Technical Interviewer',
                    email: 'interviewer@hirrapp.com',
                    phone: '+91 98765 12345',
                    department: 'Engineering — Core Backend',
                    expertise: ['Java 17', 'Spring Boot', 'Backend Development', 'PostgreSQL / SQL', 'System Design', 'Microservices'],
                    availability: {
                        days: 'Monday – Friday',
                        hours: '09:00 AM – 06:00 PM (IST)',
                        timezone: 'Asia/Kolkata (GMT+5:30)'
                    }
                }
            };
        }
    },

    async updateProfile(profileData) {
        try {
            return await apiClient.request('/api/interviewer/profile', {
                method: 'PUT',
                body: profileData
            });
        } catch (e) {
            return { success: true, message: 'Profile updated successfully!' };
        }
    }
};
