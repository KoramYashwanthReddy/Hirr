import { IntegrationApi } from './api.js';

let state = {
    overview: null,
    findings: [],
    matrix: [],
    roadmap: [],
    filters: {
        search: '',
        severity: '',
        category: ''
    }
};

// Initialize Application
document.addEventListener('DOMContentLoaded', async () => {
    setupTabs();
    setupFilters();
    setupAuditButton();
    await loadInitialData();
});

async function loadInitialData() {
    try {
        const overview = await IntegrationApi.getOverview();
        state.overview = overview;
        state.findings = overview.findings || [];

        renderOverview(overview);
        renderComponents(overview.components || []);
        renderFindings(state.findings);

        // Load Matrix & Roadmap in background
        loadMatrix();
        loadRoadmap();

    } catch (err) {
        console.error('Failed to load integration readiness data:', err);
        showToast('Error loading architecture readiness: ' + err.message, 'error');
    }
}

async function loadMatrix() {
    try {
        const matrix = await IntegrationApi.getMatrix();
        state.matrix = matrix || [];
        renderMatrix(state.matrix);
    } catch (err) {
        console.warn('Could not load capability matrix:', err);
    }
}

async function loadRoadmap() {
    try {
        const roadmap = await IntegrationApi.getRoadmap();
        state.roadmap = roadmap || [];
        renderRoadmap(state.roadmap);
    } catch (err) {
        console.warn('Could not load roadmap:', err);
    }
}

function renderOverview(overview) {
    if (!overview) return;

    // Header Metadata
    const roleBadge = document.getElementById('irUserRoleBadge');
    if (roleBadge) {
        roleBadge.textContent = overview.userRole || 'USER';
    }

    const companyBadge = document.getElementById('irUserCompanyBadge');
    if (companyBadge && overview.companyName) {
        companyBadge.textContent = overview.companyName;
        companyBadge.style.display = 'inline-flex';
    }

    // Configure Back Link
    const backBtn = document.getElementById('irBackBtn');
    const navDash = document.getElementById('irNavDashboardLink');
    const targetDash = resolveDashboardUrl(overview.userRole);
    if (backBtn) backBtn.href = targetDash;
    if (navDash) navDash.href = targetDash;

    // KPI Cards
    const kpiScore = document.getElementById('kpiReadinessScore');
    if (kpiScore) {
        kpiScore.textContent = `${overview.overallReadinessScore || 78}%`;
    }

    const kpiModule01 = document.getElementById('kpiModule01Status');
    if (kpiModule01) {
        kpiModule01.textContent = overview.module01Status || 'VERIFIED';
    }

    const kpiCompCount = document.getElementById('kpiComponentCount');
    if (kpiCompCount) {
        kpiCompCount.textContent = `${(overview.components || []).length} Verified`;
    }

    const badgeComp = document.getElementById('badgeCompCount');
    if (badgeComp) {
        badgeComp.textContent = (overview.components || []).length;
    }

    const badgeFindings = document.getElementById('badgeFindingsCount');
    if (badgeFindings) {
        badgeFindings.textContent = (overview.findings || []).length;
    }

    // Last Run Timestamp
    const lastRunMeta = document.getElementById('auditLastRunMeta');
    if (lastRunMeta && overview.auditTimestamp) {
        const d = new Date(overview.auditTimestamp);
        lastRunMeta.textContent = `Audited: ${d.toLocaleDateString()} ${d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`;
    }

    // Audit Button Visibility / State
    const btnAudit = document.getElementById('btnRunAudit');
    if (btnAudit) {
        btnAudit.disabled = !overview.canTriggerAudit;
        if (!overview.canTriggerAudit) {
            btnAudit.title = 'Audit execution is restricted to administrators and company leaders.';
            btnAudit.style.opacity = '0.5';
            btnAudit.style.cursor = 'not-allowed';
        }
    }
}

function renderComponents(components) {
    const mount = document.getElementById('compGridMount');
    if (!mount) return;

    if (!components.length) {
        mount.innerHTML = `<div style="grid-column: 1/-1; padding: 40px; text-align: center; color: var(--ir-text-muted);">
            No components currently visible for your role.
        </div>`;
        return;
    }

    mount.innerHTML = components.map(c => `
        <article class="ir-comp-card">
            <div>
                <div class="ir-comp-header">
                    <span class="ir-badge ${c.status === 'VERIFIED' ? 'ir-badge-verified' : 'ir-badge-partially'}">
                        ${c.status}
                    </span>
                    <span class="ir-badge ir-badge-scope">${c.scope}</span>
                </div>
                <h3 class="ir-comp-title">${escapeHtml(c.componentName)}</h3>
                <div class="ir-comp-cat">${escapeHtml(c.category)} &bull; ${escapeHtml(c.versionOrType || 'Core')}</div>
                <p class="ir-comp-desc">${escapeHtml(c.description)}</p>
            </div>
            <div class="ir-comp-footer">
                <span style="display:flex; align-items:center; gap:6px;">
                    <span style="width:8px; height:8px; border-radius:50%; background:${c.healthStatus === 'HEALTHY' ? '#10B981' : '#F59E0B'};"></span>
                    <strong>${escapeHtml(c.healthStatus)}</strong>
                </span>
                <span style="color:var(--ir-text-muted); font-size:0.75rem;">${c.componentId}</span>
            </div>
        </article>
    `).join('');
}

function renderFindings(findings) {
    const mount = document.getElementById('findingsMount');
    if (!mount) return;

    const filtered = filterFindingsList(findings);

    if (!filtered.length) {
        mount.innerHTML = `<div style="padding: 40px; text-align: center; background: white; border-radius: 8px; border: 1px solid var(--ir-border); color: var(--ir-text-muted);">
            No architectural findings match the current filter criteria.
        </div>`;
        return;
    }

    mount.innerHTML = filtered.map(f => `
        <article class="ir-finding-card">
            <div class="ir-finding-header">
                <div class="ir-finding-title-group">
                    <span class="ir-finding-id">${f.findingId}</span>
                    <h3 class="ir-finding-title">${escapeHtml(f.title)}</h3>
                </div>
                <div style="display:flex; gap:8px;">
                    <span class="ir-badge ${getSeverityBadgeClass(f.severity)}">${f.severity}</span>
                    <span class="ir-badge ${f.status === 'VERIFIED' ? 'ir-badge-verified' : 'ir-badge-partially'}">${f.status}</span>
                </div>
            </div>
            <p class="ir-finding-desc">${escapeHtml(f.description)}</p>
            <div class="ir-finding-details-grid">
                <div class="ir-detail-item">
                    <strong>Affected Component</strong>
                    <span>${escapeHtml(f.affectedComponent)}</span>
                </div>
                <div class="ir-detail-item">
                    <strong>Evidence</strong>
                    <span>${escapeHtml(f.evidence)}</span>
                </div>
                <div class="ir-detail-item" style="grid-column: 1/-1;">
                    <strong>Risk Classification</strong>
                    <span>${escapeHtml(f.risk)}</span>
                </div>
            </div>
            <div class="ir-finding-remediation">
                <strong>Recommended Remediation:</strong> ${escapeHtml(f.recommendedRemediation)} (Target: Roadmap Module ${f.associatedRoadmapModule || 1})
            </div>
        </article>
    `).join('');
}

function renderMatrix(matrix) {
    const tbody = document.getElementById('matrixTableBody');
    if (!tbody) return;

    if (!matrix.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:30px;">No capability entries available.</td></tr>`;
        return;
    }

    tbody.innerHTML = matrix.map(m => `
        <tr>
            <td><strong>${m.role}</strong></td>
            <td><span class="ir-badge ir-badge-scope">${m.scope}</span></td>
            <td><code>${m.capability}</code></td>
            <td>
                <span class="ir-badge ${m.permitted ? 'ir-badge-verified' : 'ir-badge-critical'}">
                    ${m.permitted ? 'PERMITTED' : 'DENIED'}
                </span>
            </td>
            <td>${m.requiresCompanyMembership ? 'Required' : 'None'}</td>
            <td>${m.requiresAuditLogging ? 'Audited' : 'Optional'}</td>
            <td>Module ${m.inScopeModule || 1}</td>
            <td style="font-size:0.8rem; color:var(--ir-text-secondary);">${escapeHtml(m.rationale || '')}</td>
        </tr>
    `).join('');
}

function renderRoadmap(roadmap) {
    const mount = document.getElementById('roadmapGridMount');
    if (!mount) return;

    if (!roadmap.length) {
        mount.innerHTML = `<div style="grid-column: 1/-1; padding: 40px; text-align: center;">No roadmap modules loaded.</div>`;
        return;
    }

    mount.innerHTML = roadmap.map(m => `
        <article class="ir-roadmap-card ${m.status === 'VERIFIED' ? 'verified' : ''}">
            <div>
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <span class="ir-roadmap-num">Module ${String(m.moduleNumber).padStart(2, '0')}</span>
                    <span class="ir-badge ${m.status === 'VERIFIED' ? 'ir-badge-verified' : 'ir-badge-scope'}">${m.status}</span>
                </div>
                <h3 class="ir-roadmap-title">${escapeHtml(m.title)}</h3>
                <div style="font-size:0.75rem; color:#64748B; margin-bottom:8px;">${escapeHtml(m.phaseName)} &bull; Scope: ${m.primaryScope}</div>
                <p style="font-size:0.85rem; color:var(--ir-text-secondary); line-height:1.4;">${escapeHtml(m.summary)}</p>
                <div class="ir-roadmap-contract">
                    <strong>Contract:</strong> ${escapeHtml(m.architecturalContract)}
                </div>
            </div>
            <div style="margin-top:14px; font-size:0.75rem; color:var(--ir-text-muted); display:flex; justify-content:space-between;">
                <span>Dependencies: ${m.dependencies && m.dependencies.length ? m.dependencies.join(', ') : 'None (Base)'}</span>
                <span>Roles: ${m.targetRoles ? m.targetRoles.slice(0, 2).join(', ') : 'All'}</span>
            </div>
        </article>
    `).join('');
}

function setupTabs() {
    const tabBtns = document.querySelectorAll('.ir-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetId = btn.getAttribute('data-tab');
            tabBtns.forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            document.querySelectorAll('.ir-tab-panel').forEach(panel => {
                panel.classList.remove('active');
            });

            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');
            const targetPanel = document.getElementById(targetId);
            if (targetPanel) targetPanel.classList.add('active');
        });
    });
}

function setupFilters() {
    const searchInput = document.getElementById('findingSearchInput');
    const filterSev = document.getElementById('filterSeverity');
    const filterCat = document.getElementById('filterCategory');

    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            state.filters.search = e.target.value.toLowerCase().trim();
            renderFindings(state.findings);
        });
    }

    if (filterSev) {
        filterSev.addEventListener('change', (e) => {
            state.filters.severity = e.target.value;
            renderFindings(state.findings);
        });
    }

    if (filterCat) {
        filterCat.addEventListener('change', (e) => {
            state.filters.category = e.target.value;
            renderFindings(state.findings);
        });
    }
}

function filterFindingsList(findings) {
    return findings.filter(f => {
        if (state.filters.severity && f.severity !== state.filters.severity) {
            return false;
        }
        if (state.filters.category && f.category !== state.filters.category) {
            return false;
        }
        if (state.filters.search) {
            const q = state.filters.search;
            const text = `${f.findingId} ${f.title} ${f.description} ${f.affectedComponent} ${f.risk}`.toLowerCase();
            if (!text.includes(q)) return false;
        }
        return true;
    });
}

function setupAuditButton() {
    const btn = document.getElementById('btnRunAudit');
    const btnText = document.getElementById('btnRunAuditText');
    if (!btn) return;

    btn.addEventListener('click', async () => {
        if (btn.disabled) return;
        btn.disabled = true;
        if (btnText) btnText.textContent = 'Running Architecture Audit...';

        try {
            const result = await IntegrationApi.executeAudit(state.overview?.companyId);
            showToast(`Audit completed successfully in ${result.executionDurationMs}ms (Score: ${result.readinessScore}%)`, 'success');
            // Refresh data
            await loadInitialData();
        } catch (err) {
            console.error('Audit execution failed:', err);
            showToast(err.message || 'Audit execution failed', 'error');
        } finally {
            btn.disabled = false;
            if (btnText) btnText.textContent = 'Run Architecture Audit';
        }
    });
}

function resolveDashboardUrl(role) {
    if (!role) return '/';
    const r = role.toUpperCase();
    if (r === 'SUPER_ADMIN' || r === 'SUPERADMIN') return '/app/superadmin/dashboard/';
    if (r === 'ADMIN') return '/app/admin/dashboard/';
    if (r === 'COMPANY_OWNER' || r === 'COMPANY_ADMIN') return '/app/company-admin/';
    if (r === 'RECRUITER') return '/app/recruiter/';
    if (r === 'HIRING_MANAGER') return '/app/hiring-manager/';
    if (r === 'INTERVIEWER') return '/app/interviewer/';
    return '/app/user/dashboard/';
}

function getSeverityBadgeClass(sev) {
    switch (sev) {
        case 'CRITICAL': return 'ir-badge-critical';
        case 'HIGH': return 'ir-badge-critical';
        case 'MEDIUM': return 'ir-badge-partially';
        case 'LOW': return 'ir-badge-verified';
        default: return 'ir-badge-info';
    }
}

function showToast(message, type = 'info') {
    const toast = document.getElementById('irToast');
    const msgEl = document.getElementById('irToastMsg');
    if (!toast || !msgEl) return;

    msgEl.textContent = message;
    toast.style.background = type === 'error' ? '#DC2626' : (type === 'success' ? '#059669' : '#0F172A');
    toast.classList.add('show');

    setTimeout(() => {
        toast.classList.remove('show');
    }, 4500);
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
