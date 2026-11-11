import { budgetReconciliationApi } from './budget-reconciliation.api.js';

let currentCompanyId = 1;
let selectedDiscrepancyId = null;

function resolveCompanyId() {
    const urlParams = new URLSearchParams(window.location.search);
    const idFromUrl = urlParams.get('companyId');
    if (idFromUrl) return parseInt(idFromUrl, 10);
    const stored = localStorage.getItem('currentCompanyId');
    if (stored) return parseInt(stored, 10);
    return 1;
}

document.addEventListener('DOMContentLoaded', async () => {
    currentCompanyId = resolveCompanyId();
    setupTabs();
    setupEventListeners();
    await loadSummary();
    await loadDiscrepancies();
    await loadRuns();
});

function setupTabs() {
    const tabs = document.querySelectorAll('.recon-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            const target = tab.dataset.tab;
            document.getElementById('tabDiscrepancies').style.display = target === 'discrepancies' ? 'block' : 'none';
            document.getElementById('tabRuns').style.display = target === 'runs' ? 'block' : 'none';
        });
    });
}

function setupEventListeners() {
    document.getElementById('btnInitiateRecon')?.addEventListener('click', async () => {
        try {
            await budgetReconciliationApi.initiateReconciliation(currentCompanyId, { dryRun: false });
            alert('Reconciliation run completed successfully!');
            await loadSummary();
            await loadDiscrepancies();
            await loadRuns();
        } catch (err) {
            alert('Reconciliation failed: ' + (err.message || err));
        }
    });

    document.getElementById('btnDryRun')?.addEventListener('click', async () => {
        try {
            const res = await budgetReconciliationApi.initiateReconciliation(currentCompanyId, { dryRun: true });
            const count = res?.data?.discrepanciesDetected || 0;
            alert(`Dry-Run Preview complete. Records examined: ${res?.data?.recordsExamined || 0}. Inconsistencies found: ${count}. No records were persisted.`);
        } catch (err) {
            alert('Dry run failed: ' + (err.message || err));
        }
    });

    document.getElementById('filterDiscrepancyStatus')?.addEventListener('change', async () => {
        await loadDiscrepancies();
    });

    document.getElementById('modalCloseBtn')?.addEventListener('click', () => {
        document.getElementById('investigationModal').style.display = 'none';
    });

    document.getElementById('modalSaveBtn')?.addEventListener('click', async () => {
        if (!selectedDiscrepancyId) return;
        const status = document.getElementById('modalStatusSelect').value;
        const reason = document.getElementById('modalReasonText').value;

        if ((status === 'RESOLVED' || status === 'DISMISSED') && !reason.trim()) {
            alert('Resolution / Audit Reason is mandatory when resolving or dismissing a discrepancy.');
            return;
        }

        try {
            await budgetReconciliationApi.updateDiscrepancyStatus(currentCompanyId, selectedDiscrepancyId, {
                status: status,
                resolutionReason: reason
            });
            document.getElementById('investigationModal').style.display = 'none';
            alert('Discrepancy investigation updated successfully.');
            await loadSummary();
            await loadDiscrepancies();
        } catch (err) {
            alert('Failed to update status: ' + (err.message || err));
        }
    });
}

async function loadSummary() {
    try {
        const res = await budgetReconciliationApi.getSummary(currentCompanyId);
        const data = res?.data || {};
        document.getElementById('metricLatestRunTime').textContent = data.latestRunAt ? new Date(data.latestRunAt).toLocaleTimeString() : '--';
        document.getElementById('metricLatestRunStatus').textContent = data.latestRunStatus || 'Never Run';
        document.getElementById('metricOpenDiscrepancies').textContent = data.openDiscrepanciesCount || '0';
        document.getElementById('metricTotalRuns').textContent = data.totalRuns || '0';

        const badge = document.getElementById('metricDiscrepancyBadge');
        if (data.openDiscrepanciesCount > 0) {
            badge.className = 'metric-badge badge-critical';
            badge.textContent = `${data.openDiscrepanciesCount} Action Required`;
        } else {
            badge.className = 'metric-badge badge-clean';
            badge.textContent = 'Audit Clean';
        }
    } catch (e) {
        console.warn('Failed to load reconciliation summary:', e);
    }
}

async function loadDiscrepancies() {
    const tbody = document.getElementById('discrepanciesTableBody');
    const status = document.getElementById('filterDiscrepancyStatus').value;
    try {
        const res = await budgetReconciliationApi.getDiscrepancies(currentCompanyId, null, status || null);
        const list = res?.data?.content || [];
        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #6b7280; padding: 32px;">No discrepancies found matching criteria.</td></tr>`;
            return;
        }

        tbody.innerHTML = list.map(d => `
            <tr>
                <td style="font-weight: 600; font-family: monospace;">${escapeHtml(d.discrepancyReference)}</td>
                <td>${escapeHtml(d.category)}</td>
                <td><span class="severity-pill sev-${d.severity ? d.severity.toLowerCase() : 'medium'}">${escapeHtml(d.severity)}</span></td>
                <td><code>${escapeHtml(d.financialRecordType)}: ${escapeHtml(d.financialRecordId || '')}</code></td>
                <td>${formatCurrency(d.expectedAmount, d.currency)}</td>
                <td>${formatCurrency(d.observedAmount, d.currency)}</td>
                <td style="font-weight: 700; color: #b91c1c;">${formatCurrency(d.differenceAmount, d.currency)}</td>
                <td><span class="status-pill status-${d.investigationStatus ? d.investigationStatus.toLowerCase().replace(/_/g, '-') : 'open'}">${escapeHtml(d.investigationStatus)}</span></td>
                <td>
                    <button class="recon-btn recon-btn-secondary" style="padding: 4px 8px; font-size: 0.75rem;" onclick="openInvestigateModal(${d.id}, '${escapeHtml(d.discrepancyReference)}', '${escapeJs(d.detectionEvidence)}')">
                        Investigate
                    </button>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #ef4444; padding: 24px;">Failed to load discrepancies: ${escapeHtml(err.message || err)}</td></tr>`;
    }
}

async function loadRuns() {
    const tbody = document.getElementById('runsTableBody');
    try {
        const res = await budgetReconciliationApi.getReconciliationRuns(currentCompanyId);
        const list = res?.data?.content || [];
        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #6b7280; padding: 32px;">No previous runs recorded.</td></tr>`;
            return;
        }

        tbody.innerHTML = list.map(r => `
            <tr>
                <td style="font-weight: 600; font-family: monospace;">${escapeHtml(r.reconciliationReference)}</td>
                <td>${escapeHtml(r.reconciliationScope)}</td>
                <td>${r.startedAt ? new Date(r.startedAt).toLocaleString() : '--'}</td>
                <td>${r.recordsExamined || 0}</td>
                <td><span class="metric-badge ${r.discrepanciesDetected > 0 ? 'badge-critical' : 'badge-clean'}">${r.discrepanciesDetected || 0}</span></td>
                <td><span class="status-pill status-${r.status ? r.status.toLowerCase().replace(/_/g, '-') : 'pending'}">${escapeHtml(r.status)}</span></td>
                <td>${escapeHtml(r.executionTrigger || 'MANUAL')}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #ef4444; padding: 24px;">Failed to load execution runs.</td></tr>`;
    }
}

window.openInvestigateModal = function(id, ref, evidence) {
    selectedDiscrepancyId = id;
    document.getElementById('modalTitle').textContent = `Investigate Discrepancy: ${ref}`;
    document.getElementById('modalEvidence').textContent = evidence || 'No additional detection evidence recorded.';
    document.getElementById('modalReasonText').value = '';
    document.getElementById('investigationModal').style.display = 'flex';
};

function formatCurrency(amount, currency) {
    if (amount == null) return '--';
    return `${parseFloat(amount).toFixed(2)} ${currency || 'USD'}`;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function escapeJs(str) {
    if (!str) return '';
    return String(str).replace(/'/g, "\\'").replace(/"/g, '\\"');
}

