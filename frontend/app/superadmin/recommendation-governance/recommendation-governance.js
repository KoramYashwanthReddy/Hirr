/**
 * Recommendation Governance Dashboard Controller (Module 32)
 */
document.addEventListener('DOMContentLoaded', async () => {
    let currentTab = 'evaluations';
    let selectedFindingId = null;

    // Elements
    const metricCoverage = document.getElementById('metricCoverage');
    const metricPositive = document.getElementById('metricPositive');
    const metricAction = document.getElementById('metricAction');
    const metricDismissal = document.getElementById('metricDismissal');
    const metricCompleteness = document.getElementById('metricCompleteness');
    const metricDataQuality = document.getElementById('metricDataQuality');

    const tabButtons = document.querySelectorAll('.gov-tab');
    const viewEvaluations = document.getElementById('viewEvaluations');
    const viewFindings = document.getElementById('viewFindings');
    const viewFairness = document.getElementById('viewFairness');
    const viewAudit = document.getElementById('viewAudit');

    const btnTriggerEval = document.getElementById('btnTriggerEval');
    const btnRunFairness = document.getElementById('btnRunFairness');

    const modalFinding = document.getElementById('modalFinding');
    const formReviewFinding = document.getElementById('formReviewFinding');
    const btnCloseModal = document.getElementById('btnCloseModal');

    // Tab switching
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            tabButtons.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentTab = btn.getAttribute('data-tab');

            viewEvaluations.style.display = currentTab === 'evaluations' ? 'block' : 'none';
            viewFindings.style.display = currentTab === 'findings' ? 'block' : 'none';
            viewFairness.style.display = currentTab === 'fairness' ? 'block' : 'none';
            viewAudit.style.display = currentTab === 'audit' ? 'block' : 'none';

            loadCurrentTabData();
        });
    });

    async function loadMetrics() {
        try {
            const res = await window.RecommendationGovernanceApi.getMetrics();
            if (res && res.data) {
                const m = res.data;
                metricCoverage.textContent = (m.feedbackCoverageRate || 0) + '%';
                metricPositive.textContent = (m.positiveFeedbackRate || 0) + '%';
                metricAction.textContent = (m.actionRate || 0) + '%';
                metricDismissal.textContent = (m.dismissalRate || 0) + '%';
                metricCompleteness.textContent = (m.explanationCompletenessRate || 100) + '%';
                metricDataQuality.textContent = (m.dataQualityFailureRate || 0) + '%';
            }
        } catch (err) {
            console.error('Error loading metrics:', err);
        }
    }

    async function loadEvaluationRuns() {
        const tbody = document.getElementById('evaluationsTableBody');
        tbody.innerHTML = '<tr><td colspan="7">Loading evaluation runs...</td></tr>';
        try {
            const res = await window.RecommendationGovernanceApi.getEvaluationRuns();
            const runs = res.data && res.data.content ? res.data.content : [];
            if (runs.length === 0) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color:#64748b;">No evaluation runs recorded. Click "Run Evaluation" to trigger.</td></tr>';
                return;
            }
            tbody.innerHTML = runs.map(r => `
                <tr>
                    <td><strong>${escapeHtml(r.evaluationId)}</strong></td>
                    <td><span class="badge badge-low">${escapeHtml(r.scope)}</span></td>
                    <td>${r.evaluatedRecordsCount}</td>
                    <td>${r.positiveFeedbackRate}%</td>
                    <td>${r.actionRate}%</td>
                    <td><span class="badge badge-resolved">${escapeHtml(r.status)}</span></td>
                    <td>${formatDate(r.createdAt)}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = '<tr><td colspan="7" style="color:#dc2626;">Failed to load evaluation runs.</td></tr>';
        }
    }

    async function loadFindings() {
        const tbody = document.getElementById('findingsTableBody');
        tbody.innerHTML = '<tr><td colspan="6">Loading findings...</td></tr>';
        try {
            const res = await window.RecommendationGovernanceApi.getFindings();
            const findings = res.data && res.data.content ? res.data.content : [];
            if (findings.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:#64748b;">No open governance findings. System is operating within normal quality thresholds.</td></tr>';
                return;
            }
            tbody.innerHTML = findings.map(f => `
                <tr>
                    <td><strong>${escapeHtml(f.findingId)}</strong></td>
                    <td><span class="badge badge-${f.severity ? f.severity.toLowerCase() : 'medium'}">${escapeHtml(f.severity)}</span></td>
                    <td>${escapeHtml(f.title)}</td>
                    <td><span class="badge badge-${f.reviewStatus ? f.reviewStatus.toLowerCase().replace('_', '-') : 'new'}">${escapeHtml(f.reviewStatus)}</span></td>
                    <td>${formatDate(f.createdAt)}</td>
                    <td>
                        <button class="btn btn-outline btn-sm" onclick="window.openReviewModal('${escapeHtml(f.findingId)}')">Review</button>
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = '<tr><td colspan="6" style="color:#dc2626;">Failed to load findings.</td></tr>';
        }
    }

    async function loadFairnessAssessments() {
        const tbody = document.getElementById('fairnessTableBody');
        tbody.innerHTML = '<tr><td colspan="7">Loading assessments...</td></tr>';
        try {
            const res = await window.RecommendationGovernanceApi.getFairnessAssessments();
            const items = res.data && res.data.content ? res.data.content : [];
            if (items.length === 0) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color:#64748b;">No operational fairness assessments executed. Click "Assess Operational Parity" to run.</td></tr>';
                return;
            }
            tbody.innerHTML = items.map(item => `
                <tr>
                    <td><strong>${escapeHtml(item.operationalGroupValue)}</strong></td>
                    <td>${escapeHtml(item.operationalGroupDimension)}</td>
                    <td>${item.evaluatedCount}</td>
                    <td>${item.actionRate}%</td>
                    <td>${item.dismissalRate}%</td>
                    <td><strong>${item.disparityIndex}</strong></td>
                    <td>${escapeHtml(item.findingsSummary)}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = '<tr><td colspan="7" style="color:#dc2626;">Failed to load fairness assessments.</td></tr>';
        }
    }

    async function loadAuditLog() {
        const tbody = document.getElementById('auditTableBody');
        tbody.innerHTML = '<tr><td colspan="5">Loading audit log...</td></tr>';
        try {
            const res = await window.RecommendationGovernanceApi.getAuditHistory();
            const logs = res.data && res.data.content ? res.data.content : [];
            if (logs.length === 0) {
                tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:#64748b;">No governance audit events recorded yet.</td></tr>';
                return;
            }
            tbody.innerHTML = logs.map(l => `
                <tr>
                    <td><strong>${escapeHtml(l.action)}</strong></td>
                    <td>${escapeHtml(l.entityType)} (${escapeHtml(l.entityId)})</td>
                    <td>${escapeHtml(l.performedBy)}</td>
                    <td>${escapeHtml(l.details)}</td>
                    <td>${formatDate(l.timestamp)}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = '<tr><td colspan="5" style="color:#dc2626;">Failed to load audit history.</td></tr>';
        }
    }

    function loadCurrentTabData() {
        if (currentTab === 'evaluations') loadEvaluationRuns();
        else if (currentTab === 'findings') loadFindings();
        else if (currentTab === 'fairness') loadFairnessAssessments();
        else if (currentTab === 'audit') loadAuditLog();
    }

    // Trigger Run Evaluation
    btnTriggerEval.addEventListener('click', async () => {
        btnTriggerEval.disabled = true;
        btnTriggerEval.textContent = 'Running...';
        try {
            await window.RecommendationGovernanceApi.triggerEvaluation('GLOBAL');
            alert('Recommendation evaluation run executed successfully.');
            await loadMetrics();
            loadEvaluationRuns();
        } catch (err) {
            alert('Failed to trigger evaluation run: ' + err.message);
        } finally {
            btnTriggerEval.disabled = false;
            btnTriggerEval.textContent = 'Run Evaluation';
        }
    });

    // Run Fairness Assessment
    btnRunFairness.addEventListener('click', async () => {
        btnRunFairness.disabled = true;
        btnRunFairness.textContent = 'Assessing...';
        try {
            await window.RecommendationGovernanceApi.runFairnessAssessment('JOB_FUNCTION');
            alert('Operational disparity assessment completed.');
            loadFairnessAssessments();
        } catch (err) {
            alert('Failed to run fairness assessment: ' + err.message);
        } finally {
            btnRunFairness.disabled = false;
            btnRunFairness.textContent = 'Assess Operational Parity';
        }
    });

    // Modal
    window.openReviewModal = (findingId) => {
        selectedFindingId = findingId;
        document.getElementById('modalFindingId').textContent = findingId;
        modalFinding.style.display = 'flex';
    };

    btnCloseModal.addEventListener('click', () => {
        modalFinding.style.display = 'none';
    });

    formReviewFinding.addEventListener('submit', async (e) => {
        e.preventDefault();
        const status = document.getElementById('selectReviewStatus').value;
        const notes = document.getElementById('txtReviewNotes').value;
        const remediation = document.getElementById('txtRemediation').value;

        try {
            await window.RecommendationGovernanceApi.reviewFinding(selectedFindingId, status, notes, remediation);
            alert('Governance finding review updated.');
            modalFinding.style.display = 'none';
            loadFindings();
        } catch (err) {
            alert('Failed to review finding: ' + err.message);
        }
    });

    function escapeHtml(str) {
        if (!str) return '';
        return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }

    function formatDate(dt) {
        if (!dt) return '-';
        return new Date(dt).toLocaleString();
    }

    // Initial load
    await loadMetrics();
    loadEvaluationRuns();
});

