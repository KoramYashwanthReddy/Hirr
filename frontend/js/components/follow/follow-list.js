import { followApi } from './follow-api.js';
import { ProfileCard } from './profile-card.js';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

/**
 * Reusable Followers and Following List Component with Backend Pagination, Search & Authorization States
 */
export class FollowList {
    /**
     * @param {HTMLElement|string} container - Mount point
     * @param {Object} options
     * @param {'followers'|'following'} [options.type='followers'] - List mode
     * @param {'USER'|'COMPANY'} options.targetType - Target type
     * @param {number|string} options.targetId - Target ID
     * @param {'USER'|'COMPANY'|null} [options.filterType=null] - Optional filter for following list
     * @param {number} [options.pageSize=20] - Page size (1..100)
     * @param {boolean} [options.enableSearch=true] - Whether to show search filter
     * @param {'card'|'row'} [options.cardLayout='card'] - Profile card layout
     * @param {number|string|null} [options.actingAsCompanyId=null] - Acting company ID
     * @param {string|null} [options.emptyTitle=null] - Custom empty state title
     * @param {string|null} [options.emptyMessage=null] - Custom empty state message
     * @param {Function|null} [options.onItemFollowChange=null] - Callback when an item's follow state changes
     */
    constructor(container, options = {}) {
        this.container = typeof container === 'string' ? document.querySelector(container) : container;
        if (!this.container) {
            throw new Error('FollowList: container element not found');
        }

        this.options = {
            type: 'followers',
            targetType: 'USER',
            targetId: null,
            filterType: null,
            pageSize: 20,
            enableSearch: true,
            cardLayout: 'card',
            actingAsCompanyId: null,
            emptyTitle: null,
            emptyMessage: null,
            onItemFollowChange: null,
            ...options
        };

        this.type = this.options.type;
        this.targetType = String(this.options.targetType).toUpperCase();
        this.targetId = Number(this.options.targetId);
        this.pageSize = Math.min(100, Math.max(1, Number(this.options.pageSize) || 20));

        this.currentPage = 0;
        this.totalPages = 0;
        this.totalElements = 0;
        this.isLastPage = true;
        this.searchQuery = '';
        this.searchDebounceTimer = null;

        this.items = [];
        this.seenIds = new Set();
        this.cardInstances = [];

        this.isLoadingInitial = false;
        this.isLoadingMore = false;
        this.errorState = null; // null | { status, message, isPrivate }

        this.buildLayout();
        this.loadInitial();
    }

    buildLayout() {
        this.container.innerHTML = `
            <div class="hirr-follow-list-root">
                ${this.options.enableSearch ? `
                    <div class="hirr-follow-list-search-wrap">
                        <div class="hirr-follow-search-input-box">
                            <svg class="hirr-follow-search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                                <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
                            </svg>
                            <input type="text" class="hirr-follow-search-input" 
                                   placeholder="Search by name, headline or location..." 
                                   aria-label="Search ${this.type}" 
                                   maxlength="100" />
                            <button type="button" class="hirr-follow-search-clear" aria-label="Clear search" style="display:none;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                                    <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
                                </svg>
                            </button>
                        </div>
                    </div>
                ` : ''}

                <div class="hirr-follow-list-meta" style="display:none;" aria-live="polite">
                    <span class="hirr-follow-list-count"></span>
                </div>

                <div class="hirr-follow-list-grid hirr-follow-list-grid--${this.options.cardLayout}" role="region" aria-label="${this.type} list"></div>

                <div class="hirr-follow-list-footer">
                    <button type="button" class="hirr-follow-load-more-btn" style="display:none;">
                        <span class="hirr-load-more-label">Load more</span>
                        <svg class="hirr-load-more-spinner" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="display:none;">
                            <path d="M21 12a9 9 0 1 1-6.219-8.56"/>
                        </svg>
                    </button>
                </div>
            </div>
        `;

        this.gridEl = this.container.querySelector('.hirr-follow-list-grid');
        this.metaEl = this.container.querySelector('.hirr-follow-list-meta');
        this.countEl = this.container.querySelector('.hirr-follow-list-count');
        this.loadMoreBtn = this.container.querySelector('.hirr-follow-load-more-btn');
        this.searchInput = this.container.querySelector('.hirr-follow-search-input');
        this.clearSearchBtn = this.container.querySelector('.hirr-follow-search-clear');

        if (this.searchInput) {
            this.searchInput.addEventListener('input', (e) => {
                const query = e.target.value;
                if (this.clearSearchBtn) {
                    this.clearSearchBtn.style.display = query ? 'inline-flex' : 'none';
                }
                clearTimeout(this.searchDebounceTimer);
                this.searchDebounceTimer = setTimeout(() => {
                    this.searchQuery = query.trim();
                    this.loadInitial();
                }, 300);
            });
        }

        if (this.clearSearchBtn) {
            this.clearSearchBtn.addEventListener('click', () => {
                if (this.searchInput) {
                    this.searchInput.value = '';
                    this.searchInput.focus();
                }
                this.clearSearchBtn.style.display = 'none';
                this.searchQuery = '';
                this.loadInitial();
            });
        }

        if (this.loadMoreBtn) {
            this.loadMoreBtn.addEventListener('click', () => {
                if (!this.isLoadingMore && !this.isLastPage) {
                    this.loadMore();
                }
            });
        }
    }

    async loadInitial() {
        this.currentPage = 0;
        this.items = [];
        this.seenIds.clear();
        this.clearCardInstances();
        this.isLoadingInitial = true;
        this.errorState = null;
        this.renderState();

        try {
            const pageData = await this.fetchPage(0);
            this.handlePageResponse(pageData, false);
        } catch (err) {
            this.handleError(err);
        } finally {
            this.isLoadingInitial = false;
            this.renderState();
        }
    }

    async loadMore() {
        if (this.isLoadingMore || this.isLastPage) return;
        this.isLoadingMore = true;
        this.updateLoadMoreButtonState();

        try {
            const nextPage = this.currentPage + 1;
            const pageData = await this.fetchPage(nextPage);
            this.handlePageResponse(pageData, true);
        } catch (err) {
            console.error('[FollowList] Load more failed:', err);
        } finally {
            this.isLoadingMore = false;
            this.updateLoadMoreButtonState();
        }
    }

    async fetchPage(pageNumber) {
        if (this.type === 'following') {
            return await followApi.getFollowing(this.targetType, this.targetId, {
                filterType: this.options.filterType,
                page: pageNumber,
                size: this.pageSize,
                query: this.searchQuery
            });
        } else {
            return await followApi.getFollowers(this.targetType, this.targetId, {
                page: pageNumber,
                size: this.pageSize,
                query: this.searchQuery
            });
        }
    }

    handlePageResponse(pageData, isAppend) {
        if (!pageData) {
            this.items = [];
            this.isLastPage = true;
            return;
        }

        const newItems = Array.isArray(pageData.content) ? pageData.content : (Array.isArray(pageData) ? pageData : []);
        this.currentPage = Number(pageData.page ?? this.currentPage);
        this.totalPages = Number(pageData.totalPages ?? 1);
        this.totalElements = Number(pageData.totalElements ?? newItems.length);
        this.isLastPage = pageData.last !== undefined ? Boolean(pageData.last) : (this.currentPage + 1 >= this.totalPages);

        // Deduplicate
        for (const item of newItems) {
            const key = `${item.targetType || item.profileType || 'USER'}_${item.id}`;
            if (!this.seenIds.has(key)) {
                this.seenIds.add(key);
                this.items.push(item);
                if (isAppend) {
                    this.appendSingleCard(item);
                }
            }
        }

        if (!isAppend) {
            this.renderCards();
        }

        this.updateMetaCount();
        this.updateLoadMoreButtonState();
    }

    handleError(err) {
        console.warn('[FollowList] Fetch error:', err);
        const status = err ? err.status : 0;
        const message = err ? err.message : 'Unable to connect to server';

        if (status === 403) {
            this.errorState = {
                status: 403,
                isPrivate: true,
                message: 'This user has set their profile visibility to private. Only the profile owner and administrators can view this list.'
            };
        } else if (status === 401) {
            this.errorState = {
                status: 401,
                message: 'Authentication required to view this relationship list. Please sign in to proceed.'
            };
        } else {
            this.errorState = {
                status,
                message: message || 'Failed to load relationship list. Please try again.'
            };
        }
    }

    renderState() {
        if (this.isLoadingInitial) {
            this.gridEl.innerHTML = this.getSkeletonMarkup();
            if (this.loadMoreBtn) this.loadMoreBtn.style.display = 'none';
            if (this.metaEl) this.metaEl.style.display = 'none';
            return;
        }

        if (this.errorState) {
            this.renderError();
            if (this.loadMoreBtn) this.loadMoreBtn.style.display = 'none';
            if (this.metaEl) this.metaEl.style.display = 'none';
            return;
        }

        if (this.items.length === 0) {
            this.renderEmpty();
            if (this.loadMoreBtn) this.loadMoreBtn.style.display = 'none';
            if (this.metaEl) this.metaEl.style.display = 'none';
            return;
        }

        this.updateLoadMoreButtonState();
    }

    renderCards() {
        this.gridEl.innerHTML = '';
        this.clearCardInstances();

        for (const item of this.items) {
            this.appendSingleCard(item);
        }
    }

    appendSingleCard(item) {
        const cardContainer = document.createElement('div');
        cardContainer.className = 'hirr-follow-list-item-wrapper';
        this.gridEl.appendChild(cardContainer);

        const card = new ProfileCard(cardContainer, item, {
            layout: this.options.cardLayout,
            actingAsCompanyId: this.options.actingAsCompanyId,
            onFollowChange: (status) => {
                if (typeof this.options.onItemFollowChange === 'function') {
                    this.options.onItemFollowChange(status);
                }
            }
        });
        this.cardInstances.push(card);
    }

    renderEmpty() {
        const isSearch = Boolean(this.searchQuery);
        let title, desc;

        if (isSearch) {
            title = 'No matches found';
            desc = `No results found for "${escapeHtml(this.searchQuery)}". Try checking for spelling or searching for a different keyword.`;
        } else if (this.type === 'following') {
            title = this.options.emptyTitle || 'Not following anyone yet';
            desc = this.options.emptyMessage || 'When this profile follows other professionals or companies, they will appear here.';
        } else {
            title = this.options.emptyTitle || 'No followers yet';
            desc = this.options.emptyMessage || 'When other members follow this profile, they will appear in this list.';
        }

        this.gridEl.innerHTML = `
            <div class="hirr-empty-state">
                <div class="hirr-empty-icon" aria-hidden="true">
                    <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
                        <circle cx="12" cy="12" r="10"/><path d="M8 12h8"/><path d="M12 8v8"/>
                    </svg>
                </div>
                <h3 class="hirr-empty-title">${title}</h3>
                <p class="hirr-empty-desc">${desc}</p>
            </div>
        `;
    }

    renderError() {
        const isPrivate = this.errorState.isPrivate;
        const iconSvg = isPrivate
            ? `<svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>`
            : `<svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>`;

        const title = isPrivate ? 'Private Profile' : 'Unable to Load List';

        this.gridEl.innerHTML = `
            <div class="hirr-error-state ${isPrivate ? 'hirr-error-state--private' : ''}">
                <div class="hirr-error-icon" aria-hidden="true">${iconSvg}</div>
                <h3 class="hirr-error-title">${title}</h3>
                <p class="hirr-error-desc">${escapeHtml(this.errorState.message)}</p>
                ${!isPrivate ? `
                    <button type="button" class="hirr-retry-btn" onclick="this.closest('.hirr-follow-list-root').parentElement.__followList.loadInitial()">
                        Retry
                    </button>
                ` : ''}
            </div>
        `;

        this.container.__followList = this;
    }

    getSkeletonMarkup() {
        const count = Math.min(6, this.pageSize);
        let items = '';
        for (let i = 0; i < count; i++) {
            items += `
                <div class="hirr-profile-card-skeleton" aria-hidden="true">
                    <div class="hirr-skeleton-avatar"></div>
                    <div class="hirr-skeleton-line hirr-skeleton-line--title"></div>
                    <div class="hirr-skeleton-line hirr-skeleton-line--sub"></div>
                    <div class="hirr-skeleton-line hirr-skeleton-line--btn"></div>
                </div>
            `;
        }
        return items;
    }

    updateMetaCount() {
        if (!this.metaEl || !this.countEl) return;
        if (this.totalElements > 0) {
            this.metaEl.style.display = 'block';
            const label = this.type === 'following' ? 'following' : 'followers';
            this.countEl.textContent = `${this.totalElements.toLocaleString()} ${label}`;
        } else {
            this.metaEl.style.display = 'none';
        }
    }

    updateLoadMoreButtonState() {
        if (!this.loadMoreBtn) return;
        const spinner = this.loadMoreBtn.querySelector('.hirr-load-more-spinner');
        const label = this.loadMoreBtn.querySelector('.hirr-load-more-label');

        if (this.isLastPage || this.items.length === 0 || this.errorState) {
            this.loadMoreBtn.style.display = 'none';
            return;
        }

        this.loadMoreBtn.style.display = 'inline-flex';
        this.loadMoreBtn.disabled = this.isLoadingMore;

        if (this.isLoadingMore) {
            if (spinner) spinner.style.display = 'inline-block';
            if (label) label.textContent = 'Loading...';
        } else {
            if (spinner) spinner.style.display = 'none';
            if (label) label.textContent = 'Load more';
        }
    }

    clearCardInstances() {
        for (const card of this.cardInstances) {
            try {
                card.destroy();
            } catch {}
        }
        this.cardInstances = [];
    }

    destroy() {
        clearTimeout(this.searchDebounceTimer);
        this.clearCardInstances();
        if (this.container) {
            delete this.container.__followList;
            this.container.innerHTML = '';
        }
    }
}

/**
 * Convenience helper to mount FollowList
 */
export function initFollowList(container, options) {
    return new FollowList(container, options);
}
