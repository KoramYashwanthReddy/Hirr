export const applicationsApi = {
    async getApplications() {
        return {
            applications: [
                { id: 1, avatar: 'SK', candidate: 'Sneha Kapoor', position: 'Frontend Developer', appliedOn: 'Sep 29, 2026', status: 'New', statusClass: 'badge-new' },
                { id: 2, avatar: 'AV', candidate: 'Aman Verma', position: 'Product Manager', appliedOn: 'Sep 29, 2026', status: 'Screening', statusClass: 'badge-screening' },
                { id: 3, avatar: 'KN', candidate: 'Kavya Nair', position: 'UI/UX Designer', appliedOn: 'Sep 28, 2026', status: 'Interview', statusClass: 'badge-interview' },
                { id: 4, avatar: 'RS', candidate: 'Rohit Sharma', position: 'Backend Developer', appliedOn: 'Sep 28, 2026', status: 'New', statusClass: 'badge-new' },
                { id: 5, avatar: 'VS', candidate: 'Vikram Singh', position: 'DevOps Lead', appliedOn: 'Sep 27, 2026', status: 'Offer', statusClass: 'badge-offer' },
                { id: 6, avatar: 'PR', candidate: 'Pooja Rao', position: 'HR Specialist', appliedOn: 'Sep 25, 2026', status: 'Hired', statusClass: 'badge-hired' }
            ]
        };
    }
};
