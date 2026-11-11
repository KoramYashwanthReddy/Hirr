/**
 * Super Admin Referral Fraud Investigation & Operational Review Console Controller (Module 83).
 * Manages investigation case queue, slide-over evidence dossiers, reviewer assignment,
 * note logging, and formal dispute adjudication.
 */
(function () {
    'use strict';

    let currentCaseRef = null;
    let currentPage = 0;
    const pageSize = 15;
    let totalPages = 0;

    // DOM Elements
    let alertBanner;
    let kpiOpenCases, kpiTotalCases, kpiInvestigatingCases, kpiPendingDecision, kpiCriticalCases, kpiHighCases, kpiResolvedCases;
    let casesTableBody, pageSummary, btnPrevPage, btnNextPage;
    let filterStatus, filterPriority, filterQuery;
    let drawerOverlay, drawer, drawerCaseRef;

    document.addEventListener('DOMContentLoaded', () => {
        initDomElements();
        initEventListeners();
        loadMetrics();
        loadCases();
    });

    function initDomElements() {
        alertBanner = document.getElementById('inv-alert-banner');

        kpiOpenCases = document.getElementById('kpi-open-cases');
        kpiTotalCases = document.getElementById('kpi-total-cases');
        kpiInvestigatingCases = document.getElementById('kpi-investigating-cases');
        kpiPendingDecision = document.getElementById('kpi-pending-decision');
        kpiCriticalCases = document.getElementById('kpi-critical-cases');
        kpiHighCases = document.getElementById('kpi-high-cases');
        kpiResolvedCases = document.getElementById('kpi-resolved-cases');

        casesTableBody = document.getElementById('cases-table-body');
        pageSummary = document.getElementById('page-summary');
        btnPrevPage = document.getElementById('btn-prev-page');
        btnNextPage = document.getElementById('btn-next-page');

        filterStatus = document.getElementById('filter-status');
        filterPriority = document.getElementById('filter-priority');
        filterQuery = document.getElementById('filter-query');

        drawerOverlay = document.getElementById('drawer-overlay');
        drawer = document.getElementById('case-dossier-drawer');
        drawerCaseRef = document.getElementById('drawer-case-ref');
    }

    function initEventListeners() {
        // Refresh & Sweep Controls
        document.getElementById('btn-refresh-cases')?.addEventListener('click', () => {
            loadMetrics();
            loadCases();
        });

        document.getElementById('btn-run-sweep')?.addEventListener('click', handleRunSweep);

        // Filter Controls
        document.getElementById('btn-apply-filters')?.addEventListener('click', () => {
            currentPage = 0;
            loadCases();
        });

        document.getElementById('btn-reset-filters')?.addEventListener('click', () => {
            if (filterStatus) filterStatus.value = '';
            if (filterPriority) filterPriority.value = '';
            if (filterQuery) filterQuery.value = '';
            currentPage = 0;
            loadCases();
        });

        // Pagination Controls
        btnPrevPage?.addEventListener('click', () => {
            if (currentPage > 0) {
                currentPage--;
                loadCases();
            }
        });

        btnNextPage?.addEventListener('click', () => {
            if (currentPage < totalPages - 1) {
                currentPage++;
                loadCases();
            }
        });

        // Drawer Controls
        document.getElementById('drawer-btn-close')?.addEventListener('click', closeDrawer);
        drawerOverlay?.addEventListener('click', closeDrawer);

        // Drawer Tabs
        document.querySelectorAll('.sa-drawer-tab').forEach(tabBtn => {
            tabBtn.addEventListener('click', (e) => {
                const targetTab = e.currentTarget.getAttribute('data-tab');
                switchTab(targetTab);
            });
        });

        // Drawer Action Buttons
        document.getElementById('drawer-btn-assign')?.addEventListener('click', () => openModal('modal-assign'));
        document.getElementById('drawer-btn-status')?.addEventListener('click', () => openModal('modal-status'));
        document.getElementById('drawer-btn-resolve')?.addEventListener('click', () => openModal('modal-decision'));

        // Modal Closers
        document.querySelectorAll('.modal-close').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const overlay = e.target.closest('.sa-modal-overlay');
                if (overlay) overlay.classList.remove('open');
            });
        });

        // Modal Action Confirmations
        document.getElementById('btn-confirm-assign')?.addEventListener('click', handleConfirmAssign);
        document.getElementById('btn-confirm-status')?.addEventListener('click', handleConfirmStatus);
        document.getElementById('btn-confirm-decision')?.addEventListener('click', handleConfirmDecision);

        // Manual Case Creation Modal
        document.getElementById('btn-create-case')?.addEventListener('click', () => openModal('modal-create'));
        document.getElementById('btn-confirm-create')?.addEventListener('click', handleConfirmCreate);

        // Add Note Action
        document.getElementById('btn-submit-note')?.addEventListener('click', handleAddNote);
    }

    // =========================================================================
    // 1. DATA LOADING: METRICS & CASES
    // =========================================================================

    async function loadMetrics() {
        try {
            const res = await window.ReferralInvestigationsApi.getMetrics();
            if (res && res.data) {
                renderMetrics(res.data);
            }
        } catch (err) {
            showAlert('Failed to load investigation metrics: ' + err.message, 'error');
        }
    }

    function renderMetrics(m) {
        if (kpiOpenCases) kpiOpenCases.textContent = m.openCases ?? 0;
        if (kpiTotalCases) kpiTotalCases.textContent = m.totalCases ?? 0;
        if (kpiInvestigatingCases) kpiInvestigatingCases.textContent = m.underInvestigationCases ?? 0;
        if (kpiPendingDecision) kpiPendingDecision.textContent = m.pendingDecisionCases ?? 0;
        if (kpiCriticalCases) kpiCriticalCases.textContent = (m.criticalPriorityCases ?? 0) + (m.highPriorityCases ?? 0);
        if (kpiHighCases) kpiHighCases.textContent = m.highPriorityCases ?? 0;
        if (kpiResolvedCases) kpiResolvedCases.textContent = m.resolvedCases ?? 0;
    }

    async function loadCases() {
        if (!casesTableBody) return;
        casesTableBody.innerHTML = '<tr><td colspan="9" class="sa-empty-state">Loading investigation cases...</td></tr>';

        try {
            const params = {
                page: currentPage,
                size: pageSize,
                status: filterStatus?.value || undefined,
                priority: filterPriority?.value || undefined,
                query: filterQuery?.value.trim() || undefined
            };

            const res = await window.ReferralInvestigationsApi.searchCases(params);
            if (res && res.data) {
                renderCasesTable(res.data);
            }
        } catch (err) {
            casesTableBody.innerHTML = `<tr><td colspan="9" class="sa-empty-state" style="color: #DC2626;">Failed to load cases: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function renderCasesTable(pageData) {
        const cases = pageData.content || [];
        totalPages = pageData.totalPages || 0;

        if (pageSummary) {
            const totalElements = pageData.totalElements || 0;
            const start = cases.length > 0 ? currentPage * pageSize + 1 : 0;
            const end = Math.min((currentPage + 1) * pageSize, totalElements);
            pageSummary.textContent = `Showing ${start} - ${end} of ${totalElements} cases`;
        }

        if (btnPrevPage) btnPrevPage.disabled = currentPage <= 0;
        if (btnNextPage) btnNextPage.disabled = currentPage >= totalPages - 1;

        if (cases.length === 0) {
            casesTableBody.innerHTML = `
                <tr>
                    <td colspan="9" class="sa-empty-state">
                        <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                            <circle cx="12" cy="12" r="10"/>
                            <line x1="8" y1="12" x2="16" y2="12"/>
                        </svg>
                        <h3>No investigation cases found</h3>
                        <p>No active anomalies or filtered results match your criteria.</p>
                    </td>
                </tr>
            `;
            return;
        }

        let html = '';
        cases.forEach(c => {
            const priorityBadge = getPriorityBadge(c.priority);
            const statusBadge = getStatusBadge(c.status);
            const assigned = c.assignedToUserId ? `User #${c.assignedToUserId}` : '<span style="color: #94A3B8;">Unassigned</span>';
            const createdDate = c.createdAt ? new Date(c.createdAt).toLocaleDateString() : '-';

            html += `
                <tr>
                    <td><strong>${escapeHtml(c.caseReference)}</strong></td>
                    <td>Co #${escapeHtml(c.companyId)}</td>
                    <td>
                        <div>${escapeHtml(c.subjectType || '-')}</div>
                        <small style="color: #64748B;">${escapeHtml(c.subjectId || '-')}</small>
                    </td>
                    <td>${priorityBadge}</td>
                    <td>
                        <strong>${escapeHtml(c.riskScore ?? 0)}</strong>
                        <small style="color: #64748B;">(${escapeHtml(c.riskCategory || 'MEDIUM')})</small>
                    </td>
                    <td>${statusBadge}</td>
                    <td>${assigned}</td>
                    <td>${createdDate}</td>
                    <td style="text-align: right;">
                        <button type="button" class="sa-btn sa-btn-secondary sa-btn-sm btn-open-dossier" data-case-ref="${escapeHtml(c.caseReference)}">
                            Dossier
                        </button>
                    </td>
                </tr>
            `;
        });

        casesTableBody.innerHTML = html;

        // Attach click listeners to open dossier
        document.querySelectorAll('.btn-open-dossier').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const ref = e.currentTarget.getAttribute('data-case-ref');
                openDossier(ref);
            });
        });
    }

    // =========================================================================
    // 2. SLIDE-OVER EVIDENCE DOSSIER
    // =========================================================================

    async function openDossier(caseRef) {
        currentCaseRef = caseRef;
        if (drawerCaseRef) drawerCaseRef.textContent = `Ref: ${caseRef}`;

        if (drawerOverlay) drawerOverlay.classList.add('open');
        if (drawer) drawer.classList.add('open');

        switchTab('tab-evidence');
        loadDossierData(caseRef);
    }

    function closeDrawer() {
        if (drawerOverlay) drawerOverlay.classList.remove('open');
        if (drawer) drawer.classList.remove('open');
        currentCaseRef = null;
    }

    function switchTab(tabId) {
        document.querySelectorAll('.sa-drawer-tab').forEach(t => {
            t.classList.toggle('active', t.getAttribute('data-tab') === tabId);
        });

        document.querySelectorAll('.sa-tab-pane').forEach(p => {
            p.style.display = p.id === tabId ? 'block' : 'none';
        });
    }

    async function loadDossierData(caseRef) {
        try {
            // Load detail and evidence concurrently
            const [detailRes, evidenceRes] = await Promise.all([
                window.ReferralInvestigationsApi.getCaseDetail(caseRef),
                window.ReferralInvestigationsApi.getCaseEvidence(caseRef)
            ]);

            if (evidenceRes && evidenceRes.data) {
                renderEvidenceTab(evidenceRes.data);
            }

            if (detailRes && detailRes.data) {
                renderDetailTab(detailRes.data);
                renderNotesTab(detailRes.data.notes || []);
            }
        } catch (err) {
            showAlert('Failed to load case dossier: ' + err.message, 'error');
        }
    }

    function renderEvidenceTab(ev) {
        // Signals
        const signalsList = document.getElementById('dossier-signals-list');
        if (signalsList) {
            if (ev.detectedRiskSignals && ev.detectedRiskSignals.length > 0) {
                signalsList.innerHTML = ev.detectedRiskSignals.map(s => `
                    <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-left: 4px solid #2563EB; border-radius: 6px; padding: 10px 14px; margin-bottom: 8px;">
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
                            <strong style="color: #0F172A; font-size: 0.875rem;">${escapeHtml(s.title)}</strong>
                            <span class="sa-badge sa-badge-medium">${escapeHtml(s.neutralLabel)}</span>
                        </div>
                        <p style="font-size: 0.8125rem; color: #475569; margin: 0 0 4px 0;">${escapeHtml(s.description)}</p>
                        <small style="color: #64748B;">Source: <code>${escapeHtml(s.authoritativeSource)}</code> | Severity: ${escapeHtml(s.severity)}</small>
                    </div>
                `).join('');
            } else {
                signalsList.innerHTML = '<span style="color: #64748B; font-size: 0.8125rem;">No deterministic risk signals flagged for this case.</span>';
            }
        }

        // Referral Evidence (Masked PII)
        const ref = ev.referralEvidence;
        if (ref) {
            setVal('ev-ref-id', ref.referralId);
            setVal('ev-candidate-name', ref.candidateMaskedName || 'Candidate #' + ref.referralId);
            setVal('ev-campaign-code', ref.campaignCode || '-');
            setVal('ev-submission-status', ref.submissionStatus || '-');
            setVal('ev-lifecycle-state', ref.lifecycleStatus || '-');
            setVal('ev-eligibility-status', ref.eligibilityStatus || '-');
        }

        // Reward Evidence
        const rew = ev.rewardEligibilityEvidence;
        if (rew) {
            setVal('ev-reward-status', rew.rewardStatus || '-');
            setVal('ev-reward-bounty', rew.bountyAmount ? `${rew.bountyAmount} ${rew.currency || 'USD'}` : '-');
            setVal('ev-reward-hired', rew.isHired ? 'Yes' : 'No');
            setVal('ev-reward-probation', rew.isProbationPassed ? 'Yes' : 'No');
        }

        // Ledger Transactions in HC
        const ledgerList = document.getElementById('dossier-ledger-list');
        if (ledgerList) {
            if (ev.ledgerTransactions && ev.ledgerTransactions.length > 0) {
                ledgerList.innerHTML = `
                    <table style="width: 100%; border-collapse: collapse; font-size: 0.8125rem;">
                        <thead>
                            <tr style="border-bottom: 1px solid #E2E8F0; text-align: left; color: #64748B;">
                                <th style="padding: 6px 8px;">Tx Ref</th>
                                <th style="padding: 6px 8px;">Type</th>
                                <th style="padding: 6px 8px;">Credits (HC)</th>
                                <th style="padding: 6px 8px;">Recorded</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${ev.ledgerTransactions.map(tx => `
                                <tr style="border-bottom: 1px solid #F1F5F9;">
                                    <td style="padding: 6px 8px; font-family: monospace;">${escapeHtml(tx.transactionReference)}</td>
                                    <td style="padding: 6px 8px;">${escapeHtml(tx.transactionType)}</td>
                                    <td style="padding: 6px 8px; font-weight: 600; color: #2563EB;">${escapeHtml(tx.creditQuantity)} HC</td>
                                    <td style="padding: 6px 8px;">${tx.createdAt ? new Date(tx.createdAt).toLocaleDateString() : '-'}</td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                `;
            } else {
                ledgerList.innerHTML = '<span style="color: #64748B;">No credit ledger transactions found.</span>';
            }
        }

        // Attribution Conflicts
        const conflictsList = document.getElementById('dossier-conflicts-list');
        if (conflictsList) {
            if (ev.attributionConflicts && ev.attributionConflicts.length > 0) {
                conflictsList.innerHTML = ev.attributionConflicts.map(c => `
                    <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 8px 12px; border-radius: 6px; margin-bottom: 6px;">
                        <div><strong>Conflict #${c.conflictId}</strong>: Classification: ${escapeHtml(c.classification || 'COLLISION')}</div>
                        <small style="color: #64748B;">Existing Referrer User #${c.existingReferrerUserId} vs Competing Referrer User #${c.competingReferrerUserId} | Status: ${escapeHtml(c.status)}</small>
                    </div>
                `).join('');
            } else {
                conflictsList.innerHTML = '<span style="color: #64748B;">No attribution conflicts on file.</span>';
            }
        }

        // Quarantines
        const quarList = document.getElementById('dossier-quarantine-list');
        if (quarList) {
            if (ev.quarantineDefects && ev.quarantineDefects.length > 0) {
                quarList.innerHTML = ev.quarantineDefects.map(q => `
                    <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 8px 12px; border-radius: 6px; margin-bottom: 6px;">
                        <div><strong>${escapeHtml(q.defectCategory || 'INTEGRITY_DEFECT')}</strong>: ${escapeHtml(q.defectDescription || 'Data check failed')}</div>
                        <small style="color: #64748B;">UUID: <code>${escapeHtml(q.quarantineUuid)}</code> | Remediation: ${escapeHtml(q.remediationStatus)}</small>
                    </div>
                `).join('');
            } else {
                quarList.innerHTML = '<span style="color: #64748B;">No quarantined records.</span>';
            }
        }
    }

    function renderDetailTab(detail) {
        const c = detail.investigationCase;
        if (!c) return;

        setVal('detail-objective', c.investigationObjective || 'General Operational Review');
        setVal('detail-subject-type', c.subjectType || '-');
        setVal('detail-subject-id', c.subjectId || '-');
        setVal('detail-risk-cat', c.riskCategory || 'MEDIUM');
        setVal('detail-risk-score', c.riskScore ?? 0);

        // Alerts
        const alertsList = document.getElementById('detail-alerts-list');
        if (alertsList) {
            if (detail.alerts && detail.alerts.length > 0) {
                alertsList.innerHTML = detail.alerts.map(a => `
                    <div style="padding: 8px; border-bottom: 1px solid #E2E8F0;">
                        <strong>${escapeHtml(a.title)}</strong> (${escapeHtml(a.severity)})
                        <p style="margin: 4px 0 0 0; color: #475569;">${escapeHtml(a.description || '')}</p>
                    </div>
                `).join('');
            } else {
                alertsList.innerHTML = '<span style="color: #64748B;">No alerts attached.</span>';
            }
        }

        // Decisions
        const decList = document.getElementById('detail-decisions-list');
        if (decList) {
            if (detail.decisions && detail.decisions.length > 0) {
                decList.innerHTML = detail.decisions.map(d => `
                    <div style="background: #FFFFFF; border: 1px solid #E2E8F0; padding: 10px; border-radius: 6px; margin-bottom: 8px;">
                        <div style="display: flex; justify-content: space-between; align-items: center;">
                            <strong>${escapeHtml(d.decisionType)}</strong>
                            <small style="color: #64748B;">${d.decidedAt ? new Date(d.decidedAt).toLocaleString() : ''}</small>
                        </div>
                        <p style="margin: 6px 0 0 0; color: #1E293B;">${escapeHtml(d.rationale)}</p>
                    </div>
                `).join('');
            } else {
                decList.innerHTML = '<span style="color: #64748B;">No formal decisions recorded.</span>';
            }
        }
    }

    function renderNotesTab(notes) {
        const container = document.getElementById('notes-timeline');
        if (!container) return;

        if (notes.length === 0) {
            container.innerHTML = '<div style="color: #64748B; font-size: 0.8125rem; padding: 8px 0;">No investigation notes recorded yet.</div>';
            return;
        }

        container.innerHTML = notes.map(n => `
            <div class="sa-note-card">
                <div class="sa-note-meta">
                    <strong>${escapeHtml(n.authorEmail || 'Investigator')}</strong>
                    <span>${escapeHtml(n.noteType || 'ANALYSIS')} • ${n.createdAt ? new Date(n.createdAt).toLocaleString() : ''}</span>
                </div>
                <div class="sa-note-content">${escapeHtml(n.content)}</div>
            </div>
        `).join('');
    }

    // =========================================================================
    // 3. ACTION HANDLERS: SWEEP, ASSIGN, STATUS, NOTE, DECIDE
    // =========================================================================

    async function handleRunSweep() {
        try {
            showAlert('Running deterministic risk detection sweep across authoritative tables...', 'info');
            const res = await window.ReferralInvestigationsApi.triggerRiskSweep();
            if (res && res.data) {
                const s = res.data;
                showAlert(`Sweep Complete: Scanned ${s.totalScanned} records, Flagged ${s.flaggedRiskCount} risks, Created ${s.casesCreated} new cases (${s.existingCasesSkipped} existing cases skipped).`, 'success');
                loadMetrics();
                loadCases();
            }
        } catch (err) {
            showAlert('Failed to complete risk sweep: ' + err.message, 'error');
        }
    }

    async function handleConfirmAssign() {
        if (!currentCaseRef) return;
        const userIdInput = document.getElementById('assign-user-id');
        const notesInput = document.getElementById('assign-notes');

        const userId = parseInt(userIdInput?.value, 10);
        if (!userId) {
            showAlert('Please provide a valid numeric User ID.', 'error');
            return;
        }

        try {
            await window.ReferralInvestigationsApi.assignCase(currentCaseRef, {
                assignedToUserId: userId,
                assignmentNotes: notesInput?.value.trim() || undefined
            });

            closeModal('modal-assign');
            showAlert(`Case ${currentCaseRef} successfully assigned to Reviewer #${userId}.`, 'success');
            loadDossierData(currentCaseRef);
            loadCases();
            loadMetrics();
        } catch (err) {
            showAlert('Assignment failed: ' + err.message, 'error');
        }
    }

    async function handleConfirmStatus() {
        if (!currentCaseRef) return;
        const statusSelect = document.getElementById('update-new-status');
        const reasonInput = document.getElementById('update-reason');

        const newStatus = statusSelect?.value;
        const reason = reasonInput?.value.trim();

        if (!newStatus || !reason) {
            showAlert('Please select target status and provide mandatory transition rationale.', 'error');
            return;
        }

        try {
            await window.ReferralInvestigationsApi.updateCaseStatus(currentCaseRef, {
                newStatus: newStatus,
                reason: reason
            });

            closeModal('modal-status');
            showAlert(`Case ${currentCaseRef} transitioned to ${newStatus}.`, 'success');
            loadDossierData(currentCaseRef);
            loadCases();
            loadMetrics();
        } catch (err) {
            showAlert('Status transition failed: ' + err.message, 'error');
        }
    }

    async function handleConfirmDecision() {
        if (!currentCaseRef) return;
        const typeSelect = document.getElementById('decision-type');
        const rationaleInput = document.getElementById('decision-rationale');
        const evidenceInput = document.getElementById('decision-evidence');

        const decisionType = typeSelect?.value;
        const rationale = rationaleInput?.value.trim();

        if (!decisionType || !rationale) {
            showAlert('Decision classification and rationale are required.', 'error');
            return;
        }

        try {
            await window.ReferralInvestigationsApi.recordCaseDecision(currentCaseRef, {
                decisionType: decisionType,
                rationale: rationale,
                evidenceConsidered: evidenceInput?.value.trim() || undefined
            });

            closeModal('modal-decision');
            closeDrawer();
            showAlert(`Decision ${decisionType} successfully recorded. Case resolved/dismissed.`, 'success');
            loadCases();
            loadMetrics();
        } catch (err) {
            showAlert('Recording decision failed: ' + err.message, 'error');
        }
    }

    async function handleAddNote() {
        if (!currentCaseRef) return;
        const typeSelect = document.getElementById('note-type-select');
        const contentInput = document.getElementById('note-content-input');

        const content = contentInput?.value.trim();
        if (!content) {
            showAlert('Note content cannot be empty.', 'error');
            return;
        }

        try {
            await window.ReferralInvestigationsApi.addCaseNote(currentCaseRef, {
                noteType: typeSelect?.value || 'ANALYSIS',
                content: content
            });

            if (contentInput) contentInput.value = '';
            showAlert('Investigation note added.', 'success');
            loadDossierData(currentCaseRef);
        } catch (err) {
            showAlert('Failed to add note: ' + err.message, 'error');
        }
    }

    async function handleConfirmCreate() {
        const companyIdInput = document.getElementById('create-company-id');
        const subjectTypeSelect = document.getElementById('create-subject-type');
        const referralIdInput = document.getElementById('create-referral-id');
        const prioritySelect = document.getElementById('create-priority');
        const objectiveInput = document.getElementById('create-objective');

        const companyId = parseInt(companyIdInput?.value, 10);
        const subjectType = subjectTypeSelect?.value || 'REFERRAL_SUBMISSION';
        const referralId = referralIdInput?.value ? parseInt(referralIdInput.value, 10) : undefined;
        const priority = prioritySelect?.value || 'MEDIUM';
        const objective = objectiveInput?.value.trim();

        if (!companyId || !objective) {
            showAlert('Company ID and Investigation Objective are required.', 'error');
            return;
        }

        try {
            const res = await window.ReferralInvestigationsApi.createCase({
                companyId: companyId,
                subjectType: subjectType,
                subjectId: referralId ? `REF-${referralId}` : `CO-${companyId}`,
                referralId: referralId,
                priority: priority,
                investigationObjective: objective,
                riskScore: 50,
                riskCategory: 'MEDIUM'
            });

            closeModal('modal-create');
            showAlert(`Investigation case ${res?.data?.caseReference || ''} created successfully.`, 'success');
            loadCases();
            loadMetrics();
        } catch (err) {
            showAlert('Case creation failed: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // 4. UTILITIES & MODAL HELPERS
    // =========================================================================

    function openModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.classList.add('open');
    }

    function closeModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.classList.remove('open');
    }

    function showAlert(message, type = 'info') {
        if (!alertBanner) return;
        alertBanner.style.display = 'block';
        alertBanner.textContent = message;

        if (type === 'error') {
            alertBanner.style.background = '#FEF2F2';
            alertBanner.style.border = '1px solid #FECACA';
            alertBanner.style.color = '#DC2626';
        } else if (type === 'success') {
            alertBanner.style.background = '#F0FDF4';
            alertBanner.style.border = '1px solid #BBF7D0';
            alertBanner.style.color = '#166534';
        } else {
            alertBanner.style.background = '#EFF6FF';
            alertBanner.style.border = '1px solid #BFDBFE';
            alertBanner.style.color = '#1D4ED8';
        }

        setTimeout(() => {
            if (alertBanner) alertBanner.style.display = 'none';
        }, 7000);
    }

    function getPriorityBadge(p) {
        const prio = (p || 'MEDIUM').toUpperCase();
        if (prio === 'CRITICAL') return '<span class="sa-badge sa-badge-critical">CRITICAL</span>';
        if (prio === 'HIGH') return '<span class="sa-badge sa-badge-high">HIGH</span>';
        if (prio === 'MEDIUM') return '<span class="sa-badge sa-badge-medium">MEDIUM</span>';
        return '<span class="sa-badge sa-badge-low">LOW</span>';
    }

    function getStatusBadge(s) {
        const st = (s || 'NEW').toUpperCase();
        if (st === 'NEW') return '<span class="sa-badge sa-badge-status-new">NEW</span>';
        if (st === 'ASSIGNED') return '<span class="sa-badge sa-badge-status-assigned">ASSIGNED</span>';
        if (st === 'INVESTIGATING') return '<span class="sa-badge sa-badge-status-investigating">INVESTIGATING</span>';
        if (st === 'PENDING_DECISION') return '<span class="sa-badge sa-badge-status-pending">PENDING DECISION</span>';
        if (st === 'RESOLVED') return '<span class="sa-badge sa-badge-status-resolved">RESOLVED</span>';
        if (st === 'DISMISSED') return '<span class="sa-badge sa-badge-status-dismissed">DISMISSED</span>';
        return `<span class="sa-badge">${escapeHtml(st)}</span>`;
    }

    function setVal(elementId, val) {
        const el = document.getElementById(elementId);
        if (el) el.textContent = val !== null && val !== undefined ? val : '-';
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

})();

