import { followApi } from './follow-api.js';

/**
 * Reusable Follower and Following Counts Component
 */
export class FollowCounts {
    /**
     * @param {HTMLElement|string} container - Element or selector
     * @param {Object} options
     * @param {'USER'|'COMPANY'} options.targetType - Target type
     * @param {number|string} options.targetId - Target ID
     * @param {'both'|'followers'|'following'} [options.mode='both'] - Display mode
     * @param {boolean} [options.compact=false] - Format large numbers compactly (e.g. 1.2K)
     * @param {string|null} [options.followersUrl=null] - Link for followers count
     * @param {string|null} [options.followingUrl=null] - Link for following count
     * @param {Object|null} [options.initialCounts=null] - Pre-fetched counts if available { followerCount, followingCount }
     * @param {Function|null} [options.onLoaded=null] - Callback when authoritative counts load
     */
    constructor(container, options = {}) {
        this.container = typeof container === 'string' ? document.querySelector(container) : container;
        if (!this.container) {
            throw new Error('FollowCounts: container element not found');
        }

        this.options = {
            targetType: 'USER',
            targetId: null,
            mode: 'both',
            compact: false,
            followersUrl: null,
            followingUrl: null,
            initialCounts: null,
            onLoaded: null,
            ...options
        };

        this.targetType = String(this.options.targetType).toUpperCase();
        this.targetId = Number(this.options.targetId);

        this.followerCount = null;
        this.followingCount = null;
        this.isLoading = true;
        this.isError = false;
        this.unsubscribeEvent = null;

        if (this.options.initialCounts) {
            this.followerCount = Number(this.options.initialCounts.followerCount ?? this.options.initialCounts.followersCount ?? 0);
            this.followingCount = Number(this.options.initialCounts.followingCount ?? 0);
            this.isLoading = false;
        }

        this.render();
        this.bindEvents();

        if (this.isLoading && this.targetId > 0) {
            this.fetchCounts();
        }
    }

    async fetchCounts() {
        try {
            this.isLoading = true;
            this.isError = false;
            this.render();

            const counts = await followApi.getCounts(this.targetType, this.targetId);
            if (counts) {
                this.followerCount = Number(counts.followerCount ?? 0);
                this.followingCount = Number(counts.followingCount ?? 0);
            }
            this.isLoading = false;
            this.render();

            if (typeof this.options.onLoaded === 'function') {
                this.options.onLoaded({
                    followerCount: this.followerCount,
                    followingCount: this.followingCount,
                    targetType: this.targetType,
                    targetId: this.targetId
                });
            }
        } catch (err) {
            console.warn(`[FollowCounts] Failed to load counts for ${this.targetType} ${this.targetId}:`, err);
            this.isLoading = false;
            this.isError = true;
            this.render();
        }
    }

    bindEvents() {
        this.container.addEventListener('click', (e) => {
            const btn = e.target.closest('.hirr-count-item--btn');
            if (!btn) return;
            const action = btn.getAttribute('data-action');
            if (action === 'open-followers' && typeof this.options.onFollowersClick === 'function') {
                e.preventDefault();
                this.options.onFollowersClick();
            } else if (action === 'open-following' && typeof this.options.onFollowingClick === 'function') {
                e.preventDefault();
                this.options.onFollowingClick();
            }
        });

        // Listen to relationship changes in real time
        this.unsubscribeEvent = followApi.on('follow-changed', (event) => {
            if (event.targetType === this.targetType && Number(event.targetId) === this.targetId) {
                if (event.followerCount !== undefined && event.followerCount !== null) {
                    this.followerCount = Number(event.followerCount);
                } else if (this.followerCount !== null) {
                    // Authoritative delta when count not provided directly
                    if (event.isFollowing) {
                        this.followerCount += 1;
                    } else {
                        this.followerCount = Math.max(0, this.followerCount - 1);
                    }
                }

                if (event.followingCount !== undefined && event.followingCount !== null) {
                    this.followingCount = Number(event.followingCount);
                }

                this.render();
            }
        });
    }

    formatCount(num) {
        if (num === null || num === undefined) return '';
        if (!this.options.compact) {
            return Number(num).toLocaleString();
        }
        if (num >= 1000000) {
            return (num / 1000000).toFixed(1).replace(/\.0$/, '') + 'M';
        }
        if (num >= 1000) {
            return (num / 1000).toFixed(1).replace(/\.0$/, '') + 'K';
        }
        return String(num);
    }

    render() {
        this.container.innerHTML = '';
        const wrapper = document.createElement('div');
        wrapper.className = 'hirr-follow-counts';
        wrapper.setAttribute('aria-live', 'polite');

        if (this.isLoading) {
            wrapper.classList.add('hirr-follow-counts--loading');
            wrapper.innerHTML = `
                <span class="hirr-count-skeleton" aria-hidden="true">&nbsp;</span>
                <span class="hirr-count-skeleton hirr-count-skeleton--sm" aria-hidden="true">&nbsp;</span>
            `;
            this.container.appendChild(wrapper);
            return;
        }

        if (this.isError) {
            wrapper.classList.add('hirr-follow-counts--error');
            wrapper.innerHTML = `<span class="hirr-count-unavailable">Counts unavailable</span>`;
            this.container.appendChild(wrapper);
            return;
        }

        const showFollowers = this.options.mode === 'both' || this.options.mode === 'followers';
        const showFollowing = (this.options.mode === 'both' || this.options.mode === 'following') && 
            (this.targetType !== 'COMPANY' || Boolean(this.options.showCompanyFollowing));

        const fragments = [];

        if (showFollowers && this.followerCount !== null) {
            const formatted = this.formatCount(this.followerCount);
            const label = this.followerCount === 1 ? 'follower' : 'followers';
            if (this.options.followersUrl) {
                fragments.push(`
                    <a href="${this.options.followersUrl}" class="hirr-count-item hirr-count-item--link">
                        <strong class="hirr-count-num">${formatted}</strong>
                        <span class="hirr-count-label">${label}</span>
                    </a>
                `);
            } else if (typeof this.options.onFollowersClick === 'function') {
                fragments.push(`
                    <button type="button" class="hirr-count-item hirr-count-item--btn" data-action="open-followers" aria-label="${formatted} ${label}. Click to view followers list.">
                        <strong class="hirr-count-num">${formatted}</strong>
                        <span class="hirr-count-label">${label}</span>
                    </button>
                `);
            } else {
                fragments.push(`
                    <span class="hirr-count-item">
                        <strong class="hirr-count-num">${formatted}</strong>
                        <span class="hirr-count-label">${label}</span>
                    </span>
                `);
            }
        }

        if (showFollowing && this.followingCount !== null) {
            const formatted = this.formatCount(this.followingCount);
            if (this.options.followingUrl) {
                fragments.push(`
                    <a href="${this.options.followingUrl}" class="hirr-count-item hirr-count-item--link">
                        <strong class="hirr-count-num">${formatted}</strong>
                        <span class="hirr-count-label">following</span>
                    </a>
                `);
            } else if (typeof this.options.onFollowingClick === 'function') {
                fragments.push(`
                    <button type="button" class="hirr-count-item hirr-count-item--btn" data-action="open-following" aria-label="${formatted} following. Click to view following list.">
                        <strong class="hirr-count-num">${formatted}</strong>
                        <span class="hirr-count-label">following</span>
                    </button>
                `);
            } else {
                fragments.push(`
                    <span class="hirr-count-item">
                        <strong class="hirr-count-num">${formatted}</strong>
                        <span class="hirr-count-label">following</span>
                    </span>
                `);
            }
        }

        wrapper.innerHTML = fragments.join('<span class="hirr-count-divider" aria-hidden="true">•</span>');
        this.container.appendChild(wrapper);
    }

    destroy() {
        if (this.unsubscribeEvent) {
            this.unsubscribeEvent();
            this.unsubscribeEvent = null;
        }
        if (this.container) {
            this.container.innerHTML = '';
        }
    }
}

/**
 * Convenience helper to mount FollowCounts
 */
export function initFollowCounts(container, options) {
    return new FollowCounts(container, options);
}
