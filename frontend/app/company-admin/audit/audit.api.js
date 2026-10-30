export const auditApi = {
    async getAuditLogs() {
        return {
            logs: [
                { id: 1, user: 'Koram Yashwanth', action: 'updated role permissions for Recruiter group.', ip: '192.168.1.45', time: '10 minutes ago', category: 'SECURITY', catBg: '#EFF6FF', catColor: '#2563EB' },
                { id: 2, user: 'Priya Sharma', action: 'published new job posting: Senior Backend Engineer.', ip: '192.168.1.88', time: '1 hour ago', category: 'JOB ACTION', catBg: '#F0FDF4', catColor: '#166534' }
            ]
        };
    }
};
