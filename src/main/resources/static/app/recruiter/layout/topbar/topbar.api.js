import { apiClient } from '/js/core/api-client.js';

export const topbarApi = {
    async globalSearch(query) {
        try {
            return await apiClient.request(`/api/recruiter/search?q=${encodeURIComponent(query)}`);
        } catch (e) {
            const q = query.toLowerCase();
            return {
                candidates: [
                    { id: 'c1', name: 'Rahul Kumar', role: 'Java Backend Developer', exp: '2.4Y' },
                    { id: 'c2', name: 'Priya Sharma', role: 'System Architect', exp: '5.0Y' }
                ].filter(c => c.name.toLowerCase().includes(q) || c.role.toLowerCase().includes(q)),
                jobs: [
                    { id: 'j1', title: 'Java Backend Developer', dept: 'Engineering', loc: 'Hyderabad' },
                    { id: 'j2', title: 'Senior Frontend Engineer', dept: 'Product', loc: 'Bangalore' }
                ].filter(j => j.title.toLowerCase().includes(q)),
                applications: [
                    { id: 'HIR-10291', name: 'Rahul Kumar', stage: 'Technical Interview' }
                ].filter(a => a.id.toLowerCase().includes(q) || a.name.toLowerCase().includes(q))
            };
        }
    }
};
