/**
 * HirrApp Referral Data Integrity Controller (Module 09)
 */
import { referralIntegrityApi } from './integrity.api.js';

export function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function validateRemediationInput(action, notes) {
    if (!action || String(action).trim() === '') {
        return { valid: false, error: 'Remediation action is required.' };
    }
    if (!notes || String(notes).trim().length < 5) {
        return { valid: false, error: 'Remediation notes must be at least 5 characters for audit traceability.' };
    }
    return { valid: true };
}

let activeQuarantineRecord = null;

function showAlert(message, type = 'info') {
    const banner = document.getElementById('ref-alert-banner');
    if (!banner) return;
    banner.className = `ref-alert ref-alert-${type}`;
    banner.textContent = message;
    banner.style.display = 'block';
}

export async function loadOverview() {
    try {
        const companyIdInput = document.getElementById('filter-company-id');
        const companyId = companyIdInput && companyIdInput.value ? Number(companyIdInput.value) : null;
        const res = await referralIntegrityApi.getOverview(companyId);
        if (res && res.data) {
            renderOverview(res.data);
        }
    } catch (err) {
        showAlert(err.message || 'Failed to load referral data integrity overview', 'error');
    }
}

function renderOverview(data) {
    const totalSubmissionsEl = document.getElementById('kpi-total-submissions');
    if (totalSubmissionsEl) totalSubmissionsEl.textContent = data.totalSubmissionsAudited || 0;

    const totalConstraintsEl = document.getElementById('kpi-total-constraints');
    if (totalConstraintsEl && data.activeDatabaseConstraints) {
        totalConstraintsEl.textContent = data.activeDatabaseConstraints.length;
    }

    const quarantinedTotalEl = document.getElementById('kpi-quarantined-total');
    if (quarantinedTotalEl) quarantinedTotalEl.textContent = data.quarantinedRecordsCount || 0;

    const quarantineSubEl = document.getElementById('kpi-quarantine-sub');
    if (quarantineSubEl) {
        quarantineSubEl.textContent = `${data.unresolvedQuarantineCount || 0} Unresolved • ${data.remediatedQuarantineCount || 0} Remediated`;
    }

    // Render Constraints List
    const constraintsListEl = document.getElementById('constraints-list');
    if (constraintsListEl && data.activeDatabaseConstraints) {
        constraintsListEl.innerHTML = data.activeDatabaseConstraints
            .map(c => `<li><code>${escapeHtml(c)}</code></li>`)
            .join('');
    }

    // Render Temporal Invariants List
    const temporalListEl = document.getElementById('temporal-invariants-list');
    if (temporalListEl && data.temporalInvariants) {
        temporalListEl.innerHTML = data.temporalInvariants
            .map(t => `<li><strong>${escapeHtml(t.split(':')[0])}:</strong> ${escapeHtml(t.split(':')[1] || '')}</li>`)
            .join('');
    }

    // Render Migration Safety Guarantees List
    const safetyListEl = document.getElementById('migration-safety-list');
    if (safetyListEl && data.migrationSafetyGuarantees) {
        safetyListEl.innerHTML = data.migrationSafetyGuarantees
            .map(s => `<li><strong>${escapeHtml(s.split(':')[0])}:</strong> ${escapeHtml(s.split(':')[1] || '')}</li>`)
            .join('');
    }
}

export async function loadQuarantineRecords() {
    const tbody = document.getElementById('quarantine-tbody');
    if (!tbody) return;

    try {
        const companyIdInput = document.getElementById('filter-company-id');
        const statusSelect = document.getElementById('filter-status');

        const params = {
            companyId: companyIdInput && companyIdInput.value ? Number(companyIdInput.value) : null,
            status: statusSelect && statusSelect.value ? statusSelect.value : null,
            page: 0,
            size: 50
        };

        const res = await referralIntegrityApi.getQuarantineRecords(params);
        if (!res || !res.data || !res.data.content || res.data.content.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#64748b;">No quarantined records found. Schema and records satisfy all integrity invariants.</td></tr>';
            return;
        }

        tbody.innerHTML = res.data.content.map(r => `
            <tr>
                <td><code>${escapeHtml(r.quarantineUuid)}</code></td>
                <td><strong>${escapeHtml(r.entityType)}</strong> #${r.recordId || 'N/A'}</td>
                <td>${r.companyId ? `Company #${r.companyId}` : '<span style="color:#64748b;">Global</span>'}</td>
                <td><span class="ref-badge badge-version">${escapeHtml(r.defectCategory)}</span></td>
                <td>${escapeHtml(r.defectDescription)}</td>
                <td>
                    <span class="ref-badge ${r.remediationStatus === 'UNRESOLVED' ? 'badge-quarantined' : 'badge-ready'}">
                        ${escapeHtml(r.remediationStatus)}
                    </span>
                </td>
                <td>${escapeHtml(r.quarantinedAt ? r.quarantinedAt.replace('T', ' ').substring(0, 19) : '')}</td>
                <td>
                    ${r.remediationStatus === 'UNRESOLVED'
                        ? `<button class="ref-btn-primary btn-remediate" data-uuid="${escapeHtml(r.quarantineUuid)}">Remediate</button>`
                        : '<span style="color:#10b981;font-weight:600;">Remediated</span>'
                    }
                </td>
            </tr>
        `).join('');

        // Wire click handlers for remediation buttons
        document.querySelectorAll('.btn-remediate').forEach(btn => {
            btn.addEventListener('click', () => openRemediationDrawer(btn.getAttribute('data-uuid')));
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;color:#ef4444;">Error loading quarantine records: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function openRemediationDrawer(uuid) {
    try {
        const res = await referralIntegrityApi.getQuarantineRecordByUuid(uuid);
        if (!res || !res.data) return;
        activeQuarantineRecord = res.data;

        document.getElementById('drawer-uuid').textContent = activeQuarantineRecord.quarantineUuid;
        document.getElementById('drawer-defect').textContent = `[${activeQuarantineRecord.defectCategory}] ${activeQuarantineRecord.defectDescription}`;
        document.getElementById('drawer-snapshot').textContent = activeQuarantineRecord.payloadSnapshot || '// No snapshot payload captured';
        document.getElementById('drawer-notes').value = '';

        document.getElementById('remediation-drawer-backdrop').style.display = 'block';
        document.getElementById('remediation-drawer').classList.add('open');
    } catch (err) {
        showAlert(err.message || 'Failed to open quarantine record details', 'error');
    }
}

function closeRemediationDrawer() {
    activeQuarantineRecord = null;
    const backdrop = document.getElementById('remediation-drawer-backdrop');
    const drawer = document.getElementById('remediation-drawer');
    if (backdrop) backdrop.style.display = 'none';
    if (drawer) drawer.classList.remove('open');
}

async function executeAuditSweep() {
    const pre = document.getElementById('sweep-output-pre');
    const companyIdInput = document.getElementById('sweep-company-id');
    const autoRemediateCheckbox = document.getElementById('sweep-auto-remediate');

    const companyId = companyIdInput && companyIdInput.value ? Number(companyIdInput.value) : null;
    const autoRemediate = autoRemediateCheckbox ? autoRemediateCheckbox.checked : false;

    if (pre) pre.textContent = '// Running data integrity verification sweep...';

    try {
        const res = await referralIntegrityApi.runAuditSweep(companyId, autoRemediate);
        if (pre && res && res.data) {
            pre.textContent = JSON.stringify(res.data, null, 2);
        }
        showAlert(`Audit sweep completed: ${res.data.totalRecordsAudited} records checked, ${res.data.autoRemediatedCount} auto-remediated, ${res.data.quarantinedCount} quarantined.`, 'success');
        loadOverview();
        loadQuarantineRecords();
    } catch (err) {
        if (pre) pre.textContent = `// Error executing audit sweep: ${err.message}`;
        showAlert(err.message || 'Audit sweep failed', 'error');
    }
}

async function submitRemediation() {
    if (!activeQuarantineRecord) return;
    const actionSelect = document.getElementById('drawer-action');
    const notesInput = document.getElementById('drawer-notes');

    const action = actionSelect ? actionSelect.value : '';
    const notes = notesInput ? notesInput.value : '';

    const validation = validateRemediationInput(action, notes);
    if (!validation.valid) {
        alert(validation.error);
        return;
    }

    try {
        await referralIntegrityApi.remediateQuarantinedRecord(activeQuarantineRecord.quarantineUuid, {
            remediationAction: action,
            remediationNotes: notes
        });
        showAlert(`Quarantined record ${activeQuarantineRecord.quarantineUuid} remediated successfully.`, 'success');
        closeRemediationDrawer();
        loadOverview();
        loadQuarantineRecords();
    } catch (err) {
        alert(err.message || 'Remediation failed');
    }
}

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        // Tab switching
        document.querySelectorAll('.ref-tab-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const targetTab = btn.getAttribute('data-tab');
                document.querySelectorAll('.ref-tab-btn').forEach(b => b.classList.remove('active'));
                document.querySelectorAll('.ref-tab-content').forEach(c => c.style.display = 'none');

                btn.classList.add('active');
                const targetContent = document.getElementById(`tab-content-${targetTab}`);
                if (targetContent) targetContent.style.display = 'block';
            });
        });

        // Refresh telemetry
        const refreshBtn = document.getElementById('ref-btn-refresh');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', () => {
                loadOverview();
                loadQuarantineRecords();
            });
        }

        // Filter controls
        const applyBtn = document.getElementById('btn-apply-filters');
        if (applyBtn) applyBtn.addEventListener('click', loadQuarantineRecords);

        const resetBtn = document.getElementById('btn-reset-filters');
        if (resetBtn) {
            resetBtn.addEventListener('click', () => {
                const cid = document.getElementById('filter-company-id');
                const st = document.getElementById('filter-status');
                if (cid) cid.value = '';
                if (st) st.value = '';
                loadQuarantineRecords();
            });
        }

        // Audit sweep trigger
        const sweepBtn = document.getElementById('btn-run-sweep');
        if (sweepBtn) sweepBtn.addEventListener('click', executeAuditSweep);

        // Remediation drawer controls
        const closeDrawerBtn = document.getElementById('remediation-drawer-close');
        if (closeDrawerBtn) closeDrawerBtn.addEventListener('click', closeRemediationDrawer);

        const cancelRemediationBtn = document.getElementById('btn-cancel-remediation');
        if (cancelRemediationBtn) cancelRemediationBtn.addEventListener('click', closeRemediationDrawer);

        const submitRemediationBtn = document.getElementById('btn-submit-remediation');
        if (submitRemediationBtn) submitRemediationBtn.addEventListener('click', submitRemediation);

        // Initial load
        loadOverview();
        loadQuarantineRecords();
    });
}
