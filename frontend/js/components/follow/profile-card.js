import { FollowButton } from './follow-button.js';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getInitials(name) {
    if (!name) return 'H';
    const clean = String(name).replace(/<[^>]*>/g, '').trim();
    if (!clean) return 'H';
    const parts = clean.split(/\s+/).filter(Boolean);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return clean.substring(0, 2).toUpperCase();
}

/**
 * Reusable Profile Summary Card Component (Personal and Company identities)
 */
export class ProfileCard {
    /**
     * @param {HTMLElement|string} container - Mount point
     * @param {Object} profile - FollowerUserResponse object from backend
     * @param {Object} [options]
     * @param {'card'|'row'} [options.layout='card'] - 'card' for grid card, 'row' for list item
     * @param {boolean} [options.showFollowButton=true] - Whether to render follow button
     * @param {number|string|null} [options.actingAsCompanyId=null] - Acting company ID
     * @param {Function|null} [options.onFollowChange=null] - Follow change callback
     */
    constructor(container, profile, options = {}) {
        this.container = typeof container === 'string' ? document.querySelector(container) : container;
        if (!this.container) {
            throw new Error('ProfileCard: container element not found');
        }

        this.profile = profile || {};
        this.options = {
            layout: 'card',
            showFollowButton: true,
            actingAsCompanyId: null,
            onFollowChange: null,
            ...options
        };

        this.followButtonInstance = null;
        this.render();
    }

    render() {
        const id = this.profile.id;
        const name = this.profile.name || this.profile.fullName || 'Member';
        const headline = this.profile.headline || '';
        const location = this.profile.location || 'Global';
        const avatarUrl = this.profile.avatarUrl || null;
        const isFollowing = Boolean(this.profile.isFollowing);

        // Determine if company or user
        const isCompany = this.profile.targetType === 'COMPANY' || this.profile.profileType === 'COMPANY';
        const targetType = isCompany ? 'COMPANY' : 'USER';

        const profileUrl = isCompany
            ? `/app/user/view-company/view-company.html?id=${id}`
            : `/app/user/view-profile/view-profile.html?id=${id}`;

        const initials = getInitials(name);
        const cardEl = document.createElement('article');
        cardEl.className = `hirr-profile-card hirr-profile-card--${this.options.layout} hirr-profile-card--${targetType.toLowerCase()}`;
        cardEl.setAttribute('data-id', id);
        cardEl.setAttribute('data-type', targetType);

        const avatarMarkup = avatarUrl
            ? `<img class="hirr-avatar-img" src="${escapeHtml(avatarUrl)}" alt="${escapeHtml(name)}" loading="lazy" />`
            : `<span class="hirr-avatar-initials" aria-hidden="true">${escapeHtml(initials)}</span>`;

        let badgeText = isCompany ? 'Company' : 'Professional';
        if (!isCompany && this.profile.role) {
            if (this.profile.role === 'RECRUITER') badgeText = 'Recruiter';
            else if (this.profile.role === 'HIRING_MANAGER') badgeText = 'Hiring Manager';
        }

        if (this.options.layout === 'row') {
            cardEl.innerHTML = `
                <div class="hirr-card-row-start">
                    <a href="${profileUrl}" class="hirr-avatar-link" aria-label="${escapeHtml(name)} profile">
                        <div class="hirr-avatar ${isCompany ? 'hirr-avatar--square' : 'hirr-avatar--circle'}">
                            ${avatarMarkup}
                        </div>
                    </a>
                    <div class="hirr-card-details">
                        <div class="hirr-card-header-line">
                            <a href="${profileUrl}" class="hirr-profile-name">${escapeHtml(name)}</a>
                            <span class="hirr-profile-badge">${badgeText}</span>
                        </div>
                        ${headline ? `<p class="hirr-profile-headline" title="${escapeHtml(headline)}">${escapeHtml(headline)}</p>` : ''}
                        <div class="hirr-profile-location">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                                <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>
                            </svg>
                            <span>${escapeHtml(location)}</span>
                        </div>
                    </div>
                </div>
                <div class="hirr-card-actions" data-button-mount></div>
            `;
        } else {
            // Default 'card' grid layout
            cardEl.innerHTML = `
                <div class="hirr-card-top">
                    <a href="${profileUrl}" class="hirr-avatar-link" aria-label="${escapeHtml(name)} profile">
                        <div class="hirr-avatar ${isCompany ? 'hirr-avatar--square' : 'hirr-avatar--circle'}">
                            ${avatarMarkup}
                        </div>
                    </a>
                    <span class="hirr-profile-badge">${badgeText}</span>
                </div>
                <div class="hirr-card-details">
                    <a href="${profileUrl}" class="hirr-profile-name" title="${escapeHtml(name)}">${escapeHtml(name)}</a>
                    <p class="hirr-profile-headline" title="${escapeHtml(headline || 'HirrApp Member')}">
                        ${escapeHtml(headline || 'HirrApp Member')}
                    </p>
                    <div class="hirr-profile-location">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                            <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>
                        </svg>
                        <span>${escapeHtml(location)}</span>
                    </div>
                    ${this.profile.recommendationReason ? `
                    <div class="hirr-rec-reason" style="margin-top: 6px; font-size: 11.5px; color: #0A66C2; background: rgba(10, 102, 194, 0.08); padding: 3px 8px; border-radius: 12px; display: inline-flex; align-items: center; gap: 4px; max-width: 100%; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;" title="${escapeHtml(this.profile.recommendationReason)}">
                        <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"/></svg>
                        <span style="overflow: hidden; text-overflow: ellipsis;">${escapeHtml(this.profile.recommendationReason)}</span>
                    </div>` : ''}
                    ${Array.isArray(this.profile.matchHighlights) && this.profile.matchHighlights.length > 0 ? `
                    <div class="hirr-rec-highlights" style="margin-top: 4px; display: flex; flex-wrap: wrap; gap: 4px;">
                        ${this.profile.matchHighlights.slice(0, 2).map(h => `<span style="font-size: 10.5px; color: #475569; background: #F1F5F9; padding: 2px 6px; border-radius: 4px;">${escapeHtml(h)}</span>`).join('')}
                    </div>` : ''}
                </div>
                <div class="hirr-card-actions" data-button-mount></div>
            `;
        }

        this.container.appendChild(cardEl);

        // Mount Follow Button if enabled
        if (this.options.showFollowButton) {
            const btnMount = cardEl.querySelector('[data-button-mount]');
            if (btnMount) {
                this.followButtonInstance = new FollowButton(btnMount, {
                    targetType,
                    targetId: id,
                    targetName: name,
                    actingAsCompanyId: this.options.actingAsCompanyId,
                    initialIsFollowing: isFollowing,
                    size: this.options.layout === 'row' ? 'sm' : 'md',
                    variant: 'pill',
                    showSelfBadge: true,
                    onStatusChange: (status) => {
                        this.profile.isFollowing = status.isFollowing;
                        if (typeof this.options.onFollowChange === 'function') {
                            this.options.onFollowChange({ profile: this.profile, ...status });
                        }
                    }
                });
            }
        }
    }

    destroy() {
        if (this.followButtonInstance) {
            this.followButtonInstance.destroy();
            this.followButtonInstance = null;
        }
    }
}

/**
 * Convenience helper to render a single profile card
 */
export function renderProfileCard(container, profile, options) {
    return new ProfileCard(container, profile, options);
}
