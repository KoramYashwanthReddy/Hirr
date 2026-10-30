import { FollowList } from './follow-list.js';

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
 * Reusable Relationship List Modal Dialog (Followers / Following)
 * Provides accessible, keyboard-operable, tabbed browsing for personal and company relationships.
 */
export class RelationshipModal {
    /**
     * @param {Object} options
     * @param {'USER'|'COMPANY'} options.targetType - Target identity type
     * @param {number|string} options.targetId - Target identity ID
     * @param {string} [options.targetName='Profile'] - Target display name
     * @param {'followers'|'following'} [options.initialTab='followers'] - Starting tab
     * @param {HTMLElement|null} [options.triggerElement=null] - Element to return focus to on close
     * @param {Function|null} [options.onClose=null] - Optional close callback
     */
    constructor(options = {}) {
        this.options = {
            targetType: 'USER',
            targetId: null,
            targetName: 'Profile',
            initialTab: 'followers',
            triggerElement: null,
            onClose: null,
            ...options
        };

        this.targetType = String(this.options.targetType).toUpperCase();
        this.targetId = Number(this.options.targetId);
        this.targetName = this.options.targetName || (this.targetType === 'COMPANY' ? 'Company' : 'Profile');
        this.currentTab = this.options.initialTab === 'following' ? 'following' : 'followers';

        this.backdropEl = null;
        this.activeListInstance = null;
        this.previousActiveElement = this.options.triggerElement || document.activeElement;

        this.render();
        this.bindEvents();
        this.loadTab(this.currentTab);
    }

    render() {
        // Remove existing relationship modal if present
        const existing = document.getElementById('hirr-relationship-modal-root');
        if (existing) {
            existing.remove();
        }

        const backdrop = document.createElement('div');
        backdrop.id = 'hirr-relationship-modal-root';
        backdrop.className = 'hirr-relationship-modal-backdrop';
        backdrop.setAttribute('role', 'dialog');
        backdrop.setAttribute('aria-modal', 'true');
        backdrop.setAttribute('aria-labelledby', 'hirr-modal-title');

        backdrop.innerHTML = `
            <div class="hirr-relationship-modal-container">
                <!-- Header -->
                <div class="hirr-relationship-modal-header">
                    <div class="hirr-modal-header-text">
                        <h2 class="hirr-relationship-modal-title" id="hirr-modal-title">${escapeHtml(this.targetName)}'s Network</h2>
                    </div>
                    <button type="button" class="hirr-relationship-modal-close" aria-label="Close dialog">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
                        </svg>
                    </button>
                </div>

                <!-- Tabs -->
                <div class="hirr-relationship-modal-tabs" role="tablist" aria-label="Relationship views">
                    <button type="button" class="hirr-relationship-tab-btn ${this.currentTab === 'followers' ? 'active' : ''}" 
                            data-tab="followers" role="tab" aria-selected="${this.currentTab === 'followers'}" id="hirr-tab-followers">
                        Followers
                    </button>
                    ${(this.targetType === 'USER' || this.options.showFollowingTab !== false) ? `
                        <button type="button" class="hirr-relationship-tab-btn ${this.currentTab === 'following' ? 'active' : ''}" 
                                data-tab="following" role="tab" aria-selected="${this.currentTab === 'following'}" id="hirr-tab-following">
                            Following
                        </button>
                    ` : ''}
                </div>

                <!-- Body (Mounts FollowList) -->
                <div class="hirr-relationship-modal-body" id="hirr-modal-list-mount"></div>
            </div>
        `;

        document.body.appendChild(backdrop);
        this.backdropEl = backdrop;

        // Force reflow and add active class for animation
        requestAnimationFrame(() => {
            backdrop.classList.add('visible');
            const closeBtn = backdrop.querySelector('.hirr-relationship-modal-close');
            if (closeBtn) closeBtn.focus();
        });
    }

    bindEvents() {
        if (!this.backdropEl) return;

        // Backdrop click -> close
        this.backdropEl.addEventListener('click', (e) => {
            if (e.target === this.backdropEl) {
                this.close();
            }
        });

        // Close button click -> close
        const closeBtn = this.backdropEl.querySelector('.hirr-relationship-modal-close');
        if (closeBtn) {
            closeBtn.addEventListener('click', () => this.close());
        }

        // Tab buttons
        const tabBtns = this.backdropEl.querySelectorAll('.hirr-relationship-tab-btn');
        tabBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                const tab = btn.getAttribute('data-tab');
                if (tab && tab !== this.currentTab) {
                    this.switchTab(tab);
                }
            });
        });

        // Keyboard handler (Escape key)
        this.keyHandler = (e) => {
            if (e.key === 'Escape') {
                e.preventDefault();
                this.close();
            }
        };
        document.addEventListener('keydown', this.keyHandler);
    }

    switchTab(tab) {
        this.currentTab = tab;
        const tabBtns = this.backdropEl.querySelectorAll('.hirr-relationship-tab-btn');
        tabBtns.forEach(btn => {
            const isSelected = btn.getAttribute('data-tab') === tab;
            btn.classList.toggle('active', isSelected);
            btn.setAttribute('aria-selected', String(isSelected));
        });
        this.loadTab(tab);
    }

    loadTab(tab) {
        const mount = this.backdropEl.querySelector('#hirr-modal-list-mount');
        if (!mount) return;

        if (this.activeListInstance) {
            this.activeListInstance.destroy();
            this.activeListInstance = null;
        }

        mount.innerHTML = '';

        this.activeListInstance = new FollowList(mount, {
            type: tab,
            targetType: this.targetType,
            targetId: this.targetId,
            pageSize: 20,
            enableSearch: true,
            cardLayout: 'row' // Use row layout inside modal for compact browsing
        });
    }

    close() {
        if (!this.backdropEl) return;

        document.removeEventListener('keydown', this.keyHandler);

        if (this.activeListInstance) {
            this.activeListInstance.destroy();
            this.activeListInstance = null;
        }

        this.backdropEl.classList.remove('visible');
        setTimeout(() => {
            if (this.backdropEl) {
                this.backdropEl.remove();
                this.backdropEl = null;
            }
            if (this.previousActiveElement && typeof this.previousActiveElement.focus === 'function') {
                this.previousActiveElement.focus();
            }
            if (typeof this.options.onClose === 'function') {
                this.options.onClose();
            }
        }, 150);
    }
}

/**
 * Convenience helper to open the relationship modal dialog
 */
export function openRelationshipModal(options) {
    return new RelationshipModal(options);
}
