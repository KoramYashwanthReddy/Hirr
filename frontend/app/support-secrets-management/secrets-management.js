import { SecretsApi } from './secrets-management.api.js';

let currentSecrets = [];
let selectedSecretKey = null;

export async function initSecretsManagement() {
    setupTabs();
    setupEventListeners();
    await loadDashboardData();
}

function setupTabs() {
    const tabs = document.querySelectorAll('.tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            const targetPane = document.getElementById(tab.dataset.tab);
            if (targetPane) targetPane.classList.add('active');

            if (tab.dataset.tab === 'audit-tab') {
                loadAuditLedger();
            } else if (tab.dataset.tab === 'config-tab') {
                loadConfigValidation();
            }
        });
    });
}

function setupEventListeners() {
    const refreshBtn = document.getElementById('btn-refresh');
    if (refreshBtn) refreshBtn.addEventListener('click', loadDashboardData);

    const validateBtn = document.getElementById('btn-run-validation');
    if (validateBtn) validateBtn.addEventListener('click', runConfigValidation);

    const closeModalBtn = document.getElementById('modal-close-btn');
    if (closeModalBtn) closeModalBtn.addEventListener('click', closeRotationModal);

    const cancelModalBtn = document.getElementById('modal-cancel-btn');
    if (cancelModalBtn) cancelModalBtn.addEventListener('click', closeRotationModal);

    const rotationForm = document.getElementById('rotation-form');
    if (rotationForm) rotationForm.addEventListener('submit', handleRotationSubmit);
}

export async function loadDashboardData() {
    try {
        const [summary, secrets] = await Promise.all([
            SecretsApi.getSummary(),
            SecretsApi.getSecrets()
        ]);

        renderSummary(summary);
        currentSecrets = secrets || [];
        renderSecretsTable(currentSecrets);
    } catch (err) {
        console.error('Error loading dashboard data:', err);
    }
}

function renderSummary(summary) {
    if (!summary) return;
    const scoreEl = document.getElementById('kpi-hygiene-score');
    if (scoreEl) {
        scoreEl.textContent = `${summary.hygieneScore}%`;
        scoreEl.className = 'value score-badge ' + (summary.hygieneScore >= 80 ? 'active' : summary.hygieneScore >= 60 ? 'warning' : 'danger');
    }
    const totalEl = document.getElementById('kpi-total-secrets');
    if (totalEl) totalEl.textContent = summary.totalSecrets ?? 0;

    const activeEl = document.getElementById('kpi-active-secrets');
    if (activeEl) activeEl.textContent = summary.activeSecrets ?? 0;

    const inFlightEl = document.getElementById('kpi-inflight-rotations');
    if (inFlightEl) inFlightEl.textContent = summary.inFlightRotations ?? 0;

    const insecureEl = document.getElementById('kpi-insecure-configs');
    if (insecureEl) insecureEl.textContent = summary.insecureConfigCount ?? 0;
}

function renderSecretsTable(secrets) {
    const tbody = document.getElementById('secrets-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    if (!secrets || secrets.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color: var(--text-secondary);">No managed secrets registered</td></tr>';
        return;
    }

    secrets.forEach(s => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td>
                <strong>${escapeHtml(s.secretKey)}</strong>
                <div style="font-size:0.8rem; color:var(--text-secondary);">${escapeHtml(s.description || '')}</div>
            </td>
            <td><span class="badge badge-medium">${escapeHtml(s.category)}</span></td>
            <td>v${s.activeVersion}</td>
            <td><code class="masked-code">${escapeHtml(s.activeMaskedPreview || '****')}</code></td>
            <td><span class="badge badge-${(s.status || 'ACTIVE').toLowerCase()}">${escapeHtml(s.status || 'ACTIVE')}</span></td>
            <td>${s.nextRotationDue ? new Date(s.nextRotationDue).toLocaleDateString() : 'N/A'}</td>
            <td>
                <button class="btn btn-primary btn-sm btn-rotate" data-key="${escapeHtml(s.secretKey)}">Rotate</button>
                <button class="btn btn-secondary btn-sm btn-versions" data-key="${escapeHtml(s.secretKey)}">Versions</button>
            </td>
        `;
        tbody.appendChild(tr);
    });

    tbody.querySelectorAll('.btn-rotate').forEach(btn => {
        btn.addEventListener('click', () => openRotationModal(btn.dataset.key));
    });

    tbody.querySelectorAll('.btn-versions').forEach(btn => {
        btn.addEventListener('click', () => viewVersions(btn.dataset.key));
    });
}

export async function viewVersions(secretKey) {
    try {
        const versions = await SecretsApi.getSecretVersions(secretKey);
        renderVersionsTable(secretKey, versions);
        // Switch to versions tab
        const tabBtn = document.querySelector('[data-tab="versions-tab"]');
        if (tabBtn) tabBtn.click();
    } catch (err) {
        alert(`Error fetching versions: ${err.message}`);
    }
}

function renderVersionsTable(secretKey, versions) {
    const header = document.getElementById('versions-table-title');
    if (header) header.textContent = `Dual-Key Versions for: ${secretKey}`;

    const tbody = document.getElementById('versions-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    if (!versions || versions.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color: var(--text-secondary);">No versions found</td></tr>';
        return;
    }

    versions.forEach(v => {
        const tr = document.createElement('tr');
        const canRetire = v.state === 'RETIRING';
        tr.innerHTML = `
            <td><strong>v${v.versionNumber}</strong></td>
            <td><code class="masked-code">${escapeHtml(v.maskedPreview)}</code></td>
            <td><span class="badge badge-${v.state.toLowerCase()}">${v.state}</span></td>
            <td>${v.activatedAt ? new Date(v.activatedAt).toLocaleString() : 'N/A'}</td>
            <td>${v.retirementGraceExpiresAt ? new Date(v.retirementGraceExpiresAt).toLocaleString() : '—'}</td>
            <td>${escapeHtml(v.createdBy || 'system')}</td>
            <td>
                ${canRetire ? `<button class="btn btn-danger btn-sm btn-retire" data-key="${escapeHtml(v.secretKey)}" data-ver="${v.versionNumber}">Retire Now</button>` : '—'}
            </td>
        `;
        tbody.appendChild(tr);
    });

    tbody.querySelectorAll('.btn-retire').forEach(btn => {
        btn.addEventListener('click', () => handleRetireVersion(btn.dataset.key, parseInt(btn.dataset.ver, 10)));
    });
}

async function handleRetireVersion(secretKey, versionNumber) {
    if (!confirm(`Are you sure you want to finalize retirement for ${secretKey} v${versionNumber}?`)) return;
    try {
        await SecretsApi.retireSecretVersion({
            secretKey,
            versionNumber,
            reason: 'Manual retirement triggered via security console'
        });
        await viewVersions(secretKey);
        await loadDashboardData();
    } catch (err) {
        alert(`Failed to retire version: ${err.message}`);
    }
}

export function openRotationModal(secretKey) {
    selectedSecretKey = secretKey;
    const keyInput = document.getElementById('rotation-secret-key');
    if (keyInput) keyInput.value = secretKey;
    const modal = document.getElementById('rotation-modal');
    if (modal) modal.style.display = 'flex';
}

export function closeRotationModal() {
    const modal = document.getElementById('rotation-modal');
    if (modal) modal.style.display = 'none';
    const form = document.getElementById('rotation-form');
    if (form) form.reset();
    selectedSecretKey = null;
}

async function handleRotationSubmit(e) {
    e.preventDefault();
    const secretKey = document.getElementById('rotation-secret-key').value;
    const newSecretValue = document.getElementById('rotation-new-value').value;
    const overlapMinutes = parseInt(document.getElementById('rotation-overlap').value || '1440', 10);
    const reason = document.getElementById('rotation-reason').value;

    try {
        const result = await SecretsApi.rotateCredential({
            secretKey,
            newSecretValue,
            overlapWindowMinutes: overlapMinutes,
            reason
        });
        alert(`Success: ${result.message} (New Version: v${result.activeVersion})`);
        closeRotationModal();
        await loadDashboardData();
        await viewVersions(secretKey);
    } catch (err) {
        alert(`Rotation error: ${err.message}`);
    }
}

export async function runConfigValidation() {
    try {
        const result = await SecretsApi.validateConfiguration();
        renderConfigValidation(result);
    } catch (err) {
        alert(`Configuration validation error: ${err.message}`);
    }
}

export async function loadConfigValidation() {
    await runConfigValidation();
}

function renderConfigValidation(result) {
    if (!result) return;
    const tbody = document.getElementById('config-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    const summaryEl = document.getElementById('config-validation-summary');
    if (summaryEl) {
        summaryEl.innerHTML = `
            <strong>Compliance:</strong> <span class="badge ${result.overallCompliant ? 'badge-compliant' : 'badge-noncompliant'}">${result.overallCompliant ? 'PASSED' : 'VIOLATIONS FOUND'}</span>
            &nbsp;|&nbsp; <strong>Checked Rules:</strong> ${result.checkedCount}
            &nbsp;|&nbsp; <strong>Critical Violations:</strong> ${result.criticalCount}
            &nbsp;|&nbsp; <strong>High Violations:</strong> ${result.highCount}
        `;
    }

    (result.rules || []).forEach(r => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(r.validationRule)}</strong></td>
            <td><code>${escapeHtml(r.configKey)}</code></td>
            <td><span class="badge badge-${r.severity.toLowerCase()}">${r.severity}</span></td>
            <td><span class="badge ${r.isCompliant ? 'badge-compliant' : 'badge-noncompliant'}">${r.isCompliant ? 'COMPLIANT' : 'VIOLATION'}</span></td>
            <td>${escapeHtml(r.details || '')}</td>
        `;
        tbody.appendChild(tr);
    });
}

export async function loadAuditLedger() {
    try {
        const ledger = await SecretsApi.getAuditLedger();
        renderAuditLedger(ledger);
    } catch (err) {
        console.error('Error loading audit ledger:', err);
    }
}

function renderAuditLedger(ledger) {
    const tbody = document.getElementById('audit-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    if (!ledger || ledger.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color: var(--text-secondary);">No audit events recorded</td></tr>';
        return;
    }

    ledger.forEach(item => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><code>${escapeHtml(item.eventId)}</code></td>
            <td><strong>${escapeHtml(item.action)}</strong></td>
            <td><code>${escapeHtml(item.secretKey)}</code></td>
            <td>${escapeHtml(item.actorUsername)} <span style="font-size:0.75rem; color:var(--text-secondary);">(${escapeHtml(item.actorRole)})</span></td>
            <td><span class="badge badge-${item.outcome.toLowerCase()}">${item.outcome}</span></td>
            <td style="font-size:0.8rem;"><code title="${escapeHtml(item.payloadSha256)}">${escapeHtml(item.payloadSha256 ? item.payloadSha256.substring(0, 16) + '...' : '—')}</code></td>
            <td>${item.createdAt ? new Date(item.createdAt).toLocaleString() : 'N/A'}</td>
        `;
        tbody.appendChild(tr);
    });
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#039;');
}

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', initSecretsManagement);
}

