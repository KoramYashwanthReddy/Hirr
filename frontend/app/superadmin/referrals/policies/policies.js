/**
 * Hirr Super Admin - Global Referral Policy & Reward Governance Controller
 * Location: frontend/app/superadmin/referrals/policies/policies.js
 */

(function () {
    'use strict';

    // State
    const state = {
        currentPage: 0,
        pageSize: 15,
        totalPages: 0,
        totalElements: 0,
        searchQuery: '',
        selectedCategory: 'ALL',
        selectedStatus: 'ALL',
        selectedPolicyKey: null,
        selectedPolicyDetail: null,
        activeTab: 'active-config'
    };

    // DOM Elements
    const elements = {
        kpiTotal: document.getElementById('kpi-total-policies'),
        kpiActive: document.getElementById('kpi-active-policies'),
        kpiDraft: document.getElementById('kpi-draft-policies'),
        kpiScheduled: document.getElementById('kpi-scheduled-policies'),
        kpiRetired: document.getElementById('kpi-retired-policies'),

        filterSearch: document.getElementById('filter-search'),
        filterCategory: document.getElementById('filter-category'),
        filterStatus: document.getElementById('filter-status'),
        btnRefresh: document.getElementById('btn-refresh-policies'),
        btnCreatePolicy: document.getElementById('btn-create-policy'),

        policiesTbody: document.getElementById('policies-tbody'),
        paginationInfo: document.getElementById('pagination-info'),
        btnPrevPage: document.getElementById('btn-prev-page'),
        btnNextPage: document.getElementById('btn-next-page'),

        // Drawer
        drawerOverlay: document.getElementById('drawer-overlay'),
        policyDrawer: document.getElementById('policy-drawer'),
        drawerTitle: document.getElementById('drawer-title'),
        drawerPolicyKey: document.getElementById('drawer-policy-key'),
        btnCloseDrawer: document.getElementById('btn-close-drawer'),
        drawerTabs: document.querySelectorAll('.sa-tab-btn'),
        tabPanes: document.querySelectorAll('.sa-tab-pane'),

        paneActiveConfig: document.getElementById('active-config-content'),
        paneDraftConfig: document.getElementById('draft-config-content'),
        versionHistoryTbody: document.getElementById('version-history-tbody'),
        auditLogTimeline: document.getElementById('audit-log-timeline'),

        // Modals
        createModal: document.getElementById('create-policy-modal'),
        createForm: document.getElementById('create-policy-form'),

        editModal: document.getElementById('edit-draft-modal'),
        editForm: document.getElementById('edit-draft-form'),

        diffModal: document.getElementById('diff-modal'),
        diffContainer: document.getElementById('diff-results-container'),
        btnProceedToPublish: document.getElementById('btn-proceed-to-publish'),

        publishModal: document.getElementById('publish-modal'),
        publishForm: document.getElementById('publish-policy-form'),

        retireModal: document.getElementById('retire-modal'),
        retireForm: document.getElementById('retire-policy-form'),

        toastContainer: document.getElementById('toast-container')
    };

    // Utility: XSS escape
    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    // Utility: Toast notification
    function showToast(message, type = 'info') {
        const toast = document.createElement('div');
        toast.className = `sa-toast sa-toast-${type}`;
        toast.setAttribute('role', 'alert');
        toast.innerHTML = `
            <span>${escapeHtml(message)}</span>
        `;
        elements.toastContainer.appendChild(toast);
        setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transform = 'translateY(10px)';
            setTimeout(() => toast.remove(), 200);
        }, 4000);
    }

    // Utility: Format Date
    function formatDate(dateStr) {
        if (!dateStr) return '—';
        try {
            const d = new Date(dateStr);
            if (isNaN(d.getTime())) return dateStr;
            return d.toLocaleDateString('en-US', {
                year: 'numeric',
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch {
            return dateStr;
        }
    }

    // Utility: Format Status Badge
    function renderStatusBadge(status) {
        const s = (status || 'DRAFT').toUpperCase();
        let cssClass = 'sa-badge-draft';
        if (s === 'ACTIVE') cssClass = 'sa-badge-active';
        else if (s === 'SCHEDULED') cssClass = 'sa-badge-scheduled';
        else if (s === 'SUPERSEDED') cssClass = 'sa-badge-superseded';
        else if (s === 'RETIRED') cssClass = 'sa-badge-retired';

        return `<span class="sa-badge ${cssClass}">${escapeHtml(s)}</span>`;
    }

    // Utility: Format Category Badge
    function renderCategoryBadge(category) {
        const clean = (category || '').replace(/_/g, ' ');
        return `<span class="sa-category-badge">${escapeHtml(clean)}</span>`;
    }

    // Init
    async function init() {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            const sidebarEl = document.querySelector('.sa-sidebar');
            if (sidebarEl) sidebarEl.innerHTML = window.SuperAdminSidebar.render();
        }
        if (window.SuperAdminTopbar && typeof window.SuperAdminTopbar.render === 'function') {
            const topbarEl = document.querySelector('.sa-topbar');
            if (topbarEl) topbarEl.innerHTML = window.SuperAdminTopbar.render();
        }

        setupEventListeners();
        await Promise.all([loadMetrics(), loadPolicies()]);
    }

    function setupEventListeners() {
        // Debounced search
        let searchTimer = null;
        elements.filterSearch.addEventListener('input', (e) => {
            clearTimeout(searchTimer);
            searchTimer = setTimeout(() => {
                state.searchQuery = e.target.value.trim();
                state.currentPage = 0;
                loadPolicies();
            }, 300);
        });

        // Category filter
        elements.filterCategory.addEventListener('change', (e) => {
            state.selectedCategory = e.target.value;
            state.currentPage = 0;
            loadPolicies();
        });

        // Status filter
        elements.filterStatus.addEventListener('change', (e) => {
            state.selectedStatus = e.target.value;
            state.currentPage = 0;
            loadPolicies();
        });

        // Refresh
        elements.btnRefresh.addEventListener('click', () => {
            loadMetrics();
            loadPolicies();
            showToast('Policies refreshed', 'info');
        });

        // Pagination
        elements.btnPrevPage.addEventListener('click', () => {
            if (state.currentPage > 0) {
                state.currentPage--;
                loadPolicies();
            }
        });

        elements.btnNextPage.addEventListener('click', () => {
            if (state.currentPage < state.totalPages - 1) {
                state.currentPage++;
                loadPolicies();
            }
        });

        // Create policy modal trigger
        elements.btnCreatePolicy.addEventListener('click', () => {
            elements.createForm.reset();
            openModal(elements.createModal);
        });

        // Drawer Tabs
        elements.drawerTabs.forEach((tab) => {
            tab.addEventListener('click', () => {
                const target = tab.dataset.tab;
                switchTab(target);
            });
        });

        // Drawer Close
        elements.btnCloseDrawer.addEventListener('click', closeDrawer);
        elements.drawerOverlay.addEventListener('click', closeDrawer);

        // Modal Close handlers (data-close-modal)
        document.querySelectorAll('[data-close-modal]').forEach((btn) => {
            btn.addEventListener('click', () => {
                closeAllModals();
            });
        });

        // Backdrop click to close modals
        document.querySelectorAll('.sa-modal-backdrop').forEach((backdrop) => {
            backdrop.addEventListener('click', (e) => {
                if (e.target === backdrop) closeAllModals();
            });
        });

        // Forms
        elements.createForm.addEventListener('submit', handleCreatePolicy);
        elements.editForm.addEventListener('submit', handleUpdateDraft);
        elements.publishForm.addEventListener('submit', handlePublishPolicy);
        elements.retireForm.addEventListener('submit', handleRetirePolicy);

        // Diff modal button -> proceed to publish
        elements.btnProceedToPublish.addEventListener('click', () => {
            closeAllModals();
            openPublishModal(state.selectedPolicyKey);
        });
    }

    // Load Metrics
    async function loadMetrics() {
        try {
            const resp = await PolicyApi.getMetrics();
            if (resp && resp.success && resp.data) {
                const m = resp.data;
                elements.kpiTotal.textContent = m.totalPolicies || 0;
                elements.kpiActive.textContent = m.activePolicies || 0;
                elements.kpiDraft.textContent = m.draftPolicies || 0;
                elements.kpiScheduled.textContent = m.scheduledPolicies || 0;
                elements.kpiRetired.textContent = m.retiredPolicies || 0;
            }
        } catch (err) {
            console.error('Error loading metrics:', err);
        }
    }

    // Load Policies
    async function loadPolicies() {
        elements.policiesTbody.innerHTML = `
            <tr><td colspan="8" style="text-align:center; padding:32px; color:#64748B;">
                Loading platform policies...
            </td></tr>
        `;

        try {
            const resp = await PolicyApi.searchPolicies({
                category: state.selectedCategory,
                status: state.selectedStatus,
                q: state.searchQuery,
                page: state.currentPage,
                size: state.pageSize
            });

            if (resp && resp.success && resp.data) {
                const page = resp.data;
                state.totalPages = page.totalPages || 0;
                state.totalElements = page.totalElements || 0;
                renderPoliciesTable(page.content || []);
                updatePagination();
            } else {
                elements.policiesTbody.innerHTML = `
                    <tr><td colspan="8" style="text-align:center; padding:32px; color:#DC2626;">
                        Failed to retrieve policy records.
                    </td></tr>
                `;
            }
        } catch (err) {
            console.error('Error searching policies:', err);
            elements.policiesTbody.innerHTML = `
                <tr><td colspan="8" style="text-align:center; padding:32px; color:#DC2626;">
                    Error connecting to policy administration endpoint.
                </td></tr>
            `;
        }
    }

    // Render Table
    function renderPoliciesTable(policies) {
        if (!policies || policies.length === 0) {
            elements.policiesTbody.innerHTML = `
                <tr><td colspan="8" style="text-align:center; padding:48px 24px; color:#64748B;">
                    <div style="font-weight:600; font-size:1rem; color:#334155; margin-bottom:4px;">No policies match your search filters</div>
                    <div style="font-size:0.8125rem;">Adjust search query, change category, or create a new platform policy draft.</div>
                </td></tr>
            `;
            return;
        }

        const rows = policies.map((p) => {
            const baseReward = p.baseRewardCredits != null ? p.baseRewardCredits : 0;
            const maxCap = p.maxCreditCap != null ? p.maxCreditCap : '—';
            const effFrom = formatDate(p.effectiveFrom);
            const effUntil = p.effectiveUntil ? formatDate(p.effectiveUntil) : 'Indefinite';

            return `
                <tr data-key="${escapeHtml(p.policyKey)}">
                    <td>
                        <div class="sa-policy-key">${escapeHtml(p.policyKey)}</div>
                        <div class="sa-policy-name">${escapeHtml(p.name)}</div>
                    </td>
                    <td>${renderCategoryBadge(p.category)}</td>
                    <td>
                        <span style="font-family:ui-monospace, monospace; font-weight:600; color:#334155;">
                            ${p.activeVersionNumber ? 'v' + p.activeVersionNumber : '—'}
                        </span>
                    </td>
                    <td>
                        ${renderStatusBadge(p.currentStatus)}
                        ${p.hasDraftVersion ? '<span class="sa-badge sa-badge-draft" style="margin-left:4px; font-size:0.6875rem;">+DRAFT</span>' : ''}
                    </td>
                    <td>
                        <span class="sa-credit-pill">
                            ${baseReward} / ${maxCap} <span class="sa-credit-unit">HC</span>
                        </span>
                    </td>
                    <td>
                        <div style="font-size:0.75rem; color:#475569;">
                            <div>From: ${effFrom}</div>
                            <div>Until: ${effUntil}</div>
                        </div>
                    </td>
                    <td style="font-size:0.8125rem; color:#64748B;">${formatDate(p.updatedAt)}</td>
                    <td style="text-align:right;">
                        <div class="sa-actions-cell" style="justify-content:flex-end;">
                            <button type="button" class="sa-btn sa-btn-secondary sa-btn-sm" data-action="inspect" data-key="${escapeHtml(p.policyKey)}" title="Inspect active config, draft, and version history">
                                Inspect
                            </button>
                            ${p.hasDraftVersion ? `
                                <button type="button" class="sa-btn sa-btn-secondary sa-btn-sm" data-action="diff" data-key="${escapeHtml(p.policyKey)}" title="Compare draft against active version">
                                    Diff
                                </button>
                                <button type="button" class="sa-btn sa-btn-primary sa-btn-sm" data-action="publish" data-key="${escapeHtml(p.policyKey)}" title="Publish draft to platform" style="background-color:#059669;">
                                    Publish
                                </button>
                            ` : ''}
                            ${p.currentStatus === 'ACTIVE' ? `
                                <button type="button" class="sa-btn sa-btn-danger sa-btn-sm" data-action="retire" data-key="${escapeHtml(p.policyKey)}" title="Retire active policy">
                                    Retire
                                </button>
                            ` : ''}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        elements.policiesTbody.innerHTML = rows;

        // Attach action handlers
        elements.policiesTbody.querySelectorAll('[data-action]').forEach((btn) => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const action = btn.dataset.action;
                const key = btn.dataset.key;
                handleTableAction(action, key);
            });
        });

        // Click on row to inspect
        elements.policiesTbody.querySelectorAll('tr[data-key]').forEach((tr) => {
            tr.style.cursor = 'pointer';
            tr.addEventListener('click', () => {
                const key = tr.dataset.key;
                openPolicyDrawer(key);
            });
        });
    }

    function updatePagination() {
        const start = state.totalElements === 0 ? 0 : state.currentPage * state.pageSize + 1;
        const end = Math.min((state.currentPage + 1) * state.pageSize, state.totalElements);
        elements.paginationInfo.textContent = `Showing ${start} to ${end} of ${state.totalElements} policies`;

        elements.btnPrevPage.disabled = state.currentPage === 0;
        elements.btnNextPage.disabled = state.currentPage >= state.totalPages - 1 || state.totalPages === 0;
    }

    // Action Dispatcher
    function handleTableAction(action, policyKey) {
        if (action === 'inspect') {
            openPolicyDrawer(policyKey);
        } else if (action === 'diff') {
            openDiffModal(policyKey);
        } else if (action === 'publish') {
            openPublishModal(policyKey);
        } else if (action === 'retire') {
            openRetireModal(policyKey);
        }
    }

    // =========================================================================
    // DRAWER MANAGEMENT
    // =========================================================================

    async function openPolicyDrawer(policyKey) {
        state.selectedPolicyKey = policyKey;
        elements.drawerPolicyKey.textContent = policyKey;
        elements.drawerTitle.textContent = 'Loading policy detail...';

        elements.paneActiveConfig.innerHTML = '<div style="color:#64748B; padding:16px;">Loading active configuration...</div>';
        elements.paneDraftConfig.innerHTML = '<div style="color:#64748B; padding:16px;">Loading draft configuration...</div>';
        elements.versionHistoryTbody.innerHTML = '<tr><td colspan="5" style="text-align:center; padding:16px; color:#64748B;">Loading versions...</td></tr>';
        elements.auditLogTimeline.innerHTML = '<div style="color:#64748B; padding:16px;">Loading audit logs...</div>';

        elements.drawerOverlay.classList.add('active');
        elements.policyDrawer.classList.add('active');
        switchTab('active-config');

        try {
            const resp = await PolicyApi.getPolicyDetail(policyKey);
            if (resp && resp.success && resp.data) {
                state.selectedPolicyDetail = resp.data;
                renderPolicyDetailDrawer(resp.data);
            } else {
                elements.drawerTitle.textContent = 'Failed to load policy';
                showToast('Unable to load policy detail', 'error');
            }
        } catch (err) {
            console.error('Error loading policy detail:', err);
            elements.drawerTitle.textContent = 'Error loading policy';
            showToast('Error connecting to policy detail service', 'error');
        }
    }

    function closeDrawer() {
        elements.drawerOverlay.classList.remove('active');
        elements.policyDrawer.classList.remove('active');
    }

    function switchTab(tabId) {
        state.activeTab = tabId;
        elements.drawerTabs.forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.tab === tabId);
            btn.setAttribute('aria-selected', btn.dataset.tab === tabId);
        });

        elements.tabPanes.forEach((pane) => {
            pane.classList.toggle('active', pane.id === `pane-${tabId}`);
        });
    }

    function renderPolicyDetailDrawer(detail) {
        elements.drawerTitle.textContent = detail.name || detail.policyKey;
        elements.drawerPolicyKey.textContent = `${detail.policyKey} • ${detail.category}`;

        // 1. Render Active Config
        renderActiveConfigPane(detail.activeVersion);

        // 2. Render Draft & Staging
        renderDraftConfigPane(detail.draftVersion, detail.activeVersion);

        // 3. Render Version History
        renderVersionHistoryPane(detail.versions || []);

        // 4. Render Audit Log
        renderAuditLogPane(detail.auditHistory || []);
    }

    function renderActiveConfigPane(ver) {
        if (!ver) {
            elements.paneActiveConfig.innerHTML = `
                <div style="background-color:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:24px; text-align:center; color:#64748B;">
                    <div style="font-weight:600; color:#334155; margin-bottom:4px;">No Active Version Published</div>
                    <div style="font-size:0.8125rem;">This policy is currently in DRAFT status or has been RETIRED. Inspect the Draft &amp; Staging tab to review and publish.</div>
                </div>
            `;
            return;
        }

        elements.paneActiveConfig.innerHTML = `
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:16px;">
                <div>
                    <span style="font-weight:700; font-size:1.125rem; color:#0F172A;">Version v${ver.versionNumber}</span>
                    <span style="margin-left:8px;">${renderStatusBadge(ver.status)}</span>
                </div>
                <div style="font-size:0.8125rem; color:#64748B;">
                    Published: ${formatDate(ver.publishedAt)}
                </div>
            </div>

            <div class="sa-config-section">
                <div class="sa-config-title">1. Reward Quantity Configuration (Hirr Credits HC)</div>
                <div class="sa-config-grid">
                    <div class="sa-config-item">
                        <div class="sa-config-key">Base Referral Reward</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${ver.baseRewardCredits || 0} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Interview Micro-Reward</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${ver.interviewMicroCredits || 0} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Hiring Milestone Reward</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${ver.hiringMilestoneCredits || 0} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Max Credit Cap per Referral</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${ver.maxCreditCap || '—'} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                </div>
            </div>

            <div class="sa-config-section">
                <div class="sa-config-title">2. Eligibility & Attribution Rules</div>
                <div class="sa-config-grid">
                    <div class="sa-config-item">
                        <div class="sa-config-key">Cooling-Off Period</div>
                        <div class="sa-config-val">${ver.coolingOffPeriodDays != null ? ver.coolingOffPeriodDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Attribution Window</div>
                        <div class="sa-config-val">${ver.attributionWindowDays != null ? ver.attributionWindowDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Probation Period</div>
                        <div class="sa-config-val">${ver.probationPeriodDays != null ? ver.probationPeriodDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Attribution Model</div>
                        <div class="sa-config-val">${escapeHtml(ver.attributionModel || 'FIRST_TOUCH')}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Allow External Sourcers</div>
                        <div class="sa-config-val">${ver.allowExternalSourcers ? 'Yes' : 'No'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Require Email Domain Match</div>
                        <div class="sa-config-val">${ver.requireEmailDomainMatch ? 'Yes' : 'No'}</div>
                    </div>
                </div>
            </div>

            <div class="sa-config-section">
                <div class="sa-config-title">3. Maturation & Expiration Parameters</div>
                <div class="sa-config-grid">
                    <div class="sa-config-item">
                        <div class="sa-config-key">Retention (Cooling Maturation)</div>
                        <div class="sa-config-val">${ver.retentionDays != null ? ver.retentionDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Credit Expiration Duration</div>
                        <div class="sa-config-val">${ver.expirationDays != null ? ver.expirationDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item" style="grid-column: span 2;">
                        <div class="sa-config-key">Expiration Policy Type</div>
                        <div class="sa-config-val">${escapeHtml(ver.expirationPolicyType || 'DAYS_FROM_AVAILABILITY')}</div>
                    </div>
                </div>
            </div>

            <div class="sa-checksum-box">
                <div style="font-weight:700; color:#1E293B; margin-bottom:2px;">SHA-256 Tamper-Evident Integrity Checksum:</div>
                <div>${escapeHtml(ver.versionChecksum || 'NOT_COMPUTED')}</div>
            </div>
        `;
    }

    function renderDraftConfigPane(draft, active) {
        if (!draft) {
            elements.paneDraftConfig.innerHTML = `
                <div style="background-color:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:24px; text-align:center; color:#64748B;">
                    <div style="font-weight:600; color:#334155; margin-bottom:6px;">No Active Draft in Staging</div>
                    <div style="font-size:0.8125rem; margin-bottom:16px;">All proposed configurations have been published or retired. You can create a new version draft from the current active policy.</div>
                    <button type="button" id="btn-create-next-draft" class="sa-btn sa-btn-primary sa-btn-sm">
                        + Fork New Draft Version
                    </button>
                </div>
            `;
            const forkBtn = document.getElementById('btn-create-next-draft');
            if (forkBtn) {
                forkBtn.addEventListener('click', () => {
                    openEditDraftModal(state.selectedPolicyKey, active);
                });
            }
            return;
        }

        elements.paneDraftConfig.innerHTML = `
            <div style="background-color:#FFFBEB; border:1px solid #FDE68A; border-radius:8px; padding:16px; margin-bottom:16px;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <div>
                        <span style="font-weight:700; color:#92400E;">Draft Staging v${draft.versionNumber}</span>
                        <span class="sa-badge sa-badge-draft" style="margin-left:8px;">UNPUBLISHED</span>
                    </div>
                    <div style="display:flex; gap:8px;">
                        <button type="button" id="btn-edit-draft-trigger" class="sa-btn sa-btn-secondary sa-btn-sm">
                            Edit Draft
                        </button>
                        <button type="button" id="btn-validate-draft-trigger" class="sa-btn sa-btn-secondary sa-btn-sm">
                            Validate Rules
                        </button>
                        <button type="button" id="btn-diff-draft-trigger" class="sa-btn sa-btn-secondary sa-btn-sm">
                            Preview Diff
                        </button>
                        <button type="button" id="btn-publish-draft-trigger" class="sa-btn sa-btn-primary sa-btn-sm" style="background-color:#059669;">
                            Authorize &amp; Publish
                        </button>
                    </div>
                </div>
                <div style="margin-top:8px; font-size:0.8125rem; color:#78350F;">
                    <strong>Change Rationale:</strong> ${escapeHtml(draft.changeRationale || 'No rationale recorded')}
                </div>
            </div>

            <div id="validation-report-box" style="display:none; margin-bottom:16px;"></div>

            <div class="sa-config-section">
                <div class="sa-config-title">Draft Credit Matrix (HC Units)</div>
                <div class="sa-config-grid">
                    <div class="sa-config-item">
                        <div class="sa-config-key">Base Reward</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${draft.baseRewardCredits || 0} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Interview Micro-Reward</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${draft.interviewMicroCredits || 0} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Hiring Milestone</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${draft.hiringMilestoneCredits || 0} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Max Credit Cap</div>
                        <div class="sa-config-val"><span class="sa-credit-pill">${draft.maxCreditCap || '—'} <span class="sa-credit-unit">HC</span></span></div>
                    </div>
                </div>
            </div>

            <div class="sa-config-section">
                <div class="sa-config-title">Draft Governance Constraints</div>
                <div class="sa-config-grid">
                    <div class="sa-config-item">
                        <div class="sa-config-key">Cooling-Off Period</div>
                        <div class="sa-config-val">${draft.coolingOffPeriodDays != null ? draft.coolingOffPeriodDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Attribution Window</div>
                        <div class="sa-config-val">${draft.attributionWindowDays != null ? draft.attributionWindowDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Retention Days</div>
                        <div class="sa-config-val">${draft.retentionDays != null ? draft.retentionDays + ' days' : '—'}</div>
                    </div>
                    <div class="sa-config-item">
                        <div class="sa-config-key">Expiration Days</div>
                        <div class="sa-config-val">${draft.expirationDays != null ? draft.expirationDays + ' days' : '—'}</div>
                    </div>
                </div>
            </div>
        `;

        document.getElementById('btn-edit-draft-trigger').addEventListener('click', () => {
            openEditDraftModal(state.selectedPolicyKey, draft);
        });

        document.getElementById('btn-validate-draft-trigger').addEventListener('click', () => {
            validateDraftRules(state.selectedPolicyKey);
        });

        document.getElementById('btn-diff-draft-trigger').addEventListener('click', () => {
            openDiffModal(state.selectedPolicyKey);
        });

        document.getElementById('btn-publish-draft-trigger').addEventListener('click', () => {
            openPublishModal(state.selectedPolicyKey);
        });
    }

    async function validateDraftRules(policyKey) {
        const reportBox = document.getElementById('validation-report-box');
        if (!reportBox) return;

        reportBox.style.display = 'block';
        reportBox.innerHTML = '<div style="color:#64748B; font-size:0.8125rem;">Validating draft rules...</div>';

        try {
            const resp = await PolicyApi.validateDraft(policyKey);
            if (resp && resp.success && resp.data) {
                const res = resp.data;
                if (res.valid) {
                    reportBox.innerHTML = `
                        <div style="background-color:#ECFDF5; border:1px solid #A7F3D0; border-radius:8px; padding:12px; font-size:0.8125rem; color:#065F46;">
                            <strong>Validation Passed:</strong> All financial and operational constraints are satisfied. Zero negative values, cap &gt;= sum of milestones, expiration &gt;= retention.
                        </div>
                    `;
                } else {
                    const errItems = (res.errors || []).map(e => `<li>${escapeHtml(e)}</li>`).join('');
                    reportBox.innerHTML = `
                        <div style="background-color:#FEF2F2; border:1px solid #FECACA; border-radius:8px; padding:12px; font-size:0.8125rem; color:#991B1B;">
                            <strong>Validation Invariants Violated (${(res.errors || []).length}):</strong>
                            <ul style="margin:6px 0 0 16px; padding:0;">${errItems}</ul>
                        </div>
                    `;
                }
            }
        } catch (err) {
            console.error('Validation error:', err);
            reportBox.innerHTML = `
                <div style="background-color:#FEF2F2; border:1px solid #FECACA; border-radius:8px; padding:12px; font-size:0.8125rem; color:#991B1B;">
                    Error executing validation engine.
                </div>
            `;
        }
    }

    function renderVersionHistoryPane(versions) {
        if (!versions || versions.length === 0) {
            elements.versionHistoryTbody.innerHTML = `
                <tr><td colspan="5" style="text-align:center; padding:24px; color:#64748B;">No version history records found.</td></tr>
            `;
            return;
        }

        const rows = versions.map((v) => {
            const effFrom = formatDate(v.effectiveFrom);
            const effUntil = v.effectiveUntil ? formatDate(v.effectiveUntil) : 'Indefinite';
            const shortChecksum = v.versionChecksum ? v.versionChecksum.substring(0, 16) + '...' : '—';

            return `
                <tr>
                    <td style="font-family:ui-monospace, monospace; font-weight:700;">v${v.versionNumber}</td>
                    <td>${renderStatusBadge(v.status)}</td>
                    <td style="font-size:0.75rem; color:#475569;">
                        <div>${effFrom}</div>
                        <div>to ${effUntil}</div>
                    </td>
                    <td style="font-size:0.75rem; color:#64748B;">${formatDate(v.publishedAt)}</td>
                    <td style="font-family:ui-monospace, monospace; font-size:0.6875rem; color:#475569;" title="${escapeHtml(v.versionChecksum || '')}">
                        ${shortChecksum}
                    </td>
                </tr>
            `;
        }).join('');

        elements.versionHistoryTbody.innerHTML = rows;
    }

    function renderAuditLogPane(audits) {
        if (!audits || audits.length === 0) {
            elements.auditLogTimeline.innerHTML = `
                <div style="text-align:center; padding:24px; color:#64748B;">No audit entries found.</div>
            `;
            return;
        }

        const items = audits.map((a) => `
            <div style="border-left:2px solid #CBD5E1; padding-left:14px; margin-bottom:16px; position:relative;">
                <div style="position:absolute; left:-6px; top:0; width:10px; height:10px; border-radius:50%; background-color:#2563EB;"></div>
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:2px;">
                    <span style="font-weight:700; font-size:0.8125rem; color:#0F172A;">${escapeHtml(a.action)} (v${a.versionNumber})</span>
                    <span style="font-size:0.75rem; color:#64748B;">${formatDate(a.createdAt)}</span>
                </div>
                <div style="font-size:0.75rem; color:#475569; margin-bottom:4px;">
                    Operator: <strong>${escapeHtml(a.operatorEmail || 'System Admin')}</strong>
                </div>
                <div style="font-size:0.8125rem; color:#334155; line-height:1.4;">
                    ${escapeHtml(a.changeSummary || '')}
                </div>
            </div>
        `).join('');

        elements.auditLogTimeline.innerHTML = items;
    }

    // =========================================================================
    // MODAL HANDLERS
    // =========================================================================

    function openModal(modalEl) {
        closeAllModals();
        if (modalEl) modalEl.classList.add('active');
    }

    function closeAllModals() {
        document.querySelectorAll('.sa-modal-backdrop').forEach((m) => m.classList.remove('active'));
    }

    // Modal 1: Create Policy Form
    async function handleCreatePolicy(e) {
        e.preventDefault();
        const payload = {
            policyKey: document.getElementById('new-policy-key').value.trim(),
            name: document.getElementById('new-policy-name').value.trim(),
            category: document.getElementById('new-category').value,
            attributionModel: document.getElementById('new-attribution-model').value,
            description: document.getElementById('new-description').value.trim(),
            coolingOffPeriodDays: parseInt(document.getElementById('new-cooling-off').value, 10),
            attributionWindowDays: parseInt(document.getElementById('new-attribution-window').value, 10),
            probationPeriodDays: parseInt(document.getElementById('new-probation-days').value, 10),
            maxCampaignDurationDays: parseInt(document.getElementById('new-max-campaign-days').value, 10),
            baseRewardCredits: parseFloat(document.getElementById('new-base-credits').value),
            interviewMicroCredits: parseFloat(document.getElementById('new-interview-credits').value),
            hiringMilestoneCredits: parseFloat(document.getElementById('new-hiring-credits').value),
            maxCreditCap: parseFloat(document.getElementById('new-max-cap').value),
            retentionDays: parseInt(document.getElementById('new-retention-days').value, 10),
            expirationDays: parseInt(document.getElementById('new-expiration-days').value, 10),
            changeRationale: document.getElementById('new-change-rationale').value.trim()
        };

        try {
            const resp = await PolicyApi.createPolicy(payload);
            if (resp && resp.success) {
                showToast(`Policy ${payload.policyKey} created in DRAFT state.`, 'success');
                closeAllModals();
                await Promise.all([loadMetrics(), loadPolicies()]);
                openPolicyDrawer(payload.policyKey);
            } else {
                showToast(resp.message || 'Failed to create policy', 'error');
            }
        } catch (err) {
            console.error('Error creating policy:', err);
            showToast('Error submitting policy creation request', 'error');
        }
    }

    // Modal 2: Edit Draft Modal
    function openEditDraftModal(policyKey, existingConfig) {
        document.getElementById('edit-policy-key').value = policyKey;
        document.getElementById('edit-change-rationale').value = '';

        if (existingConfig) {
            document.getElementById('edit-cooling-off').value = existingConfig.coolingOffPeriodDays != null ? existingConfig.coolingOffPeriodDays : 30;
            document.getElementById('edit-attribution-window').value = existingConfig.attributionWindowDays != null ? existingConfig.attributionWindowDays : 90;
            document.getElementById('edit-probation-days').value = existingConfig.probationPeriodDays != null ? existingConfig.probationPeriodDays : 90;
            document.getElementById('edit-max-campaign-days').value = existingConfig.maxCampaignDurationDays != null ? existingConfig.maxCampaignDurationDays : 180;
            document.getElementById('edit-base-credits').value = existingConfig.baseRewardCredits != null ? existingConfig.baseRewardCredits : 500;
            document.getElementById('edit-interview-credits').value = existingConfig.interviewMicroCredits != null ? existingConfig.interviewMicroCredits : 100;
            document.getElementById('edit-hiring-credits').value = existingConfig.hiringMilestoneCredits != null ? existingConfig.hiringMilestoneCredits : 1000;
            document.getElementById('edit-max-cap').value = existingConfig.maxCreditCap != null ? existingConfig.maxCreditCap : 3000;
            document.getElementById('edit-retention-days').value = existingConfig.retentionDays != null ? existingConfig.retentionDays : 30;
            document.getElementById('edit-expiration-days').value = existingConfig.expirationDays != null ? existingConfig.expirationDays : 365;
        }

        openModal(elements.editModal);
    }

    async function handleUpdateDraft(e) {
        e.preventDefault();
        const policyKey = document.getElementById('edit-policy-key').value;
        const payload = {
            changeRationale: document.getElementById('edit-change-rationale').value.trim(),
            coolingOffPeriodDays: parseInt(document.getElementById('edit-cooling-off').value, 10),
            attributionWindowDays: parseInt(document.getElementById('edit-attribution-window').value, 10),
            probationPeriodDays: parseInt(document.getElementById('edit-probation-days').value, 10),
            maxCampaignDurationDays: parseInt(document.getElementById('edit-max-campaign-days').value, 10),
            baseRewardCredits: parseFloat(document.getElementById('edit-base-credits').value),
            interviewMicroCredits: parseFloat(document.getElementById('edit-interview-credits').value),
            hiringMilestoneCredits: parseFloat(document.getElementById('edit-hiring-credits').value),
            maxCreditCap: parseFloat(document.getElementById('edit-max-cap').value),
            retentionDays: parseInt(document.getElementById('edit-retention-days').value, 10),
            expirationDays: parseInt(document.getElementById('edit-expiration-days').value, 10)
        };

        const effFromVal = document.getElementById('edit-effective-from').value;
        if (effFromVal) payload.effectiveFrom = new Date(effFromVal).toISOString();

        const effUntilVal = document.getElementById('edit-effective-until').value;
        if (effUntilVal) payload.effectiveUntil = new Date(effUntilVal).toISOString();

        try {
            const resp = await PolicyApi.updatePolicyDraft(policyKey, payload);
            if (resp && resp.success) {
                showToast(`Draft version v${resp.data.versionNumber} saved successfully.`, 'success');
                closeAllModals();
                await Promise.all([loadMetrics(), loadPolicies()]);
                if (state.selectedPolicyKey === policyKey) {
                    openPolicyDrawer(policyKey);
                }
            } else {
                showToast(resp.message || 'Failed to update draft', 'error');
            }
        } catch (err) {
            console.error('Error updating draft:', err);
            showToast('Error saving draft configuration', 'error');
        }
    }

    // Modal 3: Diff Modal
    async function openDiffModal(policyKey) {
        state.selectedPolicyKey = policyKey;
        elements.diffContainer.innerHTML = '<div style="color:#64748B; padding:16px;">Computing differences...</div>';
        openModal(elements.diffModal);

        try {
            const resp = await PolicyApi.getDiff(policyKey);
            if (resp && resp.success && resp.data) {
                const diff = resp.data;
                renderDiffModal(diff);
            } else {
                elements.diffContainer.innerHTML = `
                    <div style="color:#DC2626; padding:16px;">Failed to calculate policy differences.</div>
                `;
            }
        } catch (err) {
            console.error('Diff error:', err);
            elements.diffContainer.innerHTML = `
                <div style="color:#DC2626; padding:16px;">Error calculating diff: ${escapeHtml(err.message)}</div>
            `;
        }
    }

    function renderDiffModal(diff) {
        document.getElementById('diff-intro-text').textContent =
            `Comparing Draft (v${diff.draftVersionNumber}) with Published Policy (v${diff.activeVersionNumber || 'None'}). ${diff.summary || ''}`;

        if (!diff.fieldDifferences || diff.fieldDifferences.length === 0) {
            elements.diffContainer.innerHTML = `
                <div style="background-color:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:24px; text-align:center; color:#64748B;">
                    <div style="font-weight:600; color:#334155; margin-bottom:4px;">No Configuration Changes Detected</div>
                    <div style="font-size:0.8125rem;">Draft version parameters are identical to the currently active platform version.</div>
                </div>
            `;
            return;
        }

        const rows = diff.fieldDifferences.map((f) => `
            <tr>
                <td style="font-weight:600; color:#0F172A;">${escapeHtml(f.fieldName)}</td>
                <td class="sa-diff-old">${escapeHtml(f.oldValue)}</td>
                <td class="sa-diff-new">${escapeHtml(f.newValue)}</td>
                <td style="font-size:0.75rem; color:#475569;">${escapeHtml(f.impactExplanation || '—')}</td>
            </tr>
        `).join('');

        elements.diffContainer.innerHTML = `
            <table class="sa-diff-table">
                <thead>
                    <tr>
                        <th style="width:25%;">Parameter Field</th>
                        <th style="width:22%;">Active Published (Old)</th>
                        <th style="width:23%;">Pending Draft (New)</th>
                        <th style="width:30%;">Governance Impact</th>
                    </tr>
                </thead>
                <tbody>
                    ${rows}
                </tbody>
            </table>
        `;
    }

    // Modal 4: Publish Modal
    function openPublishModal(policyKey) {
        state.selectedPolicyKey = policyKey;
        document.getElementById('publish-policy-key').value = policyKey;
        document.getElementById('publish-change-rationale').value = '';
        document.getElementById('publish-effective-from').value = '';
        document.getElementById('publish-effective-until').value = '';
        openModal(elements.publishModal);
    }

    async function handlePublishPolicy(e) {
        e.preventDefault();
        const policyKey = document.getElementById('publish-policy-key').value;
        const payload = {
            changeRationale: document.getElementById('publish-change-rationale').value.trim()
        };

        const effFromVal = document.getElementById('publish-effective-from').value;
        if (effFromVal) payload.effectiveFrom = new Date(effFromVal).toISOString();

        const effUntilVal = document.getElementById('publish-effective-until').value;
        if (effUntilVal) payload.effectiveUntil = new Date(effUntilVal).toISOString();

        try {
            const resp = await PolicyApi.publishPolicy(policyKey, payload);
            if (resp && resp.success) {
                showToast(`Policy version v${resp.data.versionNumber} successfully authorized and published.`, 'success');
                closeAllModals();
                await Promise.all([loadMetrics(), loadPolicies()]);
                if (state.selectedPolicyKey === policyKey) {
                    openPolicyDrawer(policyKey);
                }
            } else {
                showToast(resp.message || 'Failed to publish policy', 'error');
            }
        } catch (err) {
            console.error('Error publishing policy:', err);
            showToast('Error submitting publish request', 'error');
        }
    }

    // Modal 5: Retire Modal
    function openRetireModal(policyKey) {
        state.selectedPolicyKey = policyKey;
        document.getElementById('retire-policy-key').value = policyKey;
        document.getElementById('retire-reason').value = '';
        openModal(elements.retireModal);
    }

    async function handleRetirePolicy(e) {
        e.preventDefault();
        const policyKey = document.getElementById('retire-policy-key').value;
        const reason = document.getElementById('retire-reason').value.trim();

        try {
            const resp = await PolicyApi.retirePolicy(policyKey, reason);
            if (resp && resp.success) {
                showToast(`Policy ${policyKey} successfully retired.`, 'success');
                closeAllModals();
                await Promise.all([loadMetrics(), loadPolicies()]);
                if (state.selectedPolicyKey === policyKey) {
                    openPolicyDrawer(policyKey);
                }
            } else {
                showToast(resp.message || 'Failed to retire policy', 'error');
            }
        } catch (err) {
            console.error('Error retiring policy:', err);
            showToast('Error retiring policy', 'error');
        }
    }

    // DOM Ready
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();

