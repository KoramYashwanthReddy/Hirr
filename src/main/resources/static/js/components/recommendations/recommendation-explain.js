import { apiClient } from '/js/core/api-client.js';

/**
 * Module 23: Recommendation Explainability & Match Reason UI Component.
 * Provides accessible "Why am I seeing this?" modal dialogs and factor breakdowns
 * grounded in authoritative backend evidence.
 */
export class RecommendationExplainModal {
    constructor() {
        this.modalEl = null;
        this.activeTrigger = null;
        this.init();
    }

    init() {
        if (typeof document === 'undefined') return;
        this.createModalDom();
        this.bindGlobalTriggers();
    }

    createModalDom() {
        if (document.getElementById('rec-explain-modal')) {
            this.modalEl = document.getElementById('rec-explain-modal');
            return;
        }

        const modal = document.createElement('div');
        modal.id = 'rec-explain-modal';
        modal.className = 'rec-explain-modal-backdrop';
        modal.setAttribute('role', 'dialog');
        modal.setAttribute('aria-modal', 'true');
        modal.setAttribute('aria-labelledby', 'rec-explain-title');
        modal.setAttribute('aria-hidden', 'true');
        modal.style.display = 'none';

        modal.innerHTML = `
            <div class="rec-explain-dialog" tabIndex="-1">
                <header class="rec-explain-header">
                    <div class="rec-explain-title-row">
                        <span class="rec-explain-icon" aria-hidden="true">💡</span>
                        <h2 id="rec-explain-title" class="rec-explain-title">Recommendation Match Reasons</h2>
                    </div>
                    <button type="button" class="rec-explain-close-btn" aria-label="Close match reason dialog">
                        &times;
                    </button>
                </header>
                <div class="rec-explain-body">
                    <div class="rec-explain-loading" style="display:none;" role="status">
                        <div class="rec-spinner" aria-hidden="true"></div>
                        <p>Analyzing recommendation evidence...</p>
                    </div>
                    <div class="rec-explain-error" style="display:none;" role="alert"></div>
                    <div class="rec-explain-content" style="display:none;">
                        <div class="rec-explain-headline-box">
                            <h3 class="rec-explain-headline" id="rec-headline-text"></h3>
                            <p class="rec-explain-summary" id="rec-summary-text"></p>
                        </div>
                        <div class="rec-explain-meta-row">
                            <span class="rec-meta-badge" id="rec-category-badge"></span>
                            <span class="rec-meta-score" id="rec-score-badge"></span>
                            <span class="rec-meta-version" id="rec-version-badge"></span>
                        </div>
                        <div class="rec-explain-factors-section">
                            <h4 class="rec-factors-heading">Contributing Factors & Evidence</h4>
                            <div class="rec-factors-list" id="rec-factors-container"></div>
                        </div>
                    </div>
                </div>
                <footer class="rec-explain-footer">
                    <small class="rec-fairness-notice">
                        HirrApp Explainable AI: Missing profile items are marked Unverified and never penalized as incompetence. Explanations never use protected personal characteristics.
                    </small>
                </footer>
            </div>
        `;

        document.body.appendChild(modal);
        this.modalEl = modal;

        // Bind backdrop and close button
        modal.querySelector('.rec-explain-close-btn').addEventListener('click', () => this.close());
        modal.addEventListener('click', (e) => {
            if (e.target === modal) this.close();
        });

        // Escape key handling
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && this.isOpen()) {
                this.close();
            }
        });
    }

    bindGlobalTriggers(root = document) {
        const triggers = root.querySelectorAll('[data-explain-target-id]');
        triggers.forEach(trigger => {
            if (trigger._explainBound) return;
            trigger._explainBound = true;
            trigger.addEventListener('click', (e) => {
                e.preventDefault();
                const targetId = trigger.getAttribute('data-explain-target-id');
                const category = trigger.getAttribute('data-explain-category') || 'JOBS';
                const jobId = trigger.getAttribute('data-explain-job-id'); // for candidate-job matching
                this.open({ targetId, category, jobId, triggerEl: trigger });
            });
        });
    }

    async open({ targetId, category = 'JOBS', jobId = null, triggerEl = null }) {
        if (!this.modalEl) this.createModalDom();
        this.activeTrigger = triggerEl;

        this.modalEl.style.display = 'flex';
        this.modalEl.setAttribute('aria-hidden', 'false');
        document.body.classList.add('rec-modal-open');

        const dialog = this.modalEl.querySelector('.rec-explain-dialog');
        dialog.focus();

        const loadingEl = this.modalEl.querySelector('.rec-explain-loading');
        const errorEl = this.modalEl.querySelector('.rec-explain-error');
        const contentEl = this.modalEl.querySelector('.rec-explain-content');

        loadingEl.style.display = 'block';
        errorEl.style.display = 'none';
        contentEl.style.display = 'none';

        try {
            let explanation;
            if (jobId) {
                // Candidate-to-job matching reason
                const response = await apiClient.request('/api/v1/recommendations/explain/candidate-match', {
                    method: 'POST',
                    body: { candidateId: parseInt(targetId, 10), jobId: parseInt(jobId, 10) }
                });
                explanation = response.data;
            } else {
                // Recommendation explanation
                const response = await apiClient.request(`/api/v1/recommendations/explain?targetId=${targetId}&category=${category}`);
                explanation = response.data;
            }

            this.renderExplanation(explanation);
            loadingEl.style.display = 'none';
            contentEl.style.display = 'block';
        } catch (err) {
            loadingEl.style.display = 'none';
            errorEl.style.display = 'block';
            errorEl.textContent = err.message || 'Unable to retrieve match explanation. Please try again.';
        }
    }

    renderExplanation(data) {
        if (!data) return;

        const headlineEl = this.modalEl.querySelector('#rec-headline-text');
        const summaryEl = this.modalEl.querySelector('#rec-summary-text');
        const categoryBadge = this.modalEl.querySelector('#rec-category-badge');
        const scoreBadge = this.modalEl.querySelector('#rec-score-badge');
        const versionBadge = this.modalEl.querySelector('#rec-version-badge');
        const factorsContainer = this.modalEl.querySelector('#rec-factors-container');

        headlineEl.textContent = data.headline || 'Recommendation Details';
        summaryEl.textContent = data.detailedSummary || '';
        categoryBadge.textContent = data.category || 'RECOMMENDATION';
        scoreBadge.textContent = data.confidenceScore ? `Score: ${data.confidenceScore.toFixed(1)}` : '';
        versionBadge.textContent = data.algorithmVersion || 'v23.1';

        factorsContainer.innerHTML = '';
        if (data.factors && data.factors.length > 0) {
            data.factors.forEach(factor => {
                const card = document.createElement('div');
                card.className = `rec-factor-card status-${(factor.status || 'UNVERIFIED').toLowerCase()}`;
                
                const statusLabel = this.formatStatus(factor.status);
                const categoryLabel = this.formatCategory(factor.category);

                card.innerHTML = `
                    <div class="rec-factor-header">
                        <span class="rec-factor-name">${this.escapeHtml(factor.name)}</span>
                        <div class="rec-factor-badges">
                            <span class="badge-category">${categoryLabel}</span>
                            <span class="badge-status status-${(factor.status || 'UNVERIFIED').toLowerCase()}">${statusLabel}</span>
                        </div>
                    </div>
                    ${factor.evidence ? `<p class="rec-factor-evidence"><strong>Evidence:</strong> ${this.escapeHtml(factor.evidence)}</p>` : ''}
                    ${factor.missingOrUnverifiedNotes ? `<p class="rec-factor-unverified"><strong>Note:</strong> ${this.escapeHtml(factor.missingOrUnverifiedNotes)}</p>` : ''}
                `;
                factorsContainer.appendChild(card);
            });
        } else {
            factorsContainer.innerHTML = '<p class="rec-no-factors">No individual factor breakdown available for this opportunity.</p>';
        }
    }

    formatStatus(status) {
        switch (status) {
            case 'MATCHED': return '✓ Verified Match';
            case 'NOT_MATCHED': return '✗ Requirement Unmet';
            case 'UNVERIFIED': return '? Profile Unverified';
            case 'NOT_APPLICABLE': return '— N/A';
            default: return status || 'Unverified';
        }
    }

    formatCategory(category) {
        if (!category) return 'General';
        return category.replace(/_/g, ' ').toLowerCase()
            .replace(/\b\w/g, c => c.toUpperCase());
    }

    escapeHtml(str) {
        if (!str) return '';
        const div = document.createElement('div');
        div.textContent = str;
        return div.innerHTML;
    }

    close() {
        if (!this.modalEl) return;
        this.modalEl.style.display = 'none';
        this.modalEl.setAttribute('aria-hidden', 'true');
        document.body.classList.remove('rec-modal-open');
        if (this.activeTrigger && typeof this.activeTrigger.focus === 'function') {
            this.activeTrigger.focus();
        }
    }

    isOpen() {
        return this.modalEl && this.modalEl.style.display !== 'none';
    }
}

// Global instance initialization
export const recExplainModal = new RecommendationExplainModal();
