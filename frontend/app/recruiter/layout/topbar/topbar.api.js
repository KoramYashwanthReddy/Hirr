import { apiClient } from '/js/core/api-client.js';

/**
 * HirrApp Recruiter Topbar API Client
 * Module 39: Recruiter & Hiring Manager Search Experience
 *
 * Integrates directly with real HUSP APIs:
 * - Module 32: GET /api/v1/search/autocomplete (Typeahead suggestions across domains)
 * - Module 18: GET /api/v1/search (Unified search execution fallback)
 */
export const topbarApi = {
    async globalSearch(query) {
        if (!query || !query.trim()) {
            return { suggestions: [], candidates: [], jobs: [], companies: [], documents: [] };
        }

        const trimmedQ = query.trim();

        try {
            // First query Module 32 instant entity autocomplete
            const acRes = await apiClient.request(`/api/v1/search/autocomplete?q=${encodeURIComponent(trimmedQ)}&limit=8`);
            const suggestions = acRes?.data?.suggestions || acRes?.suggestions || [];

            const candidates = [];
            const jobs = [];
            const companies = [];
            const documents = [];

            suggestions.forEach(item => {
                const domain = (item.domain || '').toUpperCase();
                if (domain === 'CANDIDATE') {
                    candidates.push({
                        id: item.id,
                        name: item.label,
                        role: item.secondaryLabel || 'Candidate',
                        exp: item.metadata?.experience || ''
                    });
                } else if (domain === 'JOB') {
                    jobs.push({
                        id: item.id,
                        title: item.label,
                        dept: item.secondaryLabel || '',
                        loc: item.metadata?.location || ''
                    });
                } else if (domain === 'COMPANY') {
                    companies.push({
                        id: item.id,
                        name: item.label,
                        industry: item.secondaryLabel || ''
                    });
                } else if (domain === 'DOCUMENT') {
                    documents.push({
                        id: item.id,
                        title: item.label,
                        category: item.secondaryLabel || 'Document'
                    });
                }
            });

            return { suggestions, candidates, jobs, companies, documents };
        } catch (e) {
            console.debug('[TopbarSearch] Autocomplete fetch error, falling back to unified search:', e);
            try {
                const searchRes = await apiClient.request(`/api/v1/search?q=${encodeURIComponent(trimmedQ)}&size=5`);
                const data = searchRes?.data || searchRes || {};
                const cats = data.categories || {};
                return {
                    suggestions: [],
                    candidates: (cats.candidates?.items || cats.people?.items || []).map(c => ({
                        id: c.id,
                        name: c.fullName || c.name,
                        role: c.headline || 'Candidate',
                        exp: c.experienceYears ? `${c.experienceYears} yrs` : ''
                    })),
                    jobs: (cats.jobs?.items || []).map(j => ({
                        id: j.id,
                        title: j.title,
                        dept: j.department || j.company || '',
                        loc: j.location || ''
                    })),
                    companies: (cats.companies?.items || []).map(co => ({
                        id: co.id,
                        name: co.name,
                        industry: co.industry || ''
                    })),
                    documents: (cats.documents?.items || cats.content?.items || []).map(d => ({
                        id: d.id,
                        title: d.title,
                        category: d.documentCategory || d.category || ''
                    }))
                };
            } catch (err2) {
                console.warn('[TopbarSearch] Unified search fallback failed:', err2);
                return { suggestions: [], candidates: [], jobs: [], companies: [], documents: [] };
            }
        }
    }
};
