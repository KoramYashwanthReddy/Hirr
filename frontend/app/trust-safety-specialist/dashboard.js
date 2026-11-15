// Trust & Safety Specialist Workspace Controller (Modules 71 & 72)
import {
    // Module 71 APIs
    getTrustSafetyDashboardStats,
    getQueueInvestigations,
    searchInvestigations,
    getInvestigationById,
    registerInvestigation,
    assignInvestigator,
    transitionInvestigationStatus,
    escalateInvestigation,
    closeInvestigation,
    reopenInvestigation,
    overrideConflict,
    addInvestigationNote,
    getInvestigationNotes,
    addRelatedEntity,
    removeRelatedEntity,
    getRelatedEntities,
    addEvidenceReference,
    getEvidenceReferences,
    // Module 72 APIs
    getRecruitmentDashboardStats,
    getRecruitmentQueueInvestigations,
    searchRecruitmentInvestigations,
    getRecruitmentInvestigationById,
    getRecruitmentInvestigationByRef,
    createRecruitmentInvestigation,
    getJobInvestigationContext,
    getCompanyInvestigationContext,
    recordInvestigationFinding,
    linkRelatedInvestigation,
    getRelatedInvestigationLinks,
    removeRelatedInvestigationLink,
    recordAllegation,
    getAllegationsByInvestigationId,
    updateAllegationStatus,
    generateRiskIndicator,
    getIndicatorsByInvestigationId,
    reviewRiskIndicator,
    createRecommendation,
    getRecommendationsByInvestigationId,
    submitRecommendationForReview,
    reviewRecommendation,
    executeRecommendation,
    // Module 73 APIs
    submitMisconductReport,
    fetchMyReports,
    fetchMyReportById,
    fetchMyReportByReference,
    respondToReportInfoRequest,
    fetchMisconductDashboardStats,
    fetchMisconductQueue,
    fetchMisconductReportDetails,
    recordReportTriageDecision,
    assignMisconductReport,
    escalateMisconductReport,
    linkReportInvestigation,
    closeMisconductReport,
    requestReportInfo,
    addReportInternalNote,
    createMisconductRecommendation,
    fetchMisconductRecommendations,
    reviewMisconductRecommendation,
    executeMisconductRecommendation,
    // Module 74 APIs
    registerInvestigationEvidence,
    fetchInvestigationEvidence,
    fetchEvidenceById,
    updateEvidenceMetadata,
    changeEvidenceSensitivity,
    fetchEvidenceHistory,
    verifyEvidenceIntegrity,
    fetchEvidenceIntegrityHistory,
    createInvestigationAccessGrant,
    fetchInvestigationAccessGrants,
    revokeInvestigationAccessGrant,
    createEnforcementRecommendation,
    fetchEnforcementRecommendations,
    fetchEnforcementRecommendationsByStatus,
    fetchEnforcementRecommendationById,
    reviewEnforcementRecommendation,
    executeEnforcementAction,
    fetchEvidenceDashboardStats,
    // Module 75 APIs
    submitAppeal,
    fetchMyAppeals,
    fetchAppealById,
    withdrawAppeal,
    respondToAppealInfo,
    fetchAppealsQueue,
    assignAppealReviewer,
    declareAppealConflict,
    requestAdditionalAppealInfo,
    decideAppeal,
    executeAppealFollowUp,
    fetchRepeatAnalysis,
    fetchUnreviewedRepeatAnalyses,
    reviewRepeatAnalysis,
    fetchTrustSafetyAuditOverview,
    generateAuditReportExport,
    downloadAuditReportDirect
} from './dashboard.api.js';

let currentMode = 'RESTRICTED'; // 'RESTRICTED', 'RECRUITMENT', 'MISCONDUCT', 'EVIDENCE', or 'APPEALS'
let currentQueue = 'UNASSIGNED';
let currentRecQueue = 'UNASSIGNED';
let currentMcrQueue = 'ALL_REPORTS';
let currentEvdQueue = 'ALL';
let currentAppealsQueue = 'ALL_APPEALS';
let currentInvestigationId = null;
let currentRecruitmentInvestigation = null;
let currentIndicatorIdToReview = null;
let currentRecommendationIdToReview = null;
let currentMcrReportId = null;
let currentMcrPage = 0;
let currentMcrTotalPages = 1;
let currentEvidenceId = null;
let currentEnforcementActionId = null;
let currentAppealId = null;
let currentRepeatRecordId = null;

document.addEventListener('DOMContentLoaded', async () => {
    initNavigation();
    initModeSwitcher();
    initEventListeners();
    await refreshDashboard();
});

function initNavigation() {
    const logoutBtn = document.getElementById('btn-support-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('token');
            window.location.href = '/login';
        });
    }
}

function initModeSwitcher() {
    const tabRestricted = document.getElementById('tab-mode-restricted');
    const tabRecruitment = document.getElementById('tab-mode-recruitment');
    const tabMisconduct = document.getElementById('tab-mode-misconduct');
    const tabEvidence = document.getElementById('tab-mode-evidence');
    const tabAppeals = document.getElementById('tab-mode-appeals');
    const secRestricted = document.getElementById('section-restricted-vault');
    const secRecruitment = document.getElementById('section-recruitment-integrity');
    const secMisconduct = document.getElementById('section-misconduct-triage');
    const secEvidence = document.getElementById('section-evidence-enforcement');
    const secAppeals = document.getElementById('section-appeals-audit');

    tabRestricted?.addEventListener('click', async () => {
        tabRestricted.classList.add('active');
        tabRecruitment?.classList.remove('active');
        tabMisconduct?.classList.remove('active');
        tabEvidence?.classList.remove('active');
        tabAppeals?.classList.remove('active');
        if (secRestricted) secRestricted.style.display = 'block';
        if (secRecruitment) secRecruitment.style.display = 'none';
        if (secMisconduct) secMisconduct.style.display = 'none';
        if (secEvidence) secEvidence.style.display = 'none';
        if (secAppeals) secAppeals.style.display = 'none';
        currentMode = 'RESTRICTED';
        await refreshDashboard();
    });

    tabRecruitment?.addEventListener('click', async () => {
        tabRecruitment.classList.add('active');
        tabRestricted?.classList.remove('active');
        tabMisconduct?.classList.remove('active');
        tabEvidence?.classList.remove('active');
        tabAppeals?.classList.remove('active');
        if (secRestricted) secRestricted.style.display = 'none';
        if (secRecruitment) secRecruitment.style.display = 'block';
        if (secMisconduct) secMisconduct.style.display = 'none';
        if (secEvidence) secEvidence.style.display = 'none';
        if (secAppeals) secAppeals.style.display = 'none';
        currentMode = 'RECRUITMENT';
        await refreshRecruitmentDashboard();
    });

    tabMisconduct?.addEventListener('click', async () => {
        tabMisconduct.classList.add('active');
        tabRestricted?.classList.remove('active');
        tabRecruitment?.classList.remove('active');
        tabEvidence?.classList.remove('active');
        tabAppeals?.classList.remove('active');
        if (secRestricted) secRestricted.style.display = 'none';
        if (secRecruitment) secRecruitment.style.display = 'none';
        if (secMisconduct) secMisconduct.style.display = 'block';
        if (secEvidence) secEvidence.style.display = 'none';
        if (secAppeals) secAppeals.style.display = 'none';
        currentMode = 'MISCONDUCT';
        await refreshMisconductDashboard();
        await loadMisconductReports();
    });

    tabEvidence?.addEventListener('click', async () => {
        tabEvidence.classList.add('active');
        tabRestricted?.classList.remove('active');
        tabRecruitment?.classList.remove('active');
        tabMisconduct?.classList.remove('active');
        tabAppeals?.classList.remove('active');
        if (secRestricted) secRestricted.style.display = 'none';
        if (secRecruitment) secRecruitment.style.display = 'none';
        if (secMisconduct) secMisconduct.style.display = 'none';
        if (secEvidence) secEvidence.style.display = 'block';
        if (secAppeals) secAppeals.style.display = 'none';
        currentMode = 'EVIDENCE';
        await refreshEvidenceDashboard();
        await loadEvidenceQueue();
    });

    tabAppeals?.addEventListener('click', async () => {
        tabAppeals.classList.add('active');
        tabRestricted?.classList.remove('active');
        tabRecruitment?.classList.remove('active');
        tabMisconduct?.classList.remove('active');
        tabEvidence?.classList.remove('active');
        if (secRestricted) secRestricted.style.display = 'none';
        if (secRecruitment) secRecruitment.style.display = 'none';
        if (secMisconduct) secMisconduct.style.display = 'none';
        if (secEvidence) secEvidence.style.display = 'none';
        if (secAppeals) secAppeals.style.display = 'block';
        currentMode = 'APPEALS';
        await refreshAppealsAuditDashboard();
        await loadAppealsQueue();
    });
}

function initEventListeners() {
    // Mode 1: Module 71 Queue Tabs
    const queueTabs = document.querySelectorAll('#section-restricted-vault .queue-tab');
    queueTabs.forEach(tab => {
        tab.addEventListener('click', async (e) => {
            queueTabs.forEach(t => t.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentQueue = e.currentTarget.getAttribute('data-queue');
            await loadInvestigations();
        });
    });

    // Mode 1 Filters
    document.getElementById('btn-refresh-investigations')?.addEventListener('click', loadInvestigations);
    document.getElementById('select-investigation-category')?.addEventListener('change', loadInvestigations);
    document.getElementById('select-investigation-severity')?.addEventListener('change', loadInvestigations);
    document.getElementById('select-investigation-status')?.addEventListener('change', loadInvestigations);
    document.getElementById('input-investigation-search')?.addEventListener('keyup', (e) => {
        if (e.key === 'Enter') loadInvestigations();
    });

    // Mode 2: Module 72 Recruitment Queue Tabs
    const recQueueTabs = document.querySelectorAll('.rec-queue-tab');
    recQueueTabs.forEach(tab => {
        tab.addEventListener('click', async (e) => {
            recQueueTabs.forEach(t => t.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentRecQueue = e.currentTarget.getAttribute('data-rec-queue');
            await loadRecruitmentInvestigations();
        });
    });

    // Mode 2 Filters
    document.getElementById('btn-refresh-rec-investigations')?.addEventListener('click', loadRecruitmentInvestigations);
    document.getElementById('select-rec-subtype')?.addEventListener('change', loadRecruitmentInvestigations);
    document.getElementById('select-rec-finding')?.addEventListener('change', loadRecruitmentInvestigations);
    document.getElementById('input-rec-search')?.addEventListener('keyup', (e) => {
        if (e.key === 'Enter') loadRecruitmentInvestigations();
    });

    // Drawer Close
    document.getElementById('btn-close-inv-drawer')?.addEventListener('click', closeInvestigationDrawer);

    // Context Drawers Close
    document.getElementById('btn-close-job-ctx')?.addEventListener('click', () => {
        document.getElementById('drawer-job-context').style.display = 'none';
    });
    document.getElementById('btn-close-comp-ctx')?.addEventListener('click', () => {
        document.getElementById('drawer-company-context').style.display = 'none';
    });

    // Mode 1 Modals
    setupModule71Modals();

    // Mode 2 Modals
    setupModule72Modals();

    // Mode 3: Module 73 Event Listeners & Modals
    setupModule73EventListeners();

    // Mode 4: Module 74 Event Listeners & Modals
    setupModule74EventListeners();

    // Mode 5: Module 75 Event Listeners & Modals
    setupModule75EventListeners();
}

function setupModule71Modals() {
    const regModal = document.getElementById('modal-register-investigation');
    document.getElementById('btn-open-register-investigation')?.addEventListener('click', () => regModal.style.display = 'flex');
    document.getElementById('btn-close-register-modal')?.addEventListener('click', () => regModal.style.display = 'none');
    document.getElementById('btn-cancel-register')?.addEventListener('click', () => regModal.style.display = 'none');
    document.getElementById('form-register-investigation')?.addEventListener('submit', handleRegisterSubmit);

    // Assign modal
    const assignModal = document.getElementById('modal-assign-investigator');
    document.getElementById('btn-action-assign')?.addEventListener('click', () => assignModal.style.display = 'flex');
    document.getElementById('btn-close-assign-modal')?.addEventListener('click', () => assignModal.style.display = 'none');
    document.getElementById('btn-cancel-assign')?.addEventListener('click', () => assignModal.style.display = 'none');
    document.getElementById('form-assign-investigator')?.addEventListener('submit', handleAssignSubmit);

    // Transition modal
    const transModal = document.getElementById('modal-transition-status');
    document.getElementById('btn-action-transition')?.addEventListener('click', () => transModal.style.display = 'flex');
    document.getElementById('btn-close-transition-modal')?.addEventListener('click', () => transModal.style.display = 'none');
    document.getElementById('btn-cancel-transition')?.addEventListener('click', () => transModal.style.display = 'none');
    document.getElementById('form-transition-status')?.addEventListener('submit', handleTransitionSubmit);

    // Escalate modal
    const escModal = document.getElementById('modal-escalate-investigation');
    document.getElementById('btn-action-escalate')?.addEventListener('click', () => escModal.style.display = 'flex');
    document.getElementById('btn-close-escalate-modal')?.addEventListener('click', () => escModal.style.display = 'none');
    document.getElementById('btn-cancel-escalate')?.addEventListener('click', () => escModal.style.display = 'none');
    document.getElementById('form-escalate-investigation')?.addEventListener('submit', handleEscalateSubmit);

    // Close case modal
    const closeCaseModal = document.getElementById('modal-close-investigation');
    document.getElementById('btn-action-close')?.addEventListener('click', () => closeCaseModal.style.display = 'flex');
    document.getElementById('btn-close-case-modal')?.addEventListener('click', () => closeCaseModal.style.display = 'none');
    document.getElementById('btn-cancel-close-modal')?.addEventListener('click', () => closeCaseModal.style.display = 'none');
    document.getElementById('form-close-investigation')?.addEventListener('submit', handleCloseCaseSubmit);

    // Reopen & override buttons
    document.getElementById('btn-action-reopen')?.addEventListener('click', handleReopenSubmit);
    document.getElementById('btn-action-override')?.addEventListener('click', handleOverrideConflict);

    // Notes modal
    const noteModal = document.getElementById('modal-add-note');
    document.getElementById('btn-open-add-note')?.addEventListener('click', () => noteModal.style.display = 'flex');
    document.getElementById('btn-close-note-modal')?.addEventListener('click', () => noteModal.style.display = 'none');
    document.getElementById('btn-cancel-note')?.addEventListener('click', () => noteModal.style.display = 'none');
    document.getElementById('form-add-note')?.addEventListener('submit', handleAddNoteSubmit);

    // Entities modal
    const entityModal = document.getElementById('modal-add-entity');
    document.getElementById('btn-open-add-entity')?.addEventListener('click', () => entityModal.style.display = 'flex');
    document.getElementById('btn-close-entity-modal')?.addEventListener('click', () => entityModal.style.display = 'none');
    document.getElementById('btn-cancel-entity')?.addEventListener('click', () => entityModal.style.display = 'none');
    document.getElementById('form-add-entity')?.addEventListener('submit', handleAddEntitySubmit);

    // Evidence modal
    const evidenceModal = document.getElementById('modal-add-evidence');
    document.getElementById('btn-open-add-evidence')?.addEventListener('click', () => evidenceModal.style.display = 'flex');
    document.getElementById('btn-close-evidence-modal')?.addEventListener('click', () => evidenceModal.style.display = 'none');
    document.getElementById('btn-cancel-evidence')?.addEventListener('click', () => evidenceModal.style.display = 'none');
    document.getElementById('form-add-evidence')?.addEventListener('submit', handleAddEvidenceSubmit);
}

function setupModule72Modals() {
    // Register Recruitment Investigation modal
    const recRegModal = document.getElementById('modal-register-rec-investigation');
    document.getElementById('btn-open-register-rec-investigation')?.addEventListener('click', () => recRegModal.style.display = 'flex');
    document.getElementById('btn-close-rec-register-modal')?.addEventListener('click', () => recRegModal.style.display = 'none');
    document.getElementById('btn-cancel-rec-register')?.addEventListener('click', () => recRegModal.style.display = 'none');
    document.getElementById('check-rec-payment-requested')?.addEventListener('change', (e) => {
        document.getElementById('row-payment-details').style.display = e.target.checked ? 'grid' : 'none';
    });
    document.getElementById('form-register-rec-investigation')?.addEventListener('submit', handleRegisterRecruitmentSubmit);

    // Add Allegation modal
    const allegationModal = document.getElementById('modal-add-allegation');
    document.getElementById('btn-open-add-allegation')?.addEventListener('click', () => allegationModal.style.display = 'flex');
    document.getElementById('btn-close-allegation-modal')?.addEventListener('click', () => allegationModal.style.display = 'none');
    document.getElementById('btn-cancel-allegation')?.addEventListener('click', () => allegationModal.style.display = 'none');
    document.getElementById('check-allegation-payment')?.addEventListener('change', (e) => {
        document.getElementById('row-modal-payment-fields').style.display = e.target.checked ? 'grid' : 'none';
    });
    document.getElementById('form-add-allegation')?.addEventListener('submit', handleAddAllegationSubmit);

    // Review Risk Indicator modal
    const indModal = document.getElementById('modal-review-indicator');
    document.getElementById('btn-close-indicator-modal')?.addEventListener('click', () => indModal.style.display = 'none');
    document.getElementById('btn-cancel-indicator-review')?.addEventListener('click', () => indModal.style.display = 'none');
    document.getElementById('form-review-indicator')?.addEventListener('submit', handleReviewIndicatorSubmit);

    // Add Recommendation modal
    const recModal = document.getElementById('modal-add-recommendation');
    document.getElementById('btn-open-add-recommendation')?.addEventListener('click', () => recModal.style.display = 'flex');
    document.getElementById('btn-close-rec-modal')?.addEventListener('click', () => recModal.style.display = 'none');
    document.getElementById('btn-cancel-recommendation')?.addEventListener('click', () => recModal.style.display = 'none');
    document.getElementById('form-add-recommendation')?.addEventListener('submit', handleAddRecommendationSubmit);

    // Review Recommendation modal
    const reviewRecModal = document.getElementById('modal-review-recommendation');
    document.getElementById('btn-close-review-rec-modal')?.addEventListener('click', () => reviewRecModal.style.display = 'none');
    document.getElementById('btn-cancel-review-rec')?.addEventListener('click', () => reviewRecModal.style.display = 'none');
    document.getElementById('form-review-recommendation')?.addEventListener('submit', handleReviewRecommendationSubmit);

    // Record Finding modal
    const findingModal = document.getElementById('modal-record-finding');
    document.getElementById('btn-record-final-finding')?.addEventListener('click', () => findingModal.style.display = 'flex');
    document.getElementById('btn-close-finding-modal')?.addEventListener('click', () => findingModal.style.display = 'none');
    document.getElementById('btn-cancel-finding')?.addEventListener('click', () => findingModal.style.display = 'none');
    document.getElementById('form-record-finding')?.addEventListener('submit', handleRecordFindingSubmit);

    // Link Related Investigation modal
    const linkModal = document.getElementById('modal-link-investigation');
    document.getElementById('btn-open-link-investigation')?.addEventListener('click', () => linkModal.style.display = 'flex');
    document.getElementById('btn-close-link-modal')?.addEventListener('click', () => linkModal.style.display = 'none');
    document.getElementById('btn-cancel-link-inv')?.addEventListener('click', () => linkModal.style.display = 'none');
    document.getElementById('form-link-investigation')?.addEventListener('submit', handleLinkInvestigationSubmit);

    // Job / Company Context view triggers in detail drawer
    document.getElementById('btn-view-job-context')?.addEventListener('click', async () => {
        if (currentRecruitmentInvestigation?.targetJobId) {
            await openJobContextDrawer(currentRecruitmentInvestigation.targetJobId);
        }
    });
    document.getElementById('btn-view-company-context')?.addEventListener('click', async () => {
        if (currentRecruitmentInvestigation?.targetCompanyId) {
            await openCompanyContextDrawer(currentRecruitmentInvestigation.targetCompanyId);
        }
    });
}

// --------------------------------------------------------------------------
// MODULE 71 DASHBOARD LOGIC
// --------------------------------------------------------------------------

async function refreshDashboard() {
    try {
        const stats = await getTrustSafetyDashboardStats();
        document.getElementById('metric-tsi-open').textContent = stats.openInvestigationsCount || 0;
        document.getElementById('metric-tsi-critical').textContent = stats.criticalSeverityCount || 0;
        document.getElementById('metric-tsi-overdue').textContent = stats.overdueInvestigationsCount || 0;
        document.getElementById('metric-tsi-awaiting').textContent = stats.awaitingReviewCount || 0;
        document.getElementById('metric-tsi-escalated').textContent = stats.escalatedCasesCount || 0;
        document.getElementById('metric-tsi-closed').textContent = stats.closedInvestigationsCount || 0;
        await loadInvestigations();
    } catch (err) {
        console.error('Error refreshing Module 71 dashboard:', err);
    }
}

async function loadInvestigations() {
    const tbody = document.getElementById('table-investigations-body');
    tbody.innerHTML = '<tr><td colspan="10" style="text-align:center;padding:24px;color:#94a3b8;">Loading confidential investigations...</td></tr>';

    try {
        const category = document.getElementById('select-investigation-category')?.value;
        const severity = document.getElementById('select-investigation-severity')?.value;
        const status = document.getElementById('select-investigation-status')?.value;
        const query = document.getElementById('input-investigation-search')?.value?.trim();

        let data;
        if (category !== 'ALL' || severity !== 'ALL' || status !== 'ALL' || query) {
            data = await searchInvestigations({ category, severity, status, query });
        } else {
            data = await getQueueInvestigations(currentQueue);
        }

        const items = data.content || data || [];
        if (!items.length) {
            tbody.innerHTML = '<tr><td colspan="10" style="text-align:center;padding:24px;color:#64748b;">No investigations found in this queue.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(inv => `
            <tr>
                <td><strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(inv.reference || '')}</strong></td>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(inv.title || '')}</div>
                    <div style="font-size: 11px; color: #94a3b8; max-width: 300px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(inv.summary || '')}</div>
                </td>
                <td><span class="ticket-badge-pill">${escapeHtml(inv.category || '')}</span></td>
                <td><span class="ticket-badge-pill" style="${getSeverityStyle(inv.severity)}">${escapeHtml(inv.severity || '')}</span></td>
                <td><span class="ticket-badge-pill">${escapeHtml(inv.priority || '')}</span></td>
                <td><span class="ticket-badge-pill">${escapeHtml(inv.status || '')}</span></td>
                <td><span class="ticket-badge-pill" style="border: 1px solid #ef4444; color: #ef4444;">${escapeHtml(inv.confidentialityLevel || '')}</span></td>
                <td style="font-size: 11px; color: #cbd5e1;">${escapeHtml(inv.assignedInvestigatorName || 'Unassigned')}</td>
                <td style="font-size: 11px; color: #94a3b8;">${formatDate(inv.dueDate)}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-inv" data-id="${inv.id}" style="padding: 3px 8px; font-size: 11px;">Inspect</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-inspect-inv').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.getAttribute('data-id');
                openInvestigationDrawer(id);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align:center;padding:24px;color:#ef4444;">Error loading investigations: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// --------------------------------------------------------------------------
// MODULE 72 RECRUITMENT LOGIC
// --------------------------------------------------------------------------

async function refreshRecruitmentDashboard() {
    try {
        const stats = await getRecruitmentDashboardStats();
        document.getElementById('metric-rec-fraud-jobs').textContent = stats.fraudulentJobCasesCount || 0;
        document.getElementById('metric-rec-susp-companies').textContent = stats.suspiciousCompanyCasesCount || 0;
        document.getElementById('metric-rec-scams').textContent = stats.recruitmentScamCasesCount || 0;
        document.getElementById('metric-rec-offer-fraud').textContent = stats.employmentOfferFraudCount || 0;
        document.getElementById('metric-rec-active-indicators').textContent = stats.activeRiskIndicatorsCount || 0;
        document.getElementById('metric-rec-pending-recs').textContent = stats.pendingProtectiveActionsCount || 0;
        await loadRecruitmentInvestigations();
    } catch (err) {
        console.error('Error refreshing recruitment stats:', err);
    }
}

async function loadRecruitmentInvestigations() {
    const tbody = document.getElementById('table-rec-investigations-body');
    tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#94a3b8;">Loading recruitment integrity cases...</td></tr>';

    try {
        const subType = document.getElementById('select-rec-subtype')?.value;
        const finalFinding = document.getElementById('select-rec-finding')?.value;

        let data;
        if (subType !== 'ALL' || finalFinding !== 'ALL') {
            data = await searchRecruitmentInvestigations({ subType, finalFinding });
        } else {
            data = await getRecruitmentQueueInvestigations(currentRecQueue);
        }

        const items = data.content || data || [];
        if (!items.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#64748b;">No recruitment cases in this queue.</td></tr>';
            return;
        }

        tbody.innerHTML = items.map(inv => {
            const hasJob = !!inv.targetJobId;
            const hasComp = !!inv.targetCompanyId;
            return `
                <tr>
                    <td>
                        <strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(inv.investigationReference || '')}</strong>
                    </td>
                    <td>
                        <span class="rec-badge rec-badge-fraud">${escapeHtml(inv.investigationSubType || 'RECRUITMENT')}</span>
                    </td>
                    <td>
                        <div style="font-size: 12px; font-weight: 600; color: #f8fafc;">
                            ${hasJob ? `Job #${inv.targetJobId}: ${escapeHtml(inv.jobSnapshotTitle || 'Untitled')}` : 'No Job Target'}
                        </div>
                        <div style="font-size: 11px; color: #94a3b8;">
                            ${hasComp ? `Company #${inv.targetCompanyId}: ${escapeHtml(inv.jobSnapshotCompanyName || 'Unknown')}` : ''}
                        </div>
                    </td>
                    <td>
                        ${inv.allegationCount > 0 ? `<span class="rec-badge rec-badge-warning">Reports Logged</span>` : '<span style="color:#64748b;font-size:11px;">None</span>'}
                    </td>
                    <td>
                        <span class="ticket-badge-pill">${inv.allegationCount || 0}</span>
                    </td>
                    <td>
                        <span class="ticket-badge-pill" style="${inv.activeRiskIndicatorCount > 0 ? 'color: #38bdf8; border: 1px solid #38bdf8;' : ''}">${inv.activeRiskIndicatorCount || 0} active</span>
                    </td>
                    <td>
                        <span class="rec-badge ${getFindingBadgeClass(inv.finalFinding)}">${escapeHtml(inv.finalFinding || 'INCONCLUSIVE')}</span>
                    </td>
                    <td>
                        <div style="display: flex; gap: 4px;">
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-rec" data-ref="${inv.investigationReference}" style="padding: 3px 6px; font-size: 11px;">Inspect</button>
                            ${hasJob ? `<button type="button" class="ticket-btn ticket-btn-secondary btn-quick-job" data-jobid="${inv.targetJobId}" style="padding: 3px 6px; font-size: 11px; color: #38bdf8;">Job</button>` : ''}
                            ${hasComp ? `<button type="button" class="ticket-btn ticket-btn-secondary btn-quick-comp" data-compid="${inv.targetCompanyId}" style="padding: 3px 6px; font-size: 11px; color: #f97316;">Co</button>` : ''}
                        </div>
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-inspect-rec').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const ref = e.currentTarget.getAttribute('data-ref');
                await openRecruitmentInvestigationByRef(ref);
            });
        });

        tbody.querySelectorAll('.btn-quick-job').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const jobId = e.currentTarget.getAttribute('data-jobid');
                await openJobContextDrawer(jobId);
            });
        });

        tbody.querySelectorAll('.btn-quick-comp').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const compId = e.currentTarget.getAttribute('data-compid');
                await openCompanyContextDrawer(compId);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:24px;color:#ef4444;">Error loading recruitment cases: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// --------------------------------------------------------------------------
// INVESTIGATION DRAWER (COMBINED 71 & 72)
// --------------------------------------------------------------------------

async function openInvestigationDrawer(id) {
    currentInvestigationId = id;
    const drawer = document.getElementById('drawer-investigation-detail');
    drawer.style.display = 'flex';

    try {
        const inv = await getInvestigationById(id);
        renderInvestigationDetail(inv);

        // Check if there is recruitment integrity context
        if (inv.category === 'RECRUITMENT_INTEGRITY') {
            try {
                const rec = await getRecruitmentInvestigationById(inv.id);
                currentRecruitmentInvestigation = rec;
                renderRecruitmentPanel(rec);
            } catch {
                document.getElementById('panel-recruitment-context').style.display = 'none';
            }
        } else {
            document.getElementById('panel-recruitment-context').style.display = 'none';
        }

        await loadNotes(id);
        await loadEntities(id);
        await loadEvidence(id);
    } catch (err) {
        alert(`Error opening investigation: ${err.message}`);
    }
}

async function openRecruitmentInvestigationByRef(reference) {
    try {
        const rec = await getRecruitmentInvestigationByRef(reference);
        currentRecruitmentInvestigation = rec;
        openInvestigationDrawer(rec.investigationId);
    } catch (err) {
        alert(`Error loading recruitment investigation: ${err.message}`);
    }
}

function renderInvestigationDetail(inv) {
    document.getElementById('detail-inv-ref').textContent = inv.reference || 'TSI-2026-0000';
    document.getElementById('detail-inv-title').textContent = inv.title || 'Untitled Case';
    document.getElementById('detail-inv-summary').textContent = inv.summary || 'No summary provided.';

    const badges = document.getElementById('detail-inv-badges');
    badges.innerHTML = `
        <span class="ticket-badge-pill">${escapeHtml(inv.category || '')}</span>
        <span class="ticket-badge-pill" style="${getSeverityStyle(inv.severity)}">${escapeHtml(inv.severity || '')}</span>
        <span class="ticket-badge-pill">${escapeHtml(inv.priority || '')}</span>
        <span class="ticket-badge-pill">${escapeHtml(inv.status || '')}</span>
        <span class="ticket-badge-pill" style="border: 1px solid #ef4444; color: #ef4444;">${escapeHtml(inv.confidentialityLevel || '')}</span>
    `;

    // Conflict banner
    const conflictBanner = document.getElementById('banner-conflict-alert');
    const overrideBtn = document.getElementById('btn-action-override');
    if (inv.conflictOfInterestFlagged) {
        conflictBanner.style.display = 'block';
        document.getElementById('banner-conflict-details').textContent = inv.conflictReason || 'Conflict flagged by security policy.';
        if (overrideBtn) overrideBtn.style.display = 'inline-block';
    } else {
        conflictBanner.style.display = 'none';
        if (overrideBtn) overrideBtn.style.display = 'none';
    }
}

function renderRecruitmentPanel(rec) {
    const panel = document.getElementById('panel-recruitment-context');
    panel.style.display = 'block';

    document.getElementById('detail-rec-subtype').textContent = rec.investigationSubType || 'RECRUITMENT';

    // Target Job snapshot
    const btnJob = document.getElementById('btn-view-job-context');
    if (rec.targetJobId) {
        btnJob.style.display = 'inline-block';
        document.getElementById('detail-rec-job-title').textContent = rec.jobSnapshotTitle || `Job #${rec.targetJobId}`;
        document.getElementById('detail-rec-job-meta').textContent = `${rec.jobSnapshotLocation || 'Location N/A'} • ${rec.jobSnapshotStatus || 'Status N/A'} • ${rec.jobSnapshotCompensation || 'Comp N/A'}`;
    } else {
        btnJob.style.display = 'none';
        document.getElementById('detail-rec-job-title').textContent = 'None';
        document.getElementById('detail-rec-job-meta').textContent = '';
    }

    // Target Company snapshot
    const btnComp = document.getElementById('btn-view-company-context');
    if (rec.targetCompanyId) {
        btnComp.style.display = 'inline-block';
        document.getElementById('detail-rec-company-name').textContent = rec.jobSnapshotCompanyName || `Company #${rec.targetCompanyId}`;
        document.getElementById('detail-rec-company-meta').textContent = `Domain: ${rec.companySnapshotDomain || 'None'} • Verification: ${rec.companySnapshotVerificationStatus || 'UNVERIFIED'}`;
    } else {
        btnComp.style.display = 'none';
        document.getElementById('detail-rec-company-name').textContent = 'None';
        document.getElementById('detail-rec-company-meta').textContent = '';
    }

    // Final Finding
    document.getElementById('detail-rec-final-finding').textContent = rec.finalFinding || 'INCONCLUSIVE';
    document.getElementById('detail-rec-final-finding').className = `rec-badge ${getFindingBadgeClass(rec.finalFinding)}`;
    document.getElementById('detail-rec-finding-rationale').textContent = rec.findingRationale || 'No finding recorded yet.';
    document.getElementById('detail-rec-followup-notes').textContent = rec.followUpNotes ? `Follow-up: ${rec.followUpNotes}` : '';

    loadRecruitmentAllegations(rec.id);
    loadRecruitmentIndicators(rec.id);
    loadRecruitmentRecommendations(rec.id);
    loadRecruitmentRelatedLinks(rec.id);
}

function closeInvestigationDrawer() {
    document.getElementById('drawer-investigation-detail').style.display = 'none';
    currentInvestigationId = null;
    currentRecruitmentInvestigation = null;
}

// --------------------------------------------------------------------------
// RECRUITMENT SUB-COMPONENTS (ALLEGATIONS, INDICATORS, RECS, LINKS)
// --------------------------------------------------------------------------

async function loadRecruitmentAllegations(recId) {
    const container = document.getElementById('container-rec-allegations');
    const countEl = document.getElementById('count-rec-allegations');
    try {
        const allegations = await getAllegationsByInvestigationId(recId);
        countEl.textContent = allegations.length;
        if (!allegations.length) {
            container.innerHTML = '<span style="color: #64748b;">No allegations recorded.</span>';
            return;
        }

        container.innerHTML = allegations.map(a => `
            <div style="background: #1e293b; padding: 10px; border-radius: 4px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between; align-items: center;">
                    <div style="display: flex; align-items: center; gap: 6px;">
                        <span class="rec-badge rec-badge-fraud">${escapeHtml(a.allegationCategory)}</span>
                        <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(a.verificationStatus)}</span>
                    </div>
                    <div style="display: flex; gap: 4px;">
                        ${a.verificationStatus === 'UNVERIFIED' ? `
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-verify-allegation" data-id="${a.id}" data-status="SUBSTANTIATED" style="font-size: 10px; padding: 2px 6px; color: #10b981;">Substantiate</button>
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-verify-allegation" data-id="${a.id}" data-status="DISMISSED" style="font-size: 10px; padding: 2px 6px; color: #94a3b8;">Dismiss</button>
                        ` : ''}
                    </div>
                </div>
                <p style="margin: 6px 0 0 0; color: #cbd5e1; font-size: 12px;">${escapeHtml(a.allegationSummary || '')}</p>
                ${a.paymentRequested ? `
                    <div style="margin-top: 4px; font-size: 11px; color: #fca5a5;">
                        💰 Payment Demanded: <strong>${a.reportedAmount ? a.reportedAmount + ' ' + (a.currency || 'USD') : 'Unspecified'}</strong>
                        ${a.paymentPurpose ? ` • Purpose: ${escapeHtml(a.paymentPurpose)}` : ''}
                        ${a.paymentDestination ? ` • Destination: <code>${escapeHtml(a.paymentDestination)}</code>` : ''}
                    </div>
                ` : ''}
            </div>
        `).join('');

        container.querySelectorAll('.btn-verify-allegation').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const algId = e.currentTarget.getAttribute('data-id');
                const newStatus = e.currentTarget.getAttribute('data-status');
                try {
                    await updateAllegationStatus(recId, algId, { verificationStatus: newStatus });
                    await loadRecruitmentAllegations(recId);
                } catch (err) {
                    alert(`Error updating allegation: ${err.message}`);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<span style="color:#ef4444;">Error loading allegations: ${escapeHtml(err.message)}</span>`;
    }
}

async function loadRecruitmentIndicators(recId) {
    const container = document.getElementById('container-rec-indicators');
    const countEl = document.getElementById('count-rec-indicators');
    try {
        const indicators = await getIndicatorsByInvestigationId(recId);
        countEl.textContent = indicators.length;
        if (!indicators.length) {
            container.innerHTML = '<span style="color: #64748b;">No risk indicators triggered.</span>';
            return;
        }

        container.innerHTML = indicators.map(ind => `
            <div style="background: #1e293b; padding: 10px; border-radius: 4px; border: 1px solid #334155; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <div style="display: flex; align-items: center; gap: 6px;">
                        <span class="rec-badge rec-badge-info">${escapeHtml(ind.indicatorType)}</span>
                        <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(ind.status)}</span>
                    </div>
                    <div style="font-size: 12px; color: #f8fafc; font-weight: 500; margin-top: 4px;">${escapeHtml(ind.indicatorName)}</div>
                    <div style="font-size: 11px; color: #94a3b8; margin-top: 2px;">${escapeHtml(ind.plainLanguageReason || '')}</div>
                </div>
                <div>
                    ${ind.status === 'ACTIVE' ? `
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-review-ind" data-id="${ind.id}" style="font-size: 11px; padding: 4px 8px;">Review</button>
                    ` : `
                        <span style="font-size: 10px; color: #64748b;">Reviewed</span>
                    `}
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-review-ind').forEach(btn => {
            btn.addEventListener('click', (e) => {
                currentIndicatorIdToReview = e.currentTarget.getAttribute('data-id');
                document.getElementById('modal-review-indicator').style.display = 'flex';
            });
        });
    } catch (err) {
        container.innerHTML = `<span style="color:#ef4444;">Error loading risk indicators: ${escapeHtml(err.message)}</span>`;
    }
}

async function loadRecruitmentRecommendations(recId) {
    const container = document.getElementById('container-rec-recommendations');
    const countEl = document.getElementById('count-rec-recommendations');
    try {
        const recs = await getRecommendationsByInvestigationId(recId);
        countEl.textContent = recs.length;
        if (!recs.length) {
            container.innerHTML = '<span style="color: #64748b;">No protective recommendations proposed.</span>';
            return;
        }

        container.innerHTML = recs.map(r => `
            <div style="background: #1e293b; padding: 10px; border-radius: 4px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between; align-items: center;">
                    <div style="display: flex; align-items: center; gap: 6px;">
                        <span class="rec-badge" style="background: rgba(168, 85, 247, 0.2); color: #c084fc; border: 1px solid #a855f7;">${escapeHtml(r.recommendationType)}</span>
                        <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(r.status)}</span>
                    </div>
                    <div style="display: flex; gap: 4px;">
                        ${r.status === 'DRAFT' ? `
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-submit-rec" data-id="${r.id}" style="font-size: 10px; padding: 2px 6px;">Submit for Review</button>
                        ` : ''}
                        ${r.status === 'SUBMITTED_FOR_REVIEW' ? `
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-review-rec" data-id="${r.id}" style="font-size: 10px; padding: 2px 6px; color: #34d399;">Authorize Review</button>
                        ` : ''}
                        ${r.status === 'APPROVED' ? `
                            <button type="button" class="ticket-btn ticket-btn-primary btn-execute-rec" data-id="${r.id}" style="font-size: 10px; padding: 2px 6px; background: #dc2626; border-color: #b91c1c;">Execute Action</button>
                        ` : ''}
                    </div>
                </div>
                <div style="font-size: 12px; color: #cbd5e1; margin-top: 6px;">${escapeHtml(r.rationale || '')}</div>
                <div style="font-size: 11px; color: #94a3b8; margin-top: 4px;">
                    Target: ${escapeHtml(r.targetEntityType)} #${escapeHtml(r.targetEntityId)}
                    ${r.reviewDecisionNotes ? ` • Decision Notes: ${escapeHtml(r.reviewDecisionNotes)}` : ''}
                    ${r.executionOutcome ? ` • Execution: ${escapeHtml(r.executionOutcome)}` : ''}
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-submit-rec').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const recActionId = e.currentTarget.getAttribute('data-id');
                try {
                    await submitRecommendationForReview(recId, recActionId);
                    await loadRecruitmentRecommendations(recId);
                } catch (err) {
                    alert(`Error submitting recommendation: ${err.message}`);
                }
            });
        });

        container.querySelectorAll('.btn-review-rec').forEach(btn => {
            btn.addEventListener('click', (e) => {
                currentRecommendationIdToReview = e.currentTarget.getAttribute('data-id');
                document.getElementById('modal-review-recommendation').style.display = 'flex';
            });
        });

        container.querySelectorAll('.btn-execute-rec').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const recActionId = e.currentTarget.getAttribute('data-id');
                if (confirm('Are you sure you want to execute this authorized protective action?')) {
                    try {
                        await executeRecommendation(recId, recActionId, { executionNotes: 'Executed via Trust & Safety Specialist workspace.' });
                        alert('Protective action executed successfully.');
                        await loadRecruitmentRecommendations(recId);
                    } catch (err) {
                        alert(`Execution error: ${err.message}`);
                    }
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<span style="color:#ef4444;">Error loading recommendations: ${escapeHtml(err.message)}</span>`;
    }
}

async function loadRecruitmentRelatedLinks(recId) {
    const container = document.getElementById('container-rec-related-links');
    const countEl = document.getElementById('count-rec-related');
    try {
        const links = await getRelatedInvestigationLinks(recId);
        countEl.textContent = links.length;
        if (!links.length) {
            container.innerHTML = '<span style="color: #64748b;">No related investigations linked.</span>';
            return;
        }

        container.innerHTML = links.map(l => `
            <div style="background: #1e293b; padding: 8px 10px; border-radius: 4px; border: 1px solid #334155; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <strong style="color: #f59e0b; font-family: monospace;">${escapeHtml(l.targetInvestigationReference)}</strong>
                    <span class="ticket-badge-pill" style="font-size: 10px; margin-left: 6px;">${escapeHtml(l.relationshipType)}</span>
                    ${l.notes ? `<div style="font-size: 11px; color: #94a3b8; margin-top: 2px;">${escapeHtml(l.notes)}</div>` : ''}
                </div>
                <div>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-remove-link" data-id="${l.id}" style="font-size: 10px; padding: 2px 6px; color: #ef4444;">Remove</button>
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-remove-link').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const linkId = e.currentTarget.getAttribute('data-id');
                if (confirm('Remove this investigation correlation link?')) {
                    try {
                        await removeRelatedInvestigationLink(recId, linkId);
                        await loadRecruitmentRelatedLinks(recId);
                    } catch (err) {
                        alert(`Error removing link: ${err.message}`);
                    }
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<span style="color:#ef4444;">Error loading related links: ${escapeHtml(err.message)}</span>`;
    }
}

// --------------------------------------------------------------------------
// JOB AND COMPANY CONTEXT DRAWERS
// --------------------------------------------------------------------------

async function openJobContextDrawer(jobId) {
    const drawer = document.getElementById('drawer-job-context');
    drawer.style.display = 'flex';
    try {
        const job = await getJobInvestigationContext(jobId);
        document.getElementById('job-ctx-title').textContent = job.title || `Job #${jobId}`;
        document.getElementById('job-ctx-company').textContent = job.company || 'Unknown';
        document.getElementById('job-ctx-domain').textContent = job.companyDomain || 'None';
        document.getElementById('job-ctx-location').textContent = job.location || 'N/A';
        document.getElementById('job-ctx-workmode').textContent = job.workMode || 'N/A';
        document.getElementById('job-ctx-comp').textContent = job.compensationText || 'Not disclosed';
        document.getElementById('job-ctx-status').textContent = job.status || 'ACTIVE';
        document.getElementById('job-ctx-recruiter').textContent = job.recruiterName || 'Unassigned';
        document.getElementById('job-ctx-desc').textContent = job.description || 'No description available.';

        const indContainer = document.getElementById('job-ctx-indicators');
        if (job.riskIndicators && job.riskIndicators.length) {
            indContainer.innerHTML = job.riskIndicators.map(i => `
                <div style="background: #1e293b; padding: 6px 10px; border-radius: 4px; border: 1px solid #334155;">
                    <span class="rec-badge rec-badge-info">${escapeHtml(i.indicatorType)}</span>
                    <span style="color: #cbd5e1; margin-left: 6px;">${escapeHtml(i.indicatorName)}</span>
                </div>
            `).join('');
        } else {
            indContainer.innerHTML = '<span style="color: #64748b;">No active risk indicators for this job.</span>';
        }
    } catch (err) {
        alert(`Error loading job context: ${err.message}`);
    }
}

async function openCompanyContextDrawer(companyId) {
    const drawer = document.getElementById('drawer-company-context');
    drawer.style.display = 'flex';
    try {
        const comp = await getCompanyInvestigationContext(companyId);
        document.getElementById('comp-ctx-name').textContent = comp.name || `Company #${companyId}`;
        document.getElementById('comp-ctx-domain').textContent = comp.domain || 'None';
        document.getElementById('comp-ctx-website').textContent = comp.website || 'None';
        document.getElementById('comp-ctx-verification').textContent = comp.verificationStatus || 'UNVERIFIED';
        document.getElementById('comp-ctx-status').textContent = comp.status || 'ACTIVE';
        document.getElementById('comp-ctx-industry').textContent = comp.industry || 'General';
        document.getElementById('comp-ctx-active-jobs').textContent = comp.totalActiveJobs || 0;

        const casesContainer = document.getElementById('comp-ctx-cases');
        if (comp.activeCompanyInvestigations && comp.activeCompanyInvestigations.length) {
            casesContainer.innerHTML = comp.activeCompanyInvestigations.map(c => `
                <div style="background: #1e293b; padding: 6px 10px; border-radius: 4px; border: 1px solid #334155;">
                    <strong style="color: #38bdf8; font-family: monospace;">${escapeHtml(c.investigationReference)}</strong>
                    <span class="rec-badge rec-badge-fraud" style="margin-left: 6px;">${escapeHtml(c.investigationSubType)}</span>
                </div>
            `).join('');
        } else {
            casesContainer.innerHTML = '<span style="color: #64748b;">No other active investigations against this company.</span>';
        }
    } catch (err) {
        alert(`Error loading company context: ${err.message}`);
    }
}

// --------------------------------------------------------------------------
// FORM SUBMIT HANDLERS
// --------------------------------------------------------------------------

async function handleRegisterSubmit(e) {
    e.preventDefault();
    const payload = {
        title: document.getElementById('input-new-title').value.trim(),
        category: document.getElementById('select-new-category').value,
        severity: document.getElementById('select-new-severity').value,
        priority: document.getElementById('select-new-priority').value,
        confidentialityLevel: document.getElementById('select-new-confidentiality').value,
        summary: document.getElementById('input-new-summary').value.trim()
    };

    try {
        await registerInvestigation(payload);
        document.getElementById('modal-register-investigation').style.display = 'none';
        document.getElementById('form-register-investigation').reset();
        await refreshDashboard();
        alert('Confidential investigation registered successfully.');
    } catch (err) {
        alert(`Failed to register investigation: ${err.message}`);
    }
}

async function handleRegisterRecruitmentSubmit(e) {
    e.preventDefault();
    const jobIdVal = document.getElementById('input-rec-job-id').value.trim();
    const compIdVal = document.getElementById('input-rec-company-id').value.trim();
    const isPayment = document.getElementById('check-rec-payment-requested').checked;

    const payload = {
        title: document.getElementById('input-rec-title').value.trim(),
        investigationSubType: document.getElementById('select-rec-new-subtype').value,
        severity: document.getElementById('select-rec-new-severity').value,
        priority: 'HIGH',
        confidentialityLevel: 'HIGHLY_CONFIDENTIAL',
        targetJobId: jobIdVal ? parseInt(jobIdVal, 10) : null,
        targetCompanyId: compIdVal ? parseInt(compIdVal, 10) : null,
        initialAllegationCategory: document.getElementById('select-rec-allegation-cat').value,
        initialAllegationSummary: document.getElementById('input-rec-summary').value.trim(),
        initialPaymentRequested: isPayment,
        initialReportedPaymentAmount: isPayment && document.getElementById('input-rec-amount').value ? parseFloat(document.getElementById('input-rec-amount').value) : null,
        initialReportedPaymentCurrency: isPayment ? document.getElementById('input-rec-currency').value.trim() : null,
        initialPaymentPurpose: isPayment ? document.getElementById('input-rec-purpose').value.trim() : null,
        summary: document.getElementById('input-rec-summary').value.trim()
    };

    try {
        const created = await createRecruitmentInvestigation(payload);
        document.getElementById('modal-register-rec-investigation').style.display = 'none';
        document.getElementById('form-register-rec-investigation').reset();
        document.getElementById('row-payment-details').style.display = 'none';
        await refreshRecruitmentDashboard();
        alert(`Recruitment case registered successfully: ${created.investigationReference}`);
    } catch (err) {
        alert(`Failed to create recruitment investigation: ${err.message}`);
    }
}

async function handleAddAllegationSubmit(e) {
    e.preventDefault();
    if (!currentRecruitmentInvestigation) return;

    const isPayment = document.getElementById('check-allegation-payment').checked;
    const payload = {
        allegationCategory: document.getElementById('select-allegation-cat').value,
        allegationSummary: document.getElementById('input-allegation-summary').value.trim(),
        paymentRequested: isPayment,
        reportedAmount: isPayment && document.getElementById('input-allegation-amount').value ? parseFloat(document.getElementById('input-allegation-amount').value) : null,
        currency: isPayment ? document.getElementById('input-allegation-currency').value.trim() : null,
        paymentPurpose: isPayment ? document.getElementById('input-allegation-purpose').value.trim() : null,
        paymentDestination: isPayment ? document.getElementById('input-allegation-destination').value.trim() : null
    };

    try {
        await recordAllegation(currentRecruitmentInvestigation.id, payload);
        document.getElementById('modal-add-allegation').style.display = 'none';
        document.getElementById('form-add-allegation').reset();
        document.getElementById('row-modal-payment-fields').style.display = 'none';
        await loadRecruitmentAllegations(currentRecruitmentInvestigation.id);
        await loadRecruitmentIndicators(currentRecruitmentInvestigation.id);
        alert('Allegation recorded successfully.');
    } catch (err) {
        alert(`Failed to record allegation: ${err.message}`);
    }
}

async function handleReviewIndicatorSubmit(e) {
    e.preventDefault();
    if (!currentRecruitmentInvestigation || !currentIndicatorIdToReview) return;

    const payload = {
        status: document.getElementById('select-indicator-new-status').value,
        reviewNotes: document.getElementById('input-indicator-notes').value.trim(),
        dismissalReason: document.getElementById('input-indicator-dismissal').value.trim()
    };

    try {
        await reviewRiskIndicator(currentRecruitmentInvestigation.id, currentIndicatorIdToReview, payload);
        document.getElementById('modal-review-indicator').style.display = 'none';
        document.getElementById('form-review-indicator').reset();
        await loadRecruitmentIndicators(currentRecruitmentInvestigation.id);
        alert('Risk indicator review saved.');
    } catch (err) {
        alert(`Failed to review risk indicator: ${err.message}`);
    }
}

async function handleAddRecommendationSubmit(e) {
    e.preventDefault();
    if (!currentRecruitmentInvestigation) return;

    const payload = {
        recommendationType: document.getElementById('select-rec-action-type').value,
        targetEntityType: document.getElementById('select-rec-target-type').value,
        targetEntityId: document.getElementById('input-rec-target-id').value.trim(),
        rationale: document.getElementById('input-rec-rationale').value.trim()
    };

    try {
        await createRecommendation(currentRecruitmentInvestigation.id, payload);
        document.getElementById('modal-add-recommendation').style.display = 'none';
        document.getElementById('form-add-recommendation').reset();
        await loadRecruitmentRecommendations(currentRecruitmentInvestigation.id);
        alert('Protective action recommendation created in DRAFT status.');
    } catch (err) {
        alert(`Failed to create recommendation: ${err.message}`);
    }
}

async function handleReviewRecommendationSubmit(e) {
    e.preventDefault();
    if (!currentRecruitmentInvestigation || !currentRecommendationIdToReview) return;

    const payload = {
        decision: document.getElementById('select-review-rec-decision').value,
        reviewDecisionNotes: document.getElementById('input-review-rec-notes').value.trim()
    };

    try {
        await reviewRecommendation(currentRecruitmentInvestigation.id, currentRecommendationIdToReview, payload);
        document.getElementById('modal-review-recommendation').style.display = 'none';
        document.getElementById('form-review-recommendation').reset();
        await loadRecruitmentRecommendations(currentRecruitmentInvestigation.id);
        alert('Recommendation review decision saved.');
    } catch (err) {
        alert(`Review failed: ${err.message}`);
    }
}

async function handleRecordFindingSubmit(e) {
    e.preventDefault();
    if (!currentRecruitmentInvestigation) return;

    const payload = {
        finalFinding: document.getElementById('select-finding-cat').value,
        findingRationale: document.getElementById('input-finding-rationale').value.trim(),
        followUpNotes: document.getElementById('input-finding-followup').value.trim()
    };

    try {
        const updated = await recordInvestigationFinding(currentRecruitmentInvestigation.id, payload);
        currentRecruitmentInvestigation = updated;
        renderRecruitmentPanel(updated);
        document.getElementById('modal-record-finding').style.display = 'none';
        document.getElementById('form-record-finding').reset();
        await refreshRecruitmentDashboard();
        alert('Investigation finding recorded successfully.');
    } catch (err) {
        alert(`Failed to record finding: ${err.message}`);
    }
}

async function handleLinkInvestigationSubmit(e) {
    e.preventDefault();
    if (!currentRecruitmentInvestigation) return;

    const payload = {
        targetInvestigationReference: document.getElementById('input-link-ref').value.trim(),
        relationshipType: document.getElementById('select-link-type').value,
        notes: document.getElementById('input-link-notes').value.trim()
    };

    try {
        await linkRelatedInvestigation(currentRecruitmentInvestigation.id, payload);
        document.getElementById('modal-link-investigation').style.display = 'none';
        document.getElementById('form-link-investigation').reset();
        await loadRecruitmentRelatedLinks(currentRecruitmentInvestigation.id);
        alert('Investigation correlated successfully.');
    } catch (err) {
        alert(`Failed to link investigation: ${err.message}`);
    }
}

// --------------------------------------------------------------------------
// MODULE 71 DETAIL ACTIONS (ASSIGN, TRANSITION, ESCALATE, CLOSE, NOTES, ETC.)
// --------------------------------------------------------------------------

async function handleAssignSubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await assignInvestigator(currentInvestigationId, {
            investigatorUserId: document.getElementById('input-assignee-id').value.trim(),
            investigatorName: document.getElementById('input-assignee-name').value.trim(),
            assignmentReason: document.getElementById('input-assign-reason').value.trim()
        });
        document.getElementById('modal-assign-investigator').style.display = 'none';
        document.getElementById('form-assign-investigator').reset();
        await refreshDashboard();
        alert('Investigation assigned successfully.');
    } catch (err) {
        alert(`Assignment failed: ${err.message}`);
    }
}

async function handleTransitionSubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await transitionInvestigationStatus(currentInvestigationId, {
            targetStatus: document.getElementById('select-transition-target').value,
            reason: document.getElementById('input-transition-reason').value.trim()
        });
        document.getElementById('modal-transition-status').style.display = 'none';
        document.getElementById('form-transition-status').reset();
        await refreshDashboard();
        alert('Status transitioned successfully.');
    } catch (err) {
        alert(`Transition failed: ${err.message}`);
    }
}

async function handleEscalateSubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await escalateInvestigation(currentInvestigationId, {
            escalationTier: document.getElementById('select-escalation-tier').value,
            reason: document.getElementById('input-escalate-reason').value.trim()
        });
        document.getElementById('modal-escalate-investigation').style.display = 'none';
        document.getElementById('form-escalate-investigation').reset();
        await refreshDashboard();
        alert('Investigation escalated successfully.');
    } catch (err) {
        alert(`Escalation failed: ${err.message}`);
    }
}

async function handleCloseCaseSubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await closeInvestigation(currentInvestigationId, {
            closureReason: document.getElementById('input-close-reason').value.trim()
        });
        document.getElementById('modal-close-investigation').style.display = 'none';
        document.getElementById('form-close-investigation').reset();
        await refreshDashboard();
        alert('Investigation closed successfully.');
    } catch (err) {
        alert(`Closure failed: ${err.message}`);
    }
}

async function handleReopenSubmit() {
    if (!currentInvestigationId) return;
    const reason = prompt('Please enter reason for reopening this investigation:');
    if (!reason) return;
    try {
        await reopenInvestigation(currentInvestigationId, { reopeningReason: reason });
        await refreshDashboard();
        alert('Investigation reopened successfully.');
    } catch (err) {
        alert(`Reopen failed: ${err.message}`);
    }
}

async function handleOverrideConflict() {
    if (!currentInvestigationId) return;
    const justification = prompt('Enter authorized supervisor justification for conflict override:');
    if (!justification) return;
    try {
        await overrideConflict(currentInvestigationId, { justification });
        await refreshDashboard();
        alert('Conflict overridden successfully.');
    } catch (err) {
        alert(`Override failed: ${err.message}`);
    }
}

async function loadNotes(id) {
    const container = document.getElementById('container-inv-notes');
    const countEl = document.getElementById('count-inv-notes');
    try {
        const notes = await getInvestigationNotes(id);
        countEl.textContent = notes.length;
        if (!notes.length) {
            container.innerHTML = '<span style="color: #64748b;">No notes recorded yet.</span>';
            return;
        }
        container.innerHTML = notes.map(n => `
            <div class="note-bubble ${n.internalOnly ? 'internal' : ''}">
                <div style="display: flex; justify-content: space-between; margin-bottom: 4px;">
                    <strong style="color: #38bdf8;">${escapeHtml(n.authorName || 'Investigator')}</strong>
                    <span style="color: #64748b; font-size: 10px;">${formatDate(n.createdAt)}</span>
                </div>
                <div style="color: #e2e8f0;">${escapeHtml(n.content || '')}</div>
            </div>
        `).join('');
    } catch {
        container.innerHTML = '<span style="color: #ef4444;">Error loading notes.</span>';
    }
}

async function handleAddNoteSubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await addInvestigationNote(currentInvestigationId, {
            content: document.getElementById('input-note-content').value.trim(),
            internalOnly: document.getElementById('check-note-internal-only').checked
        });
        document.getElementById('modal-add-note').style.display = 'none';
        document.getElementById('form-add-note').reset();
        await loadNotes(currentInvestigationId);
    } catch (err) {
        alert(`Failed to add note: ${err.message}`);
    }
}

async function loadEntities(id) {
    const container = document.getElementById('container-inv-entities');
    const countEl = document.getElementById('count-inv-entities');
    try {
        const entities = await getRelatedEntities(id);
        countEl.textContent = entities.length;
        if (!entities.length) {
            container.innerHTML = '<span style="color: #64748b;">No related platform entities linked.</span>';
            return;
        }
        container.innerHTML = entities.map(e => `
            <div style="background: #1e293b; padding: 6px 10px; border-radius: 4px; border: 1px solid #334155; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(e.entityType)}</span>
                    <strong style="color: #f8fafc; margin-left: 6px;">${escapeHtml(e.entityName || e.entityId)}</strong>
                    <span style="color: #94a3b8; font-size: 11px;">(${escapeHtml(e.relationshipType)})</span>
                </div>
                <button type="button" class="ticket-btn ticket-btn-secondary btn-del-entity" data-id="${e.id}" style="padding: 2px 6px; font-size: 10px; color: #ef4444;">Unlink</button>
            </div>
        `).join('');

        container.querySelectorAll('.btn-del-entity').forEach(b => {
            b.addEventListener('click', async (evt) => {
                const entityId = evt.currentTarget.getAttribute('data-id');
                if (confirm('Unlink this platform entity?')) {
                    await removeRelatedEntity(id, entityId);
                    await loadEntities(id);
                }
            });
        });
    } catch {
        container.innerHTML = '<span style="color: #64748b;">No related entities.</span>';
    }
}

async function handleAddEntitySubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await addRelatedEntity(currentInvestigationId, {
            entityType: document.getElementById('select-entity-type').value,
            entityId: document.getElementById('input-entity-id').value.trim(),
            entityName: document.getElementById('input-entity-name').value.trim(),
            relationshipType: document.getElementById('select-entity-relation').value,
            notes: document.getElementById('input-entity-notes').value.trim()
        });
        document.getElementById('modal-add-entity').style.display = 'none';
        document.getElementById('form-add-entity').reset();
        await loadEntities(currentInvestigationId);
    } catch (err) {
        alert(`Failed to link entity: ${err.message}`);
    }
}

async function loadEvidence(id) {
    const container = document.getElementById('container-inv-evidence');
    const countEl = document.getElementById('count-inv-evidence');
    try {
        const evidence = await getEvidenceReferences(id);
        countEl.textContent = evidence.length;
        if (!evidence.length) {
            container.innerHTML = '<span style="color: #64748b;">No evidence attached yet.</span>';
            return;
        }
        container.innerHTML = evidence.map(ev => `
            <div style="background: #1e293b; padding: 6px 10px; border-radius: 4px; border: 1px solid #334155;">
                <div style="display: flex; justify-content: space-between;">
                    <strong style="color: #fbbf24;">${escapeHtml(ev.title)}</strong>
                    <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(ev.evidenceType)}</span>
                </div>
                <div style="font-size: 11px; color: #94a3b8; font-family: monospace; word-break: break-all;">${escapeHtml(ev.vaultStorageUri)}</div>
            </div>
        `).join('');
    } catch {
        container.innerHTML = '<span style="color: #64748b;">No evidence attached.</span>';
    }
}

async function handleAddEvidenceSubmit(e) {
    e.preventDefault();
    if (!currentInvestigationId) return;
    try {
        await addEvidenceReference(currentInvestigationId, {
            evidenceType: document.getElementById('select-evidence-type').value,
            title: document.getElementById('input-evidence-title').value.trim(),
            vaultStorageUri: document.getElementById('input-evidence-uri').value.trim(),
            cryptographicHash: document.getElementById('input-evidence-hash').value.trim(),
            description: document.getElementById('input-evidence-desc').value.trim()
        });
        document.getElementById('modal-add-evidence').style.display = 'none';
        document.getElementById('form-add-evidence').reset();
        await loadEvidence(currentInvestigationId);
    } catch (err) {
        alert(`Failed to attach evidence: ${err.message}`);
    }
}

// --------------------------------------------------------------------------
// HELPERS
// --------------------------------------------------------------------------

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function formatDate(dateStr) {
    if (!dateStr) return 'N/A';
    try {
        const d = new Date(dateStr);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch {
        return dateStr;
    }
}

function getSeverityStyle(severity) {
    switch (severity) {
        case 'CRITICAL': return 'background: rgba(239, 68, 68, 0.2); color: #ef4444; border: 1px solid #ef4444;';
        case 'HIGH': return 'background: rgba(249, 115, 22, 0.2); color: #f97316; border: 1px solid #f97316;';
        case 'MEDIUM': return 'background: rgba(245, 158, 11, 0.2); color: #f59e0b; border: 1px solid #f59e0b;';
        default: return 'background: rgba(16, 185, 129, 0.2); color: #10b981; border: 1px solid #10b981;';
    }
}

function getFindingBadgeClass(finding) {
    switch (finding) {
        case 'VIOLATION_SUBSTANTIATED': return 'rec-badge-fraud';
        case 'POLICY_CONCERN_IDENTIFIED': return 'rec-badge-warning';
        case 'NO_VIOLATION_IDENTIFIED': return 'rec-badge-success';
        case 'INCONCLUSIVE':
        case 'INSUFFICIENT_INFORMATION':
        default: return 'rec-badge-info';
    }
}


// =========================================================================
// MODULE 73: Misconduct, Harassment & Abuse Reporting Logic
// =========================================================================

function setupModule73EventListeners() {
    // Queue tab switching
    const mcrQueueTabs = document.querySelectorAll('#section-misconduct-triage .queue-tab');
    mcrQueueTabs.forEach(tab => {
        tab.addEventListener('click', async (e) => {
            mcrQueueTabs.forEach(t => t.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentMcrQueue = e.currentTarget.getAttribute('data-mcr-queue');
            currentMcrPage = 0;
            await loadMisconductReports();
        });
    });

    // Refresh and Pagination
    document.getElementById('btn-refresh-misconduct')?.addEventListener('click', async () => {
        await refreshMisconductDashboard();
        await loadMisconductReports();
    });
    document.getElementById('btn-prev-mcr-page')?.addEventListener('click', async () => {
        if (currentMcrPage > 0) {
            currentMcrPage--;
            await loadMisconductReports();
        }
    });
    document.getElementById('btn-next-mcr-page')?.addEventListener('click', async () => {
        if (currentMcrPage + 1 < currentMcrTotalPages) {
            currentMcrPage++;
            await loadMisconductReports();
        }
    });

    // Submit Report Modal
    document.getElementById('btn-open-submit-report')?.addEventListener('click', () => {
        document.getElementById('modal-submit-user-report').style.display = 'flex';
    });
    document.getElementById('btn-close-submit-modal')?.addEventListener('click', () => {
        document.getElementById('modal-submit-user-report').style.display = 'none';
    });
    document.getElementById('btn-cancel-submit-mcr')?.addEventListener('click', () => {
        document.getElementById('modal-submit-user-report').style.display = 'none';
    });
    document.getElementById('form-submit-user-report')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const payload = {
                reportType: document.getElementById('select-mcr-type').value,
                reportCategory: document.getElementById('select-mcr-category').value,
                targetType: document.getElementById('select-mcr-target-type').value,
                targetId: parseInt(document.getElementById('input-mcr-target-id').value, 10),
                targetName: document.getElementById('input-mcr-target-name').value.trim() || null,
                description: document.getElementById('textarea-mcr-desc').value.trim(),
                incidentContext: document.getElementById('input-mcr-context').value.trim() || null,
                evidenceReferenceUrl: document.getElementById('input-mcr-evidence-url').value.trim() || null,
                evidenceNotes: document.getElementById('input-mcr-evidence-notes').value.trim() || null,
                goodFaithConfirmed: document.getElementById('checkbox-mcr-good-faith').checked
            };
            const result = await submitMisconductReport(payload);
            alert(`Report submitted successfully! Case Reference: ${result.reportReference}`);
            document.getElementById('modal-submit-user-report').style.display = 'none';
            document.getElementById('form-submit-user-report').reset();
            await refreshMisconductDashboard();
            await loadMisconductReports();
        } catch (err) {
            alert(`Failed to submit report: ${err.message}`);
        }
    });

    // My Reports View (User Perspective)
    document.getElementById('btn-open-my-reports')?.addEventListener('click', async () => {
        document.getElementById('drawer-my-reports').style.display = 'flex';
        await loadMyReportsView();
    });
    document.getElementById('btn-close-my-reports-drawer')?.addEventListener('click', () => {
        document.getElementById('drawer-my-reports').style.display = 'none';
    });

    // Detail Drawer Close
    document.getElementById('btn-close-mcr-drawer')?.addEventListener('click', () => {
        document.getElementById('drawer-misconduct-detail').style.display = 'none';
        currentMcrReportId = null;
    });

    // Record Triage Decision Modal
    document.getElementById('btn-open-triage-decision')?.addEventListener('click', () => {
        document.getElementById('modal-report-triage-decision').style.display = 'flex';
    });
    document.getElementById('btn-close-triage-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-triage-decision').style.display = 'none';
    });
    document.getElementById('btn-cancel-triage-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-triage-decision').style.display = 'none';
    });
    document.getElementById('form-report-triage-decision')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentMcrReportId) return;
        try {
            const payload = {
                decision: document.getElementById('select-triage-decision').value,
                decisionReason: document.getElementById('textarea-triage-reason').value.trim(),
                safeClosureSummary: document.getElementById('input-triage-closure-summary').value.trim() || null
            };
            await recordReportTriageDecision(currentMcrReportId, payload);
            document.getElementById('modal-report-triage-decision').style.display = 'none';
            document.getElementById('form-report-triage-decision').reset();
            await inspectMisconductReport(currentMcrReportId);
            await refreshMisconductDashboard();
            await loadMisconductReports();
        } catch (err) {
            alert(`Failed to record triage decision: ${err.message}`);
        }
    });

    // Request Additional Info Modal
    document.getElementById('btn-open-request-info')?.addEventListener('click', () => {
        document.getElementById('modal-report-request-info').style.display = 'flex';
    });
    document.getElementById('btn-close-req-info-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-request-info').style.display = 'none';
    });
    document.getElementById('btn-cancel-req-info-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-request-info').style.display = 'none';
    });
    document.getElementById('form-report-request-info')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentMcrReportId) return;
        try {
            const payload = {
                questionText: document.getElementById('textarea-req-info-question').value.trim()
            };
            await requestReportInfo(currentMcrReportId, payload);
            document.getElementById('modal-report-request-info').style.display = 'none';
            document.getElementById('form-report-request-info').reset();
            await inspectMisconductReport(currentMcrReportId);
            await refreshMisconductDashboard();
            await loadMisconductReports();
        } catch (err) {
            alert(`Failed to request information: ${err.message}`);
        }
    });

    // Link Investigation Modal
    document.getElementById('btn-open-link-investigation')?.addEventListener('click', () => {
        document.getElementById('modal-report-link-investigation').style.display = 'flex';
    });
    document.getElementById('btn-close-link-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-link-investigation').style.display = 'none';
    });
    document.getElementById('btn-cancel-link-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-link-investigation').style.display = 'none';
    });
    document.getElementById('form-report-link-investigation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentMcrReportId) return;
        try {
            const invId = parseInt(document.getElementById('input-link-inv-id').value, 10);
            const recIdStr = document.getElementById('input-link-rec-id').value.trim();
            const payload = {
                investigationId: invId,
                module72InvestigationId: recIdStr ? parseInt(recIdStr, 10) : null,
                linkReason: document.getElementById('input-link-reason').value.trim() || null
            };
            await linkReportInvestigation(currentMcrReportId, payload);
            document.getElementById('modal-report-link-investigation').style.display = 'none';
            document.getElementById('form-report-link-investigation').reset();
            await inspectMisconductReport(currentMcrReportId);
            await refreshMisconductDashboard();
            await loadMisconductReports();
        } catch (err) {
            alert(`Failed to link investigation: ${err.message}`);
        }
    });

    // Escalate Report Button
    document.getElementById('btn-open-escalate-report')?.addEventListener('click', async () => {
        if (!currentMcrReportId) return;
        const reason = prompt('Enter escalation reason / imminent harm details:');
        if (!reason || !reason.trim()) return;
        try {
            await escalateMisconductReport(currentMcrReportId, { escalationReason: reason.trim() });
            await inspectMisconductReport(currentMcrReportId);
            await refreshMisconductDashboard();
            await loadMisconductReports();
        } catch (err) {
            alert(`Failed to escalate report: ${err.message}`);
        }
    });

    // Close Report Button
    document.getElementById('btn-open-close-report')?.addEventListener('click', async () => {
        if (!currentMcrReportId) return;
        const reason = prompt('Enter case closure reason:');
        if (!reason || !reason.trim()) return;
        const safeSummary = prompt('Enter safe closure summary visible to reporter (optional):');
        try {
            await closeMisconductReport(currentMcrReportId, {
                closureReason: reason.trim(),
                safeClosureSummary: safeSummary ? safeSummary.trim() : null
            });
            await inspectMisconductReport(currentMcrReportId);
            await refreshMisconductDashboard();
            await loadMisconductReports();
        } catch (err) {
            alert(`Failed to close report: ${err.message}`);
        }
    });

    // Add Internal Note Modal
    document.getElementById('btn-open-add-note')?.addEventListener('click', () => {
        document.getElementById('modal-report-add-note').style.display = 'flex';
    });
    document.getElementById('btn-close-note-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-add-note').style.display = 'none';
    });
    document.getElementById('btn-cancel-note-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-add-note').style.display = 'none';
    });
    document.getElementById('form-report-add-note')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentMcrReportId) return;
        try {
            const payload = {
                noteText: document.getElementById('textarea-internal-note').value.trim(),
                isConfidential: true
            };
            await addReportInternalNote(currentMcrReportId, payload);
            document.getElementById('modal-report-add-note').style.display = 'none';
            document.getElementById('form-report-add-note').reset();
            await inspectMisconductReport(currentMcrReportId);
        } catch (err) {
            alert(`Failed to add internal note: ${err.message}`);
        }
    });

    // Add Recommendation Modal
    document.getElementById('btn-open-add-recommendation')?.addEventListener('click', () => {
        document.getElementById('modal-report-add-recommendation').style.display = 'flex';
    });
    document.getElementById('btn-close-rec-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-add-recommendation').style.display = 'none';
    });
    document.getElementById('btn-cancel-rec-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-add-recommendation').style.display = 'none';
    });
    document.getElementById('form-report-add-recommendation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentMcrReportId) return;
        try {
            const payload = {
                recommendationType: document.getElementById('select-rec-type').value,
                justification: document.getElementById('textarea-rec-justification').value.trim(),
                targetType: document.getElementById('input-rec-target-type').value,
                targetId: parseInt(document.getElementById('input-rec-target-id').value, 10)
            };
            await createMisconductRecommendation(currentMcrReportId, payload);
            document.getElementById('modal-report-add-recommendation').style.display = 'none';
            document.getElementById('form-report-add-recommendation').reset();
            await inspectMisconductReport(currentMcrReportId);
        } catch (err) {
            alert(`Failed to add recommendation: ${err.message}`);
        }
    });

    // Review Recommendation Modal
    document.getElementById('btn-close-review-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-review-recommendation').style.display = 'none';
    });
    document.getElementById('btn-cancel-review-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-review-recommendation').style.display = 'none';
    });
    document.getElementById('form-report-review-recommendation')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const recId = document.getElementById('input-review-rec-id').value;
        const approved = document.getElementById('select-review-decision').value === 'APPROVE';
        const notes = document.getElementById('textarea-review-notes').value.trim();
        try {
            await reviewMisconductRecommendation(recId, { approved, reviewNotes: notes });
            document.getElementById('modal-report-review-recommendation').style.display = 'none';
            await inspectMisconductReport(currentMcrReportId);
        } catch (err) {
            alert(`Failed to review recommendation: ${err.message}`);
        }
    });

    // Reporter Info Response Modal
    document.getElementById('btn-close-respond-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-respond-info').style.display = 'none';
    });
    document.getElementById('btn-cancel-respond-modal')?.addEventListener('click', () => {
        document.getElementById('modal-report-respond-info').style.display = 'none';
    });
    document.getElementById('form-report-respond-info')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const rptId = document.getElementById('input-respond-report-id').value;
        const reqId = document.getElementById('input-respond-request-id').value;
        const responseText = document.getElementById('textarea-reporter-response').value.trim();
        try {
            await respondToReportInfoRequest(rptId, reqId, { responseText });
            document.getElementById('modal-report-respond-info').style.display = 'none';
            document.getElementById('form-report-respond-info').reset();
            await loadMyReportsView();
            if (currentMcrReportId == rptId) {
                await inspectMisconductReport(currentMcrReportId);
            }
        } catch (err) {
            alert(`Failed to submit response: ${err.message}`);
        }
    });
}

async function refreshMisconductDashboard() {
    try {
        const stats = await fetchMisconductDashboardStats();
        document.getElementById('metric-mcr-total').textContent = stats.totalReports ?? 0;
        document.getElementById('metric-mcr-awaiting').textContent = stats.awaitingTriage ?? 0;
        document.getElementById('metric-mcr-urgent').textContent = stats.urgentActive ?? 0;
        document.getElementById('metric-mcr-review').textContent = stats.underReview ?? 0;
        document.getElementById('metric-mcr-info').textContent = stats.infoRequested ?? 0;
        document.getElementById('metric-mcr-closed').textContent = stats.closedReports ?? 0;
    } catch (err) {
        console.warn('Could not load misconduct dashboard stats:', err.message);
    }
}

async function loadMisconductReports() {
    const tbody = document.getElementById('tbody-misconduct-reports');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#94a3b8;">Loading reports...</td></tr>';

    try {
        const pageData = await fetchMisconductQueue(currentMcrQueue, currentMcrPage, 20);
        const reports = pageData.content || [];
        currentMcrTotalPages = pageData.totalPages || 1;
        document.getElementById('span-mcr-page-info').textContent = `Page ${currentMcrPage + 1} of ${currentMcrTotalPages}`;

        if (!reports.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#94a3b8;">No reports found in this queue.</td></tr>';
            return;
        }

        tbody.innerHTML = reports.map(r => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #38bdf8;">${escapeHtml(r.reportReference)}</td>
                <td style="color: #94a3b8;">${formatDate(r.createdAt)}</td>
                <td><span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(r.reporterRole || 'USER')}</span></td>
                <td>
                    <span class="rec-badge ${getReportTypeBadgeClass(r.reportType)}">${escapeHtml(r.reportType)}</span>
                    <div style="font-size: 11px; color: #cbd5e1; margin-top: 2px;">${escapeHtml(r.reportCategory)}</div>
                </td>
                <td>
                    <strong style="color: #f8fafc;">${escapeHtml(r.targetName || r.targetType)}</strong>
                    <div style="font-size: 10px; color: #94a3b8;">ID: ${r.targetId} (${r.targetType})</div>
                </td>
                <td>
                    <span class="rec-badge" style="${getSeverityStyle(r.priority)}">${escapeHtml(r.priority)}</span>
                    ${r.urgencyIndicator && r.urgencyIndicator !== 'NONE' ? `<div style="font-size: 10px; color: #f87171; font-weight: 600; margin-top: 2px;">⚠️ ${escapeHtml(r.urgencyIndicator)}</div>` : ''}
                </td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 11px;">${escapeHtml(r.status)}</span>
                </td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-mcr" data-mcr-id="${r.id}" style="font-size: 11px; padding: 3px 8px;">Inspect</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-inspect-mcr').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = parseInt(e.currentTarget.getAttribute('data-mcr-id'), 10);
                await inspectMisconductReport(id);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:24px;color:#ef4444;">Error loading reports: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function inspectMisconductReport(reportId) {
    currentMcrReportId = reportId;
    const drawer = document.getElementById('drawer-misconduct-detail');
    if (!drawer) return;

    try {
        const r = await fetchMisconductReportDetails(reportId);

        document.getElementById('detail-mcr-ref').textContent = r.reportReference;
        document.getElementById('detail-mcr-title').textContent = `${r.reportType}: ${r.reportCategory}`;

        // Populate Recommendation form pre-fills
        document.getElementById('input-rec-target-type').value = r.targetType;
        document.getElementById('input-rec-target-id').value = r.targetId;

        // Badges
        const badgesContainer = document.getElementById('detail-mcr-badges');
        badgesContainer.innerHTML = `
            <span class="rec-badge ${getReportTypeBadgeClass(r.reportType)}">${escapeHtml(r.reportType)}</span>
            <span class="rec-badge" style="${getSeverityStyle(r.priority)}">Priority: ${escapeHtml(r.priority)}</span>
            <span class="ticket-badge-pill">Status: ${escapeHtml(r.status)}</span>
            ${r.requiresConfidentialityHandling ? '<span class="ticket-badge-pill" style="background: rgba(239, 68, 68, 0.2); color: #ef4444; border: 1px solid #ef4444;">🔒 Highly Confidential</span>' : ''}
            ${r.isDuplicate ? '<span class="ticket-badge-pill" style="background: rgba(245, 158, 11, 0.2); color: #f59e0b;">Duplicate Signal</span>' : ''}
        `;

        // Incident overview
        document.getElementById('detail-mcr-reporter').innerHTML = `
            <div>Role: <strong>${escapeHtml(r.reporterRole || 'USER')}</strong> (User ID: ${r.reporterUserId})</div>
            ${r.reporterEmail ? `<div style="font-size: 11px; color: #94a3b8;">${escapeHtml(r.reporterEmail)}</div>` : ''}
            <div style="font-size: 11px; color: #94a3b8; margin-top: 2px;">Filed: ${formatDate(r.createdAt)}</div>
        `;
        document.getElementById('detail-mcr-target').innerHTML = `
            <div><strong>${escapeHtml(r.targetName || r.targetType)}</strong></div>
            <div style="font-size: 11px; color: #94a3b8;">Type: ${escapeHtml(r.targetType)} | ID: ${r.targetId}</div>
            ${r.incidentDate ? `<div style="font-size: 11px; color: #cbd5e1; margin-top: 2px;">Incident Date: ${formatDate(r.incidentDate)}</div>` : ''}
        `;

        // Description & Context
        document.getElementById('detail-mcr-description').textContent = r.description;
        document.getElementById('detail-mcr-context').textContent = r.incidentContext ? `Context: ${r.incidentContext}` : '';

        // Urgency banner
        const urgencyBanner = document.getElementById('detail-mcr-urgency-banner');
        if (r.urgencyIndicator && r.urgencyIndicator !== 'NONE') {
            urgencyBanner.style.display = 'block';
            document.getElementById('detail-mcr-urgency-text').textContent = r.urgencyIndicator;
            document.getElementById('detail-mcr-urgency-rationale').textContent = r.urgencyRationale || 'Flagged for priority review.';
        } else {
            urgencyBanner.style.display = 'none';
        }

        // Linked case box
        const linkedBox = document.getElementById('detail-mcr-linked-box');
        if (r.investigationId || r.investigationReference) {
            linkedBox.style.display = 'block';
            document.getElementById('detail-mcr-linked-text').innerHTML = `
                Linked to Trust & Safety Investigation: <strong>${escapeHtml(r.investigationReference || '#' + r.investigationId)}</strong>
                ${r.module72InvestigationId ? ` | Module 72 Recruitment Investigation: #${r.module72InvestigationId}` : ''}
            `;
        } else {
            linkedBox.style.display = 'none';
        }

        // Information Requests
        const reqContainer = document.getElementById('detail-mcr-info-requests');
        if (r.infoRequests && r.infoRequests.length > 0) {
            reqContainer.innerHTML = r.infoRequests.map(q => `
                <div style="background: #1e293b; padding: 10px; border-radius: 4px; border: 1px solid #334155; margin-bottom: 6px;">
                    <div style="display: flex; justify-content: space-between; font-size: 11px; color: #94a3b8;">
                        <span>Question by ${escapeHtml(q.requestedByName)} (${formatDate(q.createdAt)}):</span>
                        <span class="ticket-badge-pill" style="font-size: 10px;">${q.isResponded ? 'Responded' : 'Pending Response'}</span>
                    </div>
                    <div style="font-size: 12px; color: #f8fafc; margin-top: 4px;">${escapeHtml(q.questionText)}</div>
                    ${q.isResponded ? `
                        <div style="background: #0f172a; padding: 6px 10px; border-radius: 4px; border-left: 2px solid #10b981; margin-top: 6px;">
                            <span style="font-size: 11px; color: #10b981; font-weight: 600;">Reporter Response (${formatDate(q.respondedAt)}):</span>
                            <div style="font-size: 12px; color: #e2e8f0; margin-top: 2px;">${escapeHtml(q.responseText)}</div>
                        </div>
                    ` : ''}
                </div>
            `).join('');
        } else {
            reqContainer.innerHTML = '<div style="color: #94a3b8; font-size: 12px;">No follow-up questions sent yet.</div>';
        }

        // Triage Decisions Timeline
        const decisionsContainer = document.getElementById('detail-mcr-triage-decisions');
        if (r.triageDecisions && r.triageDecisions.length > 0) {
            decisionsContainer.innerHTML = r.triageDecisions.map(d => `
                <div class="timeline-entry" style="margin-bottom: 8px;">
                    <div style="font-size: 11px; color: #94a3b8;">
                        <strong style="color: #fbbf24;">${escapeHtml(d.decision)}</strong> by ${escapeHtml(d.decidedByName)} (${formatDate(d.createdAt)})
                    </div>
                    <div style="font-size: 12px; color: #e2e8f0; margin-top: 2px;">${escapeHtml(d.decisionReason)}</div>
                </div>
            `).join('');
        } else {
            decisionsContainer.innerHTML = '<div style="color: #94a3b8; font-size: 12px;">No formal triage decisions recorded yet.</div>';
        }

        // Protective Recommendations
        const recContainer = document.getElementById('detail-mcr-recommendations');
        if (r.recommendations && r.recommendations.length > 0) {
            recContainer.innerHTML = r.recommendations.map(rec => `
                <div style="background: #1e293b; padding: 10px; border-radius: 4px; border: 1px solid #334155; margin-bottom: 6px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                        <strong style="color: #f59e0b; font-size: 12px;">${escapeHtml(rec.recommendationType)}</strong>
                        <span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(rec.status)}</span>
                    </div>
                    <div style="font-size: 12px; color: #cbd5e1; margin-top: 4px;">${escapeHtml(rec.justification)}</div>
                    <div style="font-size: 11px; color: #94a3b8; margin-top: 4px;">Proposed by ${escapeHtml(rec.requestedByName)} (${formatDate(rec.createdAt)})</div>
                    ${rec.status === 'SUBMITTED' ? `
                        <div style="margin-top: 6px;">
                            <button type="button" class="ticket-btn ticket-btn-secondary btn-review-rec" data-rec-id="${rec.id}" style="font-size: 10px; padding: 2px 8px; color: #10b981;">Review (Dual Control)</button>
                        </div>
                    ` : ''}
                    ${rec.status === 'APPROVED' ? `
                        <div style="margin-top: 6px;">
                            <button type="button" class="ticket-btn ticket-btn-primary btn-execute-rec" data-rec-id="${rec.id}" style="font-size: 10px; padding: 2px 8px; background: #059669;">Execute Protective Action</button>
                        </div>
                    ` : ''}
                </div>
            `).join('');

            recContainer.querySelectorAll('.btn-review-rec').forEach(btn => {
                btn.addEventListener('click', (e) => {
                    const id = e.currentTarget.getAttribute('data-rec-id');
                    document.getElementById('input-review-rec-id').value = id;
                    document.getElementById('modal-report-review-recommendation').style.display = 'flex';
                });
            });

            recContainer.querySelectorAll('.btn-execute-rec').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    const id = e.currentTarget.getAttribute('data-rec-id');
                    if (confirm('Execute this authorized protective action?')) {
                        try {
                            await executeMisconductRecommendation(id, {});
                            await inspectMisconductReport(currentMcrReportId);
                        } catch (err) {
                            alert(`Failed to execute recommendation: ${err.message}`);
                        }
                    }
                });
            });
        } else {
            recContainer.innerHTML = '<div style="color: #94a3b8; font-size: 12px;">No recommendations submitted.</div>';
        }

        // Confidential Notes
        const notesContainer = document.getElementById('detail-mcr-notes');
        if (r.notes && r.notes.length > 0) {
            notesContainer.innerHTML = r.notes.map(n => `
                <div class="note-bubble internal" style="margin-bottom: 6px;">
                    <div style="display: flex; justify-content: space-between; font-size: 11px; color: #94a3b8;">
                        <strong style="color: #f87171;">${escapeHtml(n.authorName)} (${escapeHtml(n.authorRole)})</strong>
                        <span>${formatDate(n.createdAt)}</span>
                    </div>
                    <div style="font-size: 12px; color: #f8fafc; margin-top: 3px;">${escapeHtml(n.noteText)}</div>
                </div>
            `).join('');
        } else {
            notesContainer.innerHTML = '<div style="color: #94a3b8; font-size: 12px;">No internal notes recorded.</div>';
        }

        drawer.style.display = 'flex';
    } catch (err) {
        alert(`Failed to inspect misconduct report: ${err.message}`);
    }
}

async function loadMyReportsView() {
    const tbody = document.getElementById('tbody-my-reports');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;padding:16px;color:#94a3b8;">Loading your reports...</td></tr>';

    try {
        const pageData = await fetchMyReports();
        const reports = pageData.content || [];

        if (!reports.length) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;padding:16px;color:#94a3b8;">You have not submitted any reports yet.</td></tr>';
            return;
        }

        tbody.innerHTML = reports.map(r => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #38bdf8;">${escapeHtml(r.reportReference)}</td>
                <td style="color: #94a3b8;">${formatDate(r.createdAt)}</td>
                <td>${escapeHtml(r.reportCategory)}</td>
                <td>${escapeHtml(r.targetName || r.targetType)}</td>
                <td><span class="ticket-badge-pill">${escapeHtml(r.userVisibleStatus)}</span></td>
                <td>
                    ${r.pendingInfoRequests && r.pendingInfoRequests.length > 0 ? `
                        <button type="button" class="ticket-btn ticket-btn-primary btn-respond-info"
                                data-mcr-id="${r.id}"
                                data-req-id="${r.pendingInfoRequests[0].id}"
                                data-question="${escapeHtml(r.pendingInfoRequests[0].questionText)}"
                                style="font-size: 10px; padding: 2px 8px; background: #0284c7;">
                            Answer Question (${r.pendingInfoRequests.length})
                        </button>
                    ` : '<span style="color: #64748b; font-size: 11px;">None</span>'}
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-respond-info').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const reportId = e.currentTarget.getAttribute('data-mcr-id');
                const reqId = e.currentTarget.getAttribute('data-req-id');
                const question = e.currentTarget.getAttribute('data-question');

                document.getElementById('input-respond-report-id').value = reportId;
                document.getElementById('input-respond-request-id').value = reqId;
                document.getElementById('text-respond-question').textContent = question;
                document.getElementById('modal-report-respond-info').style.display = 'flex';
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center;padding:16px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function getReportTypeBadgeClass(type) {
    switch (type) {
        case 'HARASSMENT': return 'badge-harassment';
        case 'ABUSE': return 'badge-abuse';
        case 'IMPERSONATION': return 'badge-impersonation';
        case 'MISCONDUCT': return 'badge-misconduct';
        default: return 'rec-badge-info';
    }
}

// =========================================================================
// Module 74: Investigation Evidence, Confidentiality & Authorized Enforcement
// =========================================================================

function setupModule74EventListeners() {
    // Mode 4 Evidence Queue Tabs
    const evdTabs = document.querySelectorAll('#section-evidence-enforcement [data-evd-queue]');
    evdTabs.forEach(tab => {
        tab.addEventListener('click', async (e) => {
            evdTabs.forEach(t => t.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentEvdQueue = e.currentTarget.getAttribute('data-evd-queue');
            await loadEvidenceQueue();
        });
    });

    // Refresh button
    document.getElementById('btn-refresh-evidence-workspace')?.addEventListener('click', async () => {
        await refreshEvidenceDashboard();
        await loadEvidenceQueue();
    });

    // Drawer close
    document.getElementById('btn-close-evd-drawer')?.addEventListener('click', () => {
        const d = document.getElementById('drawer-evidence-detail');
        if (d) d.style.display = 'none';
    });

    // Register Evidence Modal
    const regModal = document.getElementById('modal-register-evidence');
    document.getElementById('btn-open-register-evidence-modal')?.addEventListener('click', () => {
        if (regModal) regModal.style.display = 'flex';
    });
    document.getElementById('btn-close-register-evidence-modal')?.addEventListener('click', () => {
        if (regModal) regModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-register-evidence')?.addEventListener('click', () => {
        if (regModal) regModal.style.display = 'none';
    });

    document.getElementById('form-register-evidence')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const invId = document.getElementById('input-evd-inv-id')?.value || 1;
        const payload = {
            evidenceType: document.getElementById('select-evd-type')?.value,
            title: document.getElementById('input-evd-title')?.value,
            description: document.getElementById('textarea-evd-description')?.value,
            sourceType: document.getElementById('select-evd-source-type')?.value,
            sourceReference: document.getElementById('input-evd-source-ref')?.value,
            sensitivityLevel: document.getElementById('select-evd-sensitivity')?.value,
            originalFilename: document.getElementById('input-evd-filename')?.value,
            contentBase64: document.getElementById('textarea-evd-content')?.value
        };

        try {
            await registerInvestigationEvidence(invId, payload);
            if (regModal) regModal.style.display = 'none';
            document.getElementById('form-register-evidence')?.reset();
            await refreshEvidenceDashboard();
            await loadEvidenceQueue();
        } catch (err) {
            alert(`Failed to register evidence: ${err.message}`);
        }
    });

    // Change Sensitivity Modal
    const sensModal = document.getElementById('modal-change-sensitivity');
    document.getElementById('btn-drawer-change-sensitivity')?.addEventListener('click', () => {
        if (sensModal && currentEvidenceId) {
            document.getElementById('input-sens-evidence-id').value = currentEvidenceId;
            sensModal.style.display = 'flex';
        }
    });
    document.getElementById('btn-close-sensitivity-modal')?.addEventListener('click', () => {
        if (sensModal) sensModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-sensitivity-modal')?.addEventListener('click', () => {
        if (sensModal) sensModal.style.display = 'none';
    });

    document.getElementById('form-change-sensitivity')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const evidenceId = document.getElementById('input-sens-evidence-id')?.value;
        const payload = {
            newSensitivityLevel: document.getElementById('select-sens-new-level')?.value,
            reason: document.getElementById('textarea-sens-reason')?.value
        };

        try {
            await changeEvidenceSensitivity(evidenceId, payload);
            if (sensModal) sensModal.style.display = 'none';
            document.getElementById('form-change-sensitivity')?.reset();
            await inspectEvidenceItem(evidenceId);
            await loadEvidenceQueue();
        } catch (err) {
            alert(`Failed to update sensitivity classification: ${err.message}`);
        }
    });

    // Verify Integrity Button in Drawer
    document.getElementById('btn-drawer-verify-integrity')?.addEventListener('click', async () => {
        if (!currentEvidenceId) return;
        try {
            const res = await verifyEvidenceIntegrity(currentEvidenceId, { notes: 'Investigator on-demand cryptographic verification' });
            alert(res.matched ? `Integrity Verified! SHA-256 Checksum matched registered digest: ${res.computedDigest}` : `INTEGRITY MISMATCH DETECTED! Expected: ${res.expectedDigest}, Computed: ${res.computedDigest}`);
            await inspectEvidenceItem(currentEvidenceId);
            await refreshEvidenceDashboard();
            await loadEvidenceQueue();
        } catch (err) {
            alert(`Integrity verification failed: ${err.message}`);
        }
    });

    // Download Content Button in Drawer
    document.getElementById('btn-drawer-download-evidence')?.addEventListener('click', () => {
        if (!currentEvidenceId) return;
        window.open(`/api/v1/support/trust-safety/evidence/${currentEvidenceId}/download`, '_blank');
    });

    // Issue Access Grant Modal
    const grantModal = document.getElementById('modal-create-access-grant');
    document.getElementById('btn-open-create-access-grant-modal')?.addEventListener('click', () => {
        if (grantModal) grantModal.style.display = 'flex';
    });
    document.getElementById('btn-close-grant-modal')?.addEventListener('click', () => {
        if (grantModal) grantModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-grant-modal')?.addEventListener('click', () => {
        if (grantModal) grantModal.style.display = 'none';
    });

    document.getElementById('form-create-access-grant')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const invId = document.getElementById('input-grant-inv-id')?.value || 1;
        const evdId = document.getElementById('input-grant-evidence-id')?.value;
        const payload = {
            evidenceId: evdId ? parseInt(evdId, 10) : null,
            grantedToUserId: parseInt(document.getElementById('input-grant-user-id')?.value, 10),
            grantedToEmail: document.getElementById('input-grant-user-email')?.value,
            permittedOperations: document.getElementById('select-grant-ops')?.value,
            durationHours: parseInt(document.getElementById('input-grant-hours')?.value, 10) || 72,
            justification: document.getElementById('textarea-grant-justification')?.value
        };

        try {
            await createInvestigationAccessGrant(invId, payload);
            if (grantModal) grantModal.style.display = 'none';
            document.getElementById('form-create-access-grant')?.reset();
            await refreshEvidenceDashboard();
            if (currentEvdQueue === 'ACCESS_GRANTS_QUEUE') {
                await loadAccessGrantsQueue();
            }
        } catch (err) {
            alert(`Failed to issue access grant: ${err.message}`);
        }
    });

    // Propose Enforcement Modal
    const enfModal = document.getElementById('modal-propose-enforcement');
    document.getElementById('btn-open-propose-enforcement-modal')?.addEventListener('click', () => {
        if (enfModal) enfModal.style.display = 'flex';
    });
    document.getElementById('btn-close-enforcement-modal')?.addEventListener('click', () => {
        if (enfModal) enfModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-enforcement-modal')?.addEventListener('click', () => {
        if (enfModal) enfModal.style.display = 'none';
    });

    document.getElementById('form-propose-enforcement')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const invId = document.getElementById('input-enf-inv-id')?.value || 1;
        const payload = {
            targetType: document.getElementById('select-enf-target-type')?.value,
            targetId: parseInt(document.getElementById('input-enf-target-id')?.value, 10),
            targetName: document.getElementById('input-enf-target-name')?.value,
            actionType: document.getElementById('select-enf-action-type')?.value,
            policyReasonCode: document.getElementById('select-enf-policy-code')?.value,
            evidenceReferences: document.getElementById('input-enf-evidence-refs')?.value,
            factualRationale: document.getElementById('textarea-enf-rationale')?.value,
            proposedDurationDays: parseInt(document.getElementById('input-enf-duration-days')?.value, 10) || 0
        };

        try {
            await createEnforcementRecommendation(invId, payload);
            if (enfModal) enfModal.style.display = 'none';
            document.getElementById('form-propose-enforcement')?.reset();
            await refreshEvidenceDashboard();
            if (currentEvdQueue === 'ENFORCEMENT_QUEUE') {
                await loadEnforcementQueue();
            }
        } catch (err) {
            alert(`Failed to propose enforcement action: ${err.message}`);
        }
    });

    // Review & Execute Enforcement Modal
    const reviewEnfModal = document.getElementById('modal-review-execute-enforcement');
    document.getElementById('btn-close-review-enf-modal')?.addEventListener('click', () => {
        if (reviewEnfModal) reviewEnfModal.style.display = 'none';
    });

    document.getElementById('btn-submit-enforcement-review')?.addEventListener('click', async () => {
        if (!currentEnforcementActionId) return;
        const decision = document.getElementById('select-review-decision')?.value;
        const reason = document.getElementById('input-review-reason')?.value;
        if (!reason) {
            alert('Decision reason is required.');
            return;
        }

        try {
            await reviewEnforcementRecommendation(currentEnforcementActionId, {
                approved: decision === 'APPROVE',
                decisionReason: reason
            });
            if (reviewEnfModal) reviewEnfModal.style.display = 'none';
            await refreshEvidenceDashboard();
            await loadEnforcementQueue();
        } catch (err) {
            alert(`Enforcement review failed: ${err.message}`);
        }
    });

    document.getElementById('btn-submit-enforcement-execute')?.addEventListener('click', async () => {
        if (!currentEnforcementActionId) return;
        if (!confirm('Are you sure you want to execute this approved platform sanction?')) return;

        try {
            await executeEnforcementAction(currentEnforcementActionId, {
                idempotencyKey: `IDEM-UI-${currentEnforcementActionId}-${Date.now()}`
            });
            alert('Platform sanction executed successfully!');
            if (reviewEnfModal) reviewEnfModal.style.display = 'none';
            await refreshEvidenceDashboard();
            await loadEnforcementQueue();
        } catch (err) {
            alert(`Execution failed: ${err.message}`);
        }
    });
}

async function refreshEvidenceDashboard() {
    try {
        const stats = await fetchEvidenceDashboardStats();
        if (document.getElementById('metric-evd-total')) document.getElementById('metric-evd-total').textContent = stats.totalEvidenceItems || 0;
        if (document.getElementById('metric-evd-verified')) document.getElementById('metric-evd-verified').textContent = stats.verifiedIntegrityItems || 0;
        if (document.getElementById('metric-evd-mismatch')) document.getElementById('metric-evd-mismatch').textContent = stats.integrityMismatchCount || 0;
        if (document.getElementById('metric-evd-grants')) document.getElementById('metric-evd-grants').textContent = stats.activeAccessGrants || 0;
        if (document.getElementById('metric-evd-pending-enf')) document.getElementById('metric-evd-pending-enf').textContent = stats.pendingEnforcementRecommendations || 0;
        if (document.getElementById('metric-evd-executed-enf')) document.getElementById('metric-evd-executed-enf').textContent = stats.executedEnforcementActions || 0;
    } catch (err) {
        console.warn('Could not load evidence dashboard stats', err);
    }
}

async function loadEvidenceQueue() {
    const tableEvd = document.getElementById('container-evidence-table');
    const tableEnf = document.getElementById('container-enforcement-table');
    const tableGrants = document.getElementById('container-access-grants-table');

    if (currentEvdQueue === 'ENFORCEMENT_QUEUE') {
        if (tableEvd) tableEvd.style.display = 'none';
        if (tableGrants) tableGrants.style.display = 'none';
        if (tableEnf) tableEnf.style.display = 'block';
        await loadEnforcementQueue();
        return;
    }

    if (currentEvdQueue === 'ACCESS_GRANTS_QUEUE') {
        if (tableEvd) tableEvd.style.display = 'none';
        if (tableEnf) tableEnf.style.display = 'none';
        if (tableGrants) tableGrants.style.display = 'block';
        await loadAccessGrantsQueue();
        return;
    }

    // Default: Evidence items table
    if (tableEnf) tableEnf.style.display = 'none';
    if (tableGrants) tableGrants.style.display = 'none';
    if (tableEvd) tableEvd.style.display = 'block';

    const tbody = document.getElementById('tbody-evidence-items');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">Loading evidence items...</td></tr>';

    try {
        const items = await fetchInvestigationEvidence(1); // Default investigation 1
        let filtered = items || [];

        if (currentEvdQueue === 'COMMUNICATION_RECORD') {
            filtered = filtered.filter(i => i.evidenceType === 'COMMUNICATION_RECORD');
        } else if (currentEvdQueue === 'PLATFORM_RECORD') {
            filtered = filtered.filter(i => i.sourceType === 'PLATFORM_RECORD');
        } else if (currentEvdQueue === 'CONFIDENTIAL') {
            filtered = filtered.filter(i => i.sensitivityLevel === 'CONFIDENTIAL');
        } else if (currentEvdQueue === 'HIGHLY_RESTRICTED') {
            filtered = filtered.filter(i => i.sensitivityLevel === 'HIGHLY_RESTRICTED');
        }

        if (!filtered.length) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">No evidence items found for this view.</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map(item => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #38bdf8;">${escapeHtml(item.evidenceReference)}</td>
                <td style="font-family: monospace; color: #94a3b8;">${escapeHtml(item.investigationReference)}</td>
                <td><span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(item.evidenceType)}</span></td>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(item.title)}</div>
                    <div style="font-size: 11px; color: #94a3b8; max-width: 280px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(item.description || '')}</div>
                </td>
                <td style="color: #cbd5e1;">${escapeHtml(item.sourceType)}</td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; ${item.sensitivityLevel === 'HIGHLY_RESTRICTED' ? 'background:rgba(239,68,68,0.2);color:#ef4444;' : item.sensitivityLevel === 'CONFIDENTIAL' ? 'background:rgba(168,85,247,0.2);color:#c084fc;' : ''}">
                        ${escapeHtml(item.sensitivityLevel)}
                    </span>
                </td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; ${item.isVerified ? 'background:rgba(16,185,129,0.2);color:#10b981;' : 'background:rgba(245,158,11,0.2);color:#f59e0b;'}">
                        ${item.isVerified ? 'VERIFIED' : 'UNVERIFIED'}
                    </span>
                </td>
                <td><span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(item.status)}</span></td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-evidence" data-evidence-id="${item.id}" style="font-size: 11px; padding: 2px 8px;">Inspect</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-inspect-evidence').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.getAttribute('data-evidence-id');
                inspectEvidenceItem(id);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function inspectEvidenceItem(evidenceId) {
    currentEvidenceId = evidenceId;
    const drawer = document.getElementById('drawer-evidence-detail');
    if (!drawer) return;

    try {
        const item = await fetchEvidenceById(evidenceId);
        document.getElementById('detail-evd-ref').textContent = item.evidenceReference;
        document.getElementById('detail-evd-case-ref').textContent = item.investigationReference;
        document.getElementById('detail-evd-title').textContent = item.title;
        document.getElementById('detail-evd-type').textContent = item.evidenceType;
        document.getElementById('detail-evd-sensitivity').textContent = item.sensitivityLevel;
        document.getElementById('detail-evd-status').textContent = item.status;
        document.getElementById('detail-evd-integrity-status').textContent = item.isVerified ? 'VERIFIED' : 'UNVERIFIED';
        document.getElementById('detail-evd-source-type').textContent = item.sourceType;
        document.getElementById('detail-evd-source-ref').textContent = item.sourceReference || 'N/A';
        document.getElementById('detail-evd-registered-by').textContent = `${item.registeredByName} (${item.registeredById})`;
        document.getElementById('detail-evd-registered-at').textContent = formatDate(item.registeredAt);
        document.getElementById('detail-evd-storage-key').textContent = item.storageKey || 'N/A';
        document.getElementById('detail-evd-size').textContent = `${item.fileSizeBytes || 0} bytes`;
        document.getElementById('detail-evd-sha256').textContent = item.sha256Digest || 'Pending calculation';
        document.getElementById('detail-evd-desc').textContent = item.description || 'No description provided.';

        // Load integrity history
        const integrityLogs = await fetchEvidenceIntegrityHistory(evidenceId).catch(() => []);
        const intContainer = document.getElementById('container-evidence-integrity-logs');
        if (integrityLogs.length) {
            intContainer.innerHTML = integrityLogs.map(l => `
                <div style="background: #1e293b; padding: 8px; border-radius: 4px; border-left: 3px solid ${l.matched ? '#10b981' : '#ef4444'};">
                    <div style="display:flex; justify-content:space-between; font-size:10px; color:#94a3b8;">
                        <strong style="color:${l.matched ? '#10b981' : '#ef4444'};">${escapeHtml(l.verificationStatus)}</strong>
                        <span>${formatDate(l.verifiedAt)}</span>
                    </div>
                    <div style="font-size:11px; color:#cbd5e1; margin-top:2px;">${escapeHtml(l.notes || '')}</div>
                </div>
            `).join('');
        } else {
            intContainer.innerHTML = '<span style="color:#64748b;">No verification logs recorded.</span>';
        }

        // Load handling history
        const handlingLogs = await fetchEvidenceHistory(evidenceId).catch(() => []);
        const handContainer = document.getElementById('container-evidence-handling-history');
        if (handlingLogs.length) {
            handContainer.innerHTML = handlingLogs.map(h => `
                <div style="background: #1e293b; padding: 8px; border-radius: 4px; border-left: 3px solid #38bdf8;">
                    <div style="display:flex; justify-content:space-between; font-size:10px; color:#94a3b8;">
                        <strong style="color:#38bdf8;">${escapeHtml(h.actionType)}</strong>
                        <span>${formatDate(h.createdAt)}</span>
                    </div>
                    <div style="font-size:11px; color:#cbd5e1; margin-top:2px;">${escapeHtml(h.reason || '')}</div>
                    <div style="font-size:10px; color:#94a3b8; margin-top:2px;">By: ${escapeHtml(h.actorName)}</div>
                </div>
            `).join('');
        } else {
            handContainer.innerHTML = '<span style="color:#64748b;">No handling events recorded.</span>';
        }

        drawer.style.display = 'flex';
    } catch (err) {
        alert(`Failed to inspect evidence: ${err.message}`);
    }
}

async function loadEnforcementQueue() {
    const tbody = document.getElementById('tbody-enforcement-items');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">Loading enforcement actions...</td></tr>';

    try {
        const actions = await fetchEnforcementRecommendationsByStatus('ALL');
        if (!actions.length) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">No enforcement actions recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = actions.map(a => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #f59e0b;">${escapeHtml(a.enforcementReference)}</td>
                <td style="font-family: monospace; color: #94a3b8;">${escapeHtml(a.investigationReference)}</td>
                <td><strong>${escapeHtml(a.targetType)} #${a.targetId}</strong><div style="font-size:10px;color:#94a3b8;">${escapeHtml(a.targetName || '')}</div></td>
                <td><span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(a.actionType)}</span></td>
                <td><span style="font-size: 11px; color: #cbd5e1;">${escapeHtml(a.policyReasonCode)}</span></td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; ${a.status === 'EXECUTED' ? 'background:rgba(6,182,212,0.2);color:#06b6d4;' : a.status === 'APPROVED' ? 'background:rgba(16,185,129,0.2);color:#10b981;' : a.status === 'PENDING_APPROVAL' ? 'background:rgba(245,158,11,0.2);color:#f59e0b;' : ''}">
                        ${escapeHtml(a.status)}
                    </span>
                </td>
                <td style="color: #cbd5e1; font-size: 11px;">${escapeHtml(a.requestedByName)}</td>
                <td style="color: #94a3b8; font-size: 11px;">${escapeHtml(a.executionOutcome || a.decisionReason || 'Pending')}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-review-enforcement" data-action-id="${a.id}" style="font-size: 11px; padding: 2px 8px;">Adjudicate</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-review-enforcement').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.currentTarget.getAttribute('data-action-id');
                currentEnforcementActionId = id;
                const act = actions.find(x => String(x.id) === String(id));
                if (!act) return;

                const modal = document.getElementById('modal-review-execute-enforcement');
                document.getElementById('input-review-enf-id').value = id;
                document.getElementById('text-enf-summary').innerHTML = `
                    <div><strong>Action:</strong> ${escapeHtml(act.actionType)} against <strong>${escapeHtml(act.targetType)} #${act.targetId}</strong> (${escapeHtml(act.targetName || '')})</div>
                    <div><strong>Policy:</strong> ${escapeHtml(act.policyReasonCode)}</div>
                    <div><strong>Rationale:</strong> ${escapeHtml(act.factualRationale)}</div>
                    <div><strong>Status:</strong> ${escapeHtml(act.status)}</div>
                    <div><strong>Requested By:</strong> ${escapeHtml(act.requestedByName)}</div>
                `;

                const reviewControls = document.getElementById('section-enf-review-controls');
                const executeControls = document.getElementById('section-enf-execution-controls');

                if (act.status === 'PENDING_APPROVAL') {
                    if (reviewControls) reviewControls.style.display = 'block';
                    if (executeControls) executeControls.style.display = 'none';
                } else if (act.status === 'APPROVED') {
                    if (reviewControls) reviewControls.style.display = 'none';
                    if (executeControls) executeControls.style.display = 'block';
                    document.getElementById('text-enf-idempotency-display').textContent = `Target: ${act.targetType} #${act.targetId}`;
                } else {
                    if (reviewControls) reviewControls.style.display = 'none';
                    if (executeControls) executeControls.style.display = 'none';
                }

                modal.style.display = 'flex';
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadAccessGrantsQueue() {
    const tbody = document.getElementById('tbody-access-grants');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#94a3b8;">Loading access grants...</td></tr>';

    try {
        const grants = await fetchInvestigationAccessGrants(1); // Default investigation 1
        if (!grants.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#94a3b8;">No access grants issued.</td></tr>';
            return;
        }

        tbody.innerHTML = grants.map(g => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #a855f7;">${escapeHtml(g.grantReference)}</td>
                <td style="font-family: monospace; color: #94a3b8;">${escapeHtml(g.investigationReference)}</td>
                <td style="font-family: monospace; color: #38bdf8;">${escapeHtml(g.evidenceReference || 'Whole Case')}</td>
                <td><strong>${escapeHtml(g.grantedToEmail)}</strong> (#${g.grantedToUserId})</td>
                <td><span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(g.permittedOperations)}</span></td>
                <td style="color: #cbd5e1; font-size: 11px;">${formatDate(g.expiresAt)}</td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; ${g.isActive ? 'background:rgba(16,185,129,0.2);color:#10b981;' : 'background:rgba(239,68,68,0.2);color:#ef4444;'}">
                        ${g.isActive ? 'ACTIVE' : 'EXPIRED/REVOKED'}
                    </span>
                </td>
                <td>
                    ${g.isActive ? `
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-revoke-grant" data-grant-id="${g.id}" style="font-size: 10px; padding: 2px 8px; color: #f87171;">Revoke</button>
                    ` : '<span style="color:#64748b;font-size:11px;">Inactive</span>'}
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-revoke-grant').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.currentTarget.getAttribute('data-grant-id');
                const reason = prompt('Reason for revoking access grant:');
                if (!reason) return;
                try {
                    await revokeInvestigationAccessGrant(id, { reason });
                    await refreshEvidenceDashboard();
                    await loadAccessGrantsQueue();
                } catch (err) {
                    alert(`Failed to revoke grant: ${err.message}`);
                }
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

// =========================================================================
// Module 75: Appeals, Repeat-Offender Analysis & Audit Reporting
// =========================================================================

async function refreshAppealsAuditDashboard() {
    try {
        const stats = await fetchTrustSafetyAuditOverview();
        if (!stats) return;
        const activeEl = document.getElementById('kpi-active-appeals');
        const overturnEl = document.getElementById('kpi-overturn-rate');
        const durationEl = document.getElementById('kpi-avg-review-hours');
        const repeatEl = document.getElementById('kpi-unreviewed-repeat-entities');
        const executedEl = document.getElementById('kpi-actions-executed');
        const evidenceEl = document.getElementById('kpi-evidence-records');

        if (activeEl) activeEl.textContent = stats.activeAppealsCount ?? 0;
        if (overturnEl) overturnEl.textContent = stats.appealOverturnRate != null ? `${stats.appealOverturnRate}%` : '0.0%';
        if (durationEl) durationEl.textContent = stats.avgAppealReviewDurationHours != null ? `${stats.avgAppealReviewDurationHours}h` : '0.0h';
        if (repeatEl) repeatEl.textContent = stats.unreviewedRepeatEntitiesCount ?? 0;
        if (executedEl) executedEl.textContent = stats.actionsExecutedCount ?? 0;
        if (evidenceEl) evidenceEl.textContent = stats.totalEvidenceRecords ?? 0;
    } catch (err) {
        console.warn('Failed to load appeals overview stats', err);
    }
}

function setupModule75EventListeners() {
    const tabs = document.querySelectorAll('#section-appeals-audit [data-apl-queue]');
    tabs.forEach(tab => {
        tab.addEventListener('click', async (e) => {
            tabs.forEach(t => t.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentAppealsQueue = e.currentTarget.getAttribute('data-apl-queue');

            const appealsContainer = document.getElementById('container-appeals-table');
            const repeatContainer = document.getElementById('container-repeat-analysis-table');
            const auditContainer = document.getElementById('container-audit-reports-section');

            if (currentAppealsQueue === 'REPEAT_ANALYSIS') {
                if (appealsContainer) appealsContainer.style.display = 'none';
                if (repeatContainer) repeatContainer.style.display = 'block';
                if (auditContainer) auditContainer.style.display = 'none';
                await loadRepeatAnalysisQueue();
            } else if (currentAppealsQueue === 'AUDIT_REPORTS') {
                if (appealsContainer) appealsContainer.style.display = 'none';
                if (repeatContainer) repeatContainer.style.display = 'none';
                if (auditContainer) auditContainer.style.display = 'block';
                await loadAuditReportsView();
            } else {
                if (appealsContainer) appealsContainer.style.display = 'block';
                if (repeatContainer) repeatContainer.style.display = 'none';
                if (auditContainer) auditContainer.style.display = 'none';
                await loadAppealsQueue();
            }
        });
    });

    document.getElementById('btn-refresh-appeals')?.addEventListener('click', async () => {
        await refreshAppealsAuditDashboard();
        if (currentAppealsQueue === 'REPEAT_ANALYSIS') {
            await loadRepeatAnalysisQueue();
        } else if (currentAppealsQueue === 'AUDIT_REPORTS') {
            await loadAuditReportsView();
        } else {
            await loadAppealsQueue();
        }
    });

    document.getElementById('select-appeal-category')?.addEventListener('change', loadAppealsQueue);
    document.getElementById('select-appeal-status')?.addEventListener('change', loadAppealsQueue);

    // Detail Drawer close
    document.getElementById('btn-close-appeal-drawer')?.addEventListener('click', () => {
        const d = document.getElementById('drawer-appeal-detail');
        if (d) d.style.display = 'none';
    });

    // Drawer action buttons
    document.getElementById('btn-drawer-assign-reviewer')?.addEventListener('click', () => {
        if (!currentAppealId) return;
        document.getElementById('input-assign-appeal-id').value = currentAppealId;
        const m = document.getElementById('modal-assign-appeal-reviewer');
        if (m) m.style.display = 'flex';
    });
    document.getElementById('btn-drawer-declare-conflict')?.addEventListener('click', () => {
        if (!currentAppealId) return;
        document.getElementById('input-conflict-appeal-id').value = currentAppealId;
        const m = document.getElementById('modal-declare-appeal-conflict');
        if (m) m.style.display = 'flex';
    });
    document.getElementById('btn-drawer-decide-appeal')?.addEventListener('click', () => {
        if (!currentAppealId) return;
        document.getElementById('input-decide-appeal-id').value = currentAppealId;
        const m = document.getElementById('modal-decide-appeal');
        if (m) m.style.display = 'flex';
    });
    document.getElementById('btn-drawer-execute-followup')?.addEventListener('click', () => {
        if (!currentAppealId) return;
        document.getElementById('input-followup-appeal-id').value = currentAppealId;
        document.getElementById('input-followup-idempotency').value = `FOL-${currentAppealId}-${Date.now()}`;
        const m = document.getElementById('modal-execute-appeal-followup');
        if (m) m.style.display = 'flex';
    });

    // Submit Appeal Modal
    const subModal = document.getElementById('modal-submit-appeal');
    document.getElementById('btn-open-submit-appeal-modal')?.addEventListener('click', () => {
        if (subModal) subModal.style.display = 'flex';
    });
    document.getElementById('btn-close-submit-appeal-modal')?.addEventListener('click', () => {
        if (subModal) subModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-submit-appeal')?.addEventListener('click', () => {
        if (subModal) subModal.style.display = 'none';
    });
    document.getElementById('form-submit-appeal')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const req = {
                enforcementActionId: Number(document.getElementById('input-appeal-enf-id')?.value),
                appealCategory: document.getElementById('select-submit-appeal-category')?.value,
                appealReason: document.getElementById('textarea-appeal-reason')?.value?.trim(),
                supportingArguments: document.getElementById('textarea-appeal-arguments')?.value?.trim(),
                requestedRemedy: document.getElementById('input-appeal-remedy')?.value?.trim()
            };
            await submitAppeal(req);
            if (subModal) subModal.style.display = 'none';
            document.getElementById('form-submit-appeal').reset();
            await refreshAppealsAuditDashboard();
            await loadAppealsQueue();
            alert('Appeal submitted successfully.');
        } catch (err) {
            alert(`Failed to submit appeal: ${err.message}`);
        }
    });

    // Assign Reviewer Modal
    const assignModal = document.getElementById('modal-assign-appeal-reviewer');
    document.getElementById('btn-close-assign-appeal-modal')?.addEventListener('click', () => {
        if (assignModal) assignModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-assign-appeal')?.addEventListener('click', () => {
        if (assignModal) assignModal.style.display = 'none';
    });
    document.getElementById('form-assign-appeal-reviewer')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appealId = document.getElementById('input-assign-appeal-id')?.value;
        const reviewerId = Number(document.getElementById('input-assign-reviewer-id')?.value);
        const notes = document.getElementById('textarea-assign-appeal-notes')?.value?.trim();
        try {
            await assignAppealReviewer(appealId, { reviewerId, notes });
            if (assignModal) assignModal.style.display = 'none';
            await refreshAppealsAuditDashboard();
            await loadAppealsQueue();
            if (currentAppealId === appealId) {
                await openAppealDrawer(appealId);
            }
            alert('Reviewer assigned successfully.');
        } catch (err) {
            alert(`Failed to assign reviewer: ${err.message}`);
        }
    });

    // Declare Conflict Modal
    const conflictModal = document.getElementById('modal-declare-appeal-conflict');
    document.getElementById('btn-close-declare-conflict-modal')?.addEventListener('click', () => {
        if (conflictModal) conflictModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-declare-conflict')?.addEventListener('click', () => {
        if (conflictModal) conflictModal.style.display = 'none';
    });
    document.getElementById('form-declare-appeal-conflict')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appealId = document.getElementById('input-conflict-appeal-id')?.value;
        const conflictType = document.getElementById('select-conflict-type')?.value;
        const declarationReason = document.getElementById('textarea-conflict-reason')?.value?.trim();
        try {
            await declareAppealConflict(appealId, { conflictType, declarationReason });
            if (conflictModal) conflictModal.style.display = 'none';
            await refreshAppealsAuditDashboard();
            await loadAppealsQueue();
            if (currentAppealId === appealId) {
                await openAppealDrawer(appealId);
            }
            alert('Conflict declared. Appeal unassigned and returned to queue.');
        } catch (err) {
            alert(`Failed to declare conflict: ${err.message}`);
        }
    });

    // Decide Appeal Modal
    const decideModal = document.getElementById('modal-decide-appeal');
    document.getElementById('btn-close-decide-appeal-modal')?.addEventListener('click', () => {
        if (decideModal) decideModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-decide-appeal')?.addEventListener('click', () => {
        if (decideModal) decideModal.style.display = 'none';
    });
    document.getElementById('form-decide-appeal')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appealId = document.getElementById('input-decide-appeal-id')?.value;
        const outcome = document.getElementById('select-decide-outcome')?.value;
        const decisionReason = document.getElementById('textarea-decide-reason')?.value?.trim();
        const factualFindings = document.getElementById('textarea-decide-findings')?.value?.trim();
        const modifiedRemedyNotes = document.getElementById('textarea-decide-remedy-notes')?.value?.trim();
        const scheduledFollowUpAction = document.getElementById('select-decide-followup-action')?.value;

        try {
            await decideAppeal(appealId, {
                outcome,
                decisionReason,
                factualFindings,
                modifiedRemedyNotes,
                scheduledFollowUpAction
            });
            if (decideModal) decideModal.style.display = 'none';
            await refreshAppealsAuditDashboard();
            await loadAppealsQueue();
            if (currentAppealId === appealId) {
                await openAppealDrawer(appealId);
            }
            alert('Appeal decision recorded successfully.');
        } catch (err) {
            alert(`Failed to record decision: ${err.message}`);
        }
    });

    // Execute Follow-Up Modal
    const followUpModal = document.getElementById('modal-execute-appeal-followup');
    document.getElementById('btn-close-execute-followup-modal')?.addEventListener('click', () => {
        if (followUpModal) followUpModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-execute-followup')?.addEventListener('click', () => {
        if (followUpModal) followUpModal.style.display = 'none';
    });
    document.getElementById('form-execute-appeal-followup')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appealId = document.getElementById('input-followup-appeal-id')?.value;
        const idempotencyKey = document.getElementById('input-followup-idempotency')?.value?.trim();
        const executionNotes = document.getElementById('textarea-followup-notes')?.value?.trim();
        try {
            await executeAppealFollowUp(appealId, { idempotencyKey, executionNotes });
            if (followUpModal) followUpModal.style.display = 'none';
            await refreshAppealsAuditDashboard();
            await loadAppealsQueue();
            if (currentAppealId === appealId) {
                await openAppealDrawer(appealId);
            }
            alert('Follow-up action executed successfully.');
        } catch (err) {
            alert(`Failed to execute follow-up: ${err.message}`);
        }
    });

    // Review Repeat Analysis Modal
    const repeatModal = document.getElementById('modal-review-repeat-analysis');
    document.getElementById('btn-close-review-repeat-modal')?.addEventListener('click', () => {
        if (repeatModal) repeatModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-review-repeat')?.addEventListener('click', () => {
        if (repeatModal) repeatModal.style.display = 'none';
    });
    document.getElementById('form-review-repeat-analysis')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const recordId = document.getElementById('input-repeat-record-id')?.value;
        const reviewNotes = document.getElementById('textarea-repeat-review-notes')?.value?.trim();
        const recommendedAction = document.getElementById('select-repeat-rec-action')?.value;
        try {
            await reviewRepeatAnalysis(recordId, { reviewNotes, recommendedAction });
            if (repeatModal) repeatModal.style.display = 'none';
            await refreshAppealsAuditDashboard();
            await loadRepeatAnalysisQueue();
            alert('Repeat analysis human review recorded.');
        } catch (err) {
            alert(`Failed to review repeat record: ${err.message}`);
        }
    });

    // Export Audit Report Modal
    const exportModal = document.getElementById('modal-export-audit-report');
    document.getElementById('btn-open-export-audit-modal')?.addEventListener('click', () => {
        if (exportModal) exportModal.style.display = 'flex';
    });
    document.getElementById('btn-close-export-audit-modal')?.addEventListener('click', () => {
        if (exportModal) exportModal.style.display = 'none';
    });
    document.getElementById('btn-cancel-export-audit')?.addEventListener('click', () => {
        if (exportModal) exportModal.style.display = 'none';
    });
    document.getElementById('form-export-audit-report')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const reportScope = document.getElementById('select-export-scope')?.value;
        const fromDateVal = document.getElementById('input-export-from-date')?.value;
        const toDateVal = document.getElementById('input-export-to-date')?.value;
        const fromDate = fromDateVal ? fromDateVal + 'T00:00:00' : null;
        const toDate = toDateVal ? toDateVal + 'T23:59:59' : null;
        const includeConfidentialData = document.getElementById('check-export-confidential')?.checked || false;

        try {
            const exp = await generateAuditReportExport({
                reportScope,
                fromDate,
                toDate,
                includeConfidentialData
            });
            if (exportModal) exportModal.style.display = 'none';
            await refreshAppealsAuditDashboard();
            await loadAuditReportsView();
            alert(`Report generated: ${exp.exportReference}. Downloading CSV...`);
            await downloadAuditReportDirect(exp.id, `${exp.exportReference}.csv`);
        } catch (err) {
            alert(`Failed to generate export: ${err.message}`);
        }
    });
}

async function loadAppealsQueue() {
    const tbody = document.getElementById('tbody-appeals-items');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">Loading appeals queue...</td></tr>';

    try {
        const catFilter = document.getElementById('select-appeal-category')?.value;
        const statFilter = document.getElementById('select-appeal-status')?.value;
        const params = {};
        if (catFilter) params.category = catFilter;
        if (statFilter) params.status = statFilter;

        let statusFilterParam = null;
        if (currentAppealsQueue === 'AWAITING_REVIEW') statusFilterParam = 'AWAITING_REVIEW';
        else if (currentAppealsQueue === 'UNDER_REVIEW') statusFilterParam = 'UNDER_REVIEW';
        else if (currentAppealsQueue === 'OVERTURNED') statusFilterParam = 'OVERTURNED';
        else if (currentAppealsQueue === 'PENDING_FOLLOWUP') statusFilterParam = 'PENDING_FOLLOWUP';
        if (statusFilterParam && !params.status) params.status = statusFilterParam;

        const appeals = await fetchAppealsQueue(params);
        if (!appeals || appeals.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">No appeals found for current filter.</td></tr>';
            return;
        }

        tbody.innerHTML = appeals.map(a => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #38bdf8;">${escapeHtml(a.appealReference)}</td>
                <td style="font-family: monospace; color: #94a3b8;">${escapeHtml(a.enforcementReference || 'N/A')}</td>
                <td><strong>${escapeHtml(a.appellantName || 'User')}</strong><div style="font-size:10px;color:#94a3b8;">#${a.appellantUserId}</div></td>
                <td><span class="ticket-badge-pill" style="font-size: 10px;">${escapeHtml(a.appealCategory)}</span></td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; ${a.status === 'OVERTURNED' ? 'background:rgba(16,185,129,0.2);color:#10b981;' : a.status === 'UPHELD' ? 'background:rgba(239,68,68,0.2);color:#ef4444;' : a.status === 'UNDER_REVIEW' ? 'background:rgba(245,158,11,0.2);color:#f59e0b;' : ''}">
                        ${escapeHtml(a.status)}
                    </span>
                </td>
                <td style="color: #cbd5e1; font-size: 11px;">${escapeHtml(a.assignedReviewerName || 'Unassigned')}</td>
                <td style="color: #cbd5e1; font-size: 11px;">
                    ${a.outcome ? `<span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(a.outcome)}</span>` : '<span style="color:#64748b;">Pending</span>'}
                </td>
                <td>
                    <span class="ticket-badge-pill" style="font-size: 10px; ${a.followUpStatus === 'COMPLETED' ? 'background:rgba(16,185,129,0.2);color:#10b981;' : a.followUpStatus === 'PENDING_EXECUTION' ? 'background:rgba(245,158,11,0.2);color:#f59e0b;' : ''}">
                        ${escapeHtml(a.followUpStatus || 'NONE')}
                    </span>
                </td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-inspect-appeal" data-appeal-id="${a.id}" style="font-size: 11px; padding: 2px 8px;">Inspect</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-inspect-appeal').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const appealId = e.currentTarget.getAttribute('data-appeal-id');
                openAppealDrawer(appealId);
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error loading appeals: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function openAppealDrawer(appealId) {
    currentAppealId = appealId;
    const drawer = document.getElementById('drawer-appeal-detail');
    if (!drawer) return;

    try {
        const a = await fetchAppealById(appealId);
        document.getElementById('detail-apl-ref').textContent = a.appealReference;
        document.getElementById('detail-apl-status').textContent = a.status;
        document.getElementById('detail-apl-enf-ref').textContent = a.enforcementReference || 'N/A';
        document.getElementById('detail-apl-appellant').textContent = `${a.appellantName || 'User'} (#${a.appellantUserId})`;
        document.getElementById('detail-apl-category').textContent = a.appealCategory;
        document.getElementById('detail-apl-reviewer').textContent = a.assignedReviewerName ? `${a.assignedReviewerName} (#${a.assignedReviewerId})` : 'Unassigned';
        document.getElementById('detail-apl-submitted-at').textContent = formatDate(a.submittedAt);
        document.getElementById('detail-apl-decided-at').textContent = formatDate(a.decidedAt);
        document.getElementById('detail-apl-reason').textContent = a.appealReason || 'None provided';
        document.getElementById('detail-apl-arguments').textContent = a.supportingArguments || 'None provided';
        document.getElementById('detail-apl-remedy').textContent = a.requestedRemedy || 'None provided';
        document.getElementById('detail-apl-outcome').textContent = a.outcome || 'Pending Review';
        document.getElementById('detail-apl-decision-reason').textContent = a.decisionReason || 'N/A';
        document.getElementById('detail-apl-findings').textContent = a.factualFindings || 'N/A';
        document.getElementById('detail-apl-followup-status').textContent = a.followUpStatus || 'NONE';

        // Render status history
        const histContainer = document.getElementById('container-appeal-history');
        if (histContainer) {
            if (a.statusHistory && a.statusHistory.length > 0) {
                histContainer.innerHTML = a.statusHistory.map(h => `
                    <div style="background: #1e293b; padding: 6px 10px; border-radius: 4px; border-left: 3px solid #38bdf8; font-size: 11px;">
                        <div style="display:flex; justify-content:space-between; color:#94a3b8; font-size:10px;">
                            <strong style="color:#38bdf8;">${escapeHtml(h.toStatus)}</strong>
                            <span>${formatDate(h.createdAt)}</span>
                        </div>
                        <div style="color:#e2e8f0; margin-top:2px;">${escapeHtml(h.changeReason || '')}</div>
                        <div style="color:#64748b; font-size:10px; margin-top:2px;">By: ${escapeHtml(h.actorName || 'System')}</div>
                    </div>
                `).join('');
            } else {
                histContainer.innerHTML = '<span style="color:#64748b;font-size:11px;">No status transitions recorded.</span>';
            }
        }

        // Toggle action buttons depending on state
        const btnAssign = document.getElementById('btn-drawer-assign-reviewer');
        const btnConflict = document.getElementById('btn-drawer-declare-conflict');
        const btnDecide = document.getElementById('btn-drawer-decide-appeal');
        const btnExecute = document.getElementById('btn-drawer-execute-followup');

        if (btnAssign) btnAssign.style.display = (!a.assignedReviewerId || a.status === 'AWAITING_REVIEW' || a.status === 'SUBMITTED') ? 'inline-block' : 'none';
        if (btnConflict) btnConflict.style.display = (a.status === 'UNDER_REVIEW' || a.assignedReviewerId) ? 'inline-block' : 'none';
        if (btnDecide) btnDecide.style.display = (a.status === 'UNDER_REVIEW' || a.status === 'AWAITING_REVIEW') ? 'inline-block' : 'none';
        if (btnExecute) btnExecute.style.display = (a.followUpStatus === 'PENDING_EXECUTION') ? 'inline-block' : 'none';

        drawer.style.display = 'flex';
    } catch (err) {
        alert(`Failed to load appeal details: ${err.message}`);
    }
}

async function loadRepeatAnalysisQueue() {
    const tbody = document.getElementById('tbody-repeat-analysis-items');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">Loading repeat-offender analysis...</td></tr>';

    try {
        const analyses = await fetchUnreviewedRepeatAnalyses();
        if (!analyses || analyses.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;color:#94a3b8;">No unreviewed repeat-offender patterns pending human review.</td></tr>';
            return;
        }

        tbody.innerHTML = analyses.map(r => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td><strong>${escapeHtml(r.targetType)} #${r.targetId}</strong><div style="font-size:10px;color:#94a3b8;">${escapeHtml(r.targetName || '')}</div></td>
                <td style="color:#f59e0b; font-weight:600;">${r.qualifyingCaseCount || 0}</td>
                <td style="color:#10b981; font-weight:600;">${r.overturnedAppealsExcluded || 0}</td>
                <td><span class="ticket-badge-pill" style="font-size:10px; background:rgba(239,68,68,0.2); color:#ef4444;">${escapeHtml(r.patternIndicators || 'MULTIPLE_CONFIRMED_VIOLATIONS')}</span></td>
                <td><span class="ticket-badge-pill" style="font-size:10px; background:rgba(245,158,11,0.2); color:#f59e0b;">${escapeHtml(r.humanReviewStatus || 'PENDING_HUMAN_REVIEW')}</span></td>
                <td style="font-size:10px; color:#f87171; max-width:240px;">${escapeHtml(r.humanVerificationNotice || 'HUMAN_VERIFICATION_REQUIRED')}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-review-repeat" data-repeat-id="${r.id}" style="font-size:11px; padding:2px 8px;">Review Pattern</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-review-repeat').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.getAttribute('data-repeat-id');
                currentRepeatRecordId = id;
                const rec = analyses.find(x => String(x.id) === String(id));
                const modal = document.getElementById('modal-review-repeat-analysis');
                if (modal && rec) {
                    document.getElementById('input-repeat-record-id').value = id;
                    document.getElementById('text-repeat-summary').innerHTML = `
                        <div><strong>Target:</strong> ${escapeHtml(rec.targetType)} #${rec.targetId} (${escapeHtml(rec.targetName || '')})</div>
                        <div><strong>Confirmed Cases:</strong> ${rec.qualifyingCaseCount} | <strong>Overturned Excluded:</strong> ${rec.overturnedAppealsExcluded}</div>
                        <div><strong>Pattern:</strong> ${escapeHtml(rec.patternIndicators || '')}</div>
                        <div style="color:#f87171;margin-top:4px;"><strong>Mandatory Notice:</strong> ${escapeHtml(rec.humanVerificationNotice || '')}</div>
                    `;
                    modal.style.display = 'flex';
                }
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;padding:24px;color:#ef4444;">Error loading repeat analysis: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadAuditReportsView() {
    const tbody = document.getElementById('tbody-audit-reports');
    if (!tbody) return;
    tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;padding:24px;color:#94a3b8;">Loading audit reports...</td></tr>';

    try {
        const stats = await fetchTrustSafetyAuditOverview();
        const exportsList = stats?.recentExports || [];
        if (!exportsList.length) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;padding:24px;color:#94a3b8;">No export records generated yet. Click "Generate Audit Report" above.</td></tr>';
            return;
        }

        tbody.innerHTML = exportsList.map(exp => `
            <tr style="border-bottom: 1px solid #334155; font-size: 12px;">
                <td style="font-family: monospace; font-weight: 600; color: #a855f7;">${escapeHtml(exp.exportReference)}</td>
                <td><span class="ticket-badge-pill" style="font-size:10px;">${escapeHtml(exp.reportScope)}</span></td>
                <td style="color:#cbd5e1; font-size:11px;">${formatDate(exp.createdAt)}</td>
                <td style="color:#94a3b8; font-size:11px;">${escapeHtml(exp.generatedByName || 'Admin')}</td>
                <td><span class="ticket-badge-pill" style="font-size:10px; background:rgba(16,185,129,0.2); color:#10b981;">READY</span></td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-download-report" data-exp-id="${exp.id}" data-exp-ref="${exp.exportReference}" style="font-size:11px; padding:2px 8px; color:#38bdf8;">Download CSV</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-download-report').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.currentTarget.getAttribute('data-exp-id');
                const ref = e.currentTarget.getAttribute('data-exp-ref');
                try {
                    await downloadAuditReportDirect(id, `${ref}.csv`);
                } catch (err) {
                    alert(`Download failed: ${err.message}`);
                }
            });
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center;padding:24px;color:#ef4444;">Error loading audit reports: ${escapeHtml(err.message)}</td></tr>`;
    }
}
