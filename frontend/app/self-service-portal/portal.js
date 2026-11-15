/**
 * Module 137 — Customer Self-Service Portal, Knowledge Base & Guided Troubleshooting
 * Interactive Controller (portal.js)
 * Security rule: Uses textContent exclusively for all dynamic rendering (never innerHTML).
 */

import { SelfServicePortalApi } from './portal.api.js';

const state = {
    companyScope: 'COMP-ACME-01',
    currentArticle: null,
    viewedArticleIds: [],
    activeSession: null,
    idempotencyKey: `IDEMP-SSP-${Date.now()}`
};

function setStatus(message) {
    const banner = document.getElementById('ssp-status-banner');
    if (banner) {
        banner.textContent = message;
    }
}

function clearElement(el) {
    if (!el) return;
    while (el.firstChild) {
        el.removeChild(el.firstChild);
    }
}

function createBadge(text, variant = '') {
    const span = document.createElement('span');
    span.className = variant ? `ssp-badge ${variant}` : 'ssp-badge';
    span.textContent = text;
    return span;
}

function activateTab(tabId) {
    const tabs = Array.from(document.querySelectorAll('[role="tab"]'));
    tabs.forEach((tab) => {
        const isSelected = tab.id === tabId;
        tab.setAttribute('aria-selected', String(isSelected));
        tab.tabIndex = isSelected ? 0 : -1;
        const panelId = tab.getAttribute('aria-controls');
        const panel = panelId ? document.getElementById(panelId) : null;
        if (panel) {
            panel.hidden = !isSelected;
        }
    });
}

function initTabsKeyboardNavigation() {
    const tabs = Array.from(document.querySelectorAll('[role="tab"]'));
    tabs.forEach((tab, idx) => {
        tab.addEventListener('click', () => activateTab(tab.id));
        tab.addEventListener('keydown', (event) => {
            if (event.key === 'ArrowRight' || event.key === 'ArrowLeft') {
                event.preventDefault();
                const delta = event.key === 'ArrowRight' ? 1 : -1;
                const nextIndex = (idx + delta + tabs.length) % tabs.length;
                const nextTab = tabs[nextIndex];
                activateTab(nextTab.id);
                nextTab.focus();
            }
        });
    });
}

function renderCategories(categories = []) {
    const list = document.getElementById('ssp-categories-list');
    clearElement(list);
    if (!list) return;

    categories.forEach((cat) => {
        const li = document.createElement('li');
        li.className = 'ssp-list-item';

        const title = document.createElement('strong');
        title.textContent = `${cat.name} (${cat.articleCount || 0} articles)`;

        const desc = document.createElement('p');
        desc.style.margin = '0.35rem 0';
        desc.textContent = cat.description || '';

        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'ssp-btn ssp-btn-secondary';
        btn.textContent = `Browse ${cat.categoryId}`;
        btn.addEventListener('click', () => {
            const catInput = document.getElementById('ssp-search-category');
            if (catInput) catInput.value = cat.categoryId;
            activateTab('tab-search');
            runSearch();
        });

        li.appendChild(title);
        li.appendChild(desc);
        li.appendChild(btn);
        list.appendChild(li);
    });
}

function renderArticleSummaryList(containerId, articles = []) {
    const list = document.getElementById(containerId);
    clearElement(list);
    if (!list) return;

    articles.forEach((art) => {
        const li = document.createElement('li');
        li.className = 'ssp-list-item';

        const title = document.createElement('strong');
        title.textContent = art.title;

        const metaRow = document.createElement('div');
        metaRow.style.display = 'flex';
        metaRow.style.gap = '0.4rem';
        metaRow.style.margin = '0.35rem 0';
        metaRow.appendChild(createBadge(art.visibilityScope));
        metaRow.appendChild(createBadge(`v${art.contentVersion || 1}`));
        metaRow.appendChild(createBadge(`${art.helpfulnessPercentage ?? 100}% Helpful`, 'ssp-badge-success'));

        const summary = document.createElement('p');
        summary.style.margin = '0.35rem 0';
        summary.textContent = art.summary || '';

        const openBtn = document.createElement('button');
        openBtn.type = 'button';
        openBtn.className = 'ssp-btn ssp-btn-secondary';
        openBtn.textContent = 'Read Article';
        openBtn.addEventListener('click', () => openArticleDetail(art.articleId));

        li.appendChild(title);
        li.appendChild(metaRow);
        li.appendChild(summary);
        li.appendChild(openBtn);
        list.appendChild(li);
    });
}

function renderAvailableFlows(flows = []) {
    const list = document.getElementById('ssp-available-flows-list');
    clearElement(list);
    if (!list) return;

    flows.forEach((flow) => {
        const li = document.createElement('li');
        li.className = 'ssp-list-item';

        const title = document.createElement('strong');
        title.textContent = `${flow.title} (${flow.flowId} • v${flow.flowVersion || 1})`;

        const desc = document.createElement('p');
        desc.style.margin = '0.35rem 0';
        desc.textContent = flow.description || '';

        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'ssp-btn';
        btn.textContent = 'Start Flow';
        btn.addEventListener('click', () => {
            const input = document.getElementById('ssp-flow-id-input');
            if (input) input.value = flow.flowId;
            activateTab('tab-troubleshooting');
            startTroubleshootingFlow(flow.flowId);
        });

        li.appendChild(title);
        li.appendChild(desc);
        li.appendChild(btn);
        list.appendChild(li);
    });
}

export async function loadPortalHome() {
    try {
        const scopeInput = document.getElementById('ssp-company-scope');
        state.companyScope = scopeInput ? scopeInput.value.trim() : 'COMP-ACME-01';
        const authBadge = document.getElementById('ssp-auth-badge');
        if (authBadge) {
            authBadge.textContent = `Scope: ${state.companyScope || 'GLOBAL'}`;
        }

        const home = await SelfServicePortalApi.getPortalHome(state.companyScope);
        renderCategories(home.categories || []);
        renderArticleSummaryList('ssp-featured-articles-list', home.featuredArticles || []);
        renderAvailableFlows(home.guidedTroubleshootingFlows || []);
        setStatus(`Loaded ${home.totalAuthorizedArticles || 0} authorized articles for role ${home.userRole || 'ROLE_ANONYMOUS'}.`);
    } catch (error) {
        setStatus(`Portal home status: ${error.message}`);
    }
}

export async function runSearch() {
    try {
        const query = document.getElementById('ssp-search-query')?.value || '';
        const category = document.getElementById('ssp-search-category')?.value || '';
        const audience = document.getElementById('ssp-search-audience')?.value || '';

        const res = await SelfServicePortalApi.searchArticles({
            query,
            category,
            audience,
            companyScope: state.companyScope
        });

        const guidanceEl = document.getElementById('ssp-search-empty-guidance');
        if (guidanceEl) {
            if (res.emptyResultGuidance) {
                guidanceEl.hidden = false;
                guidanceEl.textContent = res.emptyResultGuidance;
            } else {
                guidanceEl.hidden = true;
                guidanceEl.textContent = '';
            }
        }

        renderArticleSummaryList('ssp-search-results-list', res.results || []);
        setStatus(`Search completed (${res.totalResults || 0} authorized results, ranking: ${res.rankingStrategy}).`);
    } catch (error) {
        setStatus(`Search error: ${error.message}`);
    }
}

export async function openArticleDetail(identifier) {
    try {
        const detail = await SelfServicePortalApi.getArticleDetail(identifier, state.companyScope);
        state.currentArticle = detail;
        if (detail.articleId && !state.viewedArticleIds.includes(detail.articleId)) {
            state.viewedArticleIds.push(detail.articleId);
            syncEscalationContextFields();
        }

        activateTab('tab-search');

        const titleEl = document.getElementById('ssp-article-title');
        const summaryEl = document.getElementById('ssp-article-summary');
        const contentEl = document.getElementById('ssp-article-content');
        const metaEl = document.getElementById('ssp-article-meta');

        if (titleEl) titleEl.textContent = detail.title;
        if (summaryEl) summaryEl.textContent = detail.summary;
        if (contentEl) contentEl.textContent = detail.content;

        clearElement(metaEl);
        if (metaEl) {
            metaEl.appendChild(createBadge(`ID: ${detail.articleId}`));
            metaEl.appendChild(createBadge(`Visibility: ${detail.visibilityScope}`));
            metaEl.appendChild(createBadge(`Version: v${detail.contentVersion || 1}`));
            metaEl.appendChild(createBadge(`Feature: ${detail.supportedFeature || 'GENERAL'}`));
            metaEl.appendChild(createBadge(
                detail.reviewOverdue ? 'Review Overdue' : 'Freshness Verified',
                detail.reviewOverdue ? 'ssp-badge-warning' : 'ssp-badge-success'
            ));
        }

        renderArticleSummaryList('ssp-related-articles-list', detail.relatedArticles || []);
        setStatus(`Viewing article ${detail.articleId} (v${detail.contentVersion || 1}).`);
    } catch (error) {
        setStatus(`Cannot open article: ${error.message}`);
    }
}

export async function startTroubleshootingFlow(flowId) {
    try {
        const session = await SelfServicePortalApi.startTroubleshootingSession(flowId, state.companyScope);
        state.activeSession = session;
        syncEscalationContextFields();
        renderActiveTroubleshootingSession(session);
        setStatus(`Started version-pinned troubleshooting session ${session.sessionId} (Flow v${session.flowVersion}).`);
    } catch (error) {
        setStatus(`Failed to start troubleshooting flow: ${error.message}`);
    }
}

function renderActiveTroubleshootingSession(session) {
    const badgesEl = document.getElementById('ssp-session-badges');
    const titleEl = document.getElementById('ssp-current-node-title');
    const promptEl = document.getElementById('ssp-current-node-prompt');
    const guidanceEl = document.getElementById('ssp-current-node-guidance');
    const optionsEl = document.getElementById('ssp-node-options-container');

    clearElement(badgesEl);
    clearElement(optionsEl);

    if (!session) return;

    if (badgesEl) {
        badgesEl.appendChild(createBadge(`Session: ${session.sessionId}`));
        badgesEl.appendChild(createBadge(`Pinned Flow v${session.flowVersion}`, 'ssp-badge-success'));
        badgesEl.appendChild(createBadge(`Status: ${session.sessionStatus}`));
        badgesEl.appendChild(createBadge(`Steps Completed: ${session.stepsCompleted || 0}`));
    }

    const node = session.currentNode || {};
    if (titleEl) titleEl.textContent = node.title || session.flowTitle || 'Diagnostic Step';
    if (promptEl) promptEl.textContent = node.promptText || '';
    if (guidanceEl) guidanceEl.textContent = node.actionGuidance || 'Select an option below to continue.';

    if (Array.isArray(node.options) && optionsEl) {
        node.options.forEach((opt) => {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className = 'ssp-btn ssp-btn-secondary';
            btn.textContent = `${opt.label} (${opt.optionKey})`;
            btn.addEventListener('click', async () => {
                try {
                    const updated = await SelfServicePortalApi.submitTroubleshootingAnswer(
                        session.sessionId,
                        opt.optionKey,
                        '',
                        state.companyScope
                    );
                    state.activeSession = updated;
                    syncEscalationContextFields();
                    renderActiveTroubleshootingSession(updated);
                    setStatus(`Step recorded. Current node: ${updated.currentNodeId} (status: ${updated.sessionStatus}).`);
                } catch (err) {
                    setStatus(`Step transition failed: ${err.message}`);
                }
            });
            optionsEl.appendChild(btn);
        });
    }
}

function syncEscalationContextFields() {
    const viewedInput = document.getElementById('ssp-esc-viewed-articles');
    const sessionInput = document.getElementById('ssp-esc-session-id');
    const idempInput = document.getElementById('ssp-esc-idempotency-key');

    if (viewedInput) viewedInput.value = state.viewedArticleIds.join(',');
    if (sessionInput) sessionInput.value = state.activeSession ? state.activeSession.sessionId : '';
    if (idempInput && !idempInput.value) idempInput.value = state.idempotencyKey;
}

export async function submitEscalationForm(event) {
    if (event) event.preventDefault();
    try {
        const payload = {
            idempotencyKey: document.getElementById('ssp-esc-idempotency-key')?.value || state.idempotencyKey,
            selectedCategory: document.getElementById('ssp-esc-category')?.value || 'ACCOUNT_ACCESS',
            featureContext: document.getElementById('ssp-esc-feature')?.value || 'ACCOUNT_ACCESS',
            customerReportedUrgency: document.getElementById('ssp-esc-urgency')?.value || 'NORMAL',
            conciseProblemSummary: document.getElementById('ssp-esc-summary')?.value || '',
            stepsAttempted: document.getElementById('ssp-esc-steps')?.value || '',
            confirmedObservations: document.getElementById('ssp-esc-observations')?.value || '',
            viewedArticleIds: state.viewedArticleIds,
            troubleshootingSessionId: state.activeSession ? state.activeSession.sessionId : null,
            userConfirmedOutcome: 'UNRESOLVED',
            sourceType: state.activeSession ? 'TROUBLESHOOTING_SESSION' : 'SELF_SERVICE_PORTAL'
        };

        const res = await SelfServicePortalApi.escalateToSupportTicket(payload, state.companyScope);
        const resultEl = document.getElementById('ssp-escalation-result');
        if (resultEl) {
            resultEl.textContent = `Support Ticket Created: ${res.ticketReference} | Escalation ID: ${res.escalationId} | Deduplicated: ${res.deduplicated} | Pinned Flow Version: ${res.flowVersion ?? 'N/A'}`;
        }
        setStatus(`Escalated to support ticket ${res.ticketReference} (deduplicated=${res.deduplicated}).`);
    } catch (error) {
        setStatus(`Escalation failed: ${error.message}`);
    }
}

export async function loadEffectivenessMetrics() {
    try {
        const report = await SelfServicePortalApi.getEffectivenessReport(state.companyScope);
        const list = document.getElementById('ssp-effectiveness-metrics-list');
        clearElement(list);
        if (!list) return;

        const entries = [
            `Published Articles: ${report.totalPublishedArticles} | Draft/Review Articles: ${report.totalDraftArticles}`,
            `Overdue Review Articles: ${report.overdueReviewArticlesCount}`,
            `Searches Executed: ${report.totalSearchesExecuted} | Zero-Result Searches: ${report.zeroResultSearchesCount}`,
            `Guided Sessions: ${report.totalTroubleshootingSessions} | User-Confirmed Resolutions: ${report.userConfirmedResolutionsCount} | Escalated Sessions: ${report.escalatedSessionsCount}`
        ];

        entries.forEach((line) => {
            const li = document.createElement('li');
            li.className = 'ssp-list-item';
            li.textContent = line;
            list.appendChild(li);
        });
        setStatus('Loaded real self-service effectiveness report.');
    } catch (error) {
        setStatus(`Effectiveness report error: ${error.message}`);
    }
}

function initPortalEvents() {
    initTabsKeyboardNavigation();
    syncEscalationContextFields();

    document.getElementById('ssp-refresh-home-btn')?.addEventListener('click', loadPortalHome);

    document.getElementById('ssp-load-contextual-help-btn')?.addEventListener('click', async () => {
        try {
            const ctx = document.getElementById('ssp-feature-context-select')?.value || 'ACCOUNT_ACCESS';
            const res = await SelfServicePortalApi.getContextualHelp(ctx, state.companyScope);
            renderArticleSummaryList('ssp-contextual-help-list', res.articles || []);
            setStatus(`Loaded contextual help for ${res.featureContext} (${res.recommendationBasis}).`);
        } catch (err) {
            setStatus(`Contextual help error: ${err.message}`);
        }
    });

    document.getElementById('ssp-search-form')?.addEventListener('submit', (e) => {
        e.preventDefault();
        runSearch();
    });

    document.getElementById('ssp-feedback-helpful-btn')?.addEventListener('click', async () => {
        if (!state.currentArticle) return;
        try {
            await SelfServicePortalApi.submitArticleFeedback(
                state.currentArticle.articleId,
                { helpful: true, category: 'ACCURATE_AND_CLEAR', comment: 'Helpful self-service guide' },
                state.companyScope
            );
            setStatus(`Recorded helpful feedback for ${state.currentArticle.articleId}.`);
        } catch (err) {
            setStatus(`Feedback submission failed: ${err.message}`);
        }
    });

    document.getElementById('ssp-feedback-not-helpful-btn')?.addEventListener('click', async () => {
        if (!state.currentArticle) return;
        try {
            await SelfServicePortalApi.submitArticleFeedback(
                state.currentArticle.articleId,
                { helpful: false, category: 'NEEDS_CLARIFICATION', comment: 'Did not resolve my issue' },
                state.companyScope
            );
            setStatus(`Recorded improvement feedback for ${state.currentArticle.articleId}.`);
        } catch (err) {
            setStatus(`Feedback submission failed: ${err.message}`);
        }
    });

    document.getElementById('ssp-escalate-from-article-btn')?.addEventListener('click', () => {
        syncEscalationContextFields();
        activateTab('tab-escalation');
    });

    document.getElementById('ssp-start-flow-btn')?.addEventListener('click', () => {
        const flowId = document.getElementById('ssp-flow-id-input')?.value || 'FLOW-SSO-LOGIN-01';
        startTroubleshootingFlow(flowId.trim());
    });

    document.getElementById('ssp-confirm-resolved-btn')?.addEventListener('click', async () => {
        if (!state.activeSession) return;
        try {
            const updated = await SelfServicePortalApi.recordTroubleshootingResolution(
                state.activeSession.sessionId,
                true,
                'User confirmed issue resolved via guided diagnostic steps',
                state.companyScope
            );
            state.activeSession = updated;
            renderActiveTroubleshootingSession(updated);
            setStatus(`Confirmed resolution for session ${updated.sessionId}.`);
        } catch (err) {
            setStatus(`Resolution recording failed: ${err.message}`);
        }
    });

    document.getElementById('ssp-escalate-session-btn')?.addEventListener('click', () => {
        syncEscalationContextFields();
        activateTab('tab-escalation');
    });

    document.getElementById('ssp-escalation-form')?.addEventListener('submit', submitEscalationForm);

    document.getElementById('ssp-governance-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                action: document.getElementById('ssp-gov-action')?.value,
                articleId: document.getElementById('ssp-gov-article-id')?.value || null,
                visibilityScope: document.getElementById('ssp-gov-visibility')?.value,
                title: document.getElementById('ssp-gov-title')?.value,
                supportedFeature: document.getElementById('ssp-gov-feature')?.value,
                summary: document.getElementById('ssp-gov-summary')?.value,
                content: document.getElementById('ssp-gov-content')?.value
            };
            const res = await SelfServicePortalApi.manageArticleLifecycle(payload, state.companyScope);
            setStatus(`Article ${res.articleId} transitioned to ${res.lifecycleState} (v${res.contentVersion}).`);
        } catch (err) {
            setStatus(`Governance action error: ${err.message}`);
        }
    });

    document.getElementById('ssp-load-effectiveness-btn')?.addEventListener('click', loadEffectivenessMetrics);
}

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        initPortalEvents();
        loadPortalHome();
    });
}

