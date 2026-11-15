import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { applicationsApi } from './applications.api.js';

const HUMAN_FIELD_LABELS = {
    'full_name': 'Full Legal Name',
    'candidate_email': 'Email Address',
    'candidate_phone': 'Contact Phone Number',
    'work_authorization': 'Are you legally authorized to work in this location?',
    'sponsorship_needed': 'Do you require visa sponsorship now or in the future?',
    'resume_doc': 'Attached Resume ID',
    'notice_period': 'Notice Period',
    'expected_salary': 'Expected Salary (CTC)',
    'current_salary': 'Current Salary (CTC)',
    'years_of_experience': 'Years of Relevant Experience',
    'portfolio_url': 'Portfolio / Website',
    'linkedin_url': 'LinkedIn Profile',
    'github_url': 'GitHub Profile',
    'cover_letter': 'Cover Letter / Executive Statement'
};

function formatFieldKey(key) {
    if (HUMAN_FIELD_LABELS[key]) return HUMAN_FIELD_LABELS[key];
    return String(key)
        .replace(/_/g, ' ')
        .replace(/\b\w/g, char => char.toUpperCase());
}

document.addEventListener('DOMContentLoaded', async () => {
    initTopbar();
    initFooter();

    const urlParams = new URLSearchParams(window.location.search);
    const appId = urlParams.get('id');

    if (!appId) {
        document.getElementById('dtl-loading').innerHTML = `
            <div style="color:#DC2626; font-size:1rem; padding:40px;">
                No application ID specified. <a href="/app/user/applications/applications.html" style="color:#2563EB;">Back to Applications</a>
            </div>
        `;
        return;
    }

    await loadApplication(appId);
});

async function loadApplication(id) {
    const loadingEl = document.getElementById('dtl-loading');
    const contentEl = document.getElementById('dtl-content');

    try {
        let summary = null;
        try {
            const res = await applicationsApi.getApplicationTransparency(id);
            if (res && res.data) {
                summary = res.data;
            }
        } catch (e) {
            console.warn('Could not fetch transparency summary, falling back to basic details', e);
        }

        let app = null;
        if (!summary) {
            const res = await applicationsApi.getApplicationDetails(id);
            app = res && res.data ? res.data : null;
        }

        if (!summary && !app) {
            loadingEl.innerHTML = `
                <div style="color:#DC2626; font-size:1rem; padding:40px;">
                    Application #${escapeHtml(String(id))} was not found or you are not authorized to view it.
                    <div style="margin-top:12px;"><a href="/app/user/applications/applications.html" style="color:#2563EB;">Back to My Applications</a></div>
                </div>
            `;
            return;
        }

        renderDetails(summary, app);
        loadingEl.style.display = 'none';
        contentEl.style.display = 'block';
    } catch (err) {
        loadingEl.innerHTML = `
            <div style="color:#DC2626; font-size:1rem; padding:40px;">
                Failed to load application details: ${escapeHtml(err.message)}
                <div style="margin-top:12px;"><a href="/app/user/applications/applications.html" style="color:#2563EB;">Back to My Applications</a></div>
            </div>
        `;
    }
}

function renderDetails(summary, appFallback) {
    const data = summary || appFallback;
    const appId = data.applicationId || data.id;
    const jobTitle = data.jobTitle || 'Role';
    const companyName = data.companyName || 'Enterprise';
    const status = (data.canonicalStatus || data.status || 'APPLIED').toUpperCase();
    const stage = data.stage || status;
    const initial = companyName.charAt(0).toUpperCase();
    const appliedDate = data.appliedDate || data.createdAt ? new Date(data.createdAt || data.appliedDate).toLocaleDateString() : 'N/A';
    const isTerminal = summary ? summary.terminal : (status === 'WITHDRAWN' || status === 'REJECTED' || status === 'HIRED');

    // Breadcrumb & Hero
    document.getElementById('dtl-crumb-title').textContent = `${jobTitle} (${companyName})`;
    document.getElementById('dtl-avatar').textContent = initial;
    document.getElementById('dtl-job-title').textContent = jobTitle;
    document.getElementById('dtl-company-name').textContent = companyName;
    document.getElementById('dtl-location').textContent = data.location || 'Remote';
    document.getElementById('dtl-id-text').textContent = `#${appId}`;

    const badgeEl = document.getElementById('dtl-status-badge');
    badgeEl.textContent = status;
    badgeEl.className = `usr-badge ${getBadgeClass(status)}`;

    // View Job Posting link
    const viewJobBtn = document.getElementById('dtl-view-job-btn');
    if (data.jobId && viewJobBtn) {
        viewJobBtn.href = `/app/user/job-detail/job-detail.html?id=${data.jobId}`;
        viewJobBtn.style.display = 'inline-flex';
    }

    // Planner & Deadlines link
    const plannerBtn = document.getElementById('dtl-planner-btn');
    if (plannerBtn) {
        plannerBtn.href = `/app/user/planner/planner.html?applicationId=${appId}`;
        plannerBtn.style.display = 'inline-flex';
    }

    // Withdraw button
    const withdrawBtn = document.getElementById('dtl-withdraw-btn');
    if (withdrawBtn) {
        if (!isTerminal) {
            withdrawBtn.style.display = 'inline-block';
            withdrawBtn.onclick = () => handleWithdraw(data);
        } else {
            withdrawBtn.style.display = 'none';
        }
    }

    // 1. Transparency Banner
    const bannerContainer = document.getElementById('dtl-transparency-banner');
    if (bannerContainer) {
        const statusClass = `status-${status.toLowerCase()}`;
        const statusTitle = summary?.statusTitle || `Application Status: ${status}`;
        const statusExplanation = summary?.statusExplanation || 'Your application is progressing through our talent evaluation system.';
        const nextStep = summary?.expectedNextStep || 'Our recruitment team will review your qualifications.';

        bannerContainer.innerHTML = `
            <div class="usr-transparency-banner ${statusClass}">
                <div class="usr-transparency-header">
                    <div class="usr-transparency-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="10"></circle><line x1="12" y1="16" x2="12" y2="12"></line><line x1="12" y1="8" x2="12.01" y2="8"></line></svg>
                        ${escapeHtml(statusTitle)}
                    </div>
                    <span class="usr-badge ${getBadgeClass(status)}">${status}</span>
                </div>
                <p class="usr-transparency-explanation">${escapeHtml(statusExplanation)}</p>
                <div>
                    <span class="usr-next-step-chip">
                        <strong style="color:#1E40AF;">Next Step:</strong>
                        <span>${escapeHtml(nextStep)}</span>
                    </span>
                </div>
            </div>
        `;
    }

    // 2. Next Steps Card (Module 40)
    renderNextSteps(summary, isTerminal);

    // 3. Deadlines & Scheduled Events Card (Module 40)
    renderDeadlines(summary);

    // 4. Response Commitment & Historical Responsiveness Card (Modules 37, 38, 40)
    renderCommitmentAndResponsiveness(summary);

    // 5. Data Transparency & Provenance Card (Module 40)
    renderProvenance(summary);

    // 6. Stepper
    document.getElementById('dtl-stepper-container').innerHTML = buildStepperHtml(status);

    // 7. Candidate Chronological Timeline
    const timelineContainer = document.getElementById('dtl-timeline-container');
    if (timelineContainer) {
        let timelineEvents = summary?.timeline || [];
        if (timelineEvents.length > 0) {
            const isSingleSubmission = timelineEvents.length === 1 && timelineEvents[0].eventType === 'APPLICATION_SUBMITTED';
            timelineContainer.innerHTML = `
                <div class="usr-detail-card">
                    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px; flex-wrap:wrap; gap:8px;">
                        <h3 class="usr-detail-card-title" style="margin:0;">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="12 8 12 12 14 14"></polyline><path d="M3.05 11a9 9 0 1 1 .5 4"></path><polyline points="3 16 3 11 8 11"></polyline></svg>
                            Application Timeline &amp; Milestone Events
                        </h3>
                        <span style="font-size:0.78rem; color:#64748B; background:#F1F5F9; padding:3px 8px; border-radius:4px; font-weight:600;">
                            ${timelineEvents.length} Event${timelineEvents.length === 1 ? '' : 's'} Logged
                        </span>
                    </div>
                    <div class="usr-timeline-container">
                        <div class="usr-timeline-track"></div>
                        ${timelineEvents.map(evt => {
                            const evtDate = evt.timestamp ? new Date(evt.timestamp).toLocaleString() : '';
                            const markerClass = evt.badgeType || 'neutral';
                            const currentTag = evt.isCurrentState ? `<span class="usr-badge usr-badge-primary" style="font-size:0.68rem; padding:2px 6px; margin-left:6px; vertical-align:middle;">Current Stage</span>` : '';
                            return `
                                <div class="usr-timeline-item" data-event-type="${escapeHtml(evt.eventType || '')}">
                                    <div class="usr-timeline-marker ${markerClass}"></div>
                                    <div class="usr-timeline-header">
                                        <span class="usr-timeline-title">
                                            ${escapeHtml(evt.title)}
                                            ${currentTag}
                                        </span>
                                        <span class="usr-timeline-time">${evtDate}</span>
                                    </div>
                                    <div class="usr-timeline-desc">${escapeHtml(evt.description || '')}</div>
                                </div>
                            `;
                        }).join('')}
                    </div>
                    ${isSingleSubmission ? `
                        <div style="margin-top:14px; padding:12px 16px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; font-size:0.83rem; color:#475569; display:flex; align-items:center; gap:8px;">
                            <span style="font-size:1rem;">ℹ️</span>
                            <span><strong>Initial submission logged.</strong> Milestone updates (screening, interviews, decisions) will appear as the hiring organization reviews your application.</span>
                        </div>
                    ` : ''}
                </div>
            `;
        } else {
            timelineContainer.innerHTML = `
                <div class="usr-detail-card">
                    <h3 class="usr-detail-card-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="12 8 12 12 14 14"></polyline><path d="M3.05 11a9 9 0 1 1 .5 4"></path><polyline points="3 16 3 11 8 11"></polyline></svg>
                        Application Timeline &amp; Milestone Events
                    </h3>
                    <div style="padding: 24px; text-align: center; color: #64748B;">
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8" style="margin-bottom:8px;"><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 14 14"></polyline></svg>
                        <p style="margin: 0; font-weight: 600; font-size: 0.95rem; color: #334155;">No additional milestone events recorded yet</p>
                        <p style="margin: 6px 0 0 0; font-size: 0.85rem; color: #64748B;">Your application was logged on ${escapeHtml(appliedDate)} and is currently in <strong>${escapeHtml(status)}</strong> status.</p>
                    </div>
                </div>
            `;
        }
    }

    // 5. Resume Attachment Card
    const resumeContainer = document.getElementById('dtl-resume-card-container');
    const answers = summary?.formAnswers || data.formAnswers || {};
    const resumeId = data.resumeDocumentId || (answers && answers['resume_doc']);
    const downloadUrl = resumeId ? `/api/v1/candidates/me/resumes/${resumeId}/download` : null;

    if (resumeId) {
        resumeContainer.innerHTML = `
            <div class="usr-detail-card">
                <h3 class="usr-detail-card-title">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2"><path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"></path><polyline points="13 2 13 9 20 9"></polyline></svg>
                    Attached Resume &amp; Documents
                </h3>
                <div class="usr-doc-banner">
                    <div class="usr-doc-meta">
                        <div class="usr-doc-icon">
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline></svg>
                        </div>
                        <div>
                            <div class="usr-doc-title">Candidate Resume Document #${escapeHtml(String(resumeId))}</div>
                            <div class="usr-doc-sub">Verified &amp; attached to application submission</div>
                        </div>
                    </div>
                    ${downloadUrl ? `
                        <a href="${downloadUrl}" target="_blank" class="usr-btn usr-btn-sm" style="background:#16A34A; color:#FFF; text-decoration:none; padding:6px 14px; border-radius:6px; font-weight:600; display:inline-flex; align-items:center; gap:6px;">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path><polyline points="7 10 12 15 17 10"></polyline><line x1="12" y1="15" x2="12" y2="3"></line></svg>
                            Download Resume
                        </a>
                    ` : ''}
                </div>
            </div>
        `;
    } else {
        resumeContainer.innerHTML = '';
    }

    // 6. Questionnaire Answers Card
    const answersContainer = document.getElementById('dtl-answers-card-container');
    if (answers && Object.keys(answers).length > 0) {
        answersContainer.innerHTML = `
            <div class="usr-detail-card">
                <h3 class="usr-detail-card-title">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline></svg>
                    Submitted Questionnaire &amp; Screening Responses
                </h3>
                <div class="usr-qa-list">
                    ${Object.entries(answers).map(([k, v]) => `
                        <div class="usr-qa-item">
                            <div class="usr-qa-question">${escapeHtml(formatFieldKey(k))}</div>
                            <div class="usr-qa-answer">${formatFieldValue(k, v)}</div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    } else {
        answersContainer.innerHTML = '';
    }

    // 7. Metadata Right Column
    document.getElementById('dtl-meta-id').textContent = `#${appId}`;
    document.getElementById('dtl-meta-stage').textContent = stage;
    document.getElementById('dtl-meta-applied-date').textContent = appliedDate;
    document.getElementById('dtl-meta-employment').textContent = data.employmentType ? String(data.employmentType).replace(/_/g, ' ') : 'Full-Time';
    document.getElementById('dtl-meta-location').textContent = data.location || 'Remote';

    const salaryItem = document.getElementById('dtl-meta-salary-item');
    if (data.salary || data.formattedSalary) {
        document.getElementById('dtl-meta-salary').textContent = data.formattedSalary || ('$' + data.salary);
        salaryItem.style.display = 'flex';
    } else {
        salaryItem.style.display = 'none';
    }
}

function buildStepperHtml(status) {
    const stages = [
        { key: 'APPLIED', label: '1. Applied' },
        { key: 'SCREENING', label: '2. Screening' },
        { key: 'INTERVIEW', label: '3. Interview' },
        { key: 'OFFER', label: '4. Offer' },
        { key: 'HIRED', label: '5. Hired' }
    ];

    const stageOrder = ['APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED'];
    const currentIdx = stageOrder.indexOf(status);

    if (status === 'WITHDRAWN') {
        return `
            <div style="background:#F1F5F9; border-radius:8px; padding:12px 16px; color:#475569; font-size:0.85rem; font-weight:600; display:flex; align-items:center; gap:8px;">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><line x1="15" y1="9" x2="9" y2="15"></line><line x1="9" y1="9" x2="15" y2="15"></line></svg>
                This application was voluntarily withdrawn by the candidate.
            </div>
        `;
    }

    if (status === 'REJECTED') {
        return `
            <div style="background:#FEF2F2; border-radius:8px; padding:12px 16px; color:#991B1B; font-size:0.85rem; font-weight:600; display:flex; align-items:center; gap:8px;">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><line x1="12" y1="8" x2="12" y2="12"></line><line x1="12" y1="16" x2="12.01" y2="16"></line></svg>
                The hiring team has completed review of this application and chosen not to advance at this time.
            </div>
        `;
    }

    return `
        <div class="usr-stepper-track">
            ${stages.map((st, i) => {
                let stateClass = '';
                if (currentIdx > i) {
                    stateClass = 'completed';
                } else if (currentIdx === i || (st.key === 'INTERVIEW' && status === 'SHORTLISTED')) {
                    stateClass = 'active';
                }
                const icon = stateClass === 'completed' 
                    ? `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"></polyline></svg>` 
                    : String(i + 1);

                return `
                    <div class="usr-stepper-node ${stateClass}">
                        <div class="usr-stepper-circle">${icon}</div>
                        <div class="usr-stepper-label">${st.label}</div>
                    </div>
                `;
            }).join('')}
        </div>
    `;
}

function getBadgeClass(status) {
    switch (status) {
        case 'OFFER':
        case 'HIRED':
            return 'usr-badge-success';
        case 'REJECTED':
            return 'usr-badge-danger';
        case 'WITHDRAWN':
            return 'usr-badge-secondary';
        case 'INTERVIEW':
        case 'SHORTLISTED':
            return 'usr-badge-warning';
        default:
            return 'usr-badge-primary';
    }
}

function formatFieldValue(key, val) {
    if (val === null || val === undefined) return '<span style="color:#94A3B8;">Not provided</span>';

    const valStr = String(val).trim();
    if (valStr.toLowerCase() === 'yes' || val === true) {
        return `<span class="usr-badge usr-badge-success" style="font-size:0.8rem; text-transform:none;">Yes</span>`;
    }
    if (valStr.toLowerCase() === 'no' || val === false) {
        return `<span class="usr-badge usr-badge-secondary" style="font-size:0.8rem; text-transform:none;">No</span>`;
    }

    if (key === 'candidate_email') {
        return `<a href="mailto:${escapeHtml(valStr)}" style="color:#2563EB; text-decoration:none;">${escapeHtml(valStr)}</a>`;
    }
    if (key === 'candidate_phone') {
        return `<a href="tel:${escapeHtml(valStr)}" style="color:#2563EB; text-decoration:none;">${escapeHtml(valStr)}</a>`;
    }

    return escapeHtml(valStr);
}

async function handleWithdraw(data) {
    const appId = data.applicationId || data.id;
    const confirmed = confirm(`Are you sure you want to withdraw your application for ${data.jobTitle || 'this role'}? This action cannot be undone.`);
    if (!confirmed) return;

    const btn = document.getElementById('dtl-withdraw-btn');
    if (btn) {
        btn.disabled = true;
        btn.textContent = 'Withdrawing...';
    }

    try {
        await applicationsApi.withdrawApplication(appId);
        alert('Your application has been withdrawn.');
        await loadApplication(appId);
    } catch (err) {
        if (btn) {
            btn.disabled = false;
            btn.textContent = 'Withdraw Application';
        }
        alert(err.message || 'Failed to withdraw application.');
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

/* ==============================================================================
   MODULE 40: NEXT STEPS, DEADLINES & PROVENANCE RENDERERS
   ============================================================================== */

function renderNextSteps(summary, isTerminal) {
    const container = document.getElementById('dtl-next-steps-container');
    if (!container) return;

    const nextSteps = summary?.nextSteps || [];
    if (!nextSteps.length) {
        container.innerHTML = '';
        return;
    }

    container.innerHTML = `
        <div class="usr-next-steps-card">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px; flex-wrap:wrap; gap:8px;">
                <h3 class="usr-detail-card-title" style="margin:0;">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="9 11 12 14 22 4"></polyline><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"></path></svg>
                    Your Next Steps &amp; Action Plan
                </h3>
                <span style="font-size:0.78rem; color:#64748B; background:#F1F5F9; padding:3px 8px; border-radius:4px; font-weight:600;">
                    ${nextSteps.length} Item${nextSteps.length === 1 ? '' : 's'}
                </span>
            </div>
            <div class="usr-next-steps-list">
                ${nextSteps.map(step => {
                    const isCandidate = step.ownerType === 'CANDIDATE';
                    const isCompleted = step.completed || step.status === 'COMPLETED';
                    const isMandatory = step.obligationType === 'MANDATORY';
                    const isOptional = step.obligationType === 'OPTIONAL';
                    
                    let cardClass = isCompleted ? 'step-completed' : (isCandidate ? 'candidate-action' : 'employer-action');
                    let ownerBadge = isCandidate 
                        ? `<span class="usr-badge usr-badge-primary" style="font-size:0.7rem; padding:2px 6px;">Candidate Action</span>`
                        : `<span class="usr-badge usr-badge-secondary" style="font-size:0.7rem; padding:2px 6px;">Employer Responsibility</span>`;
                    
                    let obligationBadge = isMandatory 
                        ? `<span class="usr-badge usr-badge-danger" style="font-size:0.7rem; padding:2px 6px;">Required</span>`
                        : (isOptional ? `<span class="usr-badge usr-badge-warning" style="font-size:0.7rem; padding:2px 6px;">Optional</span>` : '');

                    let statusBadge = isCompleted 
                        ? `<span class="usr-badge usr-badge-success" style="font-size:0.7rem; padding:2px 6px;">Completed</span>`
                        : (step.status === 'WAITING_ON_EMPLOYER' ? `<span class="usr-badge usr-badge-secondary" style="font-size:0.7rem; padding:2px 6px;">Awaiting Employer</span>` : '');

                    let dueFormatted = step.dueAt ? `<div style="font-size:0.76rem; color:#64748B; margin-top:4px;">Target Due: <strong>${new Date(step.dueAt).toLocaleString()}</strong></div>` : '';

                    return `
                        <div class="usr-next-step-item ${cardClass}">
                            <div style="flex:1;">
                                <div class="usr-next-step-title">
                                    <span>${escapeHtml(step.title)}</span>
                                    ${ownerBadge}
                                    ${obligationBadge}
                                    ${statusBadge}
                                </div>
                                <div class="usr-next-step-desc">${escapeHtml(step.description)}</div>
                                ${dueFormatted}
                            </div>
                            ${step.actionUrl ? `
                                <div style="margin-left:12px; align-self:center;">
                                    <a href="${escapeHtml(step.actionUrl)}" class="usr-btn usr-btn-sm usr-btn-primary" style="text-decoration:none; white-space:nowrap; padding:6px 12px; font-size:0.8rem;">
                                        ${escapeHtml(step.actionLabel || 'View')}
                                    </a>
                                </div>
                            ` : ''}
                        </div>
                    `;
                }).join('')}
            </div>
        </div>
    `;
}

function renderDeadlines(summary) {
    const container = document.getElementById('dtl-deadlines-container');
    if (!container) return;

    const deadlines = summary?.deadlines || [];
    const hasConfirmed = summary?.hasConfirmedDeadlines;

    if (!deadlines.length) {
        container.innerHTML = '';
        return;
    }

    const confirmedCount = deadlines.filter(d => d.confirmed).length;

    container.innerHTML = `
        <div class="usr-deadlines-card">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px; flex-wrap:wrap; gap:8px;">
                <h3 class="usr-detail-card-title" style="margin:0;">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"></rect><line x1="16" y1="2" x2="16" y2="6"></line><line x1="8" y1="2" x2="8" y2="6"></line><line x1="3" y1="10" x2="21" y2="10"></line></svg>
                    Deadlines &amp; Scheduled Milestones
                </h3>
                <span style="font-size:0.78rem; color:#64748B; background:#F1F5F9; padding:3px 8px; border-radius:4px; font-weight:600;">
                    ${hasConfirmed ? `${confirmedCount} Confirmed Milestone${confirmedCount === 1 ? '' : 's'}` : 'No Confirmed Deadlines'}
                </span>
            </div>
            ${!hasConfirmed ? `
                <div style="padding: 16px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; font-size:0.86rem; color:#475569; display:flex; align-items:center; gap:10px;">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><line x1="12" y1="16" x2="12" y2="12"></line><line x1="12" y1="8" x2="12.01" y2="8"></line></svg>
                    <span><strong>No confirmed deadlines currently active.</strong> HirrApp reports authoritative schedules set by the hiring team and never fabricates speculative dates.</span>
                </div>
            ` : `
                <div class="usr-deadlines-list">
                    ${deadlines.map(d => {
                        if (!d.confirmed) return '';
                        const dateFormatted = d.deadlineDate ? new Date(d.deadlineDate).toLocaleString() : 'Pending confirmation';
                        const statusKey = (d.status || 'UPCOMING').toLowerCase();
                        let chipText = d.status || 'UPCOMING';
                        if (d.remainingDays !== null && d.remainingDays !== undefined && (d.status === 'UPCOMING' || d.status === 'APPROACHING')) {
                            chipText = d.remainingDays > 0 ? `${d.remainingDays}d remaining` : `${d.remainingHours || 0}h remaining`;
                        } else if (d.status === 'DUE') {
                            chipText = 'Due Today';
                        } else if (d.status === 'PASSED') {
                            chipText = 'Deadline Passed';
                        }

                        return `
                            <div class="usr-deadline-item">
                                <div style="flex:1;">
                                    <div class="usr-deadline-title">
                                        <span>${escapeHtml(d.deadlineTypeDisplayName || d.deadlineType)}</span>
                                        <span class="usr-deadline-chip ${statusKey}">${escapeHtml(chipText)}</span>
                                    </div>
                                    <div class="usr-deadline-date">
                                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="vertical-align:middle; margin-right:4px;"><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline></svg>
                                        ${dateFormatted} (${escapeHtml(d.timezone || 'UTC')})
                                    </div>
                                    <div style="font-size:0.78rem; color:#64748B; margin-top:3px;">${escapeHtml(d.sourceDescription || '')}</div>
                                </div>
                                ${d.associatedActionUrl ? `
                                    <div>
                                        <a href="${escapeHtml(d.associatedActionUrl)}" class="usr-btn usr-btn-sm usr-btn-secondary" style="text-decoration:none; font-size:0.78rem; padding:4px 10px;">
                                            ${escapeHtml(d.associatedActionLabel || 'Action')}
                                        </a>
                                    </div>
                                ` : ''}
                            </div>
                        `;
                    }).join('')}
                </div>
            `}
        </div>
    `;
}

function renderCommitmentAndResponsiveness(summary) {
    const commitmentContainer = document.getElementById('dtl-commitment-card');
    if (!commitmentContainer) return;

    const activeCommitment = summary?.activeCommitment;
    const historical = summary?.historicalResponsiveness;

    if (!activeCommitment && !historical?.hasHistoricalEvidence) {
        commitmentContainer.innerHTML = '';
        return;
    }

    let commitmentHtml = '';
    if (activeCommitment) {
        const commitType = activeCommitment.commitmentTypeDisplayName || activeCommitment.commitmentType || 'Application Response';
        const dateFormatted = activeCommitment.expectedResponseDate ? new Date(activeCommitment.expectedResponseDate).toLocaleString() : 'Pending confirmation';
        const commitStatus = activeCommitment.computedStatus || activeCommitment.status;
        const isOverdue = activeCommitment.overdue || commitStatus === 'OVERDUE';
        const badgeClass = isOverdue ? 'usr-badge-warning' : (commitStatus === 'MET' ? 'usr-badge-success' : 'usr-badge-primary');

        commitmentHtml = `
            <div class="usr-commitment-top">
                <div style="display:flex; align-items:center; gap:8px;">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline></svg>
                    <strong style="font-size:0.95rem; color:#0F172A;">Stated Recruiter Response Commitment</strong>
                </div>
                <span class="usr-badge ${badgeClass}">${escapeHtml(commitStatus)}</span>
            </div>
            <div class="usr-commitment-deadline">
                <span style="font-size:0.85rem; color:#64748B;">Expected ${escapeHtml(commitType)} by:</span>
                <span class="usr-commitment-date">${dateFormatted}</span>
            </div>
            <div style="font-size:0.88rem; color:#334155; line-height:1.45; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:10px 14px; margin-top:8px;">
                ${escapeHtml(activeCommitment.candidateExplanation || 'The hiring organization has committed to providing a transparent update.')}
            </div>
            ${isOverdue ? `
                <div class="usr-commitment-overdue-alert">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path><line x1="12" y1="9" x2="12" y2="13"></line><line x1="12" y1="17" x2="12.01" y2="17"></line></svg>
                    <div>
                        <strong>Expected Response Date Has Passed</strong><br>
                        The target response date established for this stage has passed. The hiring team has been automatically flagged. Your application status remains actively recorded.
                    </div>
                </div>
            ` : ''}
            ${activeCommitment.revisionCount > 0 ? `
                <div style="font-size:0.78rem; color:#64748B; margin-top:8px; font-style:italic;">
                    Note: Timeline revised from previous date${activeCommitment.revisionReason ? ` (${escapeHtml(activeCommitment.revisionReason)})` : ''}.
                </div>
            ` : ''}
        `;
    }

    let historicalHtml = '';
    if (historical && historical.hasHistoricalEvidence && historical.historicalEvidence) {
        const ev = historical.historicalEvidence;
        historicalHtml = `
            <div class="usr-historical-resp-box">
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:6px; flex-wrap:wrap; gap:6px;">
                    <strong style="color:#581C87; font-size:0.88rem; display:flex; align-items:center; gap:6px;">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2v4M12 18v4M4.93 4.93l2.83 2.83M16.24 16.24l2.83 2.83M2 12h4M18 12h4M4.93 19.07l2.83-2.83M16.24 7.76l2.83-2.83"/></svg>
                        Historical Track Record
                    </strong>
                    <span class="usr-badge usr-badge-primary" style="font-size:0.68rem; padding:2px 6px;">
                        ${escapeHtml(ev.evidenceTier || 'OBSERVED')}
                    </span>
                </div>
                <div style="display:flex; gap:16px; margin:6px 0; font-size:0.82rem; color:#4A044E; flex-wrap:wrap;">
                    <span>Median Response: <strong>${ev.medianResponseDays !== null ? `${ev.medianResponseDays} days` : 'N/A'}</strong></span>
                    <span>Response Rate: <strong>${ev.responseRatePct !== null ? `${ev.responseRatePct}%` : 'N/A'}</strong></span>
                </div>
                <div style="font-size:0.74rem; color:#701A75; line-height:1.35; font-style:italic;">
                    Note: Historical data reflects aggregate past hiring response times and is distinct from this application's SLA.
                </div>
            </div>
        `;
    }

    commitmentContainer.innerHTML = `
        <div class="usr-commitment-card">
            ${commitmentHtml}
            ${historicalHtml}
        </div>
    `;
}

function renderProvenance(summary) {
    const container = document.getElementById('dtl-provenance-container');
    if (!container) return;

    const indicators = summary?.provenanceIndicators || [];
    if (!indicators.length) {
        container.innerHTML = '';
        return;
    }

    container.innerHTML = `
        <div class="usr-provenance-card">
            <h3 class="usr-detail-card-title" style="margin-bottom:12px;">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"></path></svg>
                Data Provenance &amp; Verification
            </h3>
            <div style="display:flex; flex-direction:column; gap:8px;">
                ${indicators.map(ind => {
                    const provType = ind.provenanceType || 'NOT_AVAILABLE';
                    const badgeClass = provType.toLowerCase().replace(/_/g, '-');
                    const labelText = provType.replace(/_/g, ' ');
                    return `
                        <div class="usr-provenance-item">
                            <div style="display:flex; justify-content:space-between; align-items:center; gap:6px;">
                                <span style="font-size:0.82rem; font-weight:600; color:#1E293B;">${escapeHtml(ind.label)}</span>
                                <span class="usr-prov-badge ${badgeClass}">${escapeHtml(labelText)}</span>
                            </div>
                            <div style="font-size:0.75rem; color:#64748B; line-height:1.35;">${escapeHtml(ind.explanation)}</div>
                        </div>
                    `;
                }).join('')}
            </div>
        </div>
    `;
}
