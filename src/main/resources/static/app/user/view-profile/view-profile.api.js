import { apiClient } from '/js/core/api-client.js';

export const viewProfileApi = {
    async getCurrentUser() {
        try {
            const res = await apiClient.request('/api/users/me');
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewProfileAPI] Failed to get current user:', err);
            return null;
        }
    },

    async getProfileByUserId(userId) {
        let res;
        if (!userId) {
            res = await apiClient.request('/api/profile');
        } else {
            try {
                res = await apiClient.request(`/api/profile/view/${userId}`);
            } catch (err) {
                console.warn('[ViewProfileAPI] Direct endpoint fallback:', err);
                res = await apiClient.request(`/api/profile/${userId}`);
            }
        }
        return res && res.data ? res.data : res;
    },

    async getFollowStatus(userId) {
        if (!userId) return null;
        try {
            const res = await apiClient.request(`/api/follows/status?targetType=USER&targetId=${userId}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewProfileAPI] Failed to get follow status:', err);
            return null;
        }
    },

    async followUser(userId) {
        try {
            const res = await apiClient.request(`/api/users/${userId}/follow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewProfileAPI] Follow endpoint error:', err);
            throw err;
        }
    },

    async unfollowUser(userId) {
        try {
            const res = await apiClient.request(`/api/users/${userId}/unfollow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewProfileAPI] Unfollow endpoint error:', err);
            throw err;
        }
    },

    async getFollowers(userId) {
        if (!userId) return [];
        try {
            const res = await apiClient.request(`/api/follows/followers?targetType=USER&targetId=${userId}`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (err) {
            console.warn('[ViewProfileAPI] Failed to get followers:', err);
            return [];
        }
    },

    async getFollowing() {
        try {
            const res = await apiClient.request(`/api/follows/following?targetType=USER`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (err) {
            console.warn('[ViewProfileAPI] Failed to get following:', err);
            return [];
        }
    }
};

