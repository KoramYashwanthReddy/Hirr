/**
 * Super Admin Referral Audit Explorer & Compliance Reporting Controller (Module 88).
 * Handles DOM events, tab switching, timeline visualization, and compliance report generation.
 */
(function () {
    'use strict';

    let currentTab = 'tab-events';
    let eventsPage = 0;
    const pageSize = 20;
    let totalEventsCount = 0;

    document.addEventListener('DOMContentLoaded', init);

    function init() {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }

        bindTabs();
        bindFilters();
        bindTimeline();
        bindReports();
        bindDrawer();

        loadOverview();
        loadEvents();
    }

    // -------------------------------------------------------------------------
    // Tabs Navigation
    // -------------------------------------------------------------------------
    function bindTabs() {
        const tabs = document.querySelectorAll('.sa-audit-tab');
        tabs.forEach(tab => {
            tab.addEventListener('click', () => {
                const targetTabId = tab.getAttribute('data-tab');
                if (targetTabId === currentTab) return;

                tabs.forEach(t => t.classList.remove('active'));
                tab.classList.add('active');

                document.querySelectorAll('.sa-tab-panel').forEach(panel => panel.classList.remove('active'));
                const targetPanel = document.getElementById(targetTabId);
                if (targetPanel) targetPanel.classList.add('active');

                currentTab = targetTabId;

                if (currentTab === 'tab-events') {
                    loadEvents();
                } else if (currentTab === 'tab-privileged') {
                    loadPrivilegedAccess();
                } else if (currentTab === 'tab-reports') {
                    loadReportHistory();
                }
            });
        });
    }

    // -------------------------------------------------------------------------
    // Overview Metrics
    // -------------------------------------------------------------------------
    async function loadOverview() {
        try {
            const data = await window.ReferralAuditApi.getOverview();
            document.getElementById('metric-total-events').textContent = (data.totalEventsInScope || 0).toLocaleString();
            document.getElementById('metric-privileged-actions').textContent = (data.totalPrivilegedActions || 0).toLocaleString();
            document.getElementById('metric-financial-events').textContent = (data.totalFinancialEvents || 0).toLocaleString();
            document.getElementById('metric-denied-events').textContent = (data.totalSecurityDeniedEvents || 0).toLocaleString();
            document.getElementById('metric-dispute-events').textContent = (data.totalDisputeEvents || 0).toLocaleString();
        } catch (err) {
            console.error('Failed to load audit overview:', err);
        }
    }

    // -------------------------------------------------------------------------
    // Audit Events Stream
    // -------------------------------------------------------------------------
    function bindFilters() {
        document.getElementById('btn-apply-filters').addEventListener('click', () => {
            eventsPage = 0;
            loadEvents();
        });

        document.getElementById('btn-reset-filters').addEventListener('click', () => {
            document.getElementById('filter-category').value = '';
            document.getElementById('filter-outcome').value = '';
            document.getElementById('filter-company-id').value = '';
            document.getElementById('filter-referral-id').value = '';
            document.getElementById('filter-query').value = '';
            eventsPage = 0;
            loadEvents();
        });

        document.getElementById('btn-refresh-audit').addEventListener('click', () => {
            loadOverview();
            if (currentTab === 'tab-events') loadEvents();
            else if (currentTab === 'tab-privileged') loadPrivilegedAccess();
            else if (currentTab === 'tab-reports') loadReportHistory();
        });

        document.getElementById('btn-events-prev').addEventListener('click', () => {
            if (eventsPage > 0) {
                eventsPage--;
                loadEvents();
            }
        });

        document.getElementById('btn-events-next').addEventListener('click', () => {
            if ((eventsPage + 1) * pageSize < totalEventsCount) {
                eventsPage++;
                loadEvents();
            }
        });
    }

    async function loadEvents() {
        const tbody = document.getElementById('events-tbody');
        tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #94A3B8; padding: 32px;">Loading audit events...</td></tr>';

        const filters = {
            category: document.getElementById('filter-category').value,
            outcome: document.getElementById('filter-outcome').value,
            companyId: document.getElementById('filter-company-id').value,
            referralId: document.getElementById('filter-referral-id').value,
            actorQuery: document.getElementById('filter-query').value
        };

        try {
            const pageData = await window.ReferralAuditApi.searchEvents(filters, eventsPage, pageSize);
            const events = pageData.content || [];
            totalEventsCount = pageData.totalElements || 0;

            document.getElementById('events-pagination-info').textContent =
                `Showing ${events.length > 0 ? (eventsPage * pageSize + 1) : 0} - ${Math.min((eventsPage + 1) * pageSize, totalEventsCount)} of ${totalEventsCount}`;

            document.getElementById('btn-events-prev').disabled = eventsPage === 0;
            document.getElementById('btn-events-next').disabled = (eventsPage + 1) * pageSize >= totalEventsCount;

            if (events.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #94A3B8; padding: 32px;">No audit events found matching filters.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            events.forEach(e => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td style="font-family: monospace; font-size: 0.75rem;">${escapeHtml(e.eventUuid || '')}</td>
                    <td>${formatDate(e.occurredAt)}</td>
                    <td>${formatCategoryBadge(e.actionCategory)}</td>
                    <td><strong>${escapeHtml(e.eventDisplayName || e.eventType || '')}</strong></td>
                    <td>${escapeHtml(e.actorDisplayName || 'Unknown')}<br><small style="color: #64748B;">${escapeHtml(e.actorRole || '')}</small></td>
                    <td>${e.companyId ? escapeHtml(String(e.companyId)) : '<span style="color:#94A3B8;">Global</span>'}</td>
                    <td>${e.referralId ? '#' + escapeHtml(String(e.referralId)) : '-'}</td>
                    <td>${formatOutcomeBadge(e.outcome)}</td>
                    <td>
                        <button type="button" class="sa-btn sa-btn-outline btn-view-event" data-uuid="${escapeHtml(e.eventUuid)}" style="padding: 4px 8px; font-size: 0.75rem;">
                            Inspect
                        </button>
                    </td>
                `;
                tbody.appendChild(tr);
            });

            document.querySelectorAll('.btn-view-event').forEach(btn => {
                btn.addEventListener('click', () => {
                    const uuid = btn.getAttribute('data-uuid');
                    openEventDrawer(uuid);
                });
            });

        } catch (err) {
            console.error('Failed to load audit events:', err);
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #EF4444; padding: 24px;">Failed to load events: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // -------------------------------------------------------------------------
    // Event Detail Drawer
    // -------------------------------------------------------------------------
    function bindDrawer() {
        const overlay = document.getElementById('drawer-overlay');
        const drawer = document.getElementById('event-detail-drawer');
        const closeBtn = document.getElementById('btn-close-drawer');

        function close() {
            overlay.classList.remove('active');
            drawer.classList.remove('active');
        }

        closeBtn.addEventListener('click', close);
        overlay.addEventListener('click', close);
    }

    async function openEventDrawer(eventUuid) {
        try {
            const e = await window.ReferralAuditApi.getEventDetail(eventUuid);

            document.getElementById('drawer-event-uuid').textContent = e.eventUuid;
            document.getElementById('drawer-category').textContent = e.actionCategory || '-';
            document.getElementById('drawer-type').textContent = e.eventDisplayName || e.eventType || '-';
            document.getElementById('drawer-outcome').textContent = e.outcome || '-';
            document.getElementById('drawer-time').textContent = formatDate(e.occurredAt);

            document.getElementById('drawer-actor').textContent = e.actorDisplayName || 'Unknown';
            document.getElementById('drawer-role').textContent = e.actorRole || '-';
            document.getElementById('drawer-correlation').textContent = e.correlationId || '-';
            document.getElementById('drawer-channel').textContent = e.sourceChannel || '-';

            document.getElementById('drawer-referral-id').textContent = e.referralId ? '#' + e.referralId : 'None';
            document.getElementById('drawer-reward-id').textContent = e.rewardId ? '#' + e.rewardId : 'None';
            document.getElementById('drawer-ledger-ref').textContent = e.ledgerTransactionReference || 'None';
            document.getElementById('drawer-dispute-id').textContent = e.disputeId ? '#' + e.disputeId : 'None';

            document.getElementById('drawer-summary').textContent = e.changeSummary || '-';
            document.getElementById('drawer-reason').textContent = e.adminReason || 'None provided';

            document.getElementById('drawer-prev-snapshot').textContent = formatSnapshotJson(e.previousStateSnapshot);
            document.getElementById('drawer-next-snapshot').textContent = formatSnapshotJson(e.resultingStateSnapshot);

            document.getElementById('drawer-overlay').classList.add('active');
            document.getElementById('event-detail-drawer').classList.add('active');
        } catch (err) {
            alert('Failed to retrieve event detail: ' + err.message);
        }
    }

    // -------------------------------------------------------------------------
    // Lifecycle Timeline Explorer
    // -------------------------------------------------------------------------
    function bindTimeline() {
        document.getElementById('btn-trace-timeline').addEventListener('click', async () => {
            const targetType = document.getElementById('timeline-target-type').value;
            const targetRef = document.getElementById('timeline-target-ref').value.trim();

            if (!targetRef) {
                alert('Please enter a target reference or numeric identifier.');
                return;
            }

            const resultsView = document.getElementById('timeline-results-view');
            const stepsList = document.getElementById('timeline-steps-list');
            const noticeBox = document.getElementById('timeline-coverage-notice');

            resultsView.style.display = 'block';
            stepsList.innerHTML = '<div style="color: #64748B; padding: 20px;">Tracing audit events...</div>';
            noticeBox.innerHTML = '';

            try {
                const timeline = await window.ReferralAuditApi.getLifecycleTimeline(targetType, targetRef);

                document.getElementById('timeline-title').textContent = `Timeline for ${timeline.targetType} [${timeline.targetReference}]`;
                document.getElementById('timeline-meta').textContent = `Company Scope: ${timeline.companyId ? '#' + timeline.companyId : 'Global'} | Total Events: ${timeline.totalEvents}`;
                document.getElementById('timeline-status-badge').textContent = timeline.lifecycleStatus || 'ACTIVE';

                if (timeline.coverageNotes) {
                    noticeBox.innerHTML = `<div class="sa-timeline-gap"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg> ${escapeHtml(timeline.coverageNotes)}</div>`;
                }

                if (!timeline.timelineItems || timeline.timelineItems.length === 0) {
                    stepsList.innerHTML = '<div style="color: #94A3B8; padding: 20px;">No audit events found for this target.</div>';
                    return;
                }

                stepsList.innerHTML = '';
                timeline.timelineItems.forEach(item => {
                    const stepDiv = document.createElement('div');
                    stepDiv.className = 'sa-timeline-step';
                    stepDiv.innerHTML = `
                        <div class="sa-timeline-node">
                            <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                        </div>
                        <div class="sa-timeline-step-content">
                            <div class="sa-timeline-step-title">
                                <span>#${item.sequenceNumber} ${escapeHtml(item.displayName || item.eventType)}</span>
                                ${formatOutcomeBadge(item.outcome)}
                            </div>
                            <div class="sa-timeline-step-meta">
                                ${formatDate(item.occurredAt)} • Actor: ${escapeHtml(item.actorDisplayName)} (${escapeHtml(item.actorRole)})
                                ${item.ledgerTransactionReference ? ` • Ledger: <code style="font-size:0.75rem;">${escapeHtml(item.ledgerTransactionReference)}</code>` : ''}
                            </div>
                            <div class="sa-timeline-step-body">
                                ${escapeHtml(item.changeSummary || '')}
                            </div>
                            ${item.evidenceGapNotice ? `<div class="sa-timeline-gap">${escapeHtml(item.evidenceGapNotice)}</div>` : ''}
                        </div>
                    `;
                    stepsList.appendChild(stepDiv);
                });

            } catch (err) {
                stepsList.innerHTML = `<div style="color: #EF4444; padding: 20px;">Failed to trace lifecycle: ${escapeHtml(err.message)}</div>`;
            }
        });
    }

    // -------------------------------------------------------------------------
    // Privileged Access Log
    // -------------------------------------------------------------------------
    async function loadPrivilegedAccess() {
        const tbody = document.getElementById('privileged-tbody');
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #94A3B8; padding: 32px;">Loading privileged access records...</td></tr>';

        try {
            const pageData = await window.ReferralAuditApi.getPrivilegedAccess({}, 0, 50);
            const events = pageData.content || [];

            if (events.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #94A3B8; padding: 32px;">No privileged access logs recorded yet.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            events.forEach(e => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>${formatDate(e.occurredAt)}</td>
                    <td><strong>${escapeHtml(e.actorDisplayName || 'Unknown')}</strong><br><small style="color: #64748B;">${escapeHtml(e.actorEmailMasked || '')}</small></td>
                    <td><span class="sa-badge sa-badge-admin">${escapeHtml(e.actorRole || 'ADMIN')}</span></td>
                    <td>${escapeHtml(e.eventDisplayName || e.eventType || '')}</td>
                    <td>${escapeHtml(e.targetResourceType || '-')}${e.targetResourceId ? ' #' + e.targetResourceId : ''}</td>
                    <td>${e.companyId ? '#' + e.companyId : '<span style="color:#94A3B8;">Global</span>'}</td>
                    <td>${escapeHtml(e.adminReason || e.changeSummary || 'None provided')}</td>
                    <td>${formatOutcomeBadge(e.outcome)}</td>
                `;
                tbody.appendChild(tr);
            });
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #EF4444; padding: 24px;">Failed to load logs: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // -------------------------------------------------------------------------
    // Compliance Reports & Exports
    // -------------------------------------------------------------------------
    function bindReports() {
        const modal = document.getElementById('report-modal-overlay');
        const openBtn1 = document.getElementById('btn-open-report-modal');
        const openBtn2 = document.getElementById('btn-trigger-report-modal');
        const closeBtn = document.getElementById('btn-close-report-modal');
        const cancelBtn = document.getElementById('btn-cancel-report');
        const submitBtn = document.getElementById('btn-submit-generate-report');

        function openModal() {
            modal.classList.add('active');
        }

        function closeModal() {
            modal.classList.remove('active');
        }

        if (openBtn1) openBtn1.addEventListener('click', openModal);
        if (openBtn2) openBtn2.addEventListener('click', openModal);
        if (closeBtn) closeBtn.addEventListener('click', closeModal);
        if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

        submitBtn.addEventListener('click', async () => {
            const reportType = document.getElementById('report-type-select').value;
            const exportFormat = document.getElementById('report-format-select').value;
            const fromDateVal = document.getElementById('report-from-date').value;
            const toDateVal = document.getElementById('report-to-date').value;
            const companyScopeVal = document.getElementById('report-company-scope').value;
            const notes = document.getElementById('report-notes').value;

            const payload = {
                reportType,
                exportFormat,
                fromDate: fromDateVal ? new Date(fromDateVal).toISOString() : null,
                toDate: toDateVal ? new Date(toDateVal).toISOString() : null,
                companyId: companyScopeVal ? parseInt(companyScopeVal, 10) : null,
                notes: notes || null
            };

            submitBtn.disabled = true;
            submitBtn.textContent = 'Generating...';

            try {
                // Generate report metadata
                const summary = await window.ReferralAuditApi.generateReport(payload);

                // Trigger immediate file download
                const { blob, filename } = await window.ReferralAuditApi.downloadReport(summary.reportReference);
                triggerBlobDownload(blob, filename);

                closeModal();
                alert(`Compliance report [${summary.reportReference}] generated successfully.\nRecords: ${summary.recordCount}\nSHA-256: ${summary.fileChecksumSha256}`);

                loadReportHistory();
            } catch (err) {
                alert('Report generation failed: ' + err.message);
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Generate & Download';
            }
        });
    }

    async function loadReportHistory() {
        const tbody = document.getElementById('reports-tbody');
        tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #94A3B8; padding: 32px;">Loading report history...</td></tr>';

        try {
            const pageData = await window.ReferralAuditApi.getReportHistory(null, 0, 50);
            const reports = pageData.content || [];

            if (reports.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #94A3B8; padding: 32px;">No compliance reports generated yet.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            reports.forEach(r => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td style="font-family: monospace; font-size: 0.75rem;"><strong>${escapeHtml(r.reportReference)}</strong></td>
                    <td>${escapeHtml(r.reportDisplayName || r.reportType)}</td>
                    <td><span class="sa-badge sa-badge-admin">${escapeHtml(r.exportFormat)}</span></td>
                    <td>${escapeHtml(r.requestingUserEmail || 'Admin')}</td>
                    <td>${r.companyId ? '#' + r.companyId : '<span style="color:#94A3B8;">Global</span>'}</td>
                    <td><strong>${r.recordCount}</strong></td>
                    <td style="font-family: monospace; font-size: 0.7rem; color: #64748B;" title="${escapeHtml(r.fileChecksumSha256 || '')}">${escapeHtml((r.fileChecksumSha256 || '').substring(0, 16))}...</td>
                    <td>${formatDate(r.generatedAt)}</td>
                    <td>
                        <button type="button" class="sa-btn sa-btn-outline btn-download-report" data-ref="${escapeHtml(r.reportReference)}" style="padding: 4px 8px; font-size: 0.75rem;">
                            Download
                        </button>
                    </td>
                `;
                tbody.appendChild(tr);
            });

            document.querySelectorAll('.btn-download-report').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const ref = btn.getAttribute('data-ref');
                    try {
                        const { blob, filename } = await window.ReferralAuditApi.downloadReport(ref);
                        triggerBlobDownload(blob, filename);
                    } catch (err) {
                        alert('Download failed: ' + err.message);
                    }
                });
            });

        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #EF4444; padding: 24px;">Failed to load report history: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function triggerBlobDownload(blob, filename) {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = url;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(url);
        document.body.removeChild(a);
    }

    // -------------------------------------------------------------------------
    // Formatters & Helpers
    // -------------------------------------------------------------------------
    function formatDate(isoStr) {
        if (!isoStr) return '-';
        try {
            const d = new Date(isoStr);
            return d.toLocaleString('en-US', {
                year: 'numeric',
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
                second: '2-digit',
                hour12: false
            });
        } catch {
            return isoStr;
        }
    }

    function formatCategoryBadge(cat) {
        if (!cat) return '-';
        let badgeClass = 'sa-badge-admin';
        if (cat === 'REFERRAL_LIFECYCLE') badgeClass = 'sa-badge-lifecycle';
        else if (cat === 'FINANCIAL_AND_CREDITS') badgeClass = 'sa-badge-financial';
        else if (cat === 'GOVERNANCE_AND_CONTROL') badgeClass = 'sa-badge-governance';
        else if (cat === 'SECURITY_AND_ACCESS') badgeClass = 'sa-badge-security';
        return `<span class="sa-badge ${badgeClass}">${escapeHtml(cat.replace(/_/g, ' '))}</span>`;
    }

    function formatOutcomeBadge(outcome) {
        if (!outcome) return '-';
        let badgeClass = 'sa-badge-success';
        if (outcome === 'DENIED') badgeClass = 'sa-badge-denied';
        else if (outcome === 'REJECTED') badgeClass = 'sa-badge-rejected';
        else if (outcome === 'FAILURE') badgeClass = 'sa-badge-failure';
        return `<span class="sa-badge ${badgeClass}">${escapeHtml(outcome)}</span>`;
    }

    function formatSnapshotJson(jsonStr) {
        if (!jsonStr) return 'None';
        try {
            const parsed = JSON.parse(jsonStr);
            return JSON.stringify(parsed, null, 2);
        } catch {
            return jsonStr;
        }
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

})();

