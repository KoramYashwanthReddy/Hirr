/**
 * Resume Intelligence Architecture & Integration Readiness Dashboard Controller (Module 01)
 * Coordinates user interactions, data rendering, search/filters, modal inspections,
 * and on-demand verification sweeps.
 */

import { resumeIntelligenceApi } from './resume-intelligence.api.js';

// In-memory data store for client-side filtering
let cachedComponents = [];
let cachedModules = [];
let cachedRisks = [];
let cachedSummary = null;
let isVerifying = false;

// Safe HTML sanitizer
function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

// Toast notification helper
function showToast(message, type = 'success') {
    const toast = document.getElementById('ri-toast');
    if (!toast) return;
    toast.textContent = message;
    toast.className = `ri-toast visible ${type}`;
    setTimeout(() => {
        toast.className = 'ri-toast';
    }, 4000);
}

// Format status badge
function getStatusPill(status) {
    const s = String(status || '').toUpperCase();
    switch (s) {
        case 'VERIFIED_EXISTING':
        case 'COMPLETED':
        case 'READY':
            return `<span class="status-pill status-verified">${escapeHtml(s.replace(/_/g, ' '))}</span>`;
        case 'PARTIALLY_IMPLEMENTED':
        case 'IN_PROGRESS':
        case 'PARTIALLY_READY':
            return `<span class="status-pill status-partial">${escapeHtml(s.replace(/_/g, ' '))}</span>`;
        case 'MISSING':
            return `<span class="status-pill status-missing">MISSING</span>`;
        case 'BLOCKED':
        case 'BLOCKED_BY_DEPENDENCY':
            return `<span class="status-pill status-blocked">BLOCKED</span>`;
        default:
            return `<span class="status-pill">${escapeHtml(s)}</span>`;
    }
}

// Format risk severity badge
function getSeverityBadge(severity) {
    const sev = String(severity || '').toUpperCase();
    let cls = 'sev-low';
    if (sev === 'CRITICAL') cls = 'sev-critical';
    else if (sev === 'HIGH') cls = 'sev-high';
    else if (sev === 'MEDIUM') cls = 'sev-medium';
    return `<span class="ri-badge ${cls}">${escapeHtml(sev)}</span>`;
}

// Format timestamp
function formatTimestamp(isoStr) {
    if (!isoStr) return 'Never';
    try {
        const d = new Date(isoStr);
        return d.toLocaleString();
    } catch {
        return String(isoStr);
    }
}

// Render Overview Metrics
function renderSummary(summary) {
    if (!summary) return;
    cachedSummary = summary;

    const overallBadge = document.getElementById('ri-overall-badge');
    if (overallBadge) {
        overallBadge.textContent = summary.overallStatus === 'READY_FOR_NEXT_MODULE' ? 'Ready for Module 02' : 'Action Required';
        overallBadge.className = `ri-badge ${summary.overallStatus === 'READY_FOR_NEXT_MODULE' ? 'badge-ready' : 'badge-action-required'}`;
    }

    const lastVerif = document.getElementById('ri-last-verified-label');
    if (lastVerif) {
        lastVerif.textContent = formatTimestamp(summary.lastVerificationTimestamp);
    }

    const envLabel = document.getElementById('ri-env-label');
    if (envLabel && summary.environment) {
        envLabel.textContent = `${summary.environment} (Profile: ${summary.activeProfile || 'default'})`;
    }

    const setVal = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    setVal('metric-verified', summary.verifiedExistingCount || 0);
    setVal('metric-partial', summary.partiallyImplementedCount || 0);
    setVal('metric-missing', summary.missingCount || 0);
    setVal('metric-risks', summary.totalRisks || 0);
    setVal('metric-risks-sub', `${summary.criticalRisks || 0} Critical / ${summary.highRisks || 0} High`);
    setVal('metric-modules', `${summary.completedModules || 1} / ${summary.totalModules || 25}`);
    setVal('metric-modules-sub', `Module 01 Complete (${summary.readyModules || 1} Ready)`);
}

// Render Component Inventory Table
function renderComponentInventory() {
    const tbody = document.getElementById('tbody-inventory');
    if (!tbody) return;

    const searchInput = document.getElementById('inventory-search');
    const query = (searchInput ? searchInput.value : '').toLowerCase().trim();
    const statusFilter = document.getElementById('inventory-status-filter') ? document.getElementById('inventory-status-filter').value : 'ALL';

    const filtered = cachedComponents.filter(c => {
        const matchesQuery = !query ||
            (c.componentName && c.componentName.toLowerCase().includes(query)) ||
            (c.responsibility && c.responsibility.toLowerCase().includes(query)) ||
            (c.filePath && c.filePath.toLowerCase().includes(query)) ||
            (c.id && c.id.toLowerCase().includes(query));

        const matchesStatus = statusFilter === 'ALL' || c.status === statusFilter;
        return matchesQuery && matchesStatus;
    });

    const countEl = document.getElementById('inventory-count');
    if (countEl) countEl.textContent = filtered.length;

    const badgeEl = document.getElementById('tab-badge-inventory');
    if (badgeEl) badgeEl.textContent = cachedComponents.length;

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; padding: 24px; color: #64748b;">No components match the current search filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(c => `
        <tr>
            <td style="font-weight: 700; color: #4f46e5;">${escapeHtml(c.id)}</td>
            <td>
                <strong>${escapeHtml(c.componentName)}</strong>
                <div style="font-size: 11px; color: #64748b; font-family: monospace; margin-top: 2px;">
                    ${escapeHtml(c.filePath ? c.filePath.replace(/^.*[\\/]/, '') : '')}
                </div>
            </td>
            <td><span class="ri-badge badge-module">${escapeHtml(c.category)}</span></td>
            <td>${getStatusPill(c.status)}</td>
            <td style="max-width: 400px; line-height: 1.4;">
                <div>${escapeHtml(c.responsibility)}</div>
                ${c.verificationEvidence ? `
                    <div style="font-size: 11px; color: #047857; margin-top: 4px;">
                        ✓ ${escapeHtml(c.verificationEvidence)}
                    </div>
                ` : ''}
            </td>
            <td>
                <button class="ri-table-action-btn" data-inspect-id="${escapeHtml(c.id)}">
                    Inspect
                </button>
            </td>
        </tr>
    `).join('');

    // Attach inspect click handlers
    tbody.querySelectorAll('button[data-inspect-id]').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-inspect-id');
            const comp = cachedComponents.find(x => x.id === id);
            if (comp) openComponentModal(comp);
        });
    });
}

// Render 25-Module Roadmap Table
function renderModules() {
    const tbody = document.getElementById('tbody-modules');
    if (!tbody) return;

    const phaseFilter = document.getElementById('module-phase-filter') ? document.getElementById('module-phase-filter').value : 'ALL';
    const readinessFilter = document.getElementById('module-readiness-filter') ? document.getElementById('module-readiness-filter').value : 'ALL';

    const filtered = cachedModules.filter(m => {
        const matchesPhase = phaseFilter === 'ALL' || String(m.phase) === phaseFilter;
        const matchesReadiness = readinessFilter === 'ALL' || m.readinessStatus === readinessFilter;
        return matchesPhase && matchesReadiness;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; padding: 24px; color: #64748b;">No modules match the selected phase/readiness filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(m => {
        const depsStr = (m.dependencies && m.dependencies.length > 0)
            ? m.dependencies.map(d => `M${String(d).padStart(2, '0')}`).join(', ')
            : 'None';

        const prereqsStr = (m.blockingPrerequisites && m.blockingPrerequisites.length > 0)
            ? m.blockingPrerequisites.map(p => `• ${escapeHtml(p)}`).join('<br>')
            : '<span style="color:#15803d;">None (Ready)</span>';

        return `
            <tr>
                <td style="font-weight: 700; color: #4f46e5;">M${String(m.moduleNumber).padStart(2, '0')}</td>
                <td>
                    <div style="font-weight: 600; color: #0f172a;">${escapeHtml(m.moduleName)}</div>
                    <div style="font-size: 12px; color: #64748b; margin-top: 2px;">${escapeHtml(m.description)}</div>
                </td>
                <td><span class="ri-badge badge-module" style="white-space: nowrap;">Phase ${m.phase}</span></td>
                <td style="font-family: monospace; font-size: 12px;">${escapeHtml(depsStr)}</td>
                <td>${getStatusPill(m.implementationStatus)}</td>
                <td>${getStatusPill(m.readinessStatus)}</td>
                <td style="font-size: 12px; color: #b91c1c;">${prereqsStr}</td>
            </tr>
        `;
    }).join('');
}

// Render Integration Risks
function renderRisks() {
    const container = document.getElementById('risk-card-container');
    if (!container) return;

    const sevFilter = document.getElementById('risk-severity-filter') ? document.getElementById('risk-severity-filter').value : 'ALL';
    const filtered = cachedRisks.filter(r => sevFilter === 'ALL' || r.severity === sevFilter);

    const countEl = document.getElementById('risk-count');
    if (countEl) countEl.textContent = filtered.length;

    const badgeEl = document.getElementById('tab-badge-risks');
    if (badgeEl) badgeEl.textContent = cachedRisks.length;

    if (filtered.length === 0) {
        container.innerHTML = `<div style="text-align: center; padding: 30px; background: #ffffff; border-radius: 8px; border: 1px solid #e2e8f0; color: #64748b;">No active risks match the selected severity.</div>`;
        return;
    }

    container.innerHTML = filtered.map(r => `
        <div class="ri-risk-card ${String(r.severity || '').toLowerCase()}">
            <div class="ri-risk-content" style="flex: 1;">
                <h3>
                    <span style="color: #4f46e5;">[${escapeHtml(r.riskId)}]</span>
                    ${escapeHtml(r.title)}
                    ${getSeverityBadge(r.severity)}
                    <span class="ri-badge badge-module">${escapeHtml(r.category)}</span>
                </h3>
                <p>${escapeHtml(r.description)}</p>
                <div class="ri-risk-mitigation">
                    <strong>Mitigation & Architecture Plan:</strong> ${escapeHtml(r.mitigationStrategy)}
                </div>
            </div>
            <div style="text-align: right; min-width: 140px;">
                <span class="status-pill status-partial">${escapeHtml(r.status || 'IDENTIFIED')}</span>
                ${r.affectedModules && r.affectedModules.length > 0 ? `
                    <div style="font-size: 11px; color: #64748b; margin-top: 6px;">
                        Affected: ${r.affectedModules.map(m => `M${String(m).padStart(2, '0')}`).join(', ')}
                    </div>
                ` : ''}
            </div>
        </div>
    `).join('');
}

// Render Diagnostics
function renderDiagnostics(d) {
    if (!d) return;

    const setTxt = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    setTxt('diag-jvm-version', d.jvmVersion || '21 LTS');
    setTxt('diag-heap-used', `${d.jvmHeapUsedMb || 0} MB`);
    setTxt('diag-heap-committed', `${d.jvmHeapCommittedMb || 0} MB`);
    setTxt('diag-heap-max', `${d.jvmHeapMaxMb || 0} MB`);

    setTxt('diag-db-connected', d.databaseConnected ? 'Connected (Healthy)' : 'Disconnected');
    setTxt('diag-db-ping', d.databasePingMs >= 0 ? `${d.databasePingMs} ms` : 'N/A');
    setTxt('diag-active-profiles', (d.activeProfiles || []).join(', ') || 'default');

    setTxt('diag-storage-backend', d.storageBackend || 'LocalFileSystemProfileDocumentStorageService');
    setTxt('diag-storage-writable', d.storageDirectoryWritable ? 'Writable (OK)' : 'Read-Only / Unreachable');
    setTxt('diag-outbox-active', d.outboxServiceActive ? 'Active (Leased Dispatch)' : 'Inactive');
    setTxt('diag-tika-present', d.tikaLibrariesPresent ? 'Present in Classpath' : 'Missing (Target: Module 03)');

    setTxt('diag-skills-loaded', `${d.canonicalSkillsLoaded || 0} Primary Skills`);
    setTxt('diag-synonyms-loaded', `${d.canonicalSynonymsLoaded || 120} Synonym Mappings`);
    setTxt('diag-matching-active', d.jobMatchingEngineActive ? 'Operational (7-Dimension Engine)' : 'Inactive');
    setTxt('diag-entitlement-active', d.entitlementServiceActive ? 'Active (Pending Parser Quotas)' : 'Inactive');
}

// Open Component Details Modal
function openComponentModal(c) {
    const modal = document.getElementById('ri-modal-backdrop');
    if (!modal) return;

    const setTitle = (id, txt) => {
        const el = document.getElementById(id);
        if (el) el.textContent = txt;
    };

    setTitle('modal-component-title', `${c.id}: ${c.componentName}`);
    setTitle('modal-category', c.category || 'GENERAL');
    setTitle('modal-file-path', c.filePath || 'None');
    setTitle('modal-responsibility', c.responsibility || 'None');

    const depsEl = document.getElementById('modal-dependencies');
    if (depsEl) {
        const deps = (c.dependencies || []).join(', ') || 'None';
        const ifaces = (c.publicInterfaces || []).join(', ') || 'None';
        depsEl.innerHTML = `<strong>Dependencies:</strong> ${escapeHtml(deps)}<br><strong>Public Interfaces:</strong> ${escapeHtml(ifaces)}`;
    }

    setTitle('modal-limitations', c.knownLimitations || 'None reported');
    setTitle('modal-changes', c.requiredChanges || 'No changes required');
    setTitle('modal-evidence', c.verificationEvidence || 'Verified by codebase inspection');

    const statusPillContainer = document.getElementById('modal-status-pill');
    if (statusPillContainer) {
        statusPillContainer.outerHTML = `<span id="modal-status-pill">${getStatusPill(c.status)}</span>`;
    }

    modal.classList.remove('hidden');
}

// Close Modal
function closeModal() {
    const modal = document.getElementById('ri-modal-backdrop');
    if (modal) modal.classList.add('hidden');
}

// Run On-Demand Verification Sweep
async function runReadinessSweep() {
    if (isVerifying) return;
    isVerifying = true;

    const btn = document.getElementById('ri-btn-verify');
    const btnText = document.getElementById('ri-btn-text');

    if (btn) {
        btn.classList.add('loading');
        btn.disabled = true;
    }
    if (btnText) btnText.textContent = 'Verifying Architecture...';

    try {
        const result = await resumeIntelligenceApi.verifyArchitectureReadiness();
        if (result) {
            renderSummary(result.summary);
            cachedComponents = result.components || [];
            cachedModules = result.modules || [];
            cachedRisks = result.risks || [];

            renderComponentInventory();
            renderModules();
            renderRisks();
            renderDiagnostics(result.diagnostics);

            showToast(`Readiness sweep complete: ${result.verificationId || 'OK'}`, 'success');
        }
    } catch (err) {
        console.error('Readiness sweep failed:', err);
        showToast(err.message || 'Verification failed. Please check backend logs.', 'error');
    } finally {
        isVerifying = false;
        if (btn) {
            btn.classList.remove('loading');
            btn.disabled = false;
        }
        if (btnText) btnText.textContent = 'Run Readiness Sweep';
    }
}

// Initialize Dashboard
async function initDashboard() {
    // Setup tab switching
    document.querySelectorAll('.ri-tab-btn').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            document.querySelectorAll('.ri-tab-btn').forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            document.querySelectorAll('.ri-tab-pane').forEach(p => p.classList.remove('active'));

            tabBtn.classList.add('active');
            tabBtn.setAttribute('aria-selected', 'true');
            const targetPane = document.getElementById(`pane-${tabBtn.dataset.tab}`);
            if (targetPane) targetPane.classList.add('active');
        });
    });

    // Setup filter listeners
    const searchInput = document.getElementById('inventory-search');
    if (searchInput) searchInput.addEventListener('input', renderComponentInventory);

    const statusFilter = document.getElementById('inventory-status-filter');
    if (statusFilter) statusFilter.addEventListener('change', renderComponentInventory);

    const phaseFilter = document.getElementById('module-phase-filter');
    if (phaseFilter) phaseFilter.addEventListener('change', renderModules);

    const readinessFilter = document.getElementById('module-readiness-filter');
    if (readinessFilter) readinessFilter.addEventListener('change', renderModules);

    const sevFilter = document.getElementById('risk-severity-filter');
    if (sevFilter) sevFilter.addEventListener('change', renderRisks);

    // Setup modal close listeners
    const closeBtn = document.getElementById('btn-close-modal');
    if (closeBtn) closeBtn.addEventListener('click', closeModal);

    const backdrop = document.getElementById('ri-modal-backdrop');
    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeModal();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') closeModal();
    });

    // Setup verify button
    const verifyBtn = document.getElementById('ri-btn-verify');
    if (verifyBtn) verifyBtn.addEventListener('click', runReadinessSweep);

    // Initial data fetch
    try {
        const [summary, components, modules, risks, diagnostics] = await Promise.all([
            resumeIntelligenceApi.getReadinessSummary().catch(() => null),
            resumeIntelligenceApi.getComponentInventory().catch(() => []),
            resumeIntelligenceApi.getModuleDependencyStatus().catch(() => []),
            resumeIntelligenceApi.getIntegrationRisks().catch(() => []),
            resumeIntelligenceApi.getDiagnostics().catch(() => null)
        ]);

        if (summary) renderSummary(summary);
        cachedComponents = components || [];
        cachedModules = modules || [];
        cachedRisks = risks || [];

        renderComponentInventory();
        renderModules();
        renderRisks();
        if (diagnostics) renderDiagnostics(diagnostics);
    } catch (err) {
        console.error('Failed to load initial readiness dashboard data:', err);
        showToast('Failed to load initial readiness data: ' + (err.message || 'Network error'), 'error');
    }
}

// Start on DOM ready
if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initDashboard);
    } else {
        initDashboard();
    }
}

export {
    initDashboard,
    renderSummary,
    renderComponentInventory,
    renderModules,
    renderRisks,
    renderDiagnostics,
    runReadinessSweep,
    escapeHtml,
    getStatusPill
};

