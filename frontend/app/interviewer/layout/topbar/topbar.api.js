import { apiClient } from '/js/core/api-client.js';

export const topbarApi = {
    async searchInterviewerScope(query) {
        if (!query || !query.trim()) {
            return { success: true, data: [] };
        }
        const trimmed = query.trim();
        const results = [];

        try {
            // 1. Fetch assigned interviews matching query
            const interviewRes = await apiClient.request(`/api/v1/interviews?interviewTitle=${encodeURIComponent(trimmed)}&size=5`, { method: 'GET' })
                .catch(() => null);

            if (interviewRes && interviewRes.data && Array.isArray(interviewRes.data)) {
                interviewRes.data.forEach(iv => {
                    results.push({
                        type: 'Interview',
                        title: iv.interviewTitle || `Round ${iv.round || 1} Interview`,
                        sub: `Scheduled: ${iv.scheduledAt ? new Date(iv.scheduledAt).toLocaleString() : 'TBD'}`,
                        link: `/app/interviewer/interview-details/interview-details.html?id=${encodeURIComponent(iv.id)}`
                    });
                });
            }

            // 2. Query HUSP autocomplete for authorized domains (Jobs, Companies)
            const acRes = await apiClient.request(`/api/v1/search/autocomplete?q=${encodeURIComponent(trimmed)}&limit=5`, { method: 'GET' })
                .catch(() => null);

            if (acRes && acRes.data && Array.isArray(acRes.data.suggestions)) {
                acRes.data.suggestions.forEach(sug => {
                    const domain = (sug.domain || 'job').toLowerCase();
                    const link = `/app/user/search/search.html?q=${encodeURIComponent(sug.query || sug.title || trimmed)}&type=${domain.toUpperCase()}`;
                    results.push({
                        type: domain === 'job' ? 'Job' : (domain === 'company' ? 'Company' : 'Search'),
                        title: sug.title || sug.query,
                        sub: sug.subTitle || (domain === 'job' ? 'Open Requisition' : 'Organization'),
                        link: link
                    });
                });
            }

            return {
                success: true,
                data: results
            };
        } catch (e) {
            console.warn('[InterviewerTopbar] Scoped search failed:', e);
            return { success: false, data: [] };
        }
    }
};
