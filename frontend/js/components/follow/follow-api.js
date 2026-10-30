import { apiClient } from '../../core/api-client.js';
import { storage } from '../../core/storage.js';

/**
 * Event emitter for relationship status and count synchronization
 */
class FollowEventEmitter {
    constructor() {
        this.listeners = new Map();
    }

    on(event, handler) {
        if (!this.listeners.has(event)) {
            this.listeners.set(event, new Set());
        }
        this.listeners.get(event).add(handler);
        return () => this.off(event, handler);
    }

    off(event, handler) {
        if (this.listeners.has(event)) {
            this.listeners.get(event).delete(handler);
        }
    }

    emit(event, data) {
        if (this.listeners.has(event)) {
            for (const handler of this.listeners.get(event)) {
                try {
                    handler(data);
                } catch (err) {
                    console.error(`[FollowEvents] Error in event listener for "${event}":`, err);
                }
            }
        }
    }
}

const followEvents = new FollowEventEmitter();

/**
 * Follow API Client - Authoritative integration with HirrApp Following System Backend
 */
export const followApi = {
    events: followEvents,

    /**
     * Subscribe to follow state changes
     */
    on(event, handler) {
        return followEvents.on(event, handler);
    },

    /**
     * Unsubscribe from follow state changes
     */
    off(event, handler) {
        followEvents.off(event, handler);
    },

    /**
     * Emit follow state change
     */
    emit(event, data) {
        followEvents.emit(event, data);
    },

    /**
     * Check if client has active authentication token
     */
    isAuthenticated() {
        try {
            return Boolean(storage.getToken());
        } catch {
            return false;
        }
    },

    /**
     * Retrieve current authenticated user object
     */
    getCurrentUser() {
        try {
            return storage.getUser();
        } catch {
            return null;
        }
    },

    /**
     * Verify if the target identity matches the acting actor (Self-Follow check)
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @param {number|string|null} [actingAsCompanyId]
     */
    isSelf(targetType, targetId, actingAsCompanyId = null) {
        if (!targetId) return false;
        const normalizedTargetType = String(targetType).toUpperCase();
        const normalizedTargetId = String(targetId);

        if (actingAsCompanyId) {
            // When acting as a company, self-target is that same company
            return normalizedTargetType === 'COMPANY' && String(actingAsCompanyId) === normalizedTargetId;
        }

        const user = this.getCurrentUser();
        if (!user || !user.id) return false;

        return normalizedTargetType === 'USER' && String(user.id) === normalizedTargetId;
    },

    /**
     * Follow a target identity (USER or COMPANY)
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @param {number|string|null} [actingAsCompanyId]
     * @returns {Promise<Object>} FollowStatusResponse data
     */
    async follow(targetType, targetId, actingAsCompanyId = null) {
        if (!targetId || Number(targetId) <= 0) {
            throw new Error(`Invalid targetId: ${targetId}. Must be a positive number.`);
        }
        const normalizedType = String(targetType).toUpperCase();
        let url = `/api/v1/network/follows/${encodeURIComponent(normalizedType)}/${encodeURIComponent(targetId)}`;
        if (actingAsCompanyId) {
            url += `?actingAsCompanyId=${encodeURIComponent(actingAsCompanyId)}`;
        }

        const response = await apiClient.request(url, { method: 'POST' });
        const data = response && response.data ? response.data : response;

        this.emit('follow-changed', {
            targetType: normalizedType,
            targetId: Number(targetId),
            actingAsCompanyId: actingAsCompanyId ? Number(actingAsCompanyId) : null,
            isFollowing: true,
            followerCount: data ? data.followerCount : undefined,
            followingCount: data ? data.followingCount : undefined,
            raw: data
        });

        return data;
    },

    /**
     * Unfollow a target identity (USER or COMPANY)
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @param {number|string|null} [actingAsCompanyId]
     * @returns {Promise<Object>} FollowStatusResponse data
     */
    async unfollow(targetType, targetId, actingAsCompanyId = null) {
        if (!targetId || Number(targetId) <= 0) {
            throw new Error(`Invalid targetId: ${targetId}. Must be a positive number.`);
        }
        const normalizedType = String(targetType).toUpperCase();
        let url = `/api/v1/network/follows/${encodeURIComponent(normalizedType)}/${encodeURIComponent(targetId)}`;
        if (actingAsCompanyId) {
            url += `?actingAsCompanyId=${encodeURIComponent(actingAsCompanyId)}`;
        }

        const response = await apiClient.request(url, { method: 'DELETE' });
        const data = response && response.data ? response.data : response;

        this.emit('follow-changed', {
            targetType: normalizedType,
            targetId: Number(targetId),
            actingAsCompanyId: actingAsCompanyId ? Number(actingAsCompanyId) : null,
            isFollowing: false,
            followerCount: data ? data.followerCount : undefined,
            followingCount: data ? data.followingCount : undefined,
            raw: data
        });

        return data;
    },

    /**
     * Retrieve relationship status for a target identity
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @param {number|string|null} [actingAsCompanyId]
     * @returns {Promise<Object>} FollowStatusResponse data
     */
    async getStatus(targetType, targetId, actingAsCompanyId = null) {
        if (!targetId || Number(targetId) <= 0) {
            throw new Error(`Invalid targetId: ${targetId}. Must be a positive number.`);
        }
        const normalizedType = String(targetType).toUpperCase();
        let url = `/api/v1/network/follows/status/${encodeURIComponent(normalizedType)}/${encodeURIComponent(targetId)}`;
        if (actingAsCompanyId) {
            url += `?actingAsCompanyId=${encodeURIComponent(actingAsCompanyId)}`;
        }

        const response = await apiClient.request(url, { method: 'GET' });
        return response && response.data ? response.data : response;
    },

    /**
     * Retrieve authoritative follow counts for an identity
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @returns {Promise<Object>} FollowCountsResponse data { followerCount, followingCount }
     */
    async getCounts(targetType, targetId) {
        if (!targetId || Number(targetId) <= 0) {
            throw new Error(`Invalid targetId: ${targetId}. Must be a positive number.`);
        }
        const normalizedType = String(targetType).toUpperCase();
        const url = `/api/v1/network/profiles/${encodeURIComponent(normalizedType)}/${encodeURIComponent(targetId)}/counts`;

        const response = await apiClient.request(url, { method: 'GET' });
        return response && response.data ? response.data : response;
    },

    /**
     * Retrieve paginated followers list
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @param {Object} [options]
     * @param {number} [options.page=0]
     * @param {number} [options.size=20]
     * @param {string} [options.query='']
     * @returns {Promise<Object>} PageResponse<FollowerUserResponse>
     */
    async getFollowers(targetType, targetId, { page = 0, size = 20, query = '' } = {}) {
        if (!targetId || Number(targetId) <= 0) {
            throw new Error(`Invalid targetId: ${targetId}. Must be a positive number.`);
        }
        const normalizedType = String(targetType).toUpperCase();
        let url = `/api/v1/network/profiles/${encodeURIComponent(normalizedType)}/${encodeURIComponent(targetId)}/followers?page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`;
        if (query && query.trim()) {
            const trimmed = query.trim().substring(0, 100);
            url += `&query=${encodeURIComponent(trimmed)}`;
        }

        const response = await apiClient.request(url, { method: 'GET' });
        return response && response.data ? response.data : response;
    },

    /**
     * Retrieve paginated following list
     * @param {'USER'|'COMPANY'} sourceType
     * @param {number|string} sourceId
     * @param {Object} [options]
     * @param {'USER'|'COMPANY'|null} [options.filterType=null]
     * @param {number} [options.page=0]
     * @param {number} [options.size=20]
     * @param {string} [options.query='']
     * @returns {Promise<Object>} PageResponse<FollowerUserResponse>
     */
    async getFollowing(sourceType, sourceId, { filterType = null, page = 0, size = 20, query = '' } = {}) {
        if (!sourceId || Number(sourceId) <= 0) {
            throw new Error(`Invalid sourceId: ${sourceId}. Must be a positive number.`);
        }
        const normalizedType = String(sourceType).toUpperCase();
        let url = `/api/v1/network/profiles/${encodeURIComponent(normalizedType)}/${encodeURIComponent(sourceId)}/following?page=${encodeURIComponent(page)}&size=${encodeURIComponent(size)}`;
        if (filterType) {
            url += `&filterType=${encodeURIComponent(String(filterType).toUpperCase())}`;
        }
        if (query && query.trim()) {
            const trimmed = query.trim().substring(0, 100);
            url += `&query=${encodeURIComponent(trimmed)}`;
        }

        const response = await apiClient.request(url, { method: 'GET' });
        return response && response.data ? response.data : response;
    },

    /**
     * Block an eligible target profile
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     * @param {string} [reason]
     */
    async block(targetType, targetId, reason = '') {
        const res = await apiClient.request('/api/v1/network/relationships/block', {
            method: 'POST',
            body: {
                targetId: Number(targetId),
                targetType: String(targetType).toUpperCase(),
                reason
            }
        });
        const data = res && res.data ? res.data : res;
        this.emit('followChange', {
            targetType: String(targetType).toUpperCase(),
            targetId: Number(targetId),
            isFollowing: false,
            isBlocked: true
        });
        return data;
    },

    /**
     * Unblock an eligible target profile
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     */
    async unblock(targetType, targetId) {
        const res = await apiClient.request(`/api/v1/network/relationships/block/${encodeURIComponent(targetId)}?targetType=${encodeURIComponent(targetType)}`, {
            method: 'DELETE'
        });
        const data = res && res.data ? res.data : res;
        this.emit('followChange', {
            targetType: String(targetType).toUpperCase(),
            targetId: Number(targetId),
            isFollowing: false,
            isBlocked: false
        });
        return data;
    },

    /**
     * Check if a target profile is blocked
     * @param {'USER'|'COMPANY'} targetType
     * @param {number|string} targetId
     */
    async isBlocked(targetType, targetId) {
        try {
            const res = await apiClient.request(`/api/v1/network/relationships/is-blocked?targetId=${encodeURIComponent(targetId)}&targetType=${encodeURIComponent(targetType)}`, {
                method: 'GET'
            });
            return res && res.data !== undefined ? Boolean(res.data) : false;
        } catch {
            return false;
        }
    },

    /**
     * Retrieve paginated list of blocked profiles
     * @param {number} [page=0]
     * @param {number} [size=20]
     */
    async getBlocked(page = 0, size = 20) {
        const res = await apiClient.request(`/api/v1/network/relationships/blocked?page=${page}&size=${size}`, {
            method: 'GET'
        });
        return res && res.data ? res.data : res;
    },

    /**
     * Report an eligible profile for abusive or fraudulent behavior
     * @param {Object} options
     * @param {number|string} options.targetId
     * @param {'USER'|'COMPANY'} options.targetType
     * @param {string} options.reason
     * @param {string} [options.details]
     */
    async reportProfile({ targetId, targetType, reason, details = '' }) {
        const res = await apiClient.request('/api/v1/network/relationships/report', {
            method: 'POST',
            body: {
                targetId: Number(targetId),
                targetType: String(targetType).toUpperCase(),
                reason,
                details
            }
        });
        return res && res.data ? res.data : res;
    }
};
