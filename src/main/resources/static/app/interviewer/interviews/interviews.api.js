import { apiClient } from '/js/core/api-client.js';

export const interviewsApi = {
    async getMyInterviews(filter = 'all', search = '', page = 0, size = 20) {
        try {
            const params = new URLSearchParams();
            if (filter && filter !== 'all') params.append('filter', filter);
            if (search) params.append('search', search);
            params.append('page', String(page));
            params.append('size', String(size));

            const res = await apiClient.request(`/api/interviewer/interviews?${params.toString()}`, { method: 'GET' });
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
            console.error('Failed to load interviews:', e);
            return {
                success: false,
                data: [],
                error: e.message || 'Failed to fetch assigned interviews'
            };
        }
    }
};
