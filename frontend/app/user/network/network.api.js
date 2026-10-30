import { followApi } from '../../../js/components/follow/follow-api.js';
import { apiClient } from '../../../js/core/api-client.js';

/**
 * Network API client for user workspace network features.
 * Integrates directly with the canonical HirrApp Follow System (Modules 6 & 7)
 * and Search / Company discovery endpoints.
 */
export const networkApi = {
    /**
     * Get follow counts (following count and followers count) for a user
     * @param {number|string} [userId]
     */
    async getCounts(userId = null) {
        try {
            // Priority 1: Direct authenticated endpoint
            try {
                const meRes = await apiClient.request('/api/v1/network/counts/me', { method: 'GET' });
                const meData = meRes && meRes.data ? meRes.data : meRes;
                if (meData && (typeof meData.followerCount === 'number' || typeof meData.followingCount === 'number')) {
                    return meData;
                }
            } catch (meErr) {
                // Endpoint unavailable or fallback
            }

            // Priority 2: Query by explicit userId if available
            if (userId && Number(userId) > 0) {
                const res = await followApi.getCounts('USER', userId);
                return res && res.data ? res.data : (res || { followerCount: 0, followingCount: 0 });
            }
            return { followerCount: 0, followingCount: 0, peopleFollowingCount: 0, companyFollowingCount: 0 };
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get counts:', err);
            return { followerCount: 0, followingCount: 0, peopleFollowingCount: 0, companyFollowingCount: 0 };
        }
    },

    /**
     * Get list of profiles the authenticated user is following
     * @param {string} [targetType] Optional filter (USER, COMPANY)
     */
    async getFollowing(targetType = null) {
        try {
            let url = `/api/v1/network/following?size=100`;
            if (targetType) {
                url += `&filterType=${encodeURIComponent(targetType)}`;
            }
            const res = await apiClient.request(url, { method: 'GET' });
            const pageData = res && res.data ? res.data : res;
            return pageData && pageData.content ? pageData.content : (Array.isArray(pageData) ? pageData : []);
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get following via /api/v1/network/following:', err);
            try {
                const user = followApi.getCurrentUser();
                if (user && (user.id || user.userId)) {
                    const uId = user.id || user.userId;
                    const res = await followApi.getFollowing('USER', uId, { filterType: targetType, size: 50 });
                    return res && res.content ? res.content : (Array.isArray(res) ? res : []);
                }
            } catch {}
            return [];
        }
    },

    /**
     * Get followers of a target entity (User or Company)
     * @param {string} targetType USER or COMPANY
     * @param {number|string} targetId Target entity ID
     */
    async getFollowers(targetType, targetId) {
        try {
            const res = await followApi.getFollowers(targetType, targetId, { size: 50 });
            return res && res.content ? res.content : (Array.isArray(res) ? res : []);
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get followers:', err);
            return [];
        }
    },

    /**
     * Follow an eligible profile (USER or COMPANY)
     */
    async follow(targetType, targetId, actingAsCompanyId = null) {
        return await followApi.follow(targetType, targetId, actingAsCompanyId);
    },

    /**
     * Unfollow a profile
     */
    async unfollow(targetType, targetId, actingAsCompanyId = null) {
        return await followApi.unfollow(targetType, targetId, actingAsCompanyId);
    },

    /**
     * Get follow relationship status between current user and a target
     */
    async getStatus(targetType, targetId, actingAsCompanyId = null) {
        try {
            return await followApi.getStatus(targetType, targetId, actingAsCompanyId);
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get status:', err);
            return { isFollowing: false, followerCount: 0, followingCount: 0 };
        }
    },

    /**
     * Discover / search eligible candidates/people via backend search API
     * @param {string} [query='']
     * @param {number} [page=0]
     * @param {number} [size=20]
     */
    async searchPeople(query = '', page = 0, size = 20) {
        try {
            let url = `/api/v1/search?type=PEOPLE&page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`;
            if (query && query.trim()) {
                url += `&q=${encodeURIComponent(query.trim().substring(0, 100))}`;
            }
            let res = await apiClient.request(url, { method: 'GET' });
            let data = res && res.data ? res.data : res;
            let candidates = (data && data.categories && data.categories.people && Array.isArray(data.categories.people.items))
                ? data.categories.people.items
                : (data && Array.isArray(data.candidates) ? data.candidates : []);

            if ((!candidates || candidates.length === 0) && (!data || !data.categories || !data.categories.people)) {
                let candUrl = `/api/v1/search?type=CANDIDATE&page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`;
                if (query && query.trim()) {
                    candUrl += `&q=${encodeURIComponent(query.trim().substring(0, 100))}`;
                }
                const fallbackRes = await apiClient.request(candUrl, { method: 'GET' }).catch(() => null);
                if (fallbackRes) {
                    const fallbackData = fallbackRes && fallbackRes.data ? fallbackRes.data : fallbackRes;
                    const fallbackList = (fallbackData && fallbackData.categories && fallbackData.categories.people && Array.isArray(fallbackData.categories.people.items))
                        ? fallbackData.categories.people.items
                        : (fallbackData && Array.isArray(fallbackData.candidates) ? fallbackData.candidates : []);
                    if (fallbackList && fallbackList.length > 0) {
                        candidates = fallbackList;
                        data = fallbackData;
                    }
                }
            }

            // Map CandidateSummary to normalized ProfileSummary shape
            const content = (candidates || []).map(c => {
                const id = typeof c.userId === 'number' ? c.userId : (typeof c.targetId === 'number' ? c.targetId : (Number.isFinite(Number(c.id)) ? Number(c.id) : null));
                return {
                    id,
                    targetId: id,
                    userId: id,
                    name: c.name || `${c.firstName || ''} ${c.lastName || ''}`.trim() || 'HirrApp Member',
                    headline: c.headline || c.title || 'Professional',
                    location: c.location || 'Global',
                    avatarUrl: c.avatarUrl || null,
                    targetType: 'USER',
                    profileType: 'USER',
                    isFollowing: false
                };
            });

            return {
                content,
                page: data ? data.page || page : page,
                totalPages: data ? data.totalPages || (content.length > 0 ? 1 : 0) : 1,
                totalElements: data && data.categories && data.categories.people ? data.categories.people.total : (data ? data.totalElements || content.length : content.length),
                last: data ? data.last ?? true : true
            };
        } catch (err) {
            console.warn('[NetworkAPI] Failed to search people:', err);
            return { content: [], page: 0, totalPages: 0, totalElements: 0, last: true };
        }
    },

    /**
     * Discover eligible public companies via company search endpoint
     * @param {string} [query='']
     */
    async discoverCompanies(query = '') {
        try {
            let url = '/api/companies/public/search';
            if (query && query.trim()) {
                url += `?query=${encodeURIComponent(query.trim().substring(0, 100))}`;
            }
            const res = await apiClient.request(url, { method: 'GET' });
            let list = [];
            if (Array.isArray(res)) {
                list = res;
            } else if (res && Array.isArray(res.data)) {
                list = res.data;
            } else if (res && res.data && Array.isArray(res.data.content)) {
                list = res.data.content;
            } else if (res && Array.isArray(res.content)) {
                list = res.content;
            }
            return list.map(c => ({
                id: c.id,
                name: c.name,
                headline: c.description || c.industry || 'Company',
                location: c.location || (c.address ? `${c.address.city || ''}, ${c.address.country || ''}`.trim() : 'Global'),
                avatarUrl: c.logoUrl || null,
                targetType: 'COMPANY',
                profileType: 'COMPANY',
                isFollowing: false
            }));
        } catch (err) {
            console.warn('[NetworkAPI] Failed to discover companies:', err);
            return [];
        }
    },

    /**
     * Get intelligent, explainable recommendations for people to follow
     * @param {Object} options
     * @param {string} [options.q] Query text filter
     * @param {string} [options.skill] Skill filter
     * @param {string} [options.industry] Industry filter
     * @param {number} [options.page=0]
     * @param {number} [options.size=12]
     */
    async getRecommendedPeople({ q = '', skill = '', industry = '', page = 0, size = 12 } = {}) {
        try {
            const params = new URLSearchParams();
            if (q && q.trim()) params.append('q', q.trim());
            if (skill && skill.trim()) params.append('skill', skill.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            params.append('page', page);
            params.append('size', size);

            const res = await apiClient.request(`/api/v1/network/recommendations/people?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.number !== undefined ? data.number : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : (content.length > 0 ? 1 : 0),
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get recommended people:', err);
            return { content: [], page: 0, totalPages: 0, totalElements: 0, last: true };
        }
    },

    /**
     * Get personalized, explainable professional people & recruiter recommendations (Module 14)
     * @param {Object} options
     * @param {string} [options.query]
     * @param {string} [options.role]
     * @param {string} [options.categoryFilter] (FOR_YOU, PROFESSIONALS, RECRUITERS, HIRING_MANAGERS)
     * @param {string} [options.skill]
     * @param {string} [options.industry]
     * @param {string} [options.location]
     * @param {number} [options.minScore]
     * @param {number} [options.page=0]
     * @param {number} [options.size=12]
     */
    async getPersonalizedPeople({ query = '', role = '', categoryFilter = '', skill = '', industry = '', location = '', minScore = null, page = 0, size = 12 } = {}) {
        try {
            const params = new URLSearchParams();
            if (query && query.trim()) params.append('query', query.trim());
            if (role && role.trim()) params.append('role', role.trim());
            if (categoryFilter && categoryFilter.trim()) params.append('categoryFilter', categoryFilter.trim());
            if (skill && skill.trim()) params.append('skill', skill.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            if (location && location.trim()) params.append('location', location.trim());
            if (minScore !== null && minScore !== undefined) params.append('minScore', minScore);
            params.append('page', page);
            params.append('size', size);

            const res = await apiClient.request(`/api/v1/recommendations/people?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.page !== undefined ? data.page : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : (content.length > 0 ? 1 : 0),
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get personalized people:', err);
            return { content: [], page: 0, totalPages: 0, totalElements: 0, last: true };
        }
    },

    /**
     * Get intelligent, explainable recommendations for companies to follow
     * @param {Object} options
     * @param {string} [options.q] Query text filter
     * @param {string} [options.industry] Industry filter
     * @param {number} [options.page=0]
     * @param {number} [options.size=12]
     */
    async getRecommendedCompanies({ q = '', industry = '', page = 0, size = 12 } = {}) {
        try {
            const params = new URLSearchParams();
            if (q && q.trim()) params.append('q', q.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            params.append('page', page);
            params.append('size', size);

            const res = await apiClient.request(`/api/v1/network/recommendations/companies?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.number !== undefined ? data.number : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : (content.length > 0 ? 1 : 0),
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get recommended companies:', err);
            return { content: [], page: 0, totalPages: 0, totalElements: 0, last: true };
        }
    },

    /**
     * Get personalized, explainable company recommendations (Module 13 Recommendation Engine)
     * @param {Object} options
     * @param {string} [options.query]
     * @param {string} [options.industry]
     * @param {string} [options.location]
     * @param {string} [options.workArrangement]
     * @param {boolean} [options.hasMatchingJobs]
     * @param {number} [options.minScore]
     * @param {number} [options.page=0]
     * @param {number} [options.size=12]
     */
    async getPersonalizedCompanies({ query = '', industry = '', location = '', workArrangement = '', hasMatchingJobs = null, minScore = null, page = 0, size = 12 } = {}) {
        try {
            const params = new URLSearchParams();
            if (query && query.trim()) params.append('query', query.trim());
            if (industry && industry.trim()) params.append('industry', industry.trim());
            if (location && location.trim()) params.append('location', location.trim());
            if (workArrangement && workArrangement.trim()) params.append('workArrangement', workArrangement.trim());
            if (hasMatchingJobs !== null && hasMatchingJobs !== undefined) params.append('hasMatchingJobs', hasMatchingJobs);
            if (minScore !== null && minScore !== undefined) params.append('minScore', minScore);
            params.append('page', page);
            params.append('size', size);

            const res = await apiClient.request(`/api/v1/recommendations/companies?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            const content = Array.isArray(data) ? data : (data && Array.isArray(data.content) ? data.content : []);
            return {
                content,
                page: data && data.page !== undefined ? data.page : page,
                totalPages: data && data.totalPages !== undefined ? data.totalPages : (content.length > 0 ? 1 : 0),
                totalElements: data && data.totalElements !== undefined ? data.totalElements : content.length,
                last: data && data.last !== undefined ? data.last : true
            };
        } catch (err) {
            console.warn('[NetworkAPI] Failed to get personalized companies:', err);
            return { content: [], page: 0, totalPages: 0, totalElements: 0, last: true };
        }
    }
};

