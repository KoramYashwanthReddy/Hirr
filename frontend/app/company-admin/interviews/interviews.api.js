export const interviewsApi = {
    async getInterviews() {
        return {
            interviews: [
                { id: 1, month: 'Sep', day: '30', candidate: 'Ananya Rao', role: 'Frontend Developer', round: 'Technical Round', time: '10:00 AM - 11:00 AM', tag: 'Technical', tagBg: '#EFF6FF', tagColor: '#2563EB', boxBg: '#2563EB' },
                { id: 2, month: 'Sep', day: '30', candidate: 'Rahul Mehta', role: 'Product Manager', round: 'HR Round', time: '11:30 AM - 12:15 PM', tag: 'HR Round', tagBg: '#F3E8FF', tagColor: '#7C3AED', boxBg: '#8B5CF6' },
                { id: 3, month: 'Oct', day: '01', candidate: 'Priya Sharma', role: 'UI/UX Designer', round: 'Technical Round', time: '02:00 PM - 03:00 PM', tag: 'Technical', tagBg: '#EFF6FF', tagColor: '#2563EB', boxBg: '#2563EB' },
                { id: 4, month: 'Oct', day: '01', candidate: 'Vikram Singh', role: 'Backend Developer', round: 'Manager Round', time: '03:30 PM - 04:30 PM', tag: 'Managerial', tagBg: '#FEF3C7', tagColor: '#D97706', boxBg: '#F59E0B' }
            ]
        };
    }
};
