/**
 * HirrApp Module 20: Self-Referral Detection & Identity Validation Controller
 */
(function () {
    'use strict';

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    function formatDateTime(dtStr) {
        if (!dtStr) return '-';
        try {
            const d = new Date(dtStr);
            return isNaN(d.getTime()) ? dtStr : d.toLocaleString();
        } catch (_) {
            return dtStr;
        }
    }

    function getRelationshipBadgeClass(rel) {
        switch (rel) {
            case 'SAME_VERIFIED_ACCOUNT':
            case 'SAME_VERIFIED_EMAIL':
                return 'badge-self-referral';
            case 'SAME_VERIFIED_PHONE':
            case 'POTENTIAL_IDENTITY_OVERLAP':
                return 'badge-review';
            case 'NO_SUPPORTED_MATCH':
                return 'badge-clean';
            case 'INSUFFICIENT_IDENTITY_EVIDENCE':
            default:
                return 'badge-insufficient';
        }
    }

    function showAlert(msg, type = 'info') {
        const banner = document.getElementById('ref-alert-banner');
        if (!banner) return;
        banner.className = `ref-alert ref-alert-${type}`;
        banner.textContent = msg;
        banner.style.display = 'block';
        setTimeout(() => { banner.style.display = 'none'; }, 6000);
    }

    async function loadSummary() {
        try {
            const summary = await window.referralIdentityApi.getCompanyIdentitySummary();
            if (!summary) return;

            document.getElementById('kpi-total-evaluations').textContent = summary.totalEvaluations || 0;
            document.getElementById('kpi-self-referrals').textContent = summary.selfReferralsDetected || 0;
            document.getElementById('kpi-review-required').textContent = summary.reviewsRequired || 0;
            document.getElementById('kpi-clean-count').textContent = summary.cleanEvaluations || 0;
            document.getElementById('kpi-insufficient-count').textContent = summary.insufficientEvidenceCount || 0;

            const breakdownEl = document.getElementById('summary-relationship-breakdown');
            if (breakdownEl && summary.relationshipBreakdown) {
                breakdownEl.innerHTML = '';
                const entries = Object.entries(summary.relationshipBreakdown);
                if (entries.length === 0) {
                    breakdownEl.innerHTML = '<span style="color: #64748b; font-size: 13px;">No evaluations recorded yet.</span>';
                } else {
                    for (const [rel, count] of entries) {
                        const row = document.createElement('div');
                        row.style.display = 'flex';
                        row.style.justifyContent = 'space-between';
                        row.style.alignItems = 'center';
                        row.style.padding = '4px 0';
                        row.style.borderBottom = '1px dashed #e2e8f0';
                        row.innerHTML = `
                            <span class="ref-badge ${getRelationshipBadgeClass(rel)}">${escapeHtml(rel)}</span>
                            <span style="font-weight: 600; font-size: 13px;">${count}</span>
                        `;
                        breakdownEl.appendChild(row);
                    }
                }
            }
        } catch (err) {
            console.warn('Failed to load identity summary:', err);
        }
    }

    async function inspectReferral(referralId) {
        if (!referralId) return;
        try {
            const [evalData, findingsPage] = await Promise.all([
                window.referralIdentityApi.getLatestEvaluation(referralId),
                window.referralIdentityApi.getIdentityFindings(referralId, null, 0, 50)
            ]);

            document.getElementById('inspector-empty-state').style.display = 'none';
            const resultsEl = document.getElementById('inspector-results');
            resultsEl.style.display = 'block';

            const headerCard = document.getElementById('inspector-header-card');
            headerCard.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap;">
                    <div>
                        <h4 style="margin: 0 0 6px 0; font-size: 16px; font-weight: 700;">
                            Evaluation ${escapeHtml(evalData.evaluationReference || '-')} (Referral #${escapeHtml(evalData.referralId)})
                        </h4>
                        <div style="font-size: 13px; color: #475569;">
                            Primary Relationship: <span class="ref-badge ${getRelationshipBadgeClass(evalData.primaryRelationship)}">${escapeHtml(evalData.primaryRelationship)}</span>
                            | Status: <strong>${escapeHtml(evalData.evaluationStatus)}</strong>
                            | Self-Referral: <strong style="color: ${evalData.isSelfReferral ? '#dc2626' : '#16a34a'};">${evalData.isSelfReferral ? 'YES' : 'NO'}</strong>
                            | Review Mandate: <strong style="color: ${evalData.requiresHumanReview ? '#d97706' : '#16a34a'};">${evalData.requiresHumanReview ? 'REQUIRED' : 'NONE'}</strong>
                        </div>
                    </div>
                    <div style="font-size: 12px; color: #64748b; text-align: right;">
                        Policy: ${escapeHtml(evalData.detectionPolicyVersion)}<br>
                        Evaluated: ${formatDateTime(evalData.evaluatedAt)}
                    </div>
                </div>
                <p style="margin: 12px 0 0 0; font-size: 13px; color: #334155; background: #ffffff; padding: 10px; border-radius: 6px; border: 1px solid #e2e8f0;">
                    ${escapeHtml(evalData.evaluationSummary || 'No summary text available.')}
                </p>
            `;

            const listEl = document.getElementById('inspector-findings-list');
            listEl.innerHTML = '';
            const findings = (findingsPage && findingsPage.content) || (evalData && evalData.findings) || [];

            if (findings.length === 0) {
                listEl.innerHTML = '<div style="color: #64748b; font-size: 13px; padding: 12px;">No findings recorded.</div>';
            } else {
                for (const f of findings) {
                    const item = document.createElement('div');
                    item.style.background = '#ffffff';
                    item.style.border = '1px solid #e2e8f0';
                    item.style.borderRadius = '8px';
                    item.style.padding = '14px';
                    item.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 6px;">
                            <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
                                <strong style="font-size: 14px; color: #0f172a;">${escapeHtml(f.title)}</strong>
                                <span class="ref-badge ${getRelationshipBadgeClass(f.relationshipType)}">${escapeHtml(f.relationshipType)}</span>
                                <span class="ref-badge badge-version">${escapeHtml(f.detectionMethod)}</span>
                                <span class="ref-badge badge-insufficient">${escapeHtml(f.verificationStatus)}</span>
                            </div>
                            <span style="font-size: 12px; color: #64748b;">Confidence: <strong>${escapeHtml(f.matchConfidence)}</strong></span>
                        </div>
                        <p style="margin: 0 0 8px 0; font-size: 13px; color: #475569;">${escapeHtml(f.explanation)}</p>
                        <div style="font-size: 12px; color: #64748b; display: flex; gap: 16px;">
                            <span>Source: <strong>${escapeHtml(f.evidenceSource)}</strong></span>
                            <span>Ref: <code>${escapeHtml(f.evidenceReference)}</code></span>
                            <span>Detected: ${formatDateTime(f.detectedAt)}</span>
                        </div>
                    `;
                    listEl.appendChild(item);
                }
            }
        } catch (err) {
            showAlert(`Failed to inspect referral #${referralId}: ${err.message}`, 'danger');
        }
    }

    async function searchAdminFindings() {
        const relType = document.getElementById('admin-filter-rel-type').value || null;
        const tbody = document.getElementById('admin-findings-table-body');
        tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 24px;">Searching findings...</td></tr>';

        try {
            const page = await window.referralIdentityApi.getAdminIdentityFindings(null, relType, 0, 50);
            const content = (page && page.content) || [];

            if (content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 24px;">No findings matched search criteria.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            for (const f of content) {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>#${escapeHtml(f.id)}</td>
                    <td><strong>#${escapeHtml(f.referralId)}</strong></td>
                    <td><span class="ref-badge ${getRelationshipBadgeClass(f.relationshipType)}">${escapeHtml(f.relationshipType)}</span></td>
                    <td>${escapeHtml(f.detectionMethod)}</td>
                    <td><code>${escapeHtml(f.reasonCode)}</code></td>
                    <td>${escapeHtml(f.verificationStatus)}</td>
                    <td>${escapeHtml(f.matchConfidence)}</td>
                    <td><code>${escapeHtml(f.evidenceReference)}</code></td>
                    <td>${formatDateTime(f.detectedAt)}</td>
                `;
                tbody.appendChild(tr);
            }
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #ef4444; padding: 24px;">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function initTabs() {
        const tabs = document.querySelectorAll('.ref-tab-btn');
        tabs.forEach(tab => {
            tab.addEventListener('click', () => {
                tabs.forEach(t => {
                    t.classList.remove('active');
                    t.setAttribute('aria-selected', 'false');
                });
                document.querySelectorAll('.ref-tab-pane').forEach(p => p.classList.remove('active'));

                tab.classList.add('active');
                tab.setAttribute('aria-selected', 'true');
                const targetId = `tab-${tab.getAttribute('data-tab')}`;
                const targetPane = document.getElementById(targetId);
                if (targetPane) {
                    targetPane.classList.add('active');
                }
            });
        });
    }

    function initModal() {
        const modal = document.getElementById('modal-evaluate-identity');
        const openBtn = document.getElementById('ref-btn-evaluate-new');
        const closeBtns = modal.querySelectorAll('.ref-modal-close, .ref-modal-cancel');
        const form = document.getElementById('form-evaluate-identity');

        if (openBtn) {
            openBtn.addEventListener('click', () => {
                form.reset();
                modal.style.display = 'flex';
            });
        }

        closeBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                modal.style.display = 'none';
            });
        });

        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const refId = document.getElementById('eval-referral-id').value;
            const note = document.getElementById('eval-note').value;
            const refreshRisk = document.getElementById('eval-refresh-risk').checked;

            try {
                const res = await window.referralIdentityApi.evaluateIdentityRelationship(refId, {
                    note,
                    refreshRiskAssessment: refreshRisk,
                    idempotencyKey: `idem-eval-${refId}-${Date.now()}`
                });

                modal.style.display = 'none';
                showAlert(`Identity evaluation completed for referral #${refId}: ${res.primaryRelationship}`, 'success');
                loadSummary();

                // Switch to inspector and load findings
                document.querySelector('[data-tab="inspector"]').click();
                document.getElementById('inspector-referral-id').value = refId;
                inspectReferral(refId);
            } catch (err) {
                showAlert(`Evaluation failed: ${err.message}`, 'danger');
            }
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        initTabs();
        initModal();
        loadSummary();

        document.getElementById('ref-btn-refresh').addEventListener('click', loadSummary);
        document.getElementById('btn-admin-search').addEventListener('click', searchAdminFindings);

        document.getElementById('btn-inspect-referral').addEventListener('click', () => {
            const id = document.getElementById('inspector-referral-id').value;
            if (id) inspectReferral(id);
        });

        document.getElementById('btn-filter-lookup').addEventListener('click', () => {
            const id = document.getElementById('filter-referral-id').value;
            if (id) {
                document.querySelector('[data-tab="inspector"]').click();
                document.getElementById('inspector-referral-id').value = id;
                inspectReferral(id);
            }
        });
    });
})();

