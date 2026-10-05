import { apiClient } from '/js/core/api-client.js';

export const candidatesApi = {
    async getCandidates(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/candidates?${query}`);
        } catch (e) {
            return [
                { id: 'c1', name: 'Rahul Kumar', position: 'Java Backend Developer', exp: '2.4 Years', location: 'Hyderabad', stage: 'Technical Interview', lastActivity: '2 hours ago', recruiter: 'Koram Yashwanth Reddy', status: 'Active' },
                { id: 'c2', name: 'Priya Sharma', position: 'System Architect', exp: '5.0 Years', location: 'Bangalore', stage: 'Shortlisted', lastActivity: 'Yesterday', recruiter: 'Koram Yashwanth Reddy', status: 'Active' },
                { id: 'c3', name: 'Amit Patel', position: 'Senior Frontend Engineer', exp: '6.0 Years', location: 'Mumbai', stage: 'Offer Stage', lastActivity: '3 hours ago', recruiter: 'Koram Yashwanth Reddy', status: 'Offer Pending' },
                { id: 'c4', name: 'Ananya Verma', position: 'Product Designer', exp: '4.0 Years', location: 'Delhi', stage: 'Screening', lastActivity: '4 hours ago', recruiter: 'Koram Yashwanth Reddy', status: 'Active' },
                { id: 'c5', name: 'Sneha Reddy', position: 'QA Engineer', exp: '1.8 Years', location: 'Hyderabad', stage: 'New Application', lastActivity: '1 day ago', recruiter: 'Koram Yashwanth Reddy', status: 'New' }
            ];
        }
    }
};
