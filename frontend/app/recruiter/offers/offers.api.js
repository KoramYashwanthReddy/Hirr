import { apiClient } from '/js/core/api-client.js';

export const offersApi = {
    async getOffers(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/offers?${query}`);
        } catch (e) {
            return [
                { id: 'off-101', candidate: 'Amit Patel', job: 'Senior Frontend Engineer', offerDate: '2026-10-01', salary: '₹22,00,000 / yr', status: 'Sent', expiry: '2026-10-10' },
                { id: 'off-102', candidate: 'Rohan Gupta', job: 'Java Backend Developer', offerDate: '2026-09-20', salary: '₹18,50,000 / yr', status: 'Accepted', expiry: '2026-09-28' },
                { id: 'off-103', candidate: 'Kavita Iyer', job: 'Product Designer', offerDate: '2026-10-03', salary: '₹16,00,000 / yr', status: 'Pending Approval', expiry: '2026-10-12' }
            ];
        }
    }
};
