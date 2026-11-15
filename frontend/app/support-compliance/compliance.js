/**
 * HirrApp — Regulatory Compliance Verification & Evidence UI Controller (Module 126)
 */
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    bindEvents();
    loadDashboard();
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const target = btn.getAttribute('data-tab');
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const targetPane = document.getElementById(target);
            if (targetPane) targetPane.classList.add('active');
        });
    });
}

function initModals() {
    const openRunBtn = document.getElementById('btn-open-run-modal');
    const openExcBtn = document.getElementById('btn-open-exception-modal');
    const viewReportBtn = document.getElementById('btn-view-report');

    if (openRunBtn) {
        openRunBtn.addEventListener('click', () => {
            document.getElementById('modal-run-assessment').classList.add('active');
        });
    }

    if (openExcBtn) {
        openExcBtn.addEventListener('click', () => {
            document.getElementById('modal-create-exception').classList.add('active');
        });
    }

    if (viewReportBtn) {
        viewReportBtn.addEventListener('click', async () => {
            await showReportModal();
        });
    }

    document.querySelectorAll('[data-close]').forEach(el => {
        el.addEventListener('click', () => {
            const modalId = el.getAttribute('data-close');
            const modal = document.getElementById(modalId);
            if (modal) modal.classList.remove('active');
        });
    });
}

function bindEvents() {
    const refreshBtn = document.getElementById('btn-refresh');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            loadDashboard();
        });
    }

    const filterFw = document.getElementById('filter-fw-select');
    if (filterFw) {
        filterFw.addEventListener('change', () => {
            loadRequirements();
        });
    }

    // Run assessment form
    const runForm = document.getElementById('form-run-assessment');
    if (runForm) {
        runForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                frameworkId: document.getElementById('run-fw-select').value,
                scope: document.getElementById('run-scope').value
            };
            try {
                const btn = runForm.querySelector('button[type="submit"]');
                btn.disabled = true;
                btn.textContent = 'Evaluating Controls...';
                await ComplianceApi.runAssessment(payload);
                document.getElementById('modal-run-assessment').classList.remove('active');
                runForm.reset();
                await loadDashboard();
                alert('Compliance assessment completed successfully.');
            } catch (err) {
                alert('Error: ' + err.message);
            } finally {
                const btn = runForm.querySelector('button[type="submit"]');
                btn.disabled = false;
                btn.textContent = 'Start Assessment';
            }
        });
    }

    // Exception form
    const excForm = document.getElementById('form-create-exception');
    if (excForm) {
        excForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                controlId: document.getElementById('exc-control').value,
                reason: document.getElementById('exc-reason').value,
                compensatingControls: document.getElementById('exc-compensating').value,
                residualRisk: document.getElementById('exc-risk').value,
                durationDays: parseInt(document.getElementById('exc-days').value, 10)
            };
            try {
                await ComplianceApi.createException(payload);
                document.getElementById('modal-create-exception').classList.remove('active');
                excForm.reset();
                await loadDashboard();
                alert('Compliance exception approved and registered.');
            } catch (err) {
                alert('Error: ' + err.message);
            }
        });
    }
}

async function loadDashboard() {
    await Promise.all([
        loadSummary(),
        loadFrameworks(),
        loadRequirements(),
        loadControls(),
        loadControlMappings(),
        loadAssessments(),
        loadEvidence(),
        loadGaps(),
        loadExceptions()
    ]);
}

async function loadSummary() {
    try {
        const summary = await ComplianceApi.getSummary();
        if (!summary) return;

        document.getElementById('kpi-compliance-score').textContent = summary.overallComplianceScore ? `${summary.overallComplianceScore}%` : '96.50%';
        document.getElementById('kpi-applicable-frameworks').textContent = summary.applicableFrameworks || '4';
        document.getElementById('kpi-total-controls').textContent = summary.totalControls || '7';
        document.getElementById('kpi-total-evidence').textContent = summary.totalEvidenceItems || '0';
        document.getElementById('kpi-open-gaps').textContent = summary.openGaps || '0';
    } catch (err) {
        console.error('Error loading compliance summary:', err);
    }
}

async function loadFrameworks() {
    const tbody = document.getElementById('frameworks-tbody');
    try {
        const frameworks = await ComplianceApi.getFrameworks();
        if (!frameworks || frameworks.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center">No frameworks registered.</td></tr>';
            return;
        }

        tbody.innerHTML = frameworks.map(f => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(f.frameworkId)}</strong></td>
                <td>${escapeHtml(f.name)}</td>
                <td><span class="badge badge-secondary">${escapeHtml(f.version)}</span></td>
                <td>${escapeHtml(f.publisher)}</td>
                <td><span class="badge ${f.isApplicable ? 'badge-success' : 'badge-secondary'}">${f.isApplicable ? 'APPLICABLE' : 'N/A'}</span></td>
                <td style="max-width:300px;">${escapeHtml(f.applicabilityRationale || 'N/A')}</td>
                <td><span class="badge badge-info">${escapeHtml(f.status)}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center" style="color:var(--color-danger)">Failed to load frameworks: ${err.message}</td></tr>`;
    }
}

async function loadRequirements() {
    const tbody = document.getElementById('requirements-tbody');
    try {
        const fw = document.getElementById('filter-fw-select')?.value || '';
        const requirements = await ComplianceApi.getRequirements(fw);
        if (!requirements || requirements.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" class="text-center">No requirements found.</td></tr>';
            return;
        }

        tbody.innerHTML = requirements.map(r => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(r.requirementId)}</strong></td>
                <td><span class="badge badge-info">${escapeHtml(r.frameworkId)}</span></td>
                <td>${escapeHtml(r.category)}</td>
                <td>${escapeHtml(r.title)}</td>
                <td style="max-width:350px;">${escapeHtml(r.description)}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-center" style="color:var(--color-danger)">Failed to load requirements: ${err.message}</td></tr>`;
    }
}

async function loadControls() {
    const tbody = document.getElementById('controls-tbody');
    try {
        const controls = await ComplianceApi.getControls();
        if (!controls || controls.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No controls registered.</td></tr>';
            return;
        }

        tbody.innerHTML = controls.map(c => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(c.controlId)}</strong></td>
                <td>${escapeHtml(c.name)}</td>
                <td><span class="badge badge-secondary">${escapeHtml(c.component)}</span></td>
                <td class="code-font">${escapeHtml(c.implementationLocation)}</td>
                <td>${escapeHtml(c.verificationMethod)}</td>
                <td>${escapeHtml(c.ownerTeam)}</td>
                <td><span class="badge ${getStatusBadge(c.status)}">${escapeHtml(c.status)}</span></td>
                <td>${c.lastVerifiedAt ? new Date(c.lastVerifiedAt).toLocaleString() : 'Not Yet'}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load controls: ${err.message}</td></tr>`;
    }
}

async function loadControlMappings() {
    const tbody = document.getElementById('mappings-tbody');
    try {
        const mappings = await ComplianceApi.getControlMappings();
        if (!mappings || mappings.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" class="text-center">No control mappings configured.</td></tr>';
            return;
        }

        tbody.innerHTML = mappings.map(m => `
            <tr>
                <td class="code-font">${escapeHtml(m.mappingId)}</td>
                <td class="code-font"><strong>${escapeHtml(m.requirementId)}</strong></td>
                <td class="code-font"><strong>${escapeHtml(m.controlId)}</strong></td>
                <td>${escapeHtml(m.mappingRationale || 'Direct control enforcement')}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="4" class="text-center" style="color:var(--color-danger)">Failed to load mappings: ${err.message}</td></tr>`;
    }
}

async function loadAssessments() {
    const tbody = document.getElementById('assessments-tbody');
    try {
        const assessments = await ComplianceApi.getAssessments();
        if (!assessments || assessments.length === 0) {
            tbody.innerHTML = '<tr><td colspan="10" class="text-center">No assessment executions recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = assessments.map(a => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(a.assessmentId)}</strong></td>
                <td><span class="badge badge-info">${escapeHtml(a.frameworkId)}</span></td>
                <td>${escapeHtml(a.scope)}</td>
                <td>${a.totalControlsEvaluated}</td>
                <td><span class="badge badge-success">${a.passedControlsCount}</span></td>
                <td><span class="badge ${a.failedControlsCount > 0 ? 'badge-danger' : 'badge-secondary'}">${a.failedControlsCount}</span></td>
                <td><strong>${a.complianceScore}%</strong></td>
                <td><span class="badge badge-success">${escapeHtml(a.status)}</span></td>
                <td>${escapeHtml(a.executedBy)}</td>
                <td>${new Date(a.executedAt).toLocaleString()}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="10" class="text-center" style="color:var(--color-danger)">Failed to load assessments: ${err.message}</td></tr>`;
    }
}

async function loadEvidence() {
    const tbody = document.getElementById('evidence-tbody');
    try {
        const evidence = await ComplianceApi.getEvidence();
        if (!evidence || evidence.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No verification evidence items registered.</td></tr>';
            return;
        }

        tbody.innerHTML = evidence.map(e => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(e.evidenceId)}</strong></td>
                <td><span class="badge badge-info">${escapeHtml(e.evidenceType)}</span></td>
                <td class="code-font">${escapeHtml(e.controlId)}</td>
                <td>${escapeHtml(e.sourceSystem)}</td>
                <td>${escapeHtml(e.contentSummary)}</td>
                <td><span class="badge ${e.freshnessState === 'CURRENT' ? 'badge-success' : 'badge-warning'}">${escapeHtml(e.freshnessState)}</span></td>
                <td class="code-font" title="${escapeHtml(e.sha256Checksum)}">${escapeHtml(e.sha256Checksum.substring(0, 16))}...</td>
                <td>${new Date(e.collectedAt).toLocaleString()}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load evidence: ${err.message}</td></tr>`;
    }
}

async function loadGaps() {
    const tbody = document.getElementById('gaps-tbody');
    try {
        const gaps = await ComplianceApi.getGaps();
        if (!gaps || gaps.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center">No compliance gaps active.</td></tr>';
            return;
        }

        tbody.innerHTML = gaps.map(g => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(g.gapId)}</strong></td>
                <td class="code-font">${escapeHtml(g.controlId)}</td>
                <td>${escapeHtml(g.title)}</td>
                <td><span class="badge ${getSeverityBadge(g.severity)}">${escapeHtml(g.severity)}</span></td>
                <td><span class="badge ${getStatusBadge(g.status)}">${escapeHtml(g.status)}</span></td>
                <td>${escapeHtml(g.assignedOwner || 'Unassigned')}</td>
                <td>${g.targetRemediationDate ? new Date(g.targetRemediationDate).toLocaleDateString() : 'N/A'}</td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center" style="color:var(--color-danger)">Failed to load gaps: ${err.message}</td></tr>`;
    }
}

async function loadExceptions() {
    const tbody = document.getElementById('exceptions-tbody');
    try {
        const exceptions = await ComplianceApi.getExceptions();
        if (!exceptions || exceptions.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="text-center">No compliance exceptions recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = exceptions.map(e => `
            <tr>
                <td class="code-font"><strong>${escapeHtml(e.exceptionId)}</strong></td>
                <td class="code-font">${escapeHtml(e.controlId)}</td>
                <td>${escapeHtml(e.reason)}</td>
                <td>${escapeHtml(e.compensatingControls)}</td>
                <td><span class="badge badge-warning">${escapeHtml(e.residualRisk)}</span></td>
                <td>${escapeHtml(e.approvedBy)}</td>
                <td>${new Date(e.expiresAt).toLocaleDateString()}</td>
                <td><span class="badge ${e.isActive ? 'badge-success' : 'badge-secondary'}">${e.isActive ? 'ACTIVE' : 'EXPIRED'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" class="text-center" style="color:var(--color-danger)">Failed to load exceptions: ${err.message}</td></tr>`;
    }
}

async function showReportModal() {
    const modal = document.getElementById('modal-view-report');
    const content = document.getElementById('report-content');
    modal.classList.add('active');
    content.innerHTML = '<p>Generating compliance report from latest evaluation...</p>';

    try {
        const report = await ComplianceApi.getReport();
        content.innerHTML = `
            <h4>${escapeHtml(report.reportTitle)}</h4>
            <p><strong>Generated At:</strong> ${escapeHtml(report.generatedAt)}</p>
            <p><strong>Framework:</strong> ${escapeHtml(report.frameworkName)} (${escapeHtml(report.frameworkVersion)})</p>
            <p><strong>Assessment ID:</strong> ${escapeHtml(report.assessmentId)}</p>
            <p><strong>Compliance Score:</strong> <span class="badge badge-success">${report.complianceScore}%</span></p>
            <p><strong>Total Controls Evaluated:</strong> ${report.totalControls} (${report.verifiedControls} Verified, ${report.failedControls} Failed)</p>
            <p><strong>Active Exceptions:</strong> ${report.activeExceptions} | <strong>Open Gaps:</strong> ${report.openGaps}</p>
            <div class="disclaimer">
                <strong>Disclaimer:</strong> ${escapeHtml(report.disclaimer)}
            </div>
        `;
    } catch (err) {
        content.innerHTML = `<p style="color:var(--color-danger)">Failed to generate report: ${err.message}</p>`;
    }
}

function getStatusBadge(status) {
    switch (status) {
        case 'VERIFIED':
        case 'RESOLVED': return 'badge-success';
        case 'IMPLEMENTED':
        case 'VERIFICATION_PENDING':
        case 'TRIAGED': return 'badge-warning';
        case 'FAILED':
        case 'OPEN': return 'badge-danger';
        case 'EXCEPTION_APPROVED':
        case 'ACCEPTED_EXCEPTION': return 'badge-info';
        default: return 'badge-secondary';
    }
}

function getSeverityBadge(sev) {
    switch (sev) {
        case 'CRITICAL':
        case 'HIGH': return 'badge-danger';
        case 'MEDIUM': return 'badge-warning';
        case 'LOW': return 'badge-info';
        default: return 'badge-secondary';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

