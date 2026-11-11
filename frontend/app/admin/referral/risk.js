/**
 * HirrApp Referral Risk Scoring & Explainable Fraud Assessment Engine UI Logic (Module 19)
 */
import { referralRiskApi } from './risk.api.js';

export function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function formatDateTime(isoString) {
    if (!isoString) return '--';
    try {
        const d = new Date(isoString);
        return isNaN(d.getTime()) ? isoString : d.toLocaleString();
    } catch {
        return isoString;
    }
}

export function getCategoryBadgeClass(category) {
    switch (category) {
        case 'LOW': return 'badge-low';
        case 'MEDIUM': return 'badge-medium';
        case 'HIGH': return 'badge-high';
        case 'CRITICAL': return 'badge-critical';
        case 'INSUFFICIENT_DATA': return 'badge-warning';
        default: return 'badge-info';
    }
}

let activeCompanyId = 1;
let currentAssessments = [];
let currentRules = [];

export async function loadCompanySummary() {
    try {
        const res = await referralRiskApi.getCompanyRiskSummary(activeCompanyId);
        const data = res?.data || res;
        if (!data) return;

        const totalEl = document.getElementById('kpi-total-assessments');
        const reviewEl = document.getElementById('kpi-review-queue');
        const highEl = document.getElementById('kpi-high-risk');
        const avgEl = document.getElementById('kpi-avg-score');

        if (totalEl) totalEl.textContent = data.totalAssessedReferrals || 0;
        if (reviewEl) reviewEl.textContent = data.requiresReviewCount || 0;
        if (highEl) {
            const highCount = (data.categoryDistribution?.HIGH || 0) + (data.categoryDistribution?.CRITICAL || 0);
            highEl.textContent = highCount;
        }
        if (avgEl) avgEl.textContent = Number(data.averageRiskScore || 0).toFixed(1);

        renderDistributionBars(data.categoryDistribution || {}, data.totalAssessedReferrals || 0);
    } catch (err) {
        console.warn('Could not load company risk summary:', err);
    }
}

export function renderDistributionBars(dist, total) {
    const container = document.getElementById('distribution-bars-container');
    if (!container) return;

    const categories = [
        { key: 'LOW', label: 'Low Risk (0 - 24)', color: '#10b981' },
        { key: 'MEDIUM', label: 'Medium Risk (25 - 49)', color: '#f59e0b' },
        { key: 'HIGH', label: 'High Risk (50 - 74)', color: '#ea580c' },
        { key: 'CRITICAL', label: 'Critical Risk (75 - 100)', color: '#ef4444' },
        { key: 'INSUFFICIENT_DATA', label: 'Insufficient Data', color: '#64748b' }
    ];

    container.innerHTML = categories.map(c => {
        const count = dist[c.key] || 0;
        const pct = total > 0 ? Math.round((count / total) * 100) : 0;
        return `
            <div>
                <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:4px;">
                    <span><strong>${escapeHtml(c.label)}</strong></span>
                    <span>${count} (${pct}%)</span>
                </div>
                <div style="background:#e2e8f0;height:8px;border-radius:4px;overflow:hidden;">
                    <div style="background:${c.color};width:${pct}%;height:100%;border-radius:4px;"></div>
                </div>
            </div>
        `;
    }).join('');
}

export async function loadAssessments(referralId = null) {
    const tbody = document.getElementById('assessments-table-body');
    if (!tbody) return;

    try {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#64748b;">Loading risk assessments...</td></tr>`;

        let list = [];
        if (referralId) {
            const res = await referralRiskApi.getAssessmentHistory(referralId, { companyId: activeCompanyId });
            list = res?.data?.content || res?.data || [];
        } else {
            // If general listing, inspect recent
            list = currentAssessments;
        }

        renderAssessmentsTable(list);
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error loading assessments: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export function renderAssessmentsTable(assessments) {
    const tbody = document.getElementById('assessments-table-body');
    if (!tbody) return;

    if (!assessments || assessments.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:32px;color:#64748b;">No risk assessments recorded for this filter.</td></tr>`;
        return;
    }

    tbody.innerHTML = assessments.map(a => {
        const catBadge = getCategoryBadgeClass(a.riskCategory);
        const reviewBadge = a.requiresHumanReview
            ? `<span class="ref-badge badge-warning" title="Adverse indicator flagged; review required">Review Required</span>`
            : `<span class="ref-badge badge-ready">Auto-Allow</span>`;

        return `
            <tr>
                <td><strong>${escapeHtml(a.assessmentReference)}</strong></td>
                <td>#${escapeHtml(a.referralId)}</td>
                <td>${escapeHtml(a.activityType || 'SUBMISSION')}</td>
                <td>
                    <span style="font-size:14px;font-weight:700;">${escapeHtml(a.riskScore)}</span>
                    <span style="font-size:11px;color:#64748b;">/ 100</span>
                </td>
                <td><span class="ref-badge ${catBadge}">${escapeHtml(a.riskCategory)}</span></td>
                <td><code>${escapeHtml(a.recommendedAction)}</code></td>
                <td>${reviewBadge}</td>
                <td>${escapeHtml(formatDateTime(a.assessedAt))}</td>
                <td>
                    <button class="ref-btn-secondary btn-inspect-assessment" data-id="${escapeHtml(a.id)}" style="padding:4px 8px;font-size:11px;">
                        Inspect
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    // Attach row inspection listeners
    document.querySelectorAll('.btn-inspect-assessment').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const id = e.currentTarget.dataset.id;
            inspectAssessmentDetails(id);
        });
    });
}

export async function inspectAssessmentDetails(assessmentId) {
    if (!assessmentId) return;

    // Switch to Explanation tab
    switchTab('explanation');

    const emptyState = document.getElementById('inspector-empty-state');
    const detailCard = document.getElementById('inspector-detail-card');

    try {
        const res = await referralRiskApi.getAssessmentDetails(assessmentId, activeCompanyId);
        const assessment = res?.data || res;
        if (!assessment) return;

        if (emptyState) emptyState.style.display = 'none';
        if (detailCard) detailCard.style.display = 'block';

        const refEl = document.getElementById('detail-assessment-ref');
        const refIdEl = document.getElementById('detail-referral-id');
        const actEl = document.getElementById('detail-activity-type');
        const timeEl = document.getElementById('detail-timestamp');
        const scoreEl = document.getElementById('detail-score-pill');
        const catBadge = document.getElementById('detail-category-badge');
        const reviewBadge = document.getElementById('detail-review-badge');
        const expEl = document.getElementById('detail-explanation-summary');

        if (refEl) refEl.textContent = assessment.assessmentReference || '--';
        if (refIdEl) refIdEl.textContent = assessment.referralId || '--';
        if (actEl) actEl.textContent = assessment.activityType || '--';
        if (timeEl) timeEl.textContent = formatDateTime(assessment.assessedAt);
        if (scoreEl) scoreEl.textContent = `${assessment.riskScore || 0} / 100`;

        if (catBadge) {
            catBadge.className = `ref-badge ${getCategoryBadgeClass(assessment.riskCategory)}`;
            catBadge.textContent = assessment.riskCategory || 'UNKNOWN';
        }

        if (reviewBadge) {
            reviewBadge.style.display = assessment.requiresHumanReview ? 'inline-block' : 'none';
        }

        if (expEl) expEl.textContent = assessment.explanationSummary || 'No summary available.';

        renderFindings(assessment.findings || []);
    } catch (err) {
        showAlert('Could not load assessment details: ' + err.message, 'error');
    }
}

export function renderFindings(findings) {
    const container = document.getElementById('detail-findings-container');
    if (!container) return;

    if (!findings || findings.length === 0) {
        container.innerHTML = `
            <div style="background:#f8fafc;padding:24px;border-radius:8px;text-align:center;color:#64748b;border:1px solid #e2e8f0;">
                No risk indicators matched. Activity satisfied baseline referral rules.
            </div>
        `;
        return;
    }

    container.innerHTML = findings.map(f => {
        return `
            <div class="finding-item sev-${escapeHtml(f.findingSeverity || 'LOW')}">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:8px;">
                    <div>
                        <strong style="font-size:14px;color:#0f172a;">${escapeHtml(f.title)}</strong>
                        <span class="ref-badge badge-${escapeHtml(f.findingSeverity === 'HIGH' || f.findingSeverity === 'CRITICAL' ? 'danger' : 'warning')}" style="margin-left:6px;">
                            ${escapeHtml(f.findingSeverity)}
                        </span>
                        <div style="font-size:12px;color:#64748b;margin-top:2px;">
                            Rule: <code>${escapeHtml(f.ruleCode)} (v${escapeHtml(f.ruleVersion)})</code> &bull;
                            Reason: <code>${escapeHtml(f.reasonCode)}</code>
                        </div>
                    </div>
                    <div style="text-align:right;">
                        <span style="font-size:16px;font-weight:700;color:#ef4444;">+${escapeHtml(f.scoreContribution)}</span>
                        <div style="font-size:11px;color:#64748b;">Contribution</div>
                    </div>
                </div>

                <div style="margin-top:8px;font-size:13px;color:#334155;">
                    ${escapeHtml(f.explanation)}
                </div>

                ${f.evidenceReference ? `
                    <div style="margin-top:8px;font-size:11px;background:#f8fafc;padding:6px 10px;border-radius:4px;color:#475569;">
                        Evidence: <strong>${escapeHtml(f.evidenceReference)}</strong>
                        ${f.evidenceMetadata ? ` &bull; Metadata: <code>${escapeHtml(f.evidenceMetadata)}</code>` : ''}
                    </div>
                ` : ''}
            </div>
        `;
    }).join('');
}

export async function loadRules() {
    const tbody = document.getElementById('rules-table-body');
    if (!tbody) return;

    try {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:24px;color:#64748b;">Loading risk rules...</td></tr>`;
        const res = await referralRiskApi.getRiskRules();
        currentRules = res?.data || res || [];
        renderRulesTable(currentRules);
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:24px;color:#64748b;">Requires platform administrator privileges to inspect fraud rules.</td></tr>`;
    }
}

export function renderRulesTable(rules) {
    const tbody = document.getElementById('rules-table-body');
    if (!tbody) return;

    if (!rules || rules.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:32px;color:#64748b;">No rules configured.</td></tr>`;
        return;
    }

    tbody.innerHTML = rules.map(r => {
        const statusBadge = r.enabled
            ? `<span class="ref-badge badge-ready">ACTIVE</span>`
            : `<span class="ref-badge badge-warning">DISABLED</span>`;

        return `
            <tr>
                <td><code>${escapeHtml(r.ruleCode)}</code></td>
                <td>
                    <strong>${escapeHtml(r.ruleName)}</strong>
                    <div style="font-size:11px;color:#64748b;">${escapeHtml(r.description || '--')}</div>
                </td>
                <td><span class="ref-badge badge-module">${escapeHtml(r.category)}</span></td>
                <td><span class="ref-badge badge-${r.severity === 'HIGH' || r.severity === 'CRITICAL' ? 'danger' : 'warning'}">${escapeHtml(r.severity)}</span></td>
                <td><strong>+${escapeHtml(r.weight)}</strong></td>
                <td><code>${escapeHtml(r.evidenceType)}</code></td>
                <td>${statusBadge}</td>
                <td>
                    <button class="ref-btn-secondary btn-edit-rule" data-id="${escapeHtml(r.id)}" style="padding:4px 8px;font-size:11px;">
                        Edit
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    document.querySelectorAll('.btn-edit-rule').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const id = e.currentTarget.dataset.id;
            openEditRuleModal(id);
        });
    });
}

export function openEditRuleModal(ruleId) {
    const rule = currentRules.find(r => String(r.id) === String(ruleId));
    if (!rule) return;

    const modal = document.getElementById('modal-edit-rule');
    document.getElementById('edit-rule-id').value = rule.id;
    document.getElementById('edit-rule-code').value = rule.ruleCode;
    document.getElementById('edit-rule-name').value = rule.ruleName;
    document.getElementById('edit-rule-weight').value = rule.weight;
    document.getElementById('edit-rule-severity').value = rule.severity;
    document.getElementById('edit-rule-enabled').checked = Boolean(rule.enabled);
    document.getElementById('edit-rule-reason').value = '';

    if (modal) modal.style.display = 'flex';
}

export function switchTab(tabName) {
    document.querySelectorAll('.ref-tab-btn').forEach(btn => {
        const isTarget = btn.dataset.tab === tabName;
        btn.classList.toggle('active', isTarget);
        btn.setAttribute('aria-selected', isTarget ? 'true' : 'false');
    });

    document.querySelectorAll('.ref-tab-content').forEach(content => {
        content.classList.toggle('active', content.id === `tab-content-${tabName}`);
    });
}

export function showAlert(msg, type = 'info') {
    const banner = document.getElementById('ref-alert-banner');
    if (!banner) return;
    banner.className = `ref-alert ref-alert-${type}`;
    banner.textContent = msg;
    banner.style.display = 'block';
    setTimeout(() => {
        banner.style.display = 'none';
    }, 6000);
}

// Global DOM setup
if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        // Tab switching
        document.querySelectorAll('.ref-tab-btn').forEach(btn => {
            btn.addEventListener('click', () => switchTab(btn.dataset.tab));
        });

        // Refresh
        document.getElementById('ref-btn-refresh')?.addEventListener('click', () => {
            loadCompanySummary();
            loadAssessments();
            loadRules();
            showAlert('Refreshed risk telemetry.', 'success');
        });

        // Trigger Assess modal
        const assessModal = document.getElementById('modal-assess-referral');
        document.getElementById('ref-btn-assess-new')?.addEventListener('click', () => {
            if (assessModal) assessModal.style.display = 'flex';
        });

        document.getElementById('btn-close-assess-modal')?.addEventListener('click', () => {
            if (assessModal) assessModal.style.display = 'none';
        });
        document.getElementById('btn-cancel-assess-modal')?.addEventListener('click', () => {
            if (assessModal) assessModal.style.display = 'none';
        });

        // Form Assess Referral
        document.getElementById('form-assess-referral')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const refId = document.getElementById('assess-referral-id').value;
            const actType = document.getElementById('assess-activity-type').value;
            const notes = document.getElementById('assess-notes').value;

            try {
                const res = await referralRiskApi.assessReferralRisk(refId, {
                    activityType: actType,
                    note: notes
                }, activeCompanyId);

                const data = res?.data || res;
                if (assessModal) assessModal.style.display = 'none';
                showAlert(`Risk assessment completed: Score ${data.riskScore}/100 (${data.riskCategory})`, 'success');
                loadCompanySummary();
                inspectAssessmentDetails(data.id);
            } catch (err) {
                showAlert('Assessment failed: ' + err.message, 'error');
            }
        });

        // Manual Inspector search
        document.getElementById('btn-load-assessment-details')?.addEventListener('click', () => {
            const id = document.getElementById('inspector-manual-id').value;
            if (id) inspectAssessmentDetails(id);
        });

        // Rule Edit Modal
        const ruleModal = document.getElementById('modal-edit-rule');
        document.getElementById('btn-close-rule-modal')?.addEventListener('click', () => {
            if (ruleModal) ruleModal.style.display = 'none';
        });
        document.getElementById('btn-cancel-rule-modal')?.addEventListener('click', () => {
            if (ruleModal) ruleModal.style.display = 'none';
        });

        document.getElementById('form-edit-rule')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ruleId = document.getElementById('edit-rule-id').value;
            const name = document.getElementById('edit-rule-name').value;
            const weight = parseInt(document.getElementById('edit-rule-weight').value, 10);
            const severity = document.getElementById('edit-rule-severity').value;
            const enabled = document.getElementById('edit-rule-enabled').checked;
            const reason = document.getElementById('edit-rule-reason').value;

            try {
                await referralRiskApi.updateRiskRule(ruleId, {
                    ruleName: name,
                    weight,
                    severity,
                    enabled,
                    reason
                });

                if (ruleModal) ruleModal.style.display = 'none';
                showAlert('Rule configuration updated successfully.', 'success');
                loadRules();
            } catch (err) {
                showAlert('Failed to update rule: ' + err.message, 'error');
            }
        });

        // Initial loading
        loadCompanySummary();
        loadAssessments();
        loadRules();
    });
}

