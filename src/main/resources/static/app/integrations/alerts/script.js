/**
 * HirrApp — Enterprise Integration Platform
 * Module 26: Integration Alerts & Notifications Controller Script
 */
(() => {
    'use strict';

    // State
    const state = {
        currentTab: 'active',
        activePage: 0,
        historyPage: 0,
        notificationsPage: 0,
        pageSize: 20,
        activeIncidentId: null,
        searchQuery: '',
        severityFilter: '',
        statusFilter: '',
        componentFilter: '',
        metrics: null,
        isLoading: false
    };

    // DOM Elements
    const els = {
        valTotalActive: document.getElementById('valTotalActive'),
        valCritical: document.getElementById('valCritical'),
        valError: document.getElementById('valError'),
        valWarning: document.getElementById('valWarning'),
        valAck: document.getElementById('valAck'),
        valResolved: document.getElementById('valResolved'),

        tabButtons: document.querySelectorAll('.tab-btn'),
        tabPanels: document.querySelectorAll('.tab-panel'),

        searchInput: document.getElementById('searchInput'),
        severityFilter: document.getElementById('severityFilter'),
        statusFilter: document.getElementById('statusFilter'),
        componentFilter: document.getElementById('componentFilter'),
        btnRefresh: document.getElementById('btnRefresh'),
        refreshIcon: document.getElementById('refreshIcon'),
        btnEvaluate: document.getElementById('btnEvaluate'),
        btnNewRule: document.getElementById('btnNewRule'),

        alertsTableBody: document.getElementById('alertsTableBody'),
        alertsPagination: document.getElementById('alertsPagination'),
        historyTableBody: document.getElementById('historyTableBody'),
        historyPagination: document.getElementById('historyPagination'),
        rulesTableBody: document.getElementById('rulesTableBody'),
        notificationsTableBody: document.getElementById('notificationsTableBody'),
        notificationsPagination: document.getElementById('notificationsPagination'),

        detailDrawer: document.getElementById('detailDrawer'),
        drawerOverlay: document.getElementById('drawerOverlay'),
        btnDrawerClose: document.getElementById('btnDrawerClose'),
        drawerTitle: document.getElementById('drawerTitle'),
        drawerSeverity: document.getElementById('drawerSeverity'),
        drawerStatus: document.getElementById('drawerStatus'),
        drawerComponent: document.getElementById('drawerComponent'),
        drawerOccurrences: document.getElementById('drawerOccurrences'),
        drawerValue: document.getElementById('drawerValue'),
        drawerThreshold: document.getElementById('drawerThreshold'),
        drawerFirstSeen: document.getElementById('drawerFirstSeen'),
        drawerLastSeen: document.getElementById('drawerLastSeen'),
        drawerAckBy: document.getElementById('drawerAckBy'),
        drawerResolvedBy: document.getElementById('drawerResolvedBy'),
        drawerSummaryText: document.getElementById('drawerSummaryText'),
        drawerNotesBlock: document.getElementById('drawerNotesBlock'),
        drawerNotesText: document.getElementById('drawerNotesText'),
        drawerExplorerLink: document.getElementById('drawerExplorerLink'),
        drawerNotifBody: document.getElementById('drawerNotifBody'),
        btnDrawerAck: document.getElementById('btnDrawerAck'),
        btnDrawerResolve: document.getElementById('btnDrawerResolve'),

        ackModal: document.getElementById('ackModal'),
        ackNotes: document.getElementById('ackNotes'),
        btnConfirmAck: document.getElementById('btnConfirmAck'),

        resolveModal: document.getElementById('resolveModal'),
        resolveNotes: document.getElementById('resolveNotes'),
        btnConfirmResolve: document.getElementById('btnConfirmResolve'),

        ruleModal: document.getElementById('ruleModal'),
        ruleNameInput: document.getElementById('ruleNameInput'),
        ruleConditionSelect: document.getElementById('ruleConditionSelect'),
        ruleSeveritySelect: document.getElementById('ruleSeveritySelect'),
        ruleThresholdInput: document.getElementById('ruleThresholdInput'),
        ruleWindowInput: document.getElementById('ruleWindowInput'),
        ruleCooldownInput: document.getElementById('ruleCooldownInput'),
        ruleChannelSelect: document.getElementById('ruleChannelSelect'),
        btnSaveRule: document.getElementById('btnSaveRule'),

        toastContainer: document.getElementById('toastContainer')
    };

    // Initialize
    async function init() {
        bindEvents();
        await loadAll();
    }

    async function loadAll() {
        await Promise.allSettled([
            loadMetrics(),
            loadActiveAlerts(),
            loadRules(),
            loadNotificationLogs()
        ]);
    }

    function bindEvents() {
        // Tab switching
        els.tabButtons.forEach(btn => {
            btn.addEventListener('click', () => {
                const tab = btn.dataset.tab;
                switchTab(tab);
            });
        });

        // Filter events
        let debounceTimer;
        els.searchInput.addEventListener('input', (e) => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                state.searchQuery = e.target.value.trim().toLowerCase();
                refreshCurrentTab();
            }, 300);
        });

        els.severityFilter.addEventListener('change', (e) => {
            state.severityFilter = e.target.value;
            refreshCurrentTab();
        });

        els.statusFilter.addEventListener('change', (e) => {
            state.statusFilter = e.target.value;
            refreshCurrentTab();
        });

        els.componentFilter.addEventListener('change', (e) => {
            state.componentFilter = e.target.value;
            refreshCurrentTab();
        });

        els.btnRefresh.addEventListener('click', async () => {
            spinRefreshIcon(true);
            await loadAll();
            spinRefreshIcon(false);
            showToast('Alerts and telemetry updated.', 'success');
        });

        els.btnEvaluate.addEventListener('click', handleEvaluateNow);
        els.btnNewRule.addEventListener('click', () => openModal(els.ruleModal));
        els.btnSaveRule.addEventListener('click', handleSaveRule);

        // Drawer
        els.btnDrawerClose.addEventListener('click', closeDrawer);
        els.drawerOverlay.addEventListener('click', closeDrawer);
        els.btnDrawerAck.addEventListener('click', () => openModal(els.ackModal));
        els.btnDrawerResolve.addEventListener('click', () => openModal(els.resolveModal));

        els.btnConfirmAck.addEventListener('click', handleConfirmAck);
        els.btnConfirmResolve.addEventListener('click', handleConfirmResolve);

        // Modal close buttons
        document.querySelectorAll('.modal-close').forEach(b => {
            b.addEventListener('click', () => {
                const modalId = b.dataset.close;
                if (modalId) {
                    const el = document.getElementById(modalId);
                    if (el) closeModal(el);
                }
            });
        });
    }

    function switchTab(tab) {
        state.currentTab = tab;
        els.tabButtons.forEach(b => {
            const isTarget = b.dataset.tab === tab;
            b.classList.toggle('active', isTarget);
            b.setAttribute('aria-selected', isTarget);
        });

        els.tabPanels.forEach(p => {
            p.classList.toggle('active', p.id === `panel${capitalize(tab)}`);
        });

        if (tab === 'active') loadActiveAlerts();
        else if (tab === 'history') loadAlertHistory();
        else if (tab === 'rules') loadRules();
        else if (tab === 'notifications') loadNotificationLogs();
    }

    function refreshCurrentTab() {
        if (state.currentTab === 'active') loadActiveAlerts();
        else if (state.currentTab === 'history') loadAlertHistory();
        else if (state.currentTab === 'notifications') loadNotificationLogs();
    }

    // Load Metrics
    async function loadMetrics() {
        try {
            const m = await window.AlertsApi.getMetrics();
            state.metrics = m;
            els.valTotalActive.textContent = m.totalActive || 0;
            els.valCritical.textContent = m.criticalCount || 0;
            els.valError.textContent = m.errorCount || 0;
            els.valWarning.textContent = m.warningCount || 0;
            els.valAck.textContent = m.acknowledgedCount || 0;
            els.valResolved.textContent = m.resolved24hCount || 0;
        } catch (err) {
            console.error('Failed to load metrics:', err);
        }
    }

    // Load Active Alerts
    async function loadActiveAlerts() {
        els.alertsTableBody.innerHTML = '<tr><td colspan="7" class="table-empty">Loading active alerts…</td></tr>';
        try {
            const status = state.statusFilter || '';
            const res = await window.AlertsApi.searchAlerts({
                status: status || '',
                severity: state.severityFilter,
                componentType: state.componentFilter,
                page: state.activePage,
                size: state.pageSize
            });

            let items = res.content || [];
            if (!status) {
                // Default active tab view excludes RESOLVED
                items = items.filter(i => i.status !== 'RESOLVED');
            }

            if (state.searchQuery) {
                items = items.filter(i =>
                    (i.title && i.title.toLowerCase().includes(state.searchQuery)) ||
                    (i.componentName && i.componentName.toLowerCase().includes(state.searchQuery)) ||
                    (i.fingerprint && i.fingerprint.toLowerCase().includes(state.searchQuery))
                );
            }

            renderAlertsTable(items);
            renderPagination(els.alertsPagination, res, (newPage) => {
                state.activePage = newPage;
                loadActiveAlerts();
            });
        } catch (err) {
            els.alertsTableBody.innerHTML = `<tr><td colspan="7" class="table-empty" style="color:var(--danger)">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function renderAlertsTable(items) {
        if (!items || items.length === 0) {
            els.alertsTableBody.innerHTML = '<tr><td colspan="7" class="table-empty">No active alerts detected. All systems healthy.</td></tr>';
            return;
        }

        els.alertsTableBody.innerHTML = items.map(i => `
            <tr>
                <td><span class="badge badge-${i.severity.toLowerCase()}">${escapeHtml(i.severity)}</span></td>
                <td>
                    <div style="font-weight:600; color:var(--text-primary); margin-bottom:2px;">${escapeHtml(i.title)}</div>
                    <div style="font-size:0.8rem; color:var(--text-secondary); max-width:420px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">
                        ${escapeHtml(i.summary || 'No additional summary')}
                    </div>
                </td>
                <td>
                    <div style="font-weight:500;">${escapeHtml(i.componentName || i.componentType)}</div>
                    <div style="font-size:0.75rem; color:var(--text-muted);">${escapeHtml(i.componentType)}</div>
                </td>
                <td style="text-align:center;"><span class="badge-count">${i.occurrenceCount || 1}x</span></td>
                <td style="font-size:0.8rem; color:var(--text-secondary);">${formatTime(i.lastDetectedAt)}</td>
                <td><span class="badge badge-${badgeStatusClass(i.status)}">${escapeHtml(i.status)}</span></td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:6px;">
                        ${i.status === 'ACTIVE' ? `
                            <button class="btn btn-secondary btn-sm" onclick="window.AlertsApp.openAck(${i.id})">Ack</button>
                        ` : ''}
                        ${i.status !== 'RESOLVED' ? `
                            <button class="btn btn-secondary btn-sm" onclick="window.AlertsApp.openResolve(${i.id})">Resolve</button>
                        ` : ''}
                        <button class="btn btn-primary btn-sm" onclick="window.AlertsApp.viewDetails(${i.id})">Details</button>
                    </div>
                </td>
            </tr>
        `).join('');
    }

    // Load History
    async function loadAlertHistory() {
        els.historyTableBody.innerHTML = '<tr><td colspan="7" class="table-empty">Loading alert history…</td></tr>';
        try {
            const res = await window.AlertsApi.searchAlerts({
                status: 'RESOLVED',
                severity: state.severityFilter,
                componentType: state.componentFilter,
                page: state.historyPage,
                size: state.pageSize
            });

            const items = res.content || [];
            if (!items.length) {
                els.historyTableBody.innerHTML = '<tr><td colspan="7" class="table-empty">No resolved incidents in history.</td></tr>';
                return;
            }

            els.historyTableBody.innerHTML = items.map(i => `
                <tr>
                    <td><span class="badge badge-${i.severity.toLowerCase()}">${escapeHtml(i.severity)}</span></td>
                    <td>
                        <div style="font-weight:600; color:var(--text-primary); margin-bottom:2px;">${escapeHtml(i.title)}</div>
                        <div style="font-size:0.8rem; color:var(--text-muted);">${escapeHtml(i.resolutionNotes || i.summary || '')}</div>
                    </td>
                    <td>
                        <div style="font-weight:500;">${escapeHtml(i.componentName || i.componentType)}</div>
                    </td>
                    <td style="font-size:0.8rem; color:var(--text-secondary);">${formatTime(i.firstDetectedAt)}</td>
                    <td style="font-size:0.8rem; color:var(--text-secondary);">${formatTime(i.resolvedAt)}</td>
                    <td><span class="badge badge-resolved">RESOLVED</span></td>
                    <td style="text-align:right;">
                        <button class="btn btn-secondary btn-sm" onclick="window.AlertsApp.viewDetails(${i.id})">View</button>
                    </td>
                </tr>
            `).join('');

            renderPagination(els.historyPagination, res, (newPage) => {
                state.historyPage = newPage;
                loadAlertHistory();
            });
        } catch (err) {
            els.historyTableBody.innerHTML = `<tr><td colspan="7" class="table-empty" style="color:var(--danger)">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // Load Rules
    async function loadRules() {
        els.rulesTableBody.innerHTML = '<tr><td colspan="8" class="table-empty">Loading configured rules…</td></tr>';
        try {
            const rules = await window.AlertsApi.getRules();
            if (!rules || rules.length === 0) {
                els.rulesTableBody.innerHTML = '<tr><td colspan="8" class="table-empty">No alert rules configured. Click "New Rule" above to create one.</td></tr>';
                return;
            }

            els.rulesTableBody.innerHTML = rules.map(r => `
                <tr>
                    <td style="font-weight:600; color:var(--text-primary);">${escapeHtml(r.ruleName)}</td>
                    <td style="font-size:0.8rem; color:var(--text-secondary); font-family:monospace;">${escapeHtml(r.conditionType)}</td>
                    <td><span class="badge badge-${r.severity.toLowerCase()}">${escapeHtml(r.severity)}</span></td>
                    <td style="font-weight:600;">${r.thresholdValue}</td>
                    <td style="color:var(--text-muted);">${r.windowMinutes}m</td>
                    <td><span class="badge badge-info">${escapeHtml(r.notificationChannel)}</span></td>
                    <td style="text-align:center;">
                        <label class="switch">
                            <input type="checkbox" ${r.enabled ? 'checked' : ''} onchange="window.AlertsApp.toggleRule(${r.id})">
                            <span class="slider"></span>
                        </label>
                    </td>
                    <td style="text-align:right;">
                        <button class="btn-icon" style="color:var(--danger)" onclick="window.AlertsApp.deleteRule(${r.id})" title="Delete rule">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        </button>
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            els.rulesTableBody.innerHTML = `<tr><td colspan="8" class="table-empty" style="color:var(--danger)">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // Load Notification Logs
    async function loadNotificationLogs() {
        els.notificationsTableBody.innerHTML = '<tr><td colspan="5" class="table-empty">Loading notification delivery logs…</td></tr>';
        try {
            const res = await window.AlertsApi.getNotificationLogs({
                page: state.notificationsPage,
                size: state.pageSize
            });

            const items = res.content || [];
            if (!items.length) {
                els.notificationsTableBody.innerHTML = '<tr><td colspan="5" class="table-empty">No notification deliveries recorded yet.</td></tr>';
                return;
            }

            els.notificationsTableBody.innerHTML = items.map(l => `
                <tr>
                    <td style="font-size:0.8rem; color:var(--text-secondary);">${formatTime(l.sentAt)}</td>
                    <td><span class="badge badge-info">${escapeHtml(l.channel)}</span></td>
                    <td style="font-family:monospace; font-size:0.8rem;">${escapeHtml(l.recipient)}</td>
                    <td>
                        <span class="badge badge-${l.status === 'SENT' ? 'resolved' : (l.status === 'FAILED' ? 'critical' : 'warning')}">
                            ${escapeHtml(l.status)}
                        </span>
                    </td>
                    <td style="color:var(--text-primary); font-size:0.85rem;">
                        <div>${escapeHtml(l.subject || '-')}</div>
                        ${l.errorMessage ? `<div style="font-size:0.75rem; color:var(--danger);">${escapeHtml(l.errorMessage)}</div>` : ''}
                    </td>
                </tr>
            `).join('');

            renderPagination(els.notificationsPagination, res, (newPage) => {
                state.notificationsPage = newPage;
                loadNotificationLogs();
            });
        } catch (err) {
            els.notificationsTableBody.innerHTML = `<tr><td colspan="5" class="table-empty" style="color:var(--danger)">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // Incident Details Drawer
    async function viewDetails(incidentId) {
        state.activeIncidentId = incidentId;
        openDrawer();

        try {
            const detail = await window.AlertsApi.getAlertDetail(incidentId);
            const inc = detail.incident;

            els.drawerTitle.textContent = inc.title;
            els.drawerSeverity.innerHTML = `<span class="badge badge-${inc.severity.toLowerCase()}">${inc.severity}</span>`;
            els.drawerStatus.innerHTML = `<span class="badge badge-${badgeStatusClass(inc.status)}">${inc.status}</span>`;
            els.drawerComponent.textContent = `${inc.componentType}: ${inc.componentName || 'General'}`;
            els.drawerOccurrences.textContent = `${inc.occurrenceCount} occurrences`;
            els.drawerValue.textContent = inc.currentValue != null ? inc.currentValue : '-';
            els.drawerThreshold.textContent = inc.thresholdValue != null ? inc.thresholdValue : '-';
            els.drawerFirstSeen.textContent = formatTime(inc.firstDetectedAt);
            els.drawerLastSeen.textContent = formatTime(inc.lastDetectedAt);
            els.drawerAckBy.textContent = inc.acknowledgedBy ? `${inc.acknowledgedBy} (${formatTime(inc.acknowledgedAt)})` : 'Not acknowledged';
            els.drawerResolvedBy.textContent = inc.resolvedBy ? `${inc.resolvedBy} (${formatTime(inc.resolvedAt)})` : 'Not resolved';

            els.drawerSummaryText.textContent = inc.summary || 'No summary text available.';

            if (inc.resolutionNotes) {
                els.drawerNotesBlock.style.display = 'block';
                els.drawerNotesText.textContent = inc.resolutionNotes;
            } else {
                els.drawerNotesBlock.style.display = 'none';
            }

            if (detail.activityExplorerUrl) {
                els.drawerExplorerLink.href = detail.activityExplorerUrl;
            }

            // Notification history
            const notifs = detail.notificationHistory || [];
            if (notifs.length > 0) {
                els.drawerNotifBody.innerHTML = notifs.map(n => `
                    <tr>
                        <td><span class="badge badge-info">${escapeHtml(n.channel)}</span></td>
                        <td><span class="badge badge-${n.status === 'SENT' ? 'resolved' : 'warning'}">${escapeHtml(n.status)}</span></td>
                        <td>${formatTime(n.sentAt)}</td>
                        <td>${escapeHtml(n.errorMessage || n.subject || 'OK')}</td>
                    </tr>
                `).join('');
            } else {
                els.drawerNotifBody.innerHTML = '<tr><td colspan="4" class="table-empty">No notification records for this incident.</td></tr>';
            }

            // Button visibility based on state
            els.btnDrawerAck.style.display = inc.status === 'ACTIVE' ? 'inline-flex' : 'none';
            els.btnDrawerResolve.style.display = inc.status !== 'RESOLVED' ? 'inline-flex' : 'none';

        } catch (err) {
            showToast('Failed to load incident detail: ' + err.message, 'error');
            closeDrawer();
        }
    }

    // Lifecycle Actions
    function openAck(id) {
        state.activeIncidentId = id;
        els.ackNotes.value = '';
        openModal(els.ackModal);
    }

    async function handleConfirmAck() {
        if (!state.activeIncidentId) return;
        try {
            const notes = els.ackNotes.value.trim();
            await window.AlertsApi.acknowledgeAlert(state.activeIncidentId, notes);
            closeModal(els.ackModal);
            showToast('Incident acknowledged successfully.', 'success');
            await loadAll();
            if (els.detailDrawer.classList.contains('open')) {
                viewDetails(state.activeIncidentId);
            }
        } catch (err) {
            showToast('Failed to acknowledge incident: ' + err.message, 'error');
        }
    }

    function openResolve(id) {
        state.activeIncidentId = id;
        els.resolveNotes.value = '';
        openModal(els.resolveModal);
    }

    async function handleConfirmResolve() {
        if (!state.activeIncidentId) return;
        try {
            const notes = els.resolveNotes.value.trim();
            await window.AlertsApi.resolveAlert(state.activeIncidentId, notes);
            closeModal(els.resolveModal);
            showToast('Incident marked resolved.', 'success');
            await loadAll();
            if (els.detailDrawer.classList.contains('open')) {
                viewDetails(state.activeIncidentId);
            }
        } catch (err) {
            showToast('Failed to resolve incident: ' + err.message, 'error');
        }
    }

    // Rules Management
    async function handleSaveRule() {
        const name = els.ruleNameInput.value.trim();
        const cond = els.ruleConditionSelect.value;
        const sev = els.ruleSeveritySelect.value;
        const thresh = parseFloat(els.ruleThresholdInput.value);
        const win = parseInt(els.ruleWindowInput.value, 10);
        const cool = parseInt(els.ruleCooldownInput.value, 10);
        const chan = els.ruleChannelSelect.value;

        if (!name) {
            showToast('Rule name is required.', 'warning');
            return;
        }

        try {
            await window.AlertsApi.createRule({
                ruleName: name,
                conditionType: cond,
                severity: sev,
                thresholdValue: thresh,
                windowMinutes: win || 60,
                cooldownMinutes: cool || 15,
                notificationChannel: chan,
                enabled: true
            });

            closeModal(els.ruleModal);
            els.ruleNameInput.value = '';
            showToast('Alert rule created successfully.', 'success');
            await loadRules();
        } catch (err) {
            showToast('Failed to create rule: ' + err.message, 'error');
        }
    }

    async function toggleRule(ruleId) {
        try {
            const res = await window.AlertsApi.toggleRule(ruleId);
            showToast(`Rule '${res.ruleName}' is now ${res.enabled ? 'ENABLED' : 'DISABLED'}.`, 'success');
        } catch (err) {
            showToast('Failed to toggle rule: ' + err.message, 'error');
            await loadRules();
        }
    }

    async function deleteRule(ruleId) {
        if (!confirm('Are you sure you want to delete this alert rule?')) return;
        try {
            await window.AlertsApi.deleteRule(ruleId);
            showToast('Alert rule deleted.', 'success');
            await loadRules();
        } catch (err) {
            showToast('Failed to delete rule: ' + err.message, 'error');
        }
    }

    // Evaluate Now
    async function handleEvaluateNow() {
        els.btnEvaluate.disabled = true;
        els.btnEvaluate.textContent = 'Evaluating…';
        try {
            const res = await window.AlertsApi.triggerEvaluation();
            showToast(`Evaluation completed: ${res.evaluatedRulesCount} rules checked, ${res.newIncidentsCount} new, ${res.updatedIncidentsCount} updated, ${res.resolvedIncidentsCount} auto-resolved.`, 'success');
            await loadAll();
        } catch (err) {
            showToast('Evaluation error: ' + err.message, 'error');
        } finally {
            els.btnEvaluate.disabled = false;
            els.btnEvaluate.innerHTML = `
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                Evaluate Now
            `;
        }
    }

    // Modal & Drawer Helpers
    function openModal(modalEl) {
        modalEl.classList.add('open');
        modalEl.setAttribute('aria-hidden', 'false');
    }

    function closeModal(modalEl) {
        modalEl.classList.remove('open');
        modalEl.setAttribute('aria-hidden', 'true');
    }

    function openDrawer() {
        els.detailDrawer.classList.add('open');
        els.drawerOverlay.classList.add('open');
        els.detailDrawer.setAttribute('aria-hidden', 'false');
    }

    function closeDrawer() {
        els.detailDrawer.classList.remove('open');
        els.drawerOverlay.classList.remove('open');
        els.detailDrawer.setAttribute('aria-hidden', 'true');
    }

    function spinRefreshIcon(spin) {
        if (spin) els.refreshIcon.classList.add('spinning');
        else els.refreshIcon.classList.remove('spinning');
    }

    function showToast(message, type = 'info') {
        const toast = document.createElement('div');
        toast.className = `toast toast-${type}`;
        toast.textContent = message;
        els.toastContainer.appendChild(toast);
        setTimeout(() => {
            toast.remove();
        }, 4000);
    }

    // Utilities
    function formatTime(isoStr) {
        if (!isoStr) return '-';
        const d = new Date(isoStr);
        return d.toLocaleString(undefined, {
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit'
        });
    }

    function capitalize(str) {
        return str.charAt(0).toUpperCase() + str.slice(1);
    }

    function badgeStatusClass(status) {
        switch (status) {
            case 'ACTIVE': return 'active';
            case 'ACKNOWLEDGED': return 'ack';
            case 'RESOLVED': return 'resolved';
            case 'SUPPRESSED': return 'suppressed';
            default: return 'info';
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function renderPagination(container, pageData, onPageChange) {
        if (!pageData || pageData.totalPages <= 1) {
            container.innerHTML = '';
            return;
        }

        const curr = pageData.number;
        const total = pageData.totalPages;

        container.innerHTML = `
            <span>Page ${curr + 1} of ${total} (${pageData.totalElements} total)</span>
            <button class="btn btn-secondary btn-sm" ${curr === 0 ? 'disabled' : ''} id="btnPrevPage">Previous</button>
            <button class="btn btn-secondary btn-sm" ${curr >= total - 1 ? 'disabled' : ''} id="btnNextPage">Next</button>
        `;

        const prev = container.querySelector('#btnPrevPage');
        const next = container.querySelector('#btnNextPage');
        if (prev) prev.addEventListener('click', () => onPageChange(curr - 1));
        if (next) next.addEventListener('click', () => onPageChange(curr + 1));
    }

    // Expose global methods for inline HTML onclick handlers
    window.AlertsApp = {
        viewDetails,
        openAck,
        openResolve,
        toggleRule,
        deleteRule
    };

    // DOM Ready
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
