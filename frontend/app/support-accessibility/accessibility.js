/**
 * =============================================================================
 * HirrApp — Enterprise Accessibility Compliance Console Controller
 * Module 131 (WCAG 2.2 Level AA)
 * =============================================================================
 */

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    initPreferenceListeners();
    loadAllData();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-btn');
    const panels = document.querySelectorAll('.tab-panel');

    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => {
                t.classList.remove('active');
                t.setAttribute('aria-selected', 'false');
            });
            panels.forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            tab.setAttribute('aria-selected', 'true');
            const targetPanel = document.getElementById(tab.getAttribute('aria-controls'));
            if (targetPanel) {
                targetPanel.classList.add('active');
                if (typeof A11yEngine !== 'undefined') {
                    A11yEngine.announceStatus(`Switched to tab ${tab.textContent.trim()}`, 'polite');
                }
            }
        });

        // WCAG Keyboard Arrow Navigation on Tabs
        tab.addEventListener('keydown', (e) => {
            const tabList = Array.from(tabs);
            const index = tabList.indexOf(tab);
            let nextIndex = null;

            if (e.key === 'ArrowRight') {
                nextIndex = (index + 1) % tabList.length;
            } else if (e.key === 'ArrowLeft') {
                nextIndex = (index - 1 + tabList.length) % tabList.length;
            }

            if (nextIndex !== null) {
                e.preventDefault();
                tabList[nextIndex].focus();
                tabList[nextIndex].click();
            }
        });
    });
}

function initModals() {
    // Open Scan Modal
    const btnScan = document.getElementById('btn-open-scan-modal');
    if (btnScan) {
        btnScan.addEventListener('click', () => openModal('modal-scan', btnScan));
    }

    // Open Issue Modal
    const btnIssue = document.getElementById('btn-open-issue-modal');
    if (btnIssue) {
        btnIssue.addEventListener('click', () => openModal('modal-issue', btnIssue));
    }

    // High Contrast Button
    const btnContrast = document.getElementById('btn-toggle-contrast');
    if (btnContrast) {
        btnContrast.addEventListener('click', () => {
            const isHigh = document.documentElement.getAttribute('data-a11y-contrast') === 'high';
            if (isHigh) {
                document.documentElement.removeAttribute('data-a11y-contrast');
                btnContrast.setAttribute('aria-pressed', 'false');
                A11yEngine.announceStatus('Standard contrast restored', 'polite');
            } else {
                document.documentElement.setAttribute('data-a11y-contrast', 'high');
                btnContrast.setAttribute('aria-pressed', 'true');
                A11yEngine.announceStatus('High contrast enabled', 'polite');
            }
        });
    }

    // Forms
    const scanForm = document.getElementById('scan-form');
    if (scanForm) {
        scanForm.addEventListener('submit', handleScanSubmit);
    }

    const issueForm = document.getElementById('issue-form');
    if (issueForm) {
        issueForm.addEventListener('submit', handleIssueSubmit);
    }

    const remForm = document.getElementById('remediate-form');
    if (remForm) {
        remForm.addEventListener('submit', handleRemediateSubmit);
    }

    // Filters
    const filterStatus = document.getElementById('filter-issue-status');
    const filterSeverity = document.getElementById('filter-issue-severity');
    if (filterStatus) filterStatus.addEventListener('change', loadIssues);
    if (filterSeverity) filterSeverity.addEventListener('change', loadIssues);
}

function initPreferenceListeners() {
    const prefForm = document.getElementById('preferences-form');
    if (prefForm) {
        prefForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                username: document.getElementById('pref-username').value,
                contrastMode: document.getElementById('pref-contrast').value,
                reducedMotionOverride: document.getElementById('pref-motion').value,
                textScalePercent: parseInt(document.getElementById('pref-text-scale').value, 10),
                fontPreference: document.getElementById('pref-font').value,
                screenReaderHintsEnabled: true
            };

            try {
                await AccessibilityApi.saveUserPreference(payload);
                if (typeof A11yEngine !== 'undefined') {
                    A11yEngine.applyPreferences(payload);
                    A11yEngine.announceStatus('Accessibility preferences saved successfully', 'assertive');
                }
                alert('Accessibility preferences saved and applied!');
                loadSummary();
                loadLedger();
            } catch (err) {
                alert('Error saving preferences: ' + err.message);
            }
        });
    }
}

function openModal(modalId, triggerEl = null) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    modal.classList.add('active');
    if (typeof A11yEngine !== 'undefined') {
        A11yEngine.trapFocus(modal, () => closeModal(modalId));
    }
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    modal.classList.remove('active');
    if (typeof A11yEngine !== 'undefined') {
        A11yEngine.releaseFocus();
    }
}

async function loadAllData() {
    await Promise.all([
        loadSummary(),
        loadRules(),
        loadEvaluations(),
        loadIssues(),
        loadLedger()
    ]);
}

async function loadSummary() {
    try {
        const data = await AccessibilityApi.getSummary();
        if (!data) return;

        document.getElementById('kpi-score').textContent = (data.overallComplianceScore || 100) + '%';
        document.getElementById('kpi-rules').textContent = data.activeRulesCount || 15;
        document.getElementById('kpi-evaluations').textContent = data.totalEvaluationsCount || 0;
        document.getElementById('kpi-open-issues').textContent = data.openIssuesCount || 0;
        document.getElementById('kpi-critical').textContent = data.criticalIssuesCount || 0;
        document.getElementById('kpi-major').textContent = data.majorIssuesCount || 0;
        document.getElementById('kpi-verified').textContent = data.verifiedIssuesCount || 0;

        if (data.issuesByPrinciple) {
            document.getElementById('count-perceivable').textContent = data.issuesByPrinciple.PERCEIVABLE || 0;
            document.getElementById('count-operable').textContent = data.issuesByPrinciple.OPERABLE || 0;
            document.getElementById('count-understandable').textContent = data.issuesByPrinciple.UNDERSTANDABLE || 0;
            document.getElementById('count-robust').textContent = data.issuesByPrinciple.ROBUST || 0;
        }
    } catch (err) {
        console.error('Failed to load summary metrics:', err);
    }
}

async function loadRules() {
    const tbody = document.getElementById('rules-tbody');
    try {
        const rules = await AccessibilityApi.listRules();
        if (!rules || rules.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">No rules found</td></tr>';
            return;
        }

        document.getElementById('rules-count-badge').textContent = `${rules.length} Rules`;
        tbody.innerHTML = rules.map(r => `
            <tr>
                <td><code>${escapeHtml(r.ruleId)}</code></td>
                <td><strong>${escapeHtml(r.wcagCriterion)}</strong></td>
                <td><span class="badge badge-info">${escapeHtml(r.wcagLevel)}</span></td>
                <td>${escapeHtml(r.wcagPrinciple)}</td>
                <td>${escapeHtml(r.title)}</td>
                <td>${escapeHtml(r.evaluationType)}</td>
                <td><span class="badge ${r.severity === 'CRITICAL' ? 'badge-danger' : 'badge-warning'}">${escapeHtml(r.severity)}</span></td>
                <td><span class="badge badge-success">${r.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger);">Failed to load rules: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadEvaluations() {
    const tbody = document.getElementById('evaluations-tbody');
    try {
        const evals = await AccessibilityApi.listEvaluations();
        if (!evals || evals.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">No evaluations recorded</td></tr>';
            return;
        }

        tbody.innerHTML = evals.map(e => `
            <tr>
                <td><code>${escapeHtml(e.evaluationId)}</code></td>
                <td><strong>${escapeHtml(e.pageName)}</strong></td>
                <td><code>${escapeHtml(e.scopeUrl)}</code></td>
                <td>${escapeHtml(e.evaluationType)}</td>
                <td>${e.passedRulesCount} / ${e.totalRulesEvaluated}</td>
                <td><strong>${e.complianceScorePercent}%</strong></td>
                <td>${escapeHtml(e.evaluator)}</td>
                <td title="${escapeHtml(e.evidenceChecksumSha256)}"><code>${escapeHtml((e.evidenceChecksumSha256 || '').substring(0, 16))}...</code></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger);">Failed to load evaluations: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadIssues() {
    const tbody = document.getElementById('issues-tbody');
    const status = document.getElementById('filter-issue-status')?.value || '';
    const severity = document.getElementById('filter-issue-severity')?.value || '';

    try {
        const issues = await AccessibilityApi.listIssues(status, severity);
        if (!issues || issues.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center;">Zero issues matching filter</td></tr>';
            return;
        }

        tbody.innerHTML = issues.map(i => `
            <tr>
                <td><code>${escapeHtml(i.issueId)}</code></td>
                <td><strong>${escapeHtml(i.wcagCriterion)}</strong></td>
                <td><span class="badge ${i.severity === 'CRITICAL' ? 'badge-danger' : 'badge-warning'}">${escapeHtml(i.severity)}</span></td>
                <td>${escapeHtml(i.componentName)}</td>
                <td>${escapeHtml(i.issueDescription)}</td>
                <td><span class="badge ${getStatusBadgeClass(i.status)}">${escapeHtml(i.status)}</span></td>
                <td>
                    <div style="display: flex; gap: 8px;">
                        ${i.status === 'OPEN' || i.status === 'IN_REMEDIATION' ? `
                            <button type="button" class="btn btn-secondary" style="padding: 4px 8px; font-size: 12px; min-height: 32px;" onclick="openRemediateModal('${escapeHtml(i.issueId)}')">
                                Remediate
                            </button>
                        ` : ''}
                        ${i.status === 'RESOLVED' ? `
                            <button type="button" class="btn btn-primary" style="padding: 4px 8px; font-size: 12px; min-height: 32px;" onclick="verifyIssueAction('${escapeHtml(i.issueId)}')">
                                Verify
                            </button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="color: var(--danger);">Failed to load issues: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadLedger() {
    const tbody = document.getElementById('ledger-tbody');
    try {
        const ledger = await AccessibilityApi.getAuditLedger();
        if (!ledger || ledger.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center;">Audit ledger empty</td></tr>';
            return;
        }

        tbody.innerHTML = ledger.slice(0, 20).map(l => `
            <tr>
                <td><code>${escapeHtml(l.eventId)}</code></td>
                <td><code>${escapeHtml(l.entityId)}</code></td>
                <td><strong>${escapeHtml(l.action)}</strong></td>
                <td>${escapeHtml(l.previousState || '-')}</td>
                <td><span class="badge badge-info">${escapeHtml(l.newState || '-')}</span></td>
                <td>${escapeHtml(l.actor)}</td>
                <td title="${escapeHtml(l.sha256Checksum)}"><code>${escapeHtml((l.sha256Checksum || '').substring(0, 16))}...</code></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="color: var(--danger);">Failed to load audit ledger: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function handleScanSubmit(e) {
    e.preventDefault();
    const payload = {
        pageName: document.getElementById('scan-page-name').value,
        scopeUrl: document.getElementById('scan-scope-url').value,
        evaluationType: document.getElementById('scan-type').value,
        wcagConformanceLevel: 'AA'
    };

    try {
        const res = await AccessibilityApi.runScan(payload);
        closeModal('modal-scan');
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`Scan completed with score ${res.complianceScorePercent}%`, 'assertive');
        }
        alert(`Accessibility scan completed! Score: ${res.complianceScorePercent}%`);
        await loadAllData();
    } catch (err) {
        alert('Scan failed: ' + err.message);
    }
}

async function handleIssueSubmit(e) {
    e.preventDefault();
    const payload = {
        ruleId: document.getElementById('issue-rule-id').value,
        wcagCriterion: document.getElementById('issue-rule-id').value.split('-')[1],
        severity: document.getElementById('issue-severity').value,
        componentName: document.getElementById('issue-component').value,
        pageUrl: document.getElementById('issue-url').value,
        issueDescription: document.getElementById('issue-desc').value,
        remediationGuidance: document.getElementById('issue-guidance').value
    };

    try {
        await AccessibilityApi.createIssue(payload);
        closeModal('modal-issue');
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus('Accessibility issue logged successfully', 'polite');
        }
        alert('Accessibility issue created successfully!');
        await loadAllData();
    } catch (err) {
        alert('Failed to log issue: ' + err.message);
    }
}

function openRemediateModal(issueId) {
    document.getElementById('rem-issue-id').value = issueId;
    openModal('modal-remediate');
}

async function handleRemediateSubmit(e) {
    e.preventDefault();
    const issueId = document.getElementById('rem-issue-id').value;
    const payload = {
        remediationSummary: document.getElementById('rem-summary').value,
        verificationMethod: document.getElementById('rem-method').value
    };

    try {
        await AccessibilityApi.remediateIssue(issueId, payload);
        closeModal('modal-remediate');
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus('Issue remediation submitted', 'polite');
        }
        alert('Issue remediation submitted!');
        await loadAllData();
    } catch (err) {
        alert('Failed to remediate issue: ' + err.message);
    }
}

async function verifyIssueAction(issueId) {
    if (!confirm(`Verify and close accessibility issue ${issueId}?`)) return;
    try {
        await AccessibilityApi.verifyIssue(issueId, { verificationMethod: 'SCREEN_READER_NVDA' });
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`Issue ${issueId} verified and closed`, 'assertive');
        }
        alert(`Issue ${issueId} verified and closed!`);
        await loadAllData();
    } catch (err) {
        alert('Failed to verify issue: ' + err.message);
    }
}

function getStatusBadgeClass(status) {
    switch (status) {
        case 'VERIFIED': return 'badge-success';
        case 'RESOLVED': return 'badge-info';
        case 'IN_REMEDIATION': return 'badge-warning';
        case 'OPEN': default: return 'badge-danger';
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

