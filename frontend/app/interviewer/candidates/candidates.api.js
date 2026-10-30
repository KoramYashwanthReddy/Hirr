import { apiClient } from '/js/core/api-client.js';

export const candidatesApi = {
    async getAssignedCandidates(search = '', job = '', page = 0, size = 20) {
        try {
            const params = new URLSearchParams();
            if (search) params.append('search', search);
            if (job) params.append('job', job);
            params.append('page', String(page));
            params.append('size', String(size));

            const res = await apiClient.request(`/api/interviewer/candidates?${params.toString()}`, { method: 'GET' });
            if (res && res.data) {
                const content = Array.isArray(res.data) ? res.data : (res.data.content || []);
                return {
                    success: true,
                    data: content,
                    page: res.data.pageNumber ?? page,
                    totalElements: res.data.totalElements ?? content.length,
                    totalPages: res.data.totalPages ?? 1
                };
            }
            return { success: true, data: [], totalElements: 0, totalPages: 1 };
        } catch (e) {
            console.error('Failed to load assigned candidates:', e);
            return {
                success: false,
                data: [],
                error: e.message || 'Failed to fetch assigned candidates'
            };
        }
    }
};
