/**
 * Enterprise Referral Architecture & Integration Readiness (Module 01)
 * Dashboard UI Controller
 */

import { referralApi } from './referral.api.js';

// Strict HTML escaping to prevent XSS
export function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

document.addEventListener('DOMContentLoaded', () => {
    initDashboard();
});

let cachedComponents = [];
let cachedModules = [];
let cachedRisks = [];
let cachedFindings = [];

async function initDashboard() {
    setupTabs();
    setupModals();
    setupFilters();
    setupForms();

    document.getElementById('ref-btn-verify').addEventListener('click', handleRunSweep);

    await loadAllData();
}

function showAlert(message, type = 'info') {
    const banner = document.getElementById('ref-alert-banner');
    if (!banner) return;
    banner.className = `ref-alert ref-alert-${type}`;
    banner.innerHTML = escapeHtml(message);
    banner.style.display = 'flex';
    setTimeout(() => {
        banner.style.display = 'none';
    }, 6000);
}

async function loadAllData() {
    try {
        await Promise.all([
            loadSummary(),
            loadComponents(),
            loadModules(),
            loadRisks(),
            loadFindings(),
            loadDiagnostics()
        ]);
    } catch (err) {
        console.error('Error loading referral dashboard data:', err);
        showAlert(err.message || 'Failed to load dashboard data. Check authorization.', 'error');
    }
}

async function loadSummary() {
    try {
        const summary = await referralApi.getReadinessSummary();
        renderSummary(summary);
    } catch (err) {
        console.error('Error loading readiness summary:', err);
    }
}

function renderSummary(summary) {
    if (!summary) return;

    document.getElementById('metric-verified').textContent = summary.verifiedExistingCount || 0;
    document.getElementById('metric-ready-ext').textContent = summary.readyForExtensionCount || 0;
    document.getElementById('metric-risks').textContent = summary.totalRisks || 0;
    document.getElementById('metric-risks-sub').textContent =
        `${summary.criticalRisks || 0} Critical / ${summary.highRisks || 0} High`;

    document.getElementById('metric-findings').textContent =
        (summary.openFindingsCount || 0) + (summary.remediatedFindingsCount || 0) + (summary.verifiedFindingsCount || 0);
    document.getElementById('metric-findings-sub').textContent =
        `${summary.openFindingsCount || 0} Open / ${summary.verifiedFindingsCount || 0} Verified`;

    document.getElementById('metric-modules').textContent = `${summary.completedModules || 0} / ${summary.totalModules || 89}`;
    document.getElementById('metric-modules-sub').textContent =
        `Module 01 Complete (${summary.readyModules || 0} Ready)`;

    const overallBadge = document.getElementById('ref-overall-badge');
    if (summary.overallStatus === 'READY_FOR_MODULE_02') {
        overallBadge.textContent = 'Ready for Module 02';
        overallBadge.className = 'ref-badge badge-ready';
    } else {
        overallBadge.textContent = 'Action Required';
        overallBadge.className = 'ref-badge badge-action-required';
    }

    if (summary.lastVerificationTimestamp) {
        const dt = new Date(summary.lastVerificationTimestamp);
        document.getElementById('ref-last-verified-label').textContent = dt.toLocaleString();
    }
    if (summary.architectureRuntime) {
        document.getElementById('ref-env-label').textContent =
            `${summary.architectureRuntime} [Profile: ${summary.activeProfile || 'default'}]`;
    }
}

async function loadComponents() {
    try {
        cachedComponents = await referralApi.getComponentInventory();
        document.getElementById('tab-badge-inventory').textContent = cachedComponents.length;
        renderComponentsTable(cachedComponents);
    } catch (err) {
        console.error('Error loading component inventory:', err);
        document.getElementById('inventory-tbody').innerHTML = `
            <tr><td colspan="7" style="color: #dc2626; text-align: center; padding: 20px;">Failed to load components: ${escapeHtml(err.message)}</td></tr>
        `;
    }
}

function renderComponentsTable(components) {
    const tbody = document.getElementById('inventory-tbody');
    document.getElementById('inventory-count').textContent = components.length;

    if (!components.length) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #64748b; padding: 24px;">No components match the selected filter.</td></tr>`;
        return;
    }

    tbody.innerHTML = components.map(c => `
        <tr>
            <td style="font-weight: 700; color: #334155;">${escapeHtml(c.id)}</td>
            <td style="font-weight: 600;">${escapeHtml(c.name)}</td>
            <td><span class="ref-badge" style="background:#f1f5f9;color:#334155;">${escapeHtml(c.category)}</span></td>
            <td><code style="font-size: 11px; background: #f8fafc; padding: 2px 6px; border-radius: 4px; border: 1px solid #e2e8f0;">${escapeHtml(c.existingComponentReference)}</code></td>
            <td><span class="ref-chip ${getComponentChipClass(c.status)}">${escapeHtml(c.status)}</span></td>
            <td style="max-width: 280px; font-size: 12px; color: #475569;">${escapeHtml(c.responsibility)}</td>
            <td>
                <button class="ref-action-link" style="background:none;border:none;" data-view-comp="${escapeHtml(c.id)}">Details</button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('[data-view-comp]').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-view-comp');
            showComponentDetail(id);
        });
    });
}

function getComponentChipClass(status) {
    switch (status) {
        case 'VERIFIED_EXISTING': return 'chip-verified';
        case 'READY_FOR_EXTENSION': return 'chip-ready-ext';
        case 'PARTIALLY_IMPLEMENTED': return 'chip-partial';
        case 'MISSING': return 'chip-missing';
        case 'BLOCKED': return 'chip-blocked';
        default: return 'chip-blocked';
    }
}

function showComponentDetail(id) {
    const comp = cachedComponents.find(c => c.id === id);
    if (!comp) return;

    const modal = document.getElementById('modal-component-detail');
    const content = document.getElementById('modal-comp-content');

    content.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center;">
            <h4 style="margin:0; font-size:16px;">${escapeHtml(comp.name)} (${escapeHtml(comp.id)})</h4>
            <span class="ref-chip ${getComponentChipClass(comp.status)}">${escapeHtml(comp.status)}</span>
        </div>
        <div><strong>Category:</strong> ${escapeHtml(comp.category)}</div>
        <div><strong>Existing Reference:</strong> <code>${escapeHtml(comp.existingComponentReference)}</code></div>
        <div><strong>Responsibility:</strong> ${escapeHtml(comp.responsibility)}</div>
        <div><strong>Reused Entities:</strong> ${comp.reusedEntities ? comp.reusedEntities.map(e => `<code style="background:#f1f5f9;padding:2px 6px;border-radius:4px;margin-right:4px;">${escapeHtml(e)}</code>`).join('') : 'None'}</div>
        <div><strong>Required APIs:</strong> ${comp.requiredApis ? comp.requiredApis.map(a => `<code style="background:#eff6ff;color:#1e40af;padding:2px 6px;border-radius:4px;margin-right:4px;">${escapeHtml(a)}</code>`).join('') : 'None'}</div>
        <div style="background:#f8fafc; padding:10px; border-radius:6px; border:1px solid #e2e8f0;">
            <div><strong>Tenant Isolation:</strong> ${escapeHtml(comp.tenantIsolationRequirement)}</div>
            <div style="margin-top:6px;"><strong>Security Context:</strong> ${escapeHtml(comp.securityRequirement)}</div>
        </div>
        <div><strong>Verification Evidence:</strong> <span style="color:#166534;">${escapeHtml(comp.verificationEvidence)}</span></div>
        <div><strong>Required Remediation / Actions:</strong> <span style="color:#d97706;">${escapeHtml(comp.remediationRequired)}</span></div>
    `;

    modal.classList.add('active');
}

async function loadModules() {
    try {
        cachedModules = await referralApi.getModuleRoadmap();
        renderModulesTable(cachedModules);
    } catch (err) {
        console.error('Error loading module roadmap:', err);
        document.getElementById('modules-tbody').innerHTML = `
            <tr><td colspan="7" style="color: #dc2626; text-align: center; padding: 20px;">Failed to load modules: ${escapeHtml(err.message)}</td></tr>
        `;
    }
}

function renderModulesTable(modules) {
    const tbody = document.getElementById('modules-tbody');
    document.getElementById('modules-count').textContent = modules.length;

    if (!modules.length) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: #64748b; padding: 24px;">No modules match the selected filter.</td></tr>`;
        return;
    }

    tbody.innerHTML = modules.map(m => `
        <tr>
            <td style="font-weight: 700; color: #334155;">${escapeHtml(m.moduleCode)}</td>
            <td style="font-weight: 600;">
                <div>${escapeHtml(m.moduleName)}</div>
                <div style="font-size: 11px; color: #64748b; margin-top: 2px;">${escapeHtml(m.description)}</div>
            </td>
            <td><span class="ref-badge" style="background:#e0e7ff;color:#3730a3;">${escapeHtml(m.domain)}</span></td>
            <td>Phase ${m.phase}</td>
            <td style="font-size: 11px;">
                ${m.dependencies ? m.dependencies.map(d => `<span style="background:#f1f5f9;padding:2px 6px;border-radius:4px;margin-right:2px;display:inline-block;margin-bottom:2px;">${escapeHtml(d)}</span>`).join('') : 'None'}
            </td>
            <td style="font-size: 12px; color: #334155;">${escapeHtml(m.integrationTarget)}</td>
            <td><span class="ref-chip ${getModuleChipClass(m.readinessStatus)}">${escapeHtml(m.readinessStatus)}</span></td>
        </tr>
    `).join('');
}

function getModuleChipClass(status) {
    switch (status) {
        case 'COMPLETED': return 'chip-completed';
        case 'READY': return 'chip-ready';
        case 'IN_PROGRESS': return 'chip-in-progress';
        case 'BLOCKED_BY_DEPENDENCY': return 'chip-blocked';
        case 'PLANNED': return 'chip-planned';
        default: return 'chip-planned';
    }
}

async function loadRisks() {
    try {
        cachedRisks = await referralApi.getIntegrationRisks();
        document.getElementById('tab-badge-risks').textContent = cachedRisks.length;
        renderRisks(cachedRisks);
    } catch (err) {
        console.error('Error loading risks:', err);
    }
}

function renderRisks(risks) {
    const container = document.getElementById('risks-container');
    if (!risks.length) {
        container.innerHTML = `<div style="color: #64748b;">No integration risks identified.</div>`;
        return;
    }

    container.innerHTML = risks.map(r => `
        <div class="ref-risk-card ${r.severity.toLowerCase()}">
            <div class="ref-risk-header">
                <span class="ref-risk-title">${escapeHtml(r.riskId)}: ${escapeHtml(r.title)}</span>
                <span class="ref-chip chip-${r.severity.toLowerCase()}">${escapeHtml(r.severity)}</span>
            </div>
            <div style="font-size: 12px; color: #2563eb; font-weight: 600;">Affected: ${escapeHtml(r.affectedDomain)}</div>
            <div class="ref-risk-desc">${escapeHtml(r.description)}</div>
            <div class="ref-risk-meta">
                <div><strong>Architectural Impact:</strong> ${escapeHtml(r.architecturalImpact)}</div>
                <div style="margin-top: 4px;"><strong>Mitigation Strategy:</strong> <span style="color:#166534;">${escapeHtml(r.mitigationStrategy)}</span></div>
            </div>
            <div style="display: flex; justify-content: flex-end;">
                <span class="ref-chip chip-planned" style="font-size: 10px;">${escapeHtml(r.status)}</span>
            </div>
        </div>
    `).join('');
}

async function loadFindings() {
    try {
        const statusFilter = document.getElementById('findings-status-filter').value;
        const severityFilter = document.getElementById('findings-severity-filter').value;
        cachedFindings = await referralApi.getFindings(statusFilter, severityFilter);
        document.getElementById('tab-badge-findings').textContent = cachedFindings.length;
        renderFindingsTable(cachedFindings);
    } catch (err) {
        console.error('Error loading audit findings:', err);
    }
}

function renderFindingsTable(findings) {
    const tbody = document.getElementById('findings-tbody');
    if (!findings.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #64748b; padding: 24px;">No audit findings found.</td></tr>`;
        return;
    }

    tbody.innerHTML = findings.map(f => `
        <tr>
            <td style="font-weight: 700; color: #334155;">${escapeHtml(f.findingCode)}</td>
            <td style="font-weight: 600;">${escapeHtml(f.title)}</td>
            <td><span class="ref-badge" style="background:#f1f5f9;color:#334155;">${escapeHtml(f.category)}</span></td>
            <td><span class="ref-chip chip-${f.severity.toLowerCase()}">${escapeHtml(f.severity)}</span></td>
            <td><span class="ref-chip ${getFindingStatusChip(f.status)}">${escapeHtml(f.status)}</span></td>
            <td style="font-size: 12px;">${escapeHtml(f.affectedComponent)}</td>
            <td style="font-size: 12px; color: #64748b;">${escapeHtml(f.assignedOwner || 'Unassigned')}</td>
            <td>
                <button class="ref-action-link" style="background:none;border:none;" data-view-finding="${f.id}">Manage</button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('[data-view-finding]').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = Number(btn.getAttribute('data-view-finding'));
            showFindingDetail(id);
        });
    });
}

function getFindingStatusChip(status) {
    switch (status) {
        case 'OPEN': return 'chip-open';
        case 'IN_PROGRESS': return 'chip-in-progress';
        case 'REMEDIATED': return 'chip-remediated';
        case 'VERIFIED': return 'chip-verified';
        case 'CLOSED': return 'chip-blocked';
        default: return 'chip-open';
    }
}

async function showFindingDetail(id) {
    try {
        const f = await referralApi.getFindingById(id);
        if (!f) return;

        const modal = document.getElementById('modal-finding-detail');
        const body = document.getElementById('modal-finding-body');

        body.innerHTML = `
            <div style="display: flex; justify-content: space-between; align-items: center;">
                <h4 style="margin: 0; font-size: 16px;">${escapeHtml(f.findingCode)}: ${escapeHtml(f.title)}</h4>
                <div style="display:flex; gap: 6px;">
                    <span class="ref-chip chip-${f.severity.toLowerCase()}">${escapeHtml(f.severity)}</span>
                    <span class="ref-chip ${getFindingStatusChip(f.status)}">${escapeHtml(f.status)}</span>
                </div>
            </div>
            <div><strong>Affected Component:</strong> <code>${escapeHtml(f.affectedComponent)}</code></div>
            <div><strong>Description:</strong> <div style="background:#f8fafc;padding:8px;border-radius:6px;margin-top:4px;border:1px solid #e2e8f0;">${escapeHtml(f.description)}</div></div>
            <div><strong>Supporting Evidence:</strong> <div style="font-size:12px;color:#475569;">${escapeHtml(f.supportingEvidence || 'None recorded')}</div></div>
            <div><strong>Remediation Plan:</strong> <div style="font-size:12px;color:#166534;">${escapeHtml(f.remediationPlan || 'None recorded')}</div></div>
            <div style="display:grid; grid-template-columns: 1fr 1fr; gap: 8px; font-size: 12px; color: #64748b;">
                <div>Assigned Owner: <strong>${escapeHtml(f.assignedOwner || 'Unassigned')}</strong></div>
                <div>Verified By: <strong>${escapeHtml(f.verifiedBy || 'Not yet verified')}</strong></div>
            </div>

            <!-- ACTION TABS FOR REMEDIATION & VERIFICATION -->
            <div style="border-top: 1px solid #e2e8f0; padding-top: 12px; margin-top: 6px;">
                <div style="display:flex; gap: 8px;">
                    ${f.status !== 'VERIFIED' && f.status !== 'CLOSED' ? `
                        <button id="btn-show-remediate" class="ref-btn-secondary" style="font-size:12px;padding:6px 12px;">Submit Remediation</button>
                    ` : ''}
                    ${f.status === 'REMEDIATED' ? `
                        <button id="btn-show-verify" class="ref-btn-primary" style="font-size:12px;padding:6px 12px;">Verify & Sign Off</button>
                    ` : ''}
                </div>
                <div id="finding-action-container" style="margin-top: 12px;"></div>
            </div>

            <!-- AUDIT HISTORY -->
            <div style="border-top: 1px solid #e2e8f0; padding-top: 12px; margin-top: 6px;">
                <h5 style="margin: 0 0 8px 0; font-size: 13px; color: #475569;">Audit History</h5>
                <div style="display: flex; flex-direction: column; gap: 6px; max-height: 140px; overflow-y: auto;">
                    ${f.history && f.history.length ? f.history.map(h => `
                        <div style="font-size: 11px; background: #f8fafc; border: 1px solid #e2e8f0; padding: 6px 10px; border-radius: 4px;">
                            <span style="font-weight: 700; color: #334155;">${escapeHtml(h.action)}</span> by 
                            <span style="font-weight: 600; color: #2563eb;">${escapeHtml(h.actorUsername)}</span> at 
                            <span style="color: #64748b;">${new Date(h.createdAt).toLocaleString()}</span>
                            <div style="color: #475569; margin-top: 2px;">${escapeHtml(h.details)}</div>
                        </div>
                    `).join('') : '<div style="font-size:12px;color:#94a3b8;">No audit history recorded.</div>'}
                </div>
            </div>
        `;

        modal.classList.add('active');

        const remediateBtn = document.getElementById('btn-show-remediate');
        if (remediateBtn) {
            remediateBtn.addEventListener('click', () => {
                const actionContainer = document.getElementById('finding-action-container');
                actionContainer.innerHTML = `
                    <form id="form-remediate" style="display:flex;flex-direction:column;gap:8px;">
                        <div class="ref-form-group">
                            <label>Remediation Notes *</label>
                            <textarea id="rem-notes" required placeholder="Describe architectural resolution steps"></textarea>
                        </div>
                        <div class="ref-form-group">
                            <label>Supporting Evidence / PR</label>
                            <input type="text" id="rem-evidence" placeholder="Commit SHA, branch, or test result">
                        </div>
                        <div style="display:flex;justify-content:flex-end;gap:6px;">
                            <button type="submit" class="ref-btn-primary" style="font-size:12px;padding:6px 12px;">Confirm Remediation</button>
                        </div>
                    </form>
                `;
                document.getElementById('form-remediate').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    try {
                        await referralApi.remediateFinding(id, {
                            remediationNotes: document.getElementById('rem-notes').value,
                            supportingEvidence: document.getElementById('rem-evidence').value
                        });
                        showAlert('Finding marked as remediated.', 'success');
                        modal.classList.remove('active');
                        await loadFindings();
                        await loadSummary();
                    } catch (err) {
                        alert(err.message);
                    }
                });
            });
        }

        const verifyBtn = document.getElementById('btn-show-verify');
        if (verifyBtn) {
            verifyBtn.addEventListener('click', () => {
                const actionContainer = document.getElementById('finding-action-container');
                actionContainer.innerHTML = `
                    <form id="form-verify" style="display:flex;flex-direction:column;gap:8px;">
                        <div class="ref-form-group">
                            <label>Verification Outcome *</label>
                            <input type="text" id="ver-outcome" required placeholder="e.g. APPROVED_COMPLIANT">
                        </div>
                        <div class="ref-form-group">
                            <label>Verification Notes</label>
                            <textarea id="ver-notes" placeholder="Audit verification notes and sign-off summary"></textarea>
                        </div>
                        <div style="display:flex;justify-content:flex-end;gap:6px;">
                            <button type="submit" class="ref-btn-primary" style="font-size:12px;padding:6px 12px;">Sign Off Verification</button>
                        </div>
                    </form>
                `;
                document.getElementById('form-verify').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    try {
                        await referralApi.verifyFinding(id, {
                            verificationOutcome: document.getElementById('ver-outcome').value,
                            verificationNotes: document.getElementById('ver-notes').value
                        });
                        showAlert('Finding successfully verified and closed.', 'success');
                        modal.classList.remove('active');
                        await loadFindings();
                        await loadSummary();
                    } catch (err) {
                        alert(err.message);
                    }
                });
            });
        }

    } catch (err) {
        console.error('Error opening finding detail:', err);
    }
}

async function loadDiagnostics() {
    try {
        const diag = await referralApi.getDiagnostics();
        renderDiagnostics(diag);
    } catch (err) {
        console.error('Error loading diagnostics:', err);
    }
}

function renderDiagnostics(diag) {
    const container = document.getElementById('diagnostics-container');
    if (!diag) return;

    container.innerHTML = `
        <div class="ref-diag-card">
            <span class="ref-diag-title">PostgreSQL Persistence</span>
            <span class="ref-diag-status">${escapeHtml(diag.databaseConnectionStatus)}</span>
            <span style="font-size:12px;color:#64748b;">PostgreSQL 16 LTS / HikariCP Pool</span>
        </div>
        <div class="ref-diag-card">
            <span class="ref-diag-title">Spring Security Perimeter</span>
            <span class="ref-diag-status">${escapeHtml(diag.springSecurityStatus)}</span>
            <span style="font-size:12px;color:#64748b;">Stateless JWT / Method Security</span>
        </div>
        <div class="ref-diag-card">
            <span class="ref-diag-title">Redis Cache Tier</span>
            <span class="ref-diag-status">${escapeHtml(diag.redisCacheStatus)}</span>
            <span style="font-size:12px;color:#64748b;">Lettuce Pool / Cache Fallback OK</span>
        </div>
        <div class="ref-diag-card">
            <span class="ref-diag-title">Runtime Concurrency</span>
            <span class="ref-diag-status">${escapeHtml(diag.virtualThreadsStatus)}</span>
            <span style="font-size:12px;color:#64748b;">Project Loom Virtual Threads Active</span>
        </div>
        <div class="ref-diag-card">
            <span class="ref-diag-title">Multi-Tenant Context</span>
            <span class="ref-diag-status">${escapeHtml(diag.multiTenantContextStatus)}</span>
            <span style="font-size:12px;color:#64748b;">Strict Company Partitioning</span>
        </div>
        <div class="ref-diag-card">
            <span class="ref-diag-title">Modular Monolith Boundary</span>
            <span class="ref-diag-status">${escapeHtml(diag.modularMonolithIntegrity)}</span>
            <span style="font-size:12px;color:#64748b;">Zero Circular Package Dependencies</span>
        </div>
    `;
}

async function handleRunSweep() {
    const btn = document.getElementById('ref-btn-verify');
    const spinner = document.getElementById('ref-verify-spinner');
    const text = document.getElementById('ref-verify-btn-text');

    try {
        btn.disabled = true;
        spinner.classList.add('active');
        text.textContent = 'Verifying Architecture...';

        const result = await referralApi.verifyArchitectureReadiness();
        showAlert(`Readiness sweep complete: ${result.verifiedComponents}/${result.checkedComponents} components verified. Status: ${result.status}`, 'success');

        await loadAllData();
    } catch (err) {
        console.error('Sweep verification failed:', err);
        showAlert(err.message || 'Readiness sweep failed.', 'error');
    } finally {
        btn.disabled = false;
        spinner.classList.remove('active');
        text.textContent = 'Run Readiness Sweep';
    }
}

function setupTabs() {
    const tabBtns = document.querySelectorAll('.ref-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            document.querySelectorAll('.ref-tab-pane').forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');

            const tabName = btn.getAttribute('data-tab');
            const targetPane = document.getElementById(`pane-${tabName}`);
            if (targetPane) {
                targetPane.classList.add('active');
            }
        });
    });
}

function setupModals() {
    document.querySelectorAll('[data-close-modal]').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.ref-modal-backdrop').forEach(m => m.classList.remove('active'));
        });
    });

    document.querySelectorAll('.ref-modal-backdrop').forEach(backdrop => {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) {
                backdrop.classList.remove('active');
            }
        });
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            document.querySelectorAll('.ref-modal-backdrop').forEach(m => m.classList.remove('active'));
        }
    });

    document.getElementById('ref-btn-new-finding').addEventListener('click', () => {
        document.getElementById('form-create-finding').reset();
        document.getElementById('modal-create-finding').classList.add('active');
    });
}

function setupFilters() {
    // Inventory filters
    const invSearch = document.getElementById('inventory-search');
    const invCat = document.getElementById('inventory-category-filter');
    const invStatus = document.getElementById('inventory-status-filter');

    const filterInventory = () => {
        const query = invSearch.value.trim().toLowerCase();
        const cat = invCat.value;
        const status = invStatus.value;

        const filtered = cachedComponents.filter(c => {
            const matchesQuery = !query ||
                c.id.toLowerCase().includes(query) ||
                c.name.toLowerCase().includes(query) ||
                c.responsibility.toLowerCase().includes(query) ||
                c.existingComponentReference.toLowerCase().includes(query);
            const matchesCat = cat === 'ALL' || c.category === cat;
            const matchesStatus = status === 'ALL' || c.status === status;
            return matchesQuery && matchesCat && matchesStatus;
        });

        renderComponentsTable(filtered);
    };

    invSearch.addEventListener('input', filterInventory);
    invCat.addEventListener('change', filterInventory);
    invStatus.addEventListener('change', filterInventory);

    // Module filters
    const modSearch = document.getElementById('modules-search');
    const modPhase = document.getElementById('modules-phase-filter');
    const modStatus = document.getElementById('modules-status-filter');

    const filterModules = () => {
        const query = modSearch.value.trim().toLowerCase();
        const phase = modPhase.value;
        const status = modStatus.value;

        const filtered = cachedModules.filter(m => {
            const matchesQuery = !query ||
                m.moduleCode.toLowerCase().includes(query) ||
                m.moduleName.toLowerCase().includes(query) ||
                m.domain.toLowerCase().includes(query) ||
                m.description.toLowerCase().includes(query);
            const matchesPhase = phase === 'ALL' || String(m.phase) === phase;
            const matchesStatus = status === 'ALL' || m.readinessStatus === status;
            return matchesQuery && matchesPhase && matchesStatus;
        });

        renderModulesTable(filtered);
    };

    modSearch.addEventListener('input', filterModules);
    modPhase.addEventListener('change', filterModules);
    modStatus.addEventListener('change', filterModules);

    // Finding filters
    document.getElementById('findings-status-filter').addEventListener('change', loadFindings);
    document.getElementById('findings-severity-filter').addEventListener('change', loadFindings);
}

function setupForms() {
    const createForm = document.getElementById('form-create-finding');
    createForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                findingCode: document.getElementById('f-code').value.trim(),
                title: document.getElementById('f-title').value.trim(),
                category: document.getElementById('f-category').value,
                severity: document.getElementById('f-severity').value,
                affectedComponent: document.getElementById('f-component').value.trim(),
                description: document.getElementById('f-desc').value.trim(),
                supportingEvidence: document.getElementById('f-evidence').value.trim() || null,
                remediationPlan: document.getElementById('f-remediation').value.trim() || null,
                assignedOwner: document.getElementById('f-owner').value.trim() || null
            };

            await referralApi.createFinding(payload);
            showAlert('Architecture audit finding created successfully.', 'success');
            document.getElementById('modal-create-finding').classList.remove('active');
            createForm.reset();
            await loadFindings();
            await loadSummary();
        } catch (err) {
            alert(err.message);
        }
    });
}

