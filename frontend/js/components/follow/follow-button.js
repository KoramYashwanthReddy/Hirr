import { followApi } from './follow-api.js';

/**
 * Reusable Follow/Unfollow Button Component
 */
export class FollowButton {
    /**
     * @param {HTMLElement|string} container - Element or selector to mount the button into
     * @param {Object} options
     * @param {'USER'|'COMPANY'} options.targetType - Target identity type
     * @param {number|string} options.targetId - Target identity ID
     * @param {number|string|null} [options.actingAsCompanyId=null] - Acting company ID if acting on behalf of company
     * @param {string} [options.targetName=''] - Target display name for accessible aria-labels
     * @param {boolean|null} [options.initialIsFollowing=null] - Initial follow status if known
     * @param {boolean} [options.autoFetchStatus=false] - Whether to fetch follow status from API on mount
     * @param {'sm'|'md'|'lg'} [options.size='md'] - Button size
     * @param {'pill'|'primary'|'outline'} [options.variant='pill'] - Style variant
     * @param {boolean} [options.showSelfBadge=false] - Whether to render a "You" badge when viewer is target
     * @param {Function} [options.onStatusChange=null] - Callback triggered when follow state changes
     * @param {Function} [options.onAuthRequired=null] - Callback when unauthenticated user clicks button
     */
    constructor(container, options = {}) {
        this.container = typeof container === 'string' ? document.querySelector(container) : container;
        if (!this.container) {
            throw new Error(`FollowButton: container element not found`);
        }

        this.options = {
            targetType: 'USER',
            targetId: null,
            actingAsCompanyId: null,
            targetName: '',
            initialIsFollowing: null,
            autoFetchStatus: false,
            size: 'md',
            variant: 'pill',
            showSelfBadge: false,
            onStatusChange: null,
            onAuthRequired: null,
            ...options
        };

        this.targetType = String(this.options.targetType).toUpperCase();
        this.targetId = Number(this.options.targetId);
        this.actingAsCompanyId = this.options.actingAsCompanyId ? Number(this.options.actingAsCompanyId) : null;
        const rawTargetName = this.options.targetName || (this.targetType === 'COMPANY' ? 'Company' : 'User');
        this.targetName = String(rawTargetName).replace(/<[^>]*>/g, '').trim() || (this.targetType === 'COMPANY' ? 'Company' : 'User');

        this.isFollowing = this.options.initialIsFollowing === true;
        this.isLoading = false;
        this.isBusy = false;
        this.isSelf = followApi.isSelf(this.targetType, this.targetId, this.actingAsCompanyId);

        this.buttonEl = null;
        this.unsubscribeEvent = null;

        this.render();
        this.bindEvents();

        if (this.options.autoFetchStatus && !this.isSelf && this.options.initialIsFollowing === null) {
            this.fetchInitialStatus();
        }
    }

    render() {
        this.container.innerHTML = '';

        if (this.isSelf) {
            if (this.options.showSelfBadge) {
                const selfBadge = document.createElement('span');
                selfBadge.className = 'hirr-self-badge';
                selfBadge.textContent = 'You';
                selfBadge.setAttribute('aria-label', 'Your profile');
                this.container.appendChild(selfBadge);
            }
            return;
        }

        const btn = document.createElement('button');
        btn.type = 'button';
        btn.setAttribute('type', 'button');
        btn.className = this.getButtonClassList();
        btn.setAttribute('data-target-type', this.targetType);
        btn.setAttribute('data-target-id', this.targetId);
        btn.setAttribute('aria-pressed', String(this.isFollowing));
        btn.setAttribute('aria-busy', 'false');

        this.updateButtonContent(btn);
        this.buttonEl = btn;
        this.container.appendChild(btn);
    }

    getButtonClassList() {
        const classes = ['hirr-follow-btn', `hirr-follow-btn--${this.options.size}`, `hirr-follow-btn--${this.options.variant}`];
        if (this.isFollowing) {
            classes.push('hirr-follow-btn--following');
        } else {
            classes.push('hirr-follow-btn--follow');
        }
        if (this.isLoading || this.isBusy) {
            classes.push('hirr-follow-btn--loading');
        }
        return classes.join(' ');
    }

    updateButtonContent(btn = this.buttonEl) {
        if (!btn) return;

        btn.className = this.getButtonClassList();
        btn.setAttribute('aria-pressed', String(this.isFollowing));
        btn.setAttribute('aria-busy', String(this.isBusy || this.isLoading));

        if (this.isBusy || this.isLoading) {
            btn.innerHTML = `
                <svg class="hirr-follow-spinner" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
                    <path d="M21 12a9 9 0 1 1-6.219-8.56"/>
                </svg>
                <span class="hirr-follow-label">${this.isFollowing ? 'Updating...' : 'Following...'}</span>
            `;
            btn.disabled = true;
            return;
        }

        btn.disabled = false;

        if (this.isFollowing) {
            btn.setAttribute('aria-label', `Following ${this.targetName}. Click to unfollow.`);
            btn.innerHTML = `
                <svg class="hirr-follow-icon hirr-follow-icon-check" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
                    <polyline points="20 6 9 17 4 12"/>
                </svg>
                <span class="hirr-follow-label hirr-follow-label-default">Following</span>
                <span class="hirr-follow-label hirr-follow-label-hover">Unfollow</span>
            `;
        } else {
            btn.setAttribute('aria-label', `Follow ${this.targetName}`);
            btn.innerHTML = `
                <svg class="hirr-follow-icon hirr-follow-icon-plus" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
                    <line x1="12" y1="5" x2="12" y2="19"/>
                    <line x1="5" y1="12" x2="19" y2="12"/>
                </svg>
                <span class="hirr-follow-label">Follow</span>
            `;
        }
    }

    bindEvents() {
        if (this.isSelf) return;

        this.handleClick = this.handleClick.bind(this);
        this.container.addEventListener('click', (e) => {
            const btn = e.target.closest('.hirr-follow-btn');
            if (btn && btn === this.buttonEl) {
                this.handleClick(e);
            }
        });

        // Listen for global follow-changed events to keep all instances in sync
        this.unsubscribeEvent = followApi.on('follow-changed', (event) => {
            if (event.targetType === this.targetType && Number(event.targetId) === this.targetId) {
                if (this.isFollowing !== event.isFollowing) {
                    this.isFollowing = event.isFollowing;
                    this.updateButtonContent();
                }
            }
        });
    }

    async fetchInitialStatus() {
        if (!followApi.isAuthenticated()) return;
        try {
            this.isLoading = true;
            this.updateButtonContent();
            const status = await followApi.getStatus(this.targetType, this.targetId, this.actingAsCompanyId);
            this.isFollowing = Boolean(status && (status.isFollowing || status.following));
        } catch (err) {
            console.warn(`[FollowButton] Failed to fetch status for ${this.targetType} ${this.targetId}:`, err);
        } finally {
            this.isLoading = false;
            this.updateButtonContent();
        }
    }

    async handleClick(e) {
        if (e) e.preventDefault();

        // 1. Check busy state (prevent duplicate in-flight requests)
        if (this.isBusy || this.isLoading) {
            return;
        }

        // 2. Check authentication
        if (!followApi.isAuthenticated()) {
            if (typeof this.options.onAuthRequired === 'function') {
                this.options.onAuthRequired({ targetType: this.targetType, targetId: this.targetId });
                return;
            }

            // Check if there is an auth modal on the page
            const loginBtn = document.querySelector('[data-action="open-login"]');
            if (loginBtn) {
                loginBtn.click();
            } else {
                window.location.href = `/auth/login/?returnUrl=${encodeURIComponent(window.location.pathname + window.location.search)}`;
            }
            return;
        }

        // 3. Prevent self-follow
        if (this.isSelf) {
            return;
        }

        const previousState = this.isFollowing;
        this.isBusy = true;
        this.updateButtonContent();

        try {
            let responseData;
            if (previousState) {
                // Currently following -> Unfollow
                responseData = await followApi.unfollow(this.targetType, this.targetId, this.actingAsCompanyId);
                this.isFollowing = false;
            } else {
                // Currently not following -> Follow
                responseData = await followApi.follow(this.targetType, this.targetId, this.actingAsCompanyId);
                this.isFollowing = true;
            }

            this.updateButtonContent();

            if (typeof this.options.onStatusChange === 'function') {
                this.options.onStatusChange({
                    isFollowing: this.isFollowing,
                    targetType: this.targetType,
                    targetId: this.targetId,
                    data: responseData
                });
            }
        } catch (err) {
            console.error(`[FollowButton] Operation failed for ${this.targetType} ${this.targetId}:`, err);
            // Restore previous state upon failure
            this.isFollowing = previousState;
            this.updateButtonContent();
            this.showErrorFeedback(err);
        } finally {
            this.isBusy = false;
            this.updateButtonContent();
        }
    }

    showErrorFeedback(err) {
        const message = err && err.message ? err.message : 'Action failed. Please try again.';
        let toast = document.getElementById('hirr-follow-toast');
        if (!toast) {
            toast = document.createElement('div');
            toast.id = 'hirr-follow-toast';
            toast.className = 'hirr-follow-toast';
            toast.setAttribute('role', 'alert');
            toast.setAttribute('aria-live', 'assertive');
            document.body.appendChild(toast);
        }
        toast.textContent = message;
        toast.classList.add('visible');
        setTimeout(() => {
            toast.classList.remove('visible');
        }, 3500);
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
 * Convenience helper to mount a FollowButton
 */
export function initFollowButton(container, options) {
    return new FollowButton(container, options);
}
