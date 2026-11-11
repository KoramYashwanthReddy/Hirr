/**
 * Referral Lifecycle State Machine & Transition Validation Frontend Component
 */
const ReferralLifecycleUI = (() => {

    let currentSubmissionId = null;
    let currentVersion = 0;

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function getStateBadgeClass(state) {
        switch (state) {
            case 'DRAFT': return 'state-badge-draft';
            case 'SUBMITTED': return 'state-badge-submitted';
            case 'PENDING_CANDIDATE_ACTION': return 'state-badge-pending';
            case 'CANDIDATE_ACCEPTED': return 'state-badge-accepted';
            case 'ELIGIBILITY_PENDING': return 'state-badge-evaluating';
            case 'ELIGIBLE': return 'state-badge-eligible';
            case 'APPLICATION_LINKED': return 'state-badge-linked';
            case 'IN_RECRUITMENT': return 'state-badge-recruiting';
            case 'REQUIRES_REVIEW': return 'state-badge-review';
            case 'COMPLETED': return 'state-badge-completed';
            case 'DISQUALIFIED': return 'state-badge-disqualified';
            case 'EXPIRED': return 'state-badge-expired';
            case 'CANCELLED': return 'state-badge-cancelled';
            default: return 'state-badge-default';
        }
    }

    function renderStateCard(lifecycle) {
        if (!lifecycle) {
            return '<div class="alert alert-secondary" data-test="empty-state">No lifecycle data available</div>';
        }

        const badgeClass = getStateBadgeClass(lifecycle.currentState);
        const isTerm = lifecycle.isTerminal;

        return `
            <div class="lifecycle-card" data-test="lifecycle-card">
                <div class="lifecycle-card-header">
                    <span class="lifecycle-title font-weight-bold">Referral Lifecycle State</span>
                    <span class="state-pill ${badgeClass}" data-test="state-pill">
                        ${escapeHtml(lifecycle.currentState)}
                    </span>
                    ${isTerm ? '<span class="badge badge-dark terminal-tag" data-test="terminal-tag">Terminal State</span>' : ''}
                </div>
                <div class="lifecycle-meta mt-2">
                    <span class="meta-item"><strong>Submission ID:</strong> <code>#${lifecycle.submissionId}</code></span>
                    <span class="meta-item"><strong>Version:</strong> <code data-test="version-tag">v${lifecycle.version || 0}</code></span>
                    ${lifecycle.lastTransitionAt ? `<span class="meta-item"><strong>Last Updated:</strong> ${escapeHtml(lifecycle.lastTransitionAt)}</span>` : ''}
                    ${lifecycle.lastTransitionId ? `<span class="meta-item"><strong>Via:</strong> <code>${escapeHtml(lifecycle.lastTransitionId)}</code></span>` : ''}
                </div>
                ${lifecycle.lastTransitionReason ? `
                    <div class="last-reason-box mt-2" data-test="last-reason">
                        <small><strong>Note:</strong> ${escapeHtml(lifecycle.lastTransitionReason)}</small>
                    </div>
                ` : ''}
            </div>
        `;
    }

    function renderLifecycleTimeline(currentState) {
        const primarySteps = [
            'SUBMITTED',
            'CANDIDATE_ACCEPTED',
            'ELIGIBLE',
            'APPLICATION_LINKED',
            'IN_RECRUITMENT',
            'COMPLETED'
        ];

        const currentIndex = primarySteps.indexOf(currentState);
        const isSpecialState = currentIndex === -1;

        return `
            <div class="lifecycle-timeline-wrapper" data-test="lifecycle-timeline">
                <div class="timeline-steps">
                    ${primarySteps.map((step, idx) => {
                        let stepStatus = 'future';
                        if (!isSpecialState) {
                            if (idx < currentIndex) stepStatus = 'completed';
                            else if (idx === currentIndex) stepStatus = 'active';
                        }
                        return `
                            <div class="timeline-step step-${stepStatus}" data-test="step-${step.toLowerCase()}">
                                <div class="step-circle">${stepStatus === 'completed' ? '✓' : idx + 1}</div>
                                <div class="step-label">${step.replace(/_/g, ' ')}</div>
                            </div>
                        `;
                    }).join('')}
                </div>
                ${isSpecialState ? `
                    <div class="timeline-special-banner mt-3" data-test="special-state-banner">
                        <span class="badge badge-warning">Branch State: ${escapeHtml(currentState)}</span>
                    </div>
                ` : ''}
            </div>
        `;
    }

    function renderAvailableActions(transitions) {
        if (!transitions || transitions.length === 0) {
            return `
                <div class="no-actions-box text-muted" data-test="no-actions">
                    <p>No valid next transitions available for the current role or state.</p>
                </div>
            `;
        }

        return `
            <div class="available-actions-panel" data-test="actions-panel">
                <h5 class="actions-title">Permitted Next Actions</h5>
                <div class="actions-buttons-grid">
                    ${transitions.map(t => {
                        const disabled = !t.prerequisitesSatisfied;
                        const btnClass = t.targetState === 'DISQUALIFIED' || t.targetState === 'CANCELLED'
                            ? 'btn-outline-danger'
                            : (t.targetState === 'COMPLETED' ? 'btn-success' : 'btn-primary');

                        return `
                            <div class="action-btn-wrapper" data-test="action-wrapper">
                                <button class="btn btn-sm ${btnClass} btn-transition" 
                                        data-transition-id="${escapeHtml(t.transitionId)}"
                                        data-target-state="${escapeHtml(t.targetState || '')}"
                                        data-requires-reason="${t.requiresReason}"
                                        ${disabled ? 'disabled' : ''}
                                        data-test="btn-${t.transitionId}">
                                    ${escapeHtml(t.description || t.transitionId)}
                                </button>
                                ${disabled ? `
                                    <div class="prereq-error-text text-danger mt-1" data-test="prereq-error">
                                        <small>⚠️ ${escapeHtml(t.prerequisiteNotes || 'Prerequisites unresolved')}</small>
                                    </div>
                                ` : ''}
                            </div>
                        `;
                    }).join('')}
                </div>
            </div>
        `;
    }

    function renderTransitionHistory(historyItems) {
        if (!historyItems || historyItems.length === 0) {
            return '<div class="empty-history text-muted" data-test="empty-history"><p>No transition history records.</p></div>';
        }

        return `
            <div class="transition-history-table-wrapper" data-test="history-table">
                <table class="table table-sm table-striped">
                    <thead>
                        <tr>
                            <th>#</th>
                            <th>Transition</th>
                            <th>From State</th>
                            <th>To State</th>
                            <th>Trigger</th>
                            <th>Actor</th>
                            <th>Reason / Note</th>
                            <th>Timestamp</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${historyItems.map((item, idx) => `
                            <tr data-test="history-row">
                                <td>${idx + 1}</td>
                                <td><code>${escapeHtml(item.transitionId || '')}</code></td>
                                <td><span class="badge ${getStateBadgeClass(item.fromState)}">${escapeHtml(item.fromState || 'INITIAL')}</span></td>
                                <td><span class="badge ${getStateBadgeClass(item.toState)}">${escapeHtml(item.toState || '')}</span></td>
                                <td><small>${escapeHtml(item.triggerType || 'MANUAL')}</small></td>
                                <td><small>${escapeHtml(item.actorRole || 'SYSTEM')}${item.actorUserId ? ` (${escapeHtml(item.actorUserId)})` : ''}</small></td>
                                <td><small class="text-muted">${escapeHtml(item.reason || '—')}</small></td>
                                <td><small>${escapeHtml(item.transitionedAt || item.createdAt || '—')}</small></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;
    }

    function showNotification(message, type = 'info') {
        const container = document.getElementById('lifecycle-alert');
        if (!container) return;

        const alertClass = type === 'error' ? 'alert-danger' : (type === 'success' ? 'alert-success' : 'alert-info');
        container.className = `alert ${alertClass}`;
        container.innerHTML = `<span>${escapeHtml(message)}</span>`;
        container.style.display = 'flex';

        if (type !== 'error') {
            setTimeout(() => {
                if (container.style.display !== 'none') {
                    container.style.display = 'none';
                }
            }, 6000);
        }
    }

    async function loadLifecycle(submissionId) {
        if (!submissionId) return;
        currentSubmissionId = submissionId;

        const stateContainer = document.getElementById('lifecycle-state-container');
        const timelineContainer = document.getElementById('lifecycle-timeline-container');
        const actionsContainer = document.getElementById('available-actions-container');
        const historyContainer = document.getElementById('transition-history-container');

        if (stateContainer) {
            stateContainer.innerHTML = '<div class="alert alert-info">Loading referral lifecycle state...</div>';
        }

        const api = (typeof window !== 'undefined' && window.ReferralLifecycleApi) 
            ? window.ReferralLifecycleApi 
            : (typeof ReferralLifecycleApi !== 'undefined' ? ReferralLifecycleApi : null);

        if (!api) {
            if (stateContainer) stateContainer.innerHTML = '<div class="alert alert-danger">API client not loaded.</div>';
            return;
        }

        try {
            const [stateData, transitionsData, historyData] = await Promise.allSettled([
                api.getLifecycleState(submissionId),
                api.getAvailableTransitions(submissionId),
                api.getTransitionHistory(submissionId, 0, 50)
            ]);

            if (stateData.status === 'fulfilled' && stateData.value) {
                const state = stateData.value;
                currentVersion = state.version || 0;
                if (stateContainer) stateContainer.innerHTML = renderStateCard(state);
                if (timelineContainer) timelineContainer.innerHTML = renderLifecycleTimeline(state.currentState);
            } else {
                const reason = stateData.reason ? (stateData.reason.message || String(stateData.reason)) : 'Unable to load state';
                if (stateContainer) {
                    stateContainer.innerHTML = `
                        <div class="lifecycle-card" style="border-left: 4px solid #f59e0b; padding: 24px; background: #fffdf5;">
                            <h4 style="margin: 0 0 8px; color: #b45309; font-size: 1.1rem;">Referral Submission #${escapeHtml(submissionId)} Not Found</h4>
                            <p style="margin: 0 0 14px; color: #78350f; font-size: 0.92rem;">
                                ${escapeHtml(reason)}. Please verify the submission ID or select from your active referrals below.
                            </p>
                            <a href="/app/user/referral-center/referral-center.html" class="btn btn-outline-secondary btn-sm" style="text-decoration: none;">
                                Open Candidate Referral Center
                            </a>
                        </div>
                    `;
                }
                if (timelineContainer) timelineContainer.innerHTML = '';
                if (actionsContainer) actionsContainer.innerHTML = '';
                if (historyContainer) historyContainer.innerHTML = renderTransitionHistory([]);
                return;
            }

            if (transitionsData.status === 'fulfilled') {
                const transitions = transitionsData.value || [];
                if (actionsContainer) {
                    actionsContainer.innerHTML = renderAvailableActions(transitions);
                    bindActionButtons(submissionId);
                }
            } else {
                if (actionsContainer) {
                    actionsContainer.innerHTML = '<div class="alert alert-secondary">Could not evaluate available transitions.</div>';
                }
            }

            if (historyData.status === 'fulfilled' && historyData.value) {
                const raw = historyData.value;
                const items = Array.isArray(raw) ? raw : (raw.content || []);
                if (historyContainer) historyContainer.innerHTML = renderTransitionHistory(items);
            } else {
                if (historyContainer) historyContainer.innerHTML = renderTransitionHistory([]);
            }

        } catch (err) {
            showNotification(err.message || 'Error communicating with referral lifecycle service', 'error');
        }
    }

    function bindActionButtons(submissionId) {
        const buttons = document.querySelectorAll('.btn-transition:not([disabled])');
        buttons.forEach(btn => {
            btn.addEventListener('click', async (e) => {
                e.preventDefault();
                const transitionId = btn.getAttribute('data-transition-id');
                const requiresReason = btn.getAttribute('data-requires-reason') === 'true';
                const targetState = btn.getAttribute('data-target-state');

                let reason = '';
                if (requiresReason) {
                    reason = window.prompt(`Please provide an operational note or reason for transition [${transitionId}]:`);
                    if (reason === null) return; // User cancelled
                    if (!reason.trim()) {
                        alert('A transition reason is required for this action.');
                        return;
                    }
                }

                btn.disabled = true;
                btn.textContent = 'Processing...';

                const api = (typeof window !== 'undefined' && window.ReferralLifecycleApi) 
                    ? window.ReferralLifecycleApi 
                    : (typeof ReferralLifecycleApi !== 'undefined' ? ReferralLifecycleApi : null);

                if (!api) {
                    showNotification('API client unavailable', 'error');
                    btn.disabled = false;
                    btn.textContent = transitionId;
                    return;
                }

                try {
                    const result = await api.executeTransition(submissionId, {
                        transitionId,
                        targetState: targetState || undefined,
                        expectedVersion: currentVersion,
                        reason: reason ? reason.trim() : `Executed ${transitionId} via console`
                    });

                    showNotification(`Transition ${transitionId} applied successfully! Current state: ${result.newState || targetState}`, 'success');
                    await loadLifecycle(submissionId);
                } catch (err) {
                    showNotification(`Transition failed: ${err.message}`, 'error');
                    btn.disabled = false;
                    btn.textContent = transitionId;
                }
            });
        });
    }

    async function loadCandidateReferralsQuickList() {
        const chipsContainer = document.getElementById('candidate-referrals-chips');
        if (!chipsContainer) return;

        const api = (typeof window !== 'undefined' && window.ReferralLifecycleApi) 
            ? window.ReferralLifecycleApi 
            : (typeof ReferralLifecycleApi !== 'undefined' ? ReferralLifecycleApi : null);

        if (!api || typeof api.getUserReferrals !== 'function') return;

        try {
            const pageData = await api.getUserReferrals(0, 5);
            if (!pageData) return;

            const items = Array.isArray(pageData) ? pageData : (pageData.content || []);
            if (items.length === 0) return;

            let html = '<span class="text-muted" style="font-size: 0.82rem; margin-right: 4px;">My Referrals:</span>';
            items.forEach(r => {
                const subId = r.submissionId || r.id;
                const label = r.candidateName ? `#${subId} (${r.candidateName})` : `#${subId}`;
                html += `
                    <button type="button" class="btn btn-outline-secondary btn-sm quick-chip-btn" 
                            data-sub-id="${subId}" style="font-size: 0.8rem; padding: 3px 8px;">
                        ${escapeHtml(label)}
                    </button>
                `;
            });

            chipsContainer.innerHTML = html;

            chipsContainer.querySelectorAll('.quick-chip-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-sub-id');
                    const inputField = document.getElementById('submission-id-input');
                    if (inputField) inputField.value = id;
                    const newUrl = new URL(window.location.href);
                    newUrl.searchParams.set('submissionId', id);
                    window.history.replaceState({}, '', newUrl.toString());
                    loadLifecycle(id);
                });
            });
        } catch (_) {
            // Silently ignore if unauthorized or no referrals
        }
    }

    function init() {
        if (typeof window === 'undefined' || typeof document === 'undefined') return;

        const urlParams = new URLSearchParams(window.location.search);
        const paramId = urlParams.get('submissionId') || urlParams.get('id');
        const inputField = document.getElementById('submission-id-input');
        const loadBtn = document.getElementById('btn-load-lifecycle');
        const searchForm = document.getElementById('submission-search-form');

        // Render clean empty state if no ID requested yet
        const stateContainer = document.getElementById('lifecycle-state-container');
        if (!paramId && (!inputField || !inputField.value.trim())) {
            if (stateContainer) {
                stateContainer.innerHTML = `
                    <div class="lifecycle-card" style="text-align: center; padding: 36px 20px; background: #ffffff; border: 1px dashed var(--ref-border);">
                        <div style="font-size: 2.2rem; margin-bottom: 10px;">📋</div>
                        <h3 style="margin: 0 0 8px; font-size: 1.15rem; color: #1e293b; font-weight: 600;">No Referral Submission Selected</h3>
                        <p style="color: #64748b; font-size: 0.92rem; max-width: 500px; margin: 0 auto 16px; line-height: 1.5;">
                            Enter a Referral Submission ID in the search box above or choose one from your referrals to view its real-time progression milestones, state transitions, and audit provenance.
                        </p>
                        <a href="/app/user/referral-center/referral-center.html" class="btn btn-primary btn-sm" style="text-decoration: none;">
                            Browse Candidate Referral Center &rarr;
                        </a>
                    </div>
                `;
            }
        }

        if (paramId) {
            if (inputField) inputField.value = paramId;
            loadLifecycle(paramId);
        } else if (inputField && inputField.value.trim()) {
            loadLifecycle(inputField.value.trim());
        }

        const handleSearch = () => {
            if (!inputField) return;
            const val = inputField.value.trim();
            if (val) {
                const newUrl = new URL(window.location.href);
                newUrl.searchParams.set('submissionId', val);
                window.history.replaceState({}, '', newUrl.toString());
                loadLifecycle(val);
            }
        };

        if (loadBtn) {
            loadBtn.addEventListener('click', (e) => {
                e.preventDefault();
                handleSearch();
            });
        }

        if (searchForm) {
            searchForm.addEventListener('submit', (e) => {
                e.preventDefault();
                handleSearch();
            });
        }

        // Load candidate's real referrals for quick switching
        loadCandidateReferralsQuickList();
    }

    if (typeof window !== 'undefined') {
        window.addEventListener('DOMContentLoaded', () => {
            init();
        });
    }

    return {
        escapeHtml,
        getStateBadgeClass,
        renderStateCard,
        renderLifecycleTimeline,
        renderAvailableActions,
        renderTransitionHistory,
        loadLifecycle,
        init
    };
})();

if (typeof window !== 'undefined') {
    window.ReferralLifecycleUI = ReferralLifecycleUI;
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralLifecycleUI;
}

export default ReferralLifecycleUI;
