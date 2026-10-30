import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { applicationsApi } from './applications.api.js';

let applications = [];
let drawerEl = null;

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

async function initApplicationsPage() {
    initTopbar();
    initFooter();

    initDrawerDOM();
    setupSearch();
    await loadApplications();

    // Deep-link support (?id=361)
    const urlParams = new URLSearchParams(window.location.search);
    const initialId = urlParams.get('id');
    if (initialId) {
        await openApplicationDrawer(initialId);
    }
}

async function loadApplications() {
    const tbody = document.getElementById('applications-table-body');
    try {
        const res = await applicationsApi.getMyApplications(0, 50);
        if (res && res.data && res.data.content) {
            applications = res.data.content;
            renderApplications(applications);
        } else {
            renderEmpty();
        }
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; color:#DC2626; padding:20px;">Failed to load applications. Please ensure you are logged in.</td></tr>`;
    }
}

function renderApplications(list) {
    const tbody = document.getElementById('applications-table-body');
    if (!tbody) return;

    if (!list || list.length === 0) {
        renderEmpty();
        return;
    }

    tbody.innerHTML = list.map(app => {
        const status = (app.status || 'APPLIED').toUpperCase();
        const stage = (app.stage || status);
        const badgeClass = getBadgeClass(status);
        const dateStr = app.appliedDate || app.createdAt ? new Date(app.createdAt || app.appliedDate).toLocaleDateString() : 'N/A';
        const companyName = app.companyName || 'Enterprise';
        const initial = companyName.charAt(0).toUpperCase();

        return `
            <tr style="cursor:pointer;" class="usr-app-row" data-app-id="${app.id}">
                <td>
                    <div style="display:flex; align-items:center; gap:12px;">
                        <div style="width:36px; height:36px; border-radius:8px; background:#EFF6FF; color:#1D4ED8; font-weight:700; display:flex; align-items:center; justify-content:center; font-size:0.95rem; border:1px solid #BFDBFE;">
                            ${initial}
                        </div>
                        <div>
                            <strong style="color:var(--usr-text-main, #0F172A); font-size:0.92rem;">${escapeHtml(app.jobTitle || 'Role')}</strong>
                            <div style="font-size:0.75rem; color:#64748B;">Application #${app.id}</div>
                        </div>
                    </div>
                </td>
                <td><strong style="color:#334155;">${escapeHtml(companyName)}</strong></td>
                <td>${dateStr}</td>
                <td><span class="usr-stage-step active">${escapeHtml(stage)}</span></td>
                <td><span class="usr-badge ${badgeClass}">${escapeHtml(status)}</span></td>
                <td>
                    <div style="display:flex; gap:8px; align-items:center;">
                        <button class="usr-btn usr-btn-sm usr-btn-primary btn-view-app" data-app-id="${app.id}" style="padding:6px 14px; font-weight:600; display:inline-flex; align-items:center; gap:6px;">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"></path><circle cx="12" cy="12" r="3"></circle></svg>
                            View Details
                        </button>
                        <a href="/app/user/applications/application-detail.html?id=${app.id}" class="usr-btn usr-btn-sm usr-btn-secondary" style="padding:6px 10px; font-weight:600; text-decoration:none; display:inline-flex; align-items:center; gap:4px;" title="Open in Dedicated Page" onclick="event.stopPropagation();">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"></path><polyline points="15 3 21 3 21 9"></polyline><line x1="10" y1="14" x2="21" y2="3"></line></svg>
                        </a>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.usr-app-row').forEach(row => {
        row.addEventListener('click', (e) => {
            // Prevent drawer if clicking directly on link
            if (e.target.closest('a')) return;
            const appId = row.getAttribute('data-app-id');
            openApplicationDrawer(appId);
        });
    });

    tbody.querySelectorAll('.btn-view-app').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const appId = btn.getAttribute('data-app-id');
            openApplicationDrawer(appId);
        });
    });
}

function renderEmpty() {
    const tbody = document.getElementById('applications-table-body');
    if (!tbody) return;
    tbody.innerHTML = `
        <tr>
            <td colspan="6" style="text-align:center; padding:36px 16px; color:#64748B;">
                <p style="margin:0 0 12px 0; font-size: 0.95rem;">No active job applications found.</p>
                <a href="/app/user/jobs/jobs.html" class="usr-btn usr-btn-sm usr-btn-primary" style="display:inline-block; text-decoration:none;">Browse Open Jobs</a>
            </td>
        </tr>
    `;
}

function setupSearch() {
    const input = document.getElementById('app-search');
    if (!input) return;

    input.addEventListener('input', () => {
        const query = input.value.trim().toLowerCase();
        if (!query) {
            renderApplications(applications);
            return;
        }

        const filtered = applications.filter(a =>
            (a.jobTitle && a.jobTitle.toLowerCase().includes(query)) ||
            (a.companyName && a.companyName.toLowerCase().includes(query)) ||
            (a.status && a.status.toLowerCase().includes(query)) ||
            (String(a.id).includes(query))
        );
        renderApplications(filtered);
    });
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

function initDrawerDOM() {
    if (drawerEl) return;

    drawerEl = document.createElement('div');
    drawerEl.id = 'usr-app-drawer-backdrop';
    drawerEl.className = 'usr-drawer-backdrop';
    drawerEl.innerHTML = `
        <div class="usr-drawer-panel" id="usr-app-drawer-panel">
            <!-- Header -->
            <div class="usr-drawer-header">
                <div class="usr-drawer-brand-row">
                    <div class="usr-company-avatar" id="drw-avatar">H</div>
                    <div class="usr-drawer-title-box">
                        <h2 id="drw-job-title">Loading Application...</h2>
                        <div class="usr-drawer-subtitle">
                            <span id="drw-company-name">Company</span> &bull; 
                            <span id="drw-location">Location</span> &bull; 
                            <span>Ref: <strong id="drw-ref">#---</strong></span>
                        </div>
                    </div>
                </div>
                <div class="usr-drawer-header-actions">
                    <a id="drw-full-page-btn" href="#" target="_blank" class="usr-icon-btn" title="Open in Dedicated Page">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"></path><polyline points="15 3 21 3 21 9"></polyline><line x1="10" y1="14" x2="21" y2="3"></line></svg>
                    </a>
                    <button type="button" class="usr-icon-btn" id="drw-close-btn" title="Close">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"></line><line x1="6" y1="6" x2="18" y2="18"></line></svg>
                    </button>
                </div>
            </div>

            <!-- Scrollable Body -->
            <div class="usr-drawer-body" id="drw-body">
                <!-- Dynamically Rendered -->
            </div>

            <!-- Footer -->
            <div class="usr-drawer-footer">
                <div id="drw-status-box"></div>
                <div style="display:flex; gap:10px; align-items:center;">
                    <button type="button" id="drw-withdraw-btn" class="usr-btn usr-btn-sm" style="background:#EF4444; color:#FFFFFF; border:none; padding:8px 16px; border-radius:6px; cursor:pointer; font-weight:600; display:none;">
                        Withdraw Application
                    </button>
                    <button type="button" id="drw-done-btn" class="usr-btn usr-btn-sm usr-btn-secondary" style="padding:8px 18px; border-radius:6px; cursor:pointer;">
                        Close
                    </button>
                </div>
            </div>
        </div>
    `;

    document.body.appendChild(drawerEl);

    drawerEl.addEventListener('click', (e) => {
        if (e.target === drawerEl) closeApplicationDrawer();
    });

    drawerEl.querySelector('#drw-close-btn')?.addEventListener('click', closeApplicationDrawer);
    drawerEl.querySelector('#drw-done-btn')?.addEventListener('click', closeApplicationDrawer);

    window.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && drawerEl.classList.contains('active')) {
            closeApplicationDrawer();
        }
    });
}

export async function openApplicationDrawer(appId) {
    if (!drawerEl) initDrawerDOM();

    // Show backdrop immediately with loading state
    drawerEl.style.display = 'flex';
    requestAnimationFrame(() => drawerEl.classList.add('active'));

    const bodyEl = drawerEl.querySelector('#drw-body');
    bodyEl.innerHTML = `
        <div style="text-align:center; padding:60px 20px; color:#64748B;">
            <div style="display:inline-block; width:36px; height:36px; border:3px solid #E2E8F0; border-top-color:#2563EB; border-radius:50%; animation:usrSpin 0.8s linear infinite;"></div>
            <p style="margin-top:16px; font-weight:600;">Loading application details...</p>
        </div>
        <style>@keyframes usrSpin { to { transform: rotate(360deg); } }</style>
    `;

    try {
        let summary = null;
        try {
            const res = await applicationsApi.getApplicationTransparency(appId);
            if (res && res.data) {
                summary = res.data;
            }
        } catch (e) {
            console.warn('Could not fetch transparency summary, falling back to basic details', e);
        }

        let app = null;
        if (!summary) {
            try {
                const res = await applicationsApi.getApplicationDetails(appId);
                if (res && res.data) {
                    app = res.data;
                }
            } catch (e) {
                app = applications.find(a => String(a.id) === String(appId));
            }
        }

        if (!summary && !app) {
            bodyEl.innerHTML = `<div style="text-align:center; padding:40px; color:#DC2626;">Application #${escapeHtml(String(appId))} not found.</div>`;
            return;
        }

        renderDrawerContent(summary, app);
    } catch (err) {
        bodyEl.innerHTML = `<div style="text-align:center; padding:40px; color:#DC2626;">Failed to load application details: ${escapeHtml(err.message)}</div>`;
    }
}

function renderDrawerContent(summary, appFallback) {
    const data = summary || appFallback;
    const appId = data.applicationId || data.id;
    const jobTitle = data.jobTitle || 'Role';
    const companyName = data.companyName || 'Enterprise';
    const status = (data.canonicalStatus || data.status || 'APPLIED').toUpperCase();
    const stage = data.stage || status;
    const initial = companyName.charAt(0).toUpperCase();
    const appliedDate = data.appliedDate || data.createdAt ? new Date(data.createdAt || data.appliedDate).toLocaleDateString() : 'N/A';
    const isTerminal = summary ? summary.terminal : (status === 'WITHDRAWN' || status === 'REJECTED' || status === 'HIRED');

    // Update Header
    drawerEl.querySelector('#drw-avatar').textContent = initial;
    drawerEl.querySelector('#drw-job-title').textContent = jobTitle;
    drawerEl.querySelector('#drw-company-name').textContent = companyName;
    drawerEl.querySelector('#drw-location').textContent = data.location || 'Remote';
    drawerEl.querySelector('#drw-ref').textContent = `#${appId}`;

    const fullPageBtn = drawerEl.querySelector('#drw-full-page-btn');
    if (fullPageBtn) {
        fullPageBtn.href = `/app/user/applications/application-detail.html?id=${appId}`;
    }

    // 1. Transparency Banner (Human explanation & Next steps)
    const statusClass = `status-${status.toLowerCase()}`;
    const statusTitle = summary?.statusTitle || `Application Status: ${status}`;
    const statusExplanation = summary?.statusExplanation || 'Your application is progressing through our talent evaluation system.';
    const nextStep = summary?.expectedNextStep || 'Our recruitment team will review your qualifications.';

    const transparencyBannerHtml = `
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

    // 2. Response Commitment Card (Module 48 core)
    let commitmentCardHtml = '';
    const activeCommitment = summary?.activeCommitment;
    if (activeCommitment) {
        const commitType = activeCommitment.commitmentTypeDisplayName || activeCommitment.commitmentType || 'Application Response';
        const dateFormatted = activeCommitment.expectedResponseDate ? new Date(activeCommitment.expectedResponseDate).toLocaleString() : 'Pending confirmation';
        const commitStatus = activeCommitment.computedStatus || activeCommitment.status;
        const isOverdue = activeCommitment.overdue || commitStatus === 'OVERDUE';
        const badgeClass = isOverdue ? 'usr-badge-warning' : (commitStatus === 'MET' ? 'usr-badge-success' : 'usr-badge-primary');

        commitmentCardHtml = `
            <div class="usr-commitment-card">
                <div class="usr-commitment-top">
                    <div style="display:flex; align-items:center; gap:8px;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline></svg>
                        <strong style="font-size:0.95rem; color:#0F172A;">Employer Response Commitment</strong>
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
            </div>
        `;
    }

    // 3. Journey Stepper
    const stepperHtml = buildStepperHtml(status);

    // 4. Candidate Chronological Timeline
    let timelineHtml = '';
    const timelineEvents = summary?.timeline || [];
    if (timelineEvents.length > 0) {
        timelineHtml = `
            <div class="usr-detail-card">
                <h3 class="usr-detail-card-title">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="12 8 12 12 14 14"></polyline><path d="M3.05 11a9 9 0 1 1 .5 4"></path><polyline points="3 16 3 11 8 11"></polyline></svg>
                    Application Timeline &amp; Milestone Events
                </h3>
                <div class="usr-timeline-container">
                    <div class="usr-timeline-track"></div>
                    ${timelineEvents.map(evt => {
                        const evtDate = evt.timestamp ? new Date(evt.timestamp).toLocaleString() : '';
                        const markerClass = evt.badgeType || 'neutral';
                        return `
                            <div class="usr-timeline-item">
                                <div class="usr-timeline-marker ${markerClass}"></div>
                                <div class="usr-timeline-header">
                                    <span class="usr-timeline-title">${escapeHtml(evt.title)}</span>
                                    <span class="usr-timeline-time">${evtDate}</span>
                                </div>
                                <div class="usr-timeline-desc">${escapeHtml(evt.description || '')}</div>
                            </div>
                        `;
                    }).join('')}
                </div>
            </div>
        `;
    }

    // 5. Questionnaire Answers
    const answers = summary?.formAnswers || data.formAnswers || {};
    let answersHtml = '';
    if (answers && Object.keys(answers).length > 0) {
        answersHtml = `
            <div class="usr-detail-card">
                <h3 class="usr-detail-card-title">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline></svg>
                    Submitted Questionnaire Responses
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
    }

    // 6. Resume Card
    const resumeId = data.resumeDocumentId || (answers && answers['resume_doc']);
    const downloadUrl = resumeId ? `/api/v1/candidates/me/resumes/${resumeId}/download` : null;
    const resumeHtml = resumeId ? `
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
    ` : '';

    // Render Full Body
    const bodyEl = drawerEl.querySelector('#drw-body');
    bodyEl.innerHTML = `
        ${transparencyBannerHtml}

        ${commitmentCardHtml}

        <!-- Interactive Progression Stepper -->
        <div class="usr-stepper-card">
            <div class="usr-stepper-header">
                <span class="usr-stepper-title">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"></polyline></svg>
                    Progression Journey
                </span>
                <span class="usr-badge ${getBadgeClass(status)}">${status}</span>
            </div>
            ${stepperHtml}
        </div>

        ${timelineHtml}

        <!-- Snapshot -->
        <div class="usr-detail-card">
            <h3 class="usr-detail-card-title">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"></rect><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"></path></svg>
                Role &amp; Submission Information
            </h3>
            <div class="usr-info-grid">
                <div class="usr-info-item">
                    <span class="usr-info-label">Application ID</span>
                    <span class="usr-info-value">#${appId}</span>
                </div>
                <div class="usr-info-item">
                    <span class="usr-info-label">Current Stage</span>
                    <span class="usr-info-value" style="color:#2563EB;">${escapeHtml(stage)}</span>
                </div>
                <div class="usr-info-item">
                    <span class="usr-info-label">Applied Date</span>
                    <span class="usr-info-value">${appliedDate}</span>
                </div>
                <div class="usr-info-item">
                    <span class="usr-info-label">Work Location</span>
                    <span class="usr-info-value">${escapeHtml(data.location || 'Remote')}</span>
                </div>
                ${data.salary || data.formattedSalary ? `
                    <div class="usr-info-item">
                        <span class="usr-info-label">Target Compensation</span>
                        <span class="usr-info-value" style="color:#16A34A;">${escapeHtml(data.formattedSalary || ('$' + data.salary))}</span>
                    </div>
                ` : ''}
                ${data.jobId ? `
                    <div class="usr-info-item">
                        <span class="usr-info-label">Official Job Posting</span>
                        <span class="usr-info-value">
                            <a href="/app/user/job-detail/job-detail.html?id=${data.jobId}" target="_blank" style="color:#2563EB; text-decoration:none; font-weight:700; display:inline-flex; align-items:center; gap:4px;">
                                View Job Description
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="7" y1="17" x2="17" y2="7"></line><polyline points="7 7 17 7 17 17"></polyline></svg>
                            </a>
                        </span>
                    </div>
                ` : ''}
            </div>
        </div>

        ${answersHtml}

        ${resumeHtml}
    `;

    // Footer actions
    const footerStatusBox = drawerEl.querySelector('#drw-status-box');
    footerStatusBox.innerHTML = `
        <span style="font-size:0.8rem; color:#64748B;">Application ID: #${appId}</span>
    `;

    const withdrawBtn = drawerEl.querySelector('#drw-withdraw-btn');
    if (withdrawBtn) {
        if (!isTerminal) {
            withdrawBtn.style.display = 'inline-block';
            withdrawBtn.onclick = () => handleWithdraw(data);
        } else {
            withdrawBtn.style.display = 'none';
        }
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

    const btn = drawerEl.querySelector('#drw-withdraw-btn');
    if (btn) {
        btn.disabled = true;
        btn.textContent = 'Withdrawing...';
    }

    try {
        await applicationsApi.withdrawApplication(appId);
        alert('Your application has been withdrawn.');
        await loadApplications();
        await openApplicationDrawer(appId);
    } catch (err) {
        if (btn) {
            btn.disabled = false;
            btn.textContent = 'Withdraw Application';
        }
        alert(err.message || 'Failed to withdraw application.');
    }
}

export function closeApplicationDrawer() {
    if (drawerEl) {
        drawerEl.classList.remove('active');
        setTimeout(() => {
            drawerEl.style.display = 'none';
        }, 250);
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

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initApplicationsPage);
} else {
    initApplicationsPage();
}
