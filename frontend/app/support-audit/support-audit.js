/**
 * HirrApp Module 103: Support Audit Service, Sensitive Access Monitoring & Evidence Integrity
 * Frontend Controller
 */
import { SupportAuditApi } from './support-audit.api.js';

let currentPage = 0;
let totalPages = 1;
let currentTargetAlertId = null;

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    bindEvents();
    refreshAll();
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabId = btn.getAttribute('data-tab');
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const targetPane = document.getElementById(tabId);
            if (targetPane) {
                targetPane.classList.add('active');
            }
        });
    });
}

function initModals() {
    document.querySelectorAll('.modal-close').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.modal-overlay').forEach(m => m.classList.remove('open'));
        });
    });

    document.querySelectorAll('.modal-overlay').forEach(overlay => {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) {
                overlay.classList.remove('open');
            }
        });
    });
}

function bindEvents() {
    document.getElementById('btnRefreshAll')?.addEventListener('click', refreshAll);
    document.getElementById('btnSearchEvents')?.addEventListener('click', () => {
        currentPage = 0;
        loadEvents();
    });

    document.getElementById('btnPrevPage')?.addEventListener('click', () => {
        if (currentPage > 0) {
            currentPage--;
            loadEvents();
        }
    });

    document.getElementById('btnNextPage')?.addEventListener('click', () => {
        if (currentPage < totalPages - 1) {
            currentPage++;
            loadEvents();
        }
    });

    document.getElementById('btnTriggerVerification')?.addEventListener('click', handleTriggerVerification);
    document.getElementById('btnSubmitAlertStatus')?.addEventListener('click', handleSaveAlertStatus);

    document.getElementById('filterAlertStatus')?.addEventListener('change', loadAlerts);
    document.getElementById('filterAlertSeverity')?.addEventListener('change', loadAlerts);
}

async function refreshAll() {
    await Promise.all([
        loadSummary(),
        loadEvents(),
        loadAlerts(),
        loadIntegrityRuns(),
        loadCatalog()
    ]);
}

async function loadSummary() {
    try {
        const summary = await SupportAuditApi.getSensitiveAccessSummary();
        document.getElementById('kpiTotalEvents').textContent = summary.totalAuditEvents;
        document.getElementById('kpiSensitiveAccess').textContent = summary.sensitiveAccessEvents;
        document.getElementById('kpiDeniedAttempts').textContent = summary.deniedAccessAttempts;
        document.getElementById('kpiActiveAlerts').textContent = summary.activeSuspiciousAlerts;

        const targetsElem = document.getElementById('topTargetsContainer');
        if (targetsElem && summary.topSensitiveTargets) {
            targetsElem.textContent = summary.topSensitiveTargets
                .map(t => `${t.targetType}: ${t.count} operations`)
                .join('\n');
        }

        const catElem = document.getElementById('categoryBreakdownContainer');
        if (catElem && summary.eventsByCategory) {
            catElem.textContent = Object.entries(summary.eventsByCategory)
                .map(([cat, count]) => `${cat}: ${count}`)
                .join('\n');
        }
    } catch (err) {
        console.warn('Error loading summary:', err);
    }
}

async function loadEvents() {
    const tbody = document.getElementById('eventsTableBody');
    const category = document.getElementById('filterCategory')?.value || '';
    const outcome = document.getElementById('filterOutcome')?.value || '';
    const actor = document.getElementById('filterActor')?.value || '';
    const targetId = document.getElementById('filterTargetId')?.value || '';
    const scope = document.getElementById('filterScope')?.value || '';

    try {
        const res = await SupportAuditApi.searchEvents({
            eventCategory: category,
            outcome: outcome,
            actorEmail: actor,
            targetResourceId: targetId,
            companyScope: scope,
            page: currentPage,
            size: 15
        });

        totalPages = res.totalPages || 1;
        document.getElementById('pageInfo').textContent = `Showing page ${res.page + 1} of ${Math.max(1, totalPages)} (${res.totalElements} total)`;
        document.getElementById('btnPrevPage').disabled = (res.page === 0);
        document.getElementById('btnNextPage').disabled = !res.hasNext;

        if (!res.items || res.items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--text-muted);">No audit events matching criteria.</td></tr>';
            return;
        }

        tbody.innerHTML = res.items.map(e => `
            <tr>
                <td>#${e.chainSequence}</td>
                <td><code>${escapeHtml(e.eventId)}</code></td>
                <td><span class="badge badge-module">${escapeHtml(e.eventCategory)}</span></td>
                <td><strong>${escapeHtml(e.eventType)}</strong></td>
                <td>${escapeHtml(e.actorEmail)}</td>
                <td>${escapeHtml(e.targetResourceType)}: <code>${escapeHtml(e.targetResourceId)}</code></td>
                <td>${escapeHtml(e.action)}</td>
                <td><span class="status-pill status-${(e.outcome || '').toLowerCase()}">${escapeHtml(e.outcome)}</span></td>
                <td>${formatDate(e.createdAt)}</td>
                <td><small style="font-family: monospace; color: #60a5fa;">${(e.integrityHash || '').substring(0, 16)}...</small></td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="10" style="color: var(--danger); text-align: center;">Error loading events: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadAlerts() {
    const tbody = document.getElementById('alertsTableBody');
    const status = document.getElementById('filterAlertStatus')?.value || '';
    const severity = document.getElementById('filterAlertSeverity')?.value || '';

    try {
        const alerts = await SupportAuditApi.listAlerts({ status, severity });

        if (!alerts || alerts.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: var(--text-muted);">No suspicious activity alerts found.</td></tr>';
            return;
        }

        tbody.innerHTML = alerts.map(a => `
            <tr>
                <td><strong>${escapeHtml(a.alertId)}</strong></td>
                <td>${escapeHtml(a.ruleName)} (<code>${escapeHtml(a.ruleId)}</code>)</td>
                <td><span class="status-pill status-${(a.severity || '').toLowerCase()}">${escapeHtml(a.severity)}</span></td>
                <td><span class="status-pill status-${(a.status || '').toLowerCase()}">${escapeHtml(a.status)}</span></td>
                <td>${escapeHtml(a.actorEmail)}</td>
                <td>${escapeHtml(a.companyScope)}</td>
                <td><code>${escapeHtml((a.triggeringEventIds || []).join(', '))}</code></td>
                <td>${formatDate(a.createdAt)}</td>
                <td>
                    <button class="btn btn-secondary btn-sm" onclick="window.openAlertModal('${escapeHtml(a.alertId)}')">Investigate</button>
                </td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="color: var(--danger); text-align: center;">Error loading alerts: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadIntegrityRuns() {
    const tbody = document.getElementById('integrityRunsTableBody');
    try {
        const runs = await SupportAuditApi.listIntegrityRuns();

        if (!runs || runs.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted);">No integrity runs on record.</td></tr>';
            return;
        }

        tbody.innerHTML = runs.map(r => `
            <tr>
                <td><strong>${escapeHtml(r.runId)}</strong></td>
                <td>${escapeHtml(r.partitionKey)}</td>
                <td>${r.startSequence} - ${r.endSequence}</td>
                <td>${r.recordsChecked}</td>
                <td><span class="status-pill status-${(r.status || '').toLowerCase()}">${escapeHtml(r.status)}</span></td>
                <td>${escapeHtml(r.verifiedBy)}</td>
                <td>${formatDate(r.startedAt)}</td>
                <td><small>${escapeHtml(r.mismatchDetails || 'Unbroken SHA-256 chain verified')}</small></td>
            </tr>
        `).join('');

    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger); text-align: center;">Error loading integrity runs: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadCatalog() {
    const elem = document.getElementById('catalogContainer');
    try {
        const cat = await SupportAuditApi.getCatalog();
        elem.textContent = JSON.stringify(cat, null, 2);
    } catch (err) {
        elem.textContent = 'Error loading catalog: ' + err.message;
    }
}

async function handleTriggerVerification() {
    try {
        const res = await SupportAuditApi.runIntegrityVerification({ partitionKey: 'GLOBAL', maxRecords: 500 });
        alert(`Integrity Verification Result: ${res.status}\nRecords Checked: ${res.recordsChecked}\nDetails: ${res.mismatchDetails}`);
        await loadIntegrityRuns();
    } catch (err) {
        alert('Verification failed: ' + err.message);
    }
}

async function handleSaveAlertStatus() {
    if (!currentTargetAlertId) return;
    const status = document.getElementById('updateStatusSelect')?.value;
    const investigator = document.getElementById('updateInvestigatorInput')?.value;
    const summary = document.getElementById('updateResolutionSummary')?.value;

    try {
        await SupportAuditApi.updateAlertStatus(currentTargetAlertId, {
            status,
            assignedInvestigator: investigator,
            resolutionSummary: summary
        });
        document.getElementById('modalAlertStatus').classList.remove('open');
        currentTargetAlertId = null;
        await loadAlerts();
        await loadSummary();
    } catch (err) {
        alert('Error updating alert status: ' + err.message);
    }
}

window.openAlertModal = function(alertId) {
    currentTargetAlertId = alertId;
    const target = document.getElementById('targetAlertId');
    if (target) target.textContent = alertId;
    document.getElementById('modalAlertStatus').classList.add('open');
};

function formatDate(iso) {
    if (!iso) return '--';
    try {
        return new Date(iso).toLocaleString();
    } catch {
        return iso;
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

