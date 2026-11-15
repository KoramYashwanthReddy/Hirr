import { SupplyChainApi } from './supply-chain.api.js';

let currentDependencies = [];
let currentVulnerabilities = [];

export async function initSupplyChain() {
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

            if (tab.dataset.tab === 'sbom-tab') {
                loadSbomData();
            } else if (tab.dataset.tab === 'audit-tab') {
                loadAuditLedger();
            }
        });
    });
}

function setupEventListeners() {
    const refreshBtn = document.getElementById('btn-refresh');
    if (refreshBtn) refreshBtn.addEventListener('click', loadDashboardData);

    const scanBtn = document.getElementById('btn-run-scan');
    if (scanBtn) scanBtn.addEventListener('click', handleRunScan);

    const closeTriageModal = document.getElementById('triage-close-btn');
    if (closeTriageModal) closeTriageModal.addEventListener('click', () => closeTriageModalFunc());

    const cancelTriageModal = document.getElementById('triage-cancel-btn');
    if (cancelTriageModal) cancelTriageModal.addEventListener('click', () => closeTriageModalFunc());

    const triageForm = document.getElementById('triage-form');
    if (triageForm) triageForm.addEventListener('submit', handleTriageSubmit);

    const closeExceptionModal = document.getElementById('exc-close-btn');
    if (closeExceptionModal) closeExceptionModal.addEventListener('click', () => closeExceptionModalFunc());

    const cancelExceptionModal = document.getElementById('exc-cancel-btn');
    if (cancelExceptionModal) cancelExceptionModal.addEventListener('click', () => closeExceptionModalFunc());

    const excForm = document.getElementById('exc-form');
    if (excForm) excForm.addEventListener('submit', handleExceptionSubmit);
}

export async function loadDashboardData() {
    try {
        const [summary, deps, vulns] = await Promise.all([
            SupplyChainApi.getSummary(),
            SupplyChainApi.getDependencies(),
            SupplyChainApi.getVulnerabilities()
        ]);

        renderSummary(summary);
        currentDependencies = deps || [];
        currentVulnerabilities = vulns || [];
        renderDependenciesTable(currentDependencies);
        renderVulnerabilitiesTable(currentVulnerabilities);
    } catch (err) {
        console.error('Error loading supply chain data:', err);
    }
}

function renderSummary(summary) {
    if (!summary) return;
    const scoreEl = document.getElementById('kpi-health-score');
    if (scoreEl) {
        scoreEl.textContent = `${summary.healthScore}%`;
        scoreEl.className = 'value score-badge ' + (summary.healthScore >= 80 ? 'active' : summary.healthScore >= 60 ? 'warning' : 'danger');
    }
    const totalDepsEl = document.getElementById('kpi-total-deps');
    if (totalDepsEl) totalDepsEl.textContent = summary.totalDependencies ?? 0;

    const vulnsEl = document.getElementById('kpi-total-vulns');
    if (vulnsEl) vulnsEl.textContent = summary.totalVulnerabilities ?? 0;

    const pendingTriageEl = document.getElementById('kpi-pending-triage');
    if (pendingTriageEl) pendingTriageEl.textContent = summary.pendingTriageCount ?? 0;

    const exceptionsEl = document.getElementById('kpi-active-exceptions');
    if (exceptionsEl) exceptionsEl.textContent = summary.activeExceptionsCount ?? 0;
}

function renderDependenciesTable(deps) {
    const tbody = document.getElementById('deps-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    if (!deps || deps.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color: var(--text-secondary);">No dependencies inventoried</td></tr>';
        return;
    }

    deps.forEach(d => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td>
                <strong>${escapeHtml(d.artifactId)}</strong>
                ${d.groupId ? `<div style="font-size:0.8rem; color:var(--text-secondary);">${escapeHtml(d.groupId)}</div>` : ''}
            </td>
            <td><span class="badge badge-${d.ecosystem.toLowerCase()}">${d.ecosystem}</span></td>
            <td><code>${escapeHtml(d.version)}</code></td>
            <td><span class="badge badge-low">${escapeHtml(d.scope)}</span></td>
            <td><span class="badge badge-medium">${escapeHtml(d.license || 'Apache-2.0')}</span></td>
            <td><code class="code-purl" style="font-size:0.75rem;">${escapeHtml(d.componentPurl)}</code></td>
        `;
        tbody.appendChild(tr);
    });
}

function renderVulnerabilitiesTable(vulns) {
    const tbody = document.getElementById('vulns-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    if (!vulns || vulns.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color: var(--text-secondary);">No active vulnerabilities detected</td></tr>';
        return;
    }

    vulns.forEach(v => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(v.vulnerabilityId)}</strong></td>
            <td><code>${escapeHtml(v.cveId)}</code></td>
            <td><span class="badge badge-${v.severity.toLowerCase()}">${v.severity} (${v.cvssScore})</span></td>
            <td style="max-width:300px;">
                <div>${escapeHtml(v.summary)}</div>
                <div style="font-size:0.75rem; color:var(--text-secondary); margin-top:4px;">Affected: ${escapeHtml(v.affectedVersions)} | Fixed: ${escapeHtml(v.fixedVersion || 'N/A')}</div>
            </td>
            <td>
                <span class="badge badge-${v.status.toLowerCase()}">${v.status}</span>
                ${v.isExceptionActive ? '<span class="badge badge-accepted_exception" style="margin-left:4px;">EXCEPTED</span>' : ''}
            </td>
            <td>
                <div style="font-size:0.8rem;">${v.reachabilityAssessment ? escapeHtml(v.reachabilityAssessment) : 'Pending analysis'}</div>
            </td>
            <td>
                <button class="btn btn-primary btn-sm btn-triage" data-id="${escapeHtml(v.vulnerabilityId)}">Triage</button>
                <button class="btn btn-secondary btn-sm btn-exception" data-id="${escapeHtml(v.vulnerabilityId)}">Exception</button>
            </td>
        `;
        tbody.appendChild(tr);
    });

    tbody.querySelectorAll('.btn-triage').forEach(btn => {
        btn.addEventListener('click', () => openTriageModal(btn.dataset.id));
    });

    tbody.querySelectorAll('.btn-exception').forEach(btn => {
        btn.addEventListener('click', () => openExceptionModal(btn.dataset.id));
    });
}

export function openTriageModal(vulnId) {
    const input = document.getElementById('triage-vuln-id');
    if (input) input.value = vulnId;
    const modal = document.getElementById('triage-modal');
    if (modal) modal.style.display = 'flex';
}

export function closeTriageModalFunc() {
    const modal = document.getElementById('triage-modal');
    if (modal) modal.style.display = 'none';
    const form = document.getElementById('triage-form');
    if (form) form.reset();
}

async function handleTriageSubmit(e) {
    e.preventDefault();
    const vulnId = document.getElementById('triage-vuln-id').value;
    const newStatus = document.getElementById('triage-status').value;
    const reachability = document.getElementById('triage-reachability').value;
    const reason = document.getElementById('triage-reason').value;

    try {
        await SupplyChainApi.triageVulnerability({
            vulnerabilityId: vulnId,
            newStatus,
            reachabilityAssessment: reachability,
            reason
        });
        alert(`Vulnerability ${vulnId} triaged to ${newStatus}`);
        closeTriageModalFunc();
        await loadDashboardData();
    } catch (err) {
        alert(`Triage error: ${err.message}`);
    }
}

export function openExceptionModal(vulnId) {
    const input = document.getElementById('exc-vuln-id');
    if (input) input.value = vulnId;
    const modal = document.getElementById('exception-modal');
    if (modal) modal.style.display = 'flex';
}

export function closeExceptionModalFunc() {
    const modal = document.getElementById('exception-modal');
    if (modal) modal.style.display = 'none';
    const form = document.getElementById('exc-form');
    if (form) form.reset();
}

async function handleExceptionSubmit(e) {
    e.preventDefault();
    const vulnId = document.getElementById('exc-vuln-id').value;
    const reason = document.getElementById('exc-reason').value;
    const risk = document.getElementById('exc-risk').value;
    const mitigation = document.getElementById('exc-mitigation').value;
    const duration = parseInt(document.getElementById('exc-duration').value || '60', 10);

    try {
        await SupplyChainApi.registerException({
            vulnerabilityId: vulnId,
            reason,
            riskAssessment: risk,
            mitigationDetails: mitigation,
            durationDays: duration
        });
        alert(`Exception approved for ${vulnId} (${duration} days)`);
        closeExceptionModalFunc();
        await loadDashboardData();
    } catch (err) {
        alert(`Exception approval error: ${err.message}`);
    }
}

export async function handleRunScan() {
    try {
        const result = await SupplyChainApi.runScan();
        alert(`Scan Completed: ${result.message}\nTotal Scanned: ${result.totalDependenciesScanned}, Found: ${result.vulnerabilitiesFound}, Passing: ${result.isPassing}`);
        await loadDashboardData();
    } catch (err) {
        alert(`Scan error: ${err.message}`);
    }
}

export async function loadSbomData() {
    try {
        const sbom = await SupplyChainApi.getSbom();
        renderSbom(sbom);
    } catch (err) {
        console.error('Error loading SBOM:', err);
    }
}

function renderSbom(sbom) {
    if (!sbom) return;
    const infoEl = document.getElementById('sbom-info-card');
    if (infoEl) {
        infoEl.innerHTML = `
            <div><strong>Format:</strong> ${escapeHtml(sbom.format)} v${escapeHtml(sbom.specVersion)}</div>
            <div><strong>Serial Number:</strong> <code>${escapeHtml(sbom.serialNumber)}</code></div>
            <div><strong>Total Components:</strong> ${sbom.componentCount}</div>
            <div><strong>Artifact SHA-256:</strong> <code>${escapeHtml(sbom.artifactSha256 || 'N/A')}</code></div>
            <div><strong>Generated At:</strong> ${sbom.generatedAt ? new Date(sbom.generatedAt).toLocaleString() : 'N/A'}</div>
        `;
    }

    const tbody = document.getElementById('sbom-samples-tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    (sbom.sampleComponents || []).forEach(c => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><code>${escapeHtml(c.componentPurl)}</code></td>
            <td><span class="badge badge-${c.ecosystem.toLowerCase()}">${c.ecosystem}</span></td>
            <td>${escapeHtml(c.license || 'Apache-2.0')}</td>
            <td><code style="font-size:0.75rem;">${escapeHtml(c.sha256Checksum ? c.sha256Checksum.substring(0, 16) + '...' : '—')}</code></td>
        `;
        tbody.appendChild(tr);
    });
}

export async function loadAuditLedger() {
    try {
        const ledger = await SupplyChainApi.getAuditLedger();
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
            <td><code style="font-size:0.8rem;">${escapeHtml(item.componentPurl || 'GLOBAL')}</code></td>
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
    document.addEventListener('DOMContentLoaded', initSupplyChain);
}

