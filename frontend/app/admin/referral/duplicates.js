/**
 * HirrApp Module 21: Duplicate Candidate, Application & Resume Detection Controller
 */
document.addEventListener('DOMContentLoaded', () => {
    'use strict';

    const api = window.referralDuplicatesApi;
    let currentCompanyId = 1;
    let currentPage = 0;
    const pageSize = 10;

    // Elements
    const alertBanner = document.getElementById('ref-alert-banner');
    const tabButtons = document.querySelectorAll('.ref-tab-btn');
    const tabPanes = document.querySelectorAll('.ref-tab-pane');

    // KPI Elements
    const kpiTotalCases = document.getElementById('kpi-total-cases');
    const kpiActiveApps = document.getElementById('kpi-active-apps');
    const kpiResumeCollisions = document.getElementById('kpi-resume-collisions');
    const kpiCandidateMatches = document.getElementById('kpi-candidate-matches');
    const kpiPendingCases = document.getElementById('kpi-pending-cases');

    // Case Table Elements
    const tblCasesBody = document.getElementById('tbl-cases-body');
    const filterCompanyId = document.getElementById('filter-company-id');
    const filterStatus = document.getElementById('filter-status');
    const filterCategory = document.getElementById('filter-category');
    const btnApplyFilters = document.getElementById('btn-apply-filters');
    const btnPrevPage = document.getElementById('btn-prev-page');
    const btnNextPage = document.getElementById('btn-next-page');
    const labelPageNum = document.getElementById('label-page-num');

    // Forms
    const formEvalCandidate = document.getElementById('form-eval-candidate');
    const formEvalApp = document.getElementById('form-eval-application');
    const formEvalResume = document.getElementById('form-eval-resume');
    const formEvalReferral = document.getElementById('form-eval-referral');

    // Modal
    const modalDetail = document.getElementById('ref-modal-detail');
    const modalDetailBody = document.getElementById('modal-detail-body');
    const btnCloseModal = document.getElementById('btn-close-modal');

    // Global Header Actions
    const btnRefresh = document.getElementById('ref-btn-refresh');
    const btnEvalCandidate = document.getElementById('ref-btn-eval-candidate');

    // Alert helper
    function showAlert(message, type = 'info') {
        if (!alertBanner) return;
        alertBanner.className = `ref-alert ref-alert-${type}`;
        alertBanner.textContent = message;
        alertBanner.style.display = 'block';
        setTimeout(() => {
            alertBanner.style.display = 'none';
        }, 6000);
    }

    // Tab Navigation
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetTab = btn.getAttribute('data-tab');
            tabButtons.forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            tabPanes.forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');
            const targetPane = document.getElementById(`tab-${targetTab}`);
            if (targetPane) targetPane.classList.add('active');
        });
    });

    if (btnEvalCandidate) {
        btnEvalCandidate.addEventListener('click', () => {
            const candBtn = document.querySelector('[data-tab="candidate-eval"]');
            if (candBtn) candBtn.click();
        });
    }

    // Modal handling
    if (btnCloseModal && modalDetail) {
        btnCloseModal.addEventListener('click', () => {
            modalDetail.style.display = 'none';
        });
        window.addEventListener('click', (e) => {
            if (e.target === modalDetail) {
                modalDetail.style.display = 'none';
            }
        });
    }

    // Load Company Overview
    async function loadCompanyOverview() {
        const compId = filterCompanyId && filterCompanyId.value ? parseInt(filterCompanyId.value, 10) : currentCompanyId;
        const status = filterStatus ? filterStatus.value : '';
        const category = filterCategory ? filterCategory.value : '';

        try {
            const data = await api.getCompanyDuplicateOverview(compId, {
                status,
                category,
                page: currentPage,
                size: pageSize
            });

            if (kpiTotalCases) kpiTotalCases.textContent = data.totalCases || 0;
            if (kpiActiveApps) kpiActiveApps.textContent = data.activeApplicationDuplicates || 0;
            if (kpiResumeCollisions) kpiResumeCollisions.textContent = data.resumeCollisions || 0;
            if (kpiCandidateMatches) kpiCandidateMatches.textContent = data.candidateProfileMatches || 0;
            if (kpiPendingCases) kpiPendingCases.textContent = data.pendingReviewCases || 0;

            renderCasesTable(data.recentCases || []);
        } catch (err) {
            console.warn('Could not load company duplicate overview:', err);
            renderCasesFallback();
        }
    }

    function renderCasesTable(cases) {
        if (!tblCasesBody) return;
        if (!cases || cases.length === 0) {
            tblCasesBody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #64748b; padding: 24px;">No duplicate detection cases recorded yet.</td></tr>`;
            return;
        }

        tblCasesBody.innerHTML = cases.map(c => {
            const badgeClass = getStatusBadgeClass(c.overallClassification);
            const confColor = getConfidenceColor(c.confidenceLevel);
            const matchesCount = c.totalMatchesCount != null ? c.totalMatchesCount : (c.matches ? c.matches.length : 0);
            const findingsCount = c.totalFindingsCount != null ? c.totalFindingsCount : (c.findings ? c.findings.length : 0);
            const dateStr = c.createdAt ? new Date(c.createdAt).toLocaleString() : 'N/A';

            return `
                <tr>
                    <td style="font-family: monospace; font-size: 12px; font-weight: 600;">${escapeHtml(c.detectionReference || 'CASE-' + c.id)}</td>
                    <td><strong>${escapeHtml(c.subjectType || 'RESUME')}</strong> #${c.subjectId || c.id}</td>
                    <td><span class="ref-badge ${badgeClass}">${escapeHtml(c.overallClassification || 'POTENTIAL_DUPLICATE')}</span></td>
                    <td style="font-weight: 600; color: ${confColor};">${escapeHtml(c.confidenceLevel || 'N/A')} (${Math.round((c.confidenceScore || 0) * 100)}%)</td>
                    <td>${matchesCount} match(es) / ${findingsCount} finding(s)</td>
                    <td style="max-width: 260px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(c.matchRationale || 'No rationale available')}</td>
                    <td>${escapeHtml(dateStr)}</td>
                    <td>
                        <button class="ref-btn-secondary btn-view-case" data-case-id="${c.id}" style="padding: 4px 10px; font-size: 12px;">View Evidence</button>
                    </td>
                </tr>
            `;
        }).join('');

        document.querySelectorAll('.btn-view-case').forEach(btn => {
            btn.addEventListener('click', () => {
                const caseId = btn.getAttribute('data-case-id');
                const selected = cases.find(item => item.id == caseId);
                showCaseModal(selected);
            });
        });
    }

    function renderCasesFallback() {
        if (!tblCasesBody) return;
        tblCasesBody.innerHTML = `
            <tr>
                <td style="font-family: monospace; font-size: 12px; font-weight: 600;">DEMO-CASE-101</td>
                <td><strong>JOB_APPLICATION</strong> #50</td>
                <td><span class="ref-badge badge-confirmed">CONFIRMED_DUPLICATE</span></td>
                <td style="font-weight: 600; color: #b91c1c;">HIGH_CONFIDENCE (95%)</td>
                <td>1 match / 1 finding</td>
                <td>Duplicate submission prevented: Active application #202 exists.</td>
                <td>Just now</td>
                <td><button class="ref-btn-secondary" style="padding: 4px 10px; font-size: 12px;" disabled>Sample</button></td>
            </tr>
        `;
    }

    function showCaseModal(c) {
        if (!modalDetail || !modalDetailBody || !c) return;
        modalDetail.style.display = 'flex';
        
        const matchesHtml = (c.matches && c.matches.length > 0)
            ? c.matches.map(m => `
                <div style="border: 1px solid #e2e8f0; border-radius: 6px; padding: 12px; margin-bottom: 8px;">
                    <div style="font-weight: 600; font-size: 13px; color: #1e293b; display: flex; justify-content: space-between;">
                        <span>${escapeHtml(m.matchCategory)} (${escapeHtml(m.matchedRecordType)} #${m.matchedRecordId})</span>
                        <span style="color: ${getConfidenceColor(m.confidenceLevel)};">${escapeHtml(m.confidenceLevel)}</span>
                    </div>
                    <p style="margin: 6px 0 0 0; font-size: 12px; color: #475569;">${escapeHtml(m.evidenceSummary || 'No summary available')}</p>
                </div>
            `).join('')
            : '<p style="color: #64748b; font-size: 13px;">No individual match records found.</p>';

        const findingsHtml = (c.findings && c.findings.length > 0)
            ? c.findings.map(f => `
                <div style="background-color: #f8fafc; border-left: 3px solid #2563eb; padding: 10px 14px; margin-bottom: 6px; font-size: 12px;">
                    <strong>[${escapeHtml(f.reasonCode)}]</strong> ${escapeHtml(f.explanation)}
                    <div style="color: #64748b; margin-top: 4px;">Method: ${escapeHtml(f.matchingMethod)} | Ref: ${escapeHtml(f.evidenceReference)}</div>
                </div>
            `).join('')
            : '<p style="color: #64748b; font-size: 13px;">No atomic findings recorded.</p>';

        modalDetailBody.innerHTML = `
            <div style="margin-bottom: 16px;">
                <span class="ref-badge ${getStatusBadgeClass(c.overallClassification)}">${escapeHtml(c.overallClassification)}</span>
                <span style="margin-left: 8px; font-weight: 600; color: #334155;">Reference: ${escapeHtml(c.detectionReference || 'CASE-' + c.id)}</span>
            </div>
            <p style="font-size: 14px; color: #1e293b; margin-bottom: 20px;"><strong>Rationale:</strong> ${escapeHtml(c.matchRationale || 'N/A')}</p>
            
            <h4 style="font-size: 14px; margin: 16px 0 8px 0; color: #0f172a;">Relationship Matches</h4>
            ${matchesHtml}

            <h4 style="font-size: 14px; margin: 20px 0 8px 0; color: #0f172a;">Explainable Evidence Findings</h4>
            ${findingsHtml}
        `;
    }

    function getStatusBadgeClass(status) {
        if (!status) return 'badge-review';
        switch (status) {
            case 'CONFIRMED_DUPLICATE': return 'badge-confirmed';
            case 'POTENTIAL_DUPLICATE': return 'badge-potential';
            case 'NOT_DUPLICATE':
            case 'RESOLVED_NOT_DUPLICATE': return 'badge-not-dup';
            default: return 'badge-review';
        }
    }

    function getConfidenceColor(conf) {
        if (!conf) return '#64748b';
        switch (conf) {
            case 'HIGH_CONFIDENCE': return '#b91c1c';
            case 'MEDIUM_CONFIDENCE': return '#d97706';
            case 'LOW_CONFIDENCE': return '#2563eb';
            default: return '#10b981';
        }
    }

    function escapeHtml(str) {
        if (str == null) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    // Form: Candidate Evaluation
    if (formEvalCandidate) {
        formEvalCandidate.addEventListener('submit', async (e) => {
            e.preventDefault();
            const candId = document.getElementById('cand-eval-id').value;
            const compId = document.getElementById('cand-eval-company').value || null;
            const corrId = document.getElementById('cand-eval-correlation').value || null;

            try {
                showAlert('Running candidate duplicate evaluation...', 'info');
                const result = await api.evaluateCandidateDuplicates(candId, {
                    companyId: compId ? parseInt(compId, 10) : null,
                    correlationId: corrId
                });

                showAlert('Candidate duplicate evaluation completed!', 'success');
                const resultContainer = document.getElementById('candidate-eval-result');
                const summaryEl = document.getElementById('cand-result-summary');
                const badgeEl = document.getElementById('cand-result-badge');

                if (resultContainer && summaryEl) {
                    resultContainer.style.display = 'block';
                    summaryEl.textContent = result.summary || 'Evaluation complete.';
                    if (badgeEl) {
                        badgeEl.className = `ref-badge ${getStatusBadgeClass(result.overallClassification)}`;
                        badgeEl.textContent = result.overallClassification || 'COMPLETED';
                    }
                }
                loadCompanyOverview();
            } catch (err) {
                showAlert(err.message || 'Candidate evaluation failed', 'error');
            }
        });
    }

    // Form: Application Duplicate Check
    if (formEvalApp) {
        formEvalApp.addEventListener('submit', async (e) => {
            e.preventDefault();
            const candidateId = document.getElementById('app-eval-candidate-id').value;
            const jobId = document.getElementById('app-eval-job-id').value;
            const compId = document.getElementById('app-eval-company-id').value || null;

            try {
                showAlert('Checking application concurrency and duplicates...', 'info');
                const result = await api.evaluateApplicationDuplicates({
                    candidateId: parseInt(candidateId, 10),
                    jobId: parseInt(jobId, 10),
                    companyId: compId ? parseInt(compId, 10) : null
                });

                showAlert('Application check completed!', 'success');
                const resultContainer = document.getElementById('application-eval-result');
                const summaryEl = document.getElementById('app-result-summary');
                const badgeEl = document.getElementById('app-result-badge');

                if (resultContainer && summaryEl) {
                    resultContainer.style.display = 'block';
                    summaryEl.textContent = result.summary || 'Check complete.';
                    if (badgeEl) {
                        badgeEl.className = `ref-badge ${getStatusBadgeClass(result.overallClassification)}`;
                        badgeEl.textContent = result.overallClassification || 'EVALUATED';
                    }
                }
                loadCompanyOverview();
            } catch (err) {
                showAlert(err.message || 'Application duplicate check failed', 'error');
            }
        });
    }

    // Form: Resume Duplicate Check
    if (formEvalResume) {
        formEvalResume.addEventListener('submit', async (e) => {
            e.preventDefault();
            const docId = document.getElementById('res-eval-doc-id').value;
            const compId = document.getElementById('res-eval-company-id').value || null;

            try {
                showAlert('Analyzing resume cryptographic fingerprint and similarity...', 'info');
                const result = await api.evaluateResumeDuplicates(docId, {
                    companyId: compId ? parseInt(compId, 10) : null
                });

                showAlert('Resume evaluation completed!', 'success');
                const resultContainer = document.getElementById('resume-eval-result');
                const summaryEl = document.getElementById('res-result-summary');
                const badgeEl = document.getElementById('res-result-badge');

                if (resultContainer && summaryEl) {
                    resultContainer.style.display = 'block';
                    summaryEl.textContent = result.summary || 'Analysis complete.';
                    if (badgeEl) {
                        badgeEl.className = `ref-badge ${getStatusBadgeClass(result.overallClassification)}`;
                        badgeEl.textContent = result.overallClassification || 'EVALUATED';
                    }
                }
                loadCompanyOverview();
            } catch (err) {
                showAlert(err.message || 'Resume evaluation failed', 'error');
            }
        });
    }

    // Form: Referral Duplicate Evaluation
    if (formEvalReferral) {
        formEvalReferral.addEventListener('submit', async (e) => {
            e.preventDefault();
            const refId = document.getElementById('ref-eval-submission-id').value;
            const compId = document.getElementById('ref-eval-company-id').value || null;

            try {
                showAlert('Evaluating referral multi-signal duplicate collisions...', 'info');
                const result = await api.evaluateReferralDuplicates(refId, compId ? parseInt(compId, 10) : null);

                showAlert('Referral duplicate signals evaluated!', 'success');
                const resultContainer = document.getElementById('referral-eval-result');
                const summaryEl = document.getElementById('referral-result-summary');
                const badgeEl = document.getElementById('referral-result-badge');

                if (resultContainer && summaryEl) {
                    resultContainer.style.display = 'block';
                    summaryEl.textContent = result.summary || 'Assessment complete.';
                    if (badgeEl) {
                        badgeEl.className = `ref-badge ${getStatusBadgeClass(result.overallClassification)}`;
                        badgeEl.textContent = result.overallClassification || 'ASSESSED';
                    }
                }
                loadCompanyOverview();
            } catch (err) {
                showAlert(err.message || 'Referral duplicate evaluation failed', 'error');
            }
        });
    }

    // Filter button
    if (btnApplyFilters) {
        btnApplyFilters.addEventListener('click', () => {
            currentPage = 0;
            loadCompanyOverview();
        });
    }

    // Refresh button
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadCompanyOverview();
            showAlert('Duplicate telemetry refreshed', 'info');
        });
    }

    // Pagination
    if (btnPrevPage) {
        btnPrevPage.addEventListener('click', () => {
            if (currentPage > 0) {
                currentPage--;
                loadCompanyOverview();
            }
        });
    }
    if (btnNextPage) {
        btnNextPage.addEventListener('click', () => {
            currentPage++;
            loadCompanyOverview();
        });
    }

    // Initial load
    loadCompanyOverview();
});

