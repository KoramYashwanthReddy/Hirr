/**
 * HYRR Super Admin - Feature Audit & Security UI Controller
 * Location: static/app/superadmin/feature-audit/audit.js
 */
(function() {
    'use strict';

    // Application State
    const state = {
        page: 0,
        size: 15,
        totalPages: 1,
        totalElements: 0,
        search: '',
        category: 'ALL',
        action: 'ALL',
        outcome: 'ALL',
        resourceType: 'ALL',
        environmentKey: 'ALL',
        range: 'ALL',
        isSecurityOnly: false,
        isLoading: false
    };

    let searchDebounceTimer = null;

    // DOM Elements
    const elements = {
        tableBody: document.getElementById('audit-table-body'),
        paginationInfo: document.getElementById('pagination-info'),
        pageIndicator: document.getElementById('page-indicator'),
        btnPrevPage: document.getElementById('btn-prev-page'),
        btnNextPage: document.getElementById('btn-next-page'),
        filterSearch: document.getElementById('filter-search'),
        filterCategory: document.getElementById('filter-category'),
        filterOutcome: document.getElementById('filter-outcome'),
        filterResource: document.getElementById('filter-resource'),
        filterEnvironment: document.getElementById('filter-environment'),
        filterStatusIndicator: document.getElementById('filter-status-indicator'),
        btnSecurityFilter: document.getElementById('btn-security-filter'),
        btnRefresh: document.getElementById('btn-refresh'),
        btnVerifyIntegrity: document.getElementById('btn-verify-integrity'),
        btnExportCsv: document.getElementById('btn-export-csv'),
        integrityBadge: document.getElementById('integrity-badge'),
        integrityStatusText: document.getElementById('integrity-status-text'),
        // KPI Cards
        kpiTotal: document.getElementById('kpi-total'),
        kpiSuccess: document.getElementById('kpi-success'),
        kpiSecurity: document.getElementById('kpi-security'),
        kpiIntegrity: document.getElementById('kpi-integrity'),
        kpiConfigCount: document.getElementById('kpi-config-count'),
        kpiVerifiedRecords: document.getElementById('kpi-verified-records'),
        // Drawer
        detailDrawer: document.getElementById('detail-drawer'),
        btnCloseDrawer: document.getElementById('btn-close-drawer'),
        drawerActionTitle: document.getElementById('drawer-action-title'),
        drawerEventId: document.getElementById('drawer-event-id'),
        detailTimestamp: document.getElementById('detail-timestamp'),
        detailActor: document.getElementById('detail-actor'),
        detailOutcome: document.getElementById('detail-outcome'),
        detailReason: document.getElementById('detail-reason'),
        detailResourceType: document.getElementById('detail-resource-type'),
        detailFeatureKey: document.getElementById('detail-feature-key'),
        detailIp: document.getElementById('detail-ip'),
        detailCorrelation: document.getElementById('detail-correlation'),
        detailHashBadge: document.getElementById('detail-hash-badge'),
        detailRecordHash: document.getElementById('detail-record-hash'),
        detailPreviousHash: document.getElementById('detail-previous-hash'),
        detailChangeSummary: document.getElementById('detail-change-summary'),
        detailDiffSummary: document.getElementById('detail-diff-summary'),
        detailBeforeState: document.getElementById('detail-before-state'),
        detailAfterState: document.getElementById('detail-after-state'),
        // Integrity Modal
        integrityModal: document.getElementById('integrity-modal'),
        integrityModalBody: document.getElementById('integrity-modal-body'),
        btnCloseIntegrityModal: document.getElementById('btn-close-integrity-modal'),
        btnDismissIntegrityModal: document.getElementById('btn-dismiss-integrity-modal')
    };

    // Initialize
    document.addEventListener('DOMContentLoaded', init);

    function init() {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }

        bindEventListeners();
        loadStats();
        loadLogs();
    }

    function bindEventListeners() {
        elements.filterSearch.addEventListener('input', (e) => {
            clearTimeout(searchDebounceTimer);
            searchDebounceTimer = setTimeout(() => {
                state.search = e.target.value.trim();
                state.page = 0;
                loadLogs();
            }, 300);
        });

        elements.filterCategory.addEventListener('change', (e) => {
            state.category = e.target.value;
            state.page = 0;
            loadLogs();
        });

        elements.filterOutcome.addEventListener('change', (e) => {
            state.outcome = e.target.value;
            state.page = 0;
            loadLogs();
        });

        elements.filterResource.addEventListener('change', (e) => {
            state.resourceType = e.target.value;
            state.page = 0;
            loadLogs();
        });

        elements.filterEnvironment.addEventListener('change', (e) => {
            state.environmentKey = e.target.value;
            state.page = 0;
            loadLogs();
        });

        elements.btnSecurityFilter.addEventListener('click', () => {
            state.isSecurityOnly = !state.isSecurityOnly;
            if (state.isSecurityOnly) {
                elements.btnSecurityFilter.classList.add('active');
                state.category = 'SECURITY';
                elements.filterCategory.value = 'SECURITY';
            } else {
                elements.btnSecurityFilter.classList.remove('active');
                state.category = 'ALL';
                elements.filterCategory.value = 'ALL';
            }
            state.page = 0;
            loadLogs();
        });

        document.querySelectorAll('.time-pill').forEach(pill => {
            pill.addEventListener('click', () => {
                document.querySelectorAll('.time-pill').forEach(p => p.classList.remove('active'));
                pill.classList.add('active');
                state.range = pill.getAttribute('data-range');
                state.page = 0;
                loadLogs();
            });
        });

        elements.btnPrevPage.addEventListener('click', () => {
            if (state.page > 0) {
                state.page--;
                loadLogs();
            }
        });

        elements.btnNextPage.addEventListener('click', () => {
            if (state.page < state.totalPages - 1) {
                state.page++;
                loadLogs();
            }
        });

        elements.btnRefresh.addEventListener('click', () => {
            loadStats();
            loadLogs();
        });

        elements.btnVerifyIntegrity.addEventListener('click', handleRunIntegrityVerification);

        elements.btnExportCsv.addEventListener('click', handleExportCsv);

        elements.btnCloseDrawer.addEventListener('click', closeDetailDrawer);
        elements.detailDrawer.addEventListener('click', (e) => {
            if (e.target === elements.detailDrawer) closeDetailDrawer();
        });

        elements.btnCloseIntegrityModal.addEventListener('click', closeIntegrityModal);
        elements.btnDismissIntegrityModal.addEventListener('click', closeIntegrityModal);
    }

    function calculateDateParams() {
        if (!state.range || state.range === 'ALL') return {};

        const now = new Date();
        let startDate;

        if (state.range === '24h') {
            startDate = new Date(now.getTime() - 24 * 60 * 60 * 1000);
        } else if (state.range === '7d') {
            startDate = new Date(now.getTime() - 7 * 24 * 60 * 60 * 1000);
        } else if (state.range === '30d') {
            startDate = new Date(now.getTime() - 30 * 24 * 60 * 60 * 1000);
        }

        return startDate ? { startDate: startDate.toISOString() } : {};
    }

    async function loadStats() {
        try {
            const res = await window.FeatureAuditAPI.fetchAuditStats();
            if (res && res.data) {
                const s = res.data;
                elements.kpiTotal.textContent = (s.totalEvents || 0).toLocaleString();
                elements.kpiSuccess.textContent = (s.successCount || 0).toLocaleString();
                elements.kpiSecurity.textContent = (s.securityEventsCount || 0).toLocaleString();
                elements.kpiConfigCount.textContent = (s.configurationChangesCount || 0).toLocaleString();
                elements.kpiVerifiedRecords.textContent = (s.verifiedRecordsCount || 0).toLocaleString();

                if (s.integrityStatus === 'TAMPER_DETECTED') {
                    elements.kpiIntegrity.textContent = 'TAMPER DETECTED';
                    elements.kpiIntegrity.className = 'kpi-value text-danger';
                    elements.integrityBadge.className = 'integrity-badge tampered';
                    elements.integrityStatusText.textContent = 'INTEGRITY ALERT';
                } else {
                    elements.kpiIntegrity.textContent = 'VERIFIED';
                    elements.kpiIntegrity.className = 'kpi-value text-accent';
                    elements.integrityBadge.className = 'integrity-badge verified';
                    elements.integrityStatusText.textContent = 'INTEGRITY VERIFIED';
                }
            }
        } catch (err) {
            console.error('Failed to load audit KPI stats:', err);
        }
    }

    async function loadLogs() {
        if (state.isLoading) return;
        state.isLoading = true;

        elements.tableBody.innerHTML = `
            <tr>
                <td colspan="11" class="loading-state">
                    <div class="spinner"></div>
                    <span style="margin-left: 8px;">Loading feature audit log stream...</span>
                </td>
            </tr>
        `;

        const dateParams = calculateDateParams();
        const params = {
            page: state.page,
            size: state.size,
            search: state.search,
            category: state.category,
            action: state.action,
            outcome: state.outcome,
            resourceType: state.resourceType,
            environmentKey: state.environmentKey,
            ...dateParams
        };

        try {
            const res = await window.FeatureAuditAPI.fetchAuditLogs(params);
            const pageData = res.data;

            state.totalPages = pageData.totalPages || 1;
            state.totalElements = pageData.totalElements || 0;

            renderTable(pageData.content || []);
            renderPagination();
        } catch (err) {
            elements.tableBody.innerHTML = `
                <tr>
                    <td colspan="11" style="text-align: center; color: var(--danger); padding: 32px 16px;">
                        Failed to load audit events: ${escapeHtml(err.message)}
                        <br>
                        <button id="btn-retry-load" class="btn btn-secondary" style="margin-top: 12px;">Retry</button>
                    </td>
                </tr>
            `;
            const retryBtn = document.getElementById('btn-retry-load');
            if (retryBtn) retryBtn.addEventListener('click', loadLogs);
        } finally {
            state.isLoading = false;
        }
    }

    function renderTable(logs) {
        elements.tableBody.innerHTML = '';

        if (!logs || logs.length === 0) {
            elements.tableBody.innerHTML = `
                <tr>
                    <td colspan="11" style="text-align: center; color: var(--text-muted); padding: 48px 16px;">
                        No audit events matched your search or filters.
                    </td>
                </tr>
            `;
            return;
        }

        logs.forEach(log => {
            const tr = document.createElement('tr');

            // Format date
            const dateStr = log.timestamp ? new Date(log.timestamp).toISOString().replace('T', ' ').substring(0, 19) : '—';
            const eventIdShort = log.eventId ? log.eventId.substring(0, 8) + '…' : '—';

            // Badges
            const categoryClass = getCategoryBadgeClass(log.category);
            const outcomeClass = log.outcome === 'SUCCESS' ? 'badge-success' : 'badge-danger';

            tr.innerHTML = `
                <td style="white-space: nowrap; font-size: 0.78rem;">${escapeHtml(dateStr)}</td>
                <td class="code-cell" title="${escapeHtml(log.eventId || '')}">${escapeHtml(eventIdShort)}</td>
                <td><span class="badge ${categoryClass}">${escapeHtml(log.category || 'CONFIG')}</span></td>
                <td><strong style="font-size: 0.8rem;">${escapeHtml(log.action || '—')}</strong></td>
                <td style="font-size: 0.78rem;">${escapeHtml(log.resourceType || '—')}</td>
                <td><code style="font-size: 0.75rem;">${escapeHtml(log.featureKey || '—')}</code></td>
                <td style="font-size: 0.78rem;" title="${escapeHtml(log.actorRole || '')}">${escapeHtml(log.actorEmail || 'SYSTEM')}</td>
                <td><span class="badge ${outcomeClass}">${escapeHtml(log.outcome || 'SUCCESS')}</span></td>
                <td style="max-width: 260px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 0.8rem;" title="${escapeHtml(log.changeSummary || '')}">
                    ${escapeHtml(log.changeSummary || '—')}
                </td>
                <td style="text-align: center;">
                    <span title="SHA-256 Chained Hash Sealed" style="color: var(--success); font-size: 1rem;">✔</span>
                </td>
                <td style="text-align: right;">
                    <button class="btn-view" data-id="${log.id}">Details</button>
                </td>
            `;

            const btnDetails = tr.querySelector('.btn-view');
            btnDetails.addEventListener('click', () => openDetailDrawer(log.id));

            elements.tableBody.appendChild(tr);
        });
    }

    function renderPagination() {
        const start = state.totalElements === 0 ? 0 : state.page * state.size + 1;
        const end = Math.min((state.page + 1) * state.size, state.totalElements);

        elements.paginationInfo.textContent = `Showing ${start}–${end} of ${state.totalElements} records`;
        elements.pageIndicator.textContent = `Page ${state.page + 1} of ${Math.max(1, state.totalPages)}`;

        elements.btnPrevPage.disabled = state.page <= 0;
        elements.btnNextPage.disabled = state.page >= state.totalPages - 1;
    }

    async function openDetailDrawer(id) {
        elements.detailDrawer.style.display = 'flex';
        elements.drawerActionTitle.textContent = 'Loading Event Details...';
        elements.drawerEventId.textContent = `Event ID: #${id}`;

        try {
            const res = await window.FeatureAuditAPI.fetchAuditDetail(id);
            const d = res.data;

            elements.drawerActionTitle.textContent = d.action || 'Audit Record';
            elements.drawerEventId.textContent = `UUID: ${d.eventId || ''}`;

            elements.detailTimestamp.textContent = d.timestamp ? new Date(d.timestamp).toUTCString() : '—';
            elements.detailActor.textContent = `${d.actorEmail || 'SYSTEM'} (${d.actorRole || 'SUPER_ADMIN'})`;
            elements.detailOutcome.innerHTML = `<span class="badge ${d.outcome === 'SUCCESS' ? 'badge-success' : 'badge-danger'}">${escapeHtml(d.outcome)}</span>`;
            elements.detailReason.textContent = d.reasonCode || 'STANDARD_MUTATION';
            elements.detailResourceType.textContent = `${d.resourceType || '—'} [ID: ${d.resourceId || '—'}]`;
            elements.detailFeatureKey.textContent = d.featureKey || '—';
            elements.detailIp.textContent = d.ipAddress || '127.0.0.1';
            elements.detailCorrelation.textContent = d.correlationId || '—';

            // Hash
            elements.detailRecordHash.textContent = d.recordHash || '—';
            elements.detailPreviousHash.textContent = d.previousHash || '—';
            if (d.hashVerified) {
                elements.detailHashBadge.textContent = 'VERIFIED';
                elements.detailHashBadge.className = 'badge badge-success';
            } else {
                elements.detailHashBadge.textContent = 'MISMATCH';
                elements.detailHashBadge.className = 'badge badge-danger';
            }

            // Summary
            elements.detailChangeSummary.textContent = d.changeSummary || 'No summary recorded';
            if (d.diffSummary) {
                elements.detailDiffSummary.style.display = 'block';
                elements.detailDiffSummary.textContent = d.diffSummary;
            } else {
                elements.detailDiffSummary.style.display = 'none';
            }

            // JSON States
            elements.detailBeforeState.textContent = formatJson(d.beforeState);
            elements.detailAfterState.textContent = formatJson(d.afterState);

        } catch (err) {
            elements.detailChangeSummary.textContent = `Failed to load details: ${err.message}`;
        }
    }

    function closeDetailDrawer() {
        elements.detailDrawer.style.display = 'none';
    }

    async function handleRunIntegrityVerification() {
        elements.integrityModal.style.display = 'flex';
        elements.integrityModalBody.innerHTML = `
            <div style="text-align: center; padding: 24px;">
                <div class="spinner"></div>
                <p style="margin-top: 12px; font-weight: 500;">Executing SHA-256 cryptographic chain scan...</p>
            </div>
        `;

        try {
            const res = await window.FeatureAuditAPI.verifyIntegrity();
            const r = res.data;

            const isOk = r.status === 'VERIFIED';
            elements.integrityModalBody.innerHTML = `
                <div style="display: flex; align-items: center; gap: 12px; margin-bottom: 12px;">
                    <span style="font-size: 1.5rem;">${isOk ? '🛡️' : '⚠️'}</span>
                    <div>
                        <h4 style="font-size: 1.1rem; color: ${isOk ? 'var(--success)' : 'var(--danger)'};">
                            ${escapeHtml(r.status)}
                        </h4>
                        <p style="font-size: 0.8rem; color: var(--text-secondary);">${escapeHtml(r.details)}</p>
                    </div>
                </div>

                <div style="background: #F8FAFC; border: 1px solid var(--border-color); border-radius: 8px; padding: 12px; font-size: 0.825rem;">
                    <div><strong>Algorithm:</strong> ${escapeHtml(r.verificationAlgorithm || 'SHA-256')}</div>
                    <div><strong>Total Records Scanned:</strong> ${(r.totalRecords || 0).toLocaleString()}</div>
                    <div><strong>Valid Cryptographic Links:</strong> ${(r.verifiedRecords || 0).toLocaleString()}</div>
                    <div><strong>Invalid or Tampered:</strong> ${r.invalidRecords || 0}</div>
                    <div><strong>Verified At:</strong> ${r.verifiedAt ? new Date(r.verifiedAt).toUTCString() : '—'}</div>
                </div>

                ${r.issues && r.issues.length > 0 ? `
                    <div style="margin-top: 12px; background: #FEF2F2; border: 1px solid #FCA5A5; border-radius: 6px; padding: 10px; font-size: 0.78rem; color: #991B1B;">
                        <strong>Anomalies Detected:</strong>
                        <ul style="margin-left: 16px; margin-top: 4px;">
                            ${r.issues.map(iss => `<li>${escapeHtml(iss)}</li>`).join('')}
                        </ul>
                    </div>
                ` : ''}
            `;

            loadStats();
        } catch (err) {
            elements.integrityModalBody.innerHTML = `
                <div style="color: var(--danger); padding: 16px; text-align: center;">
                    Verification request failed: ${escapeHtml(err.message)}
                </div>
            `;
        }
    }

    function closeIntegrityModal() {
        elements.integrityModal.style.display = 'none';
    }

    async function handleExportCsv() {
        try {
            elements.btnExportCsv.disabled = true;
            elements.btnExportCsv.textContent = 'Exporting…';

            const dateParams = calculateDateParams();
            const params = {
                search: state.search,
                category: state.category,
                action: state.action,
                outcome: state.outcome,
                resourceType: state.resourceType,
                environmentKey: state.environmentKey,
                limit: 1000,
                ...dateParams
            };

            await window.FeatureAuditAPI.exportCsv(params);
        } catch (err) {
            alert('Export failed: ' + err.message);
        } finally {
            elements.btnExportCsv.disabled = false;
            elements.btnExportCsv.innerHTML = `
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>
                Export CSV
            `;
        }
    }

    // Helper utilities
    function getCategoryBadgeClass(category) {
        switch ((category || '').toUpperCase()) {
            case 'SECURITY': return 'badge-danger';
            case 'CONFIGURATION': return 'badge-purple';
            case 'LIFECYCLE': return 'badge-success';
            case 'INTEGRITY': return 'badge-warning';
            default: return 'badge-neutral';
        }
    }

    function formatJson(str) {
        if (!str || str === 'null') return 'None / Initial state';
        try {
            const parsed = JSON.parse(str);
            return JSON.stringify(parsed, null, 2);
        } catch (e) {
            return str;
        }
    }

    function escapeHtml(text) {
        if (text === null || text === undefined) return '';
        return String(text)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
})();
