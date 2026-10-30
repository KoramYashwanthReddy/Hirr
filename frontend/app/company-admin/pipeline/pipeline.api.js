export const pipelineApi = {
    async getPipelineStages() {
        return {
            stages: [
                { id: 'new', name: 'NEW STAGE', count: 420, color: '#3B82F6', candidates: [{ name: 'Sneha Kapoor', role: 'Frontend Dev' }, { name: 'Rohit Sharma', role: 'Backend Dev' }] },
                { id: 'screening', name: 'SCREENING', count: 312, color: '#8B5CF6', candidates: [{ name: 'Aman Verma', role: 'Product Manager' }] },
                { id: 'interview', name: 'INTERVIEW', count: 256, color: '#F59E0B', candidates: [{ name: 'Kavya Nair', role: 'UI/UX Designer' }] },
                { id: 'offer', name: 'OFFER', count: 116, color: '#0284C7', candidates: [{ name: 'Nikhil Roy', role: 'QA Lead' }] },
                { id: 'hired', name: 'HIRED', count: 72, color: '#10B981', candidates: [{ name: 'Vikram Singh', role: 'DevOps Lead' }] }
            ]
        };
    }
};
