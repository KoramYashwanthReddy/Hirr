// ==================================================
// COMPANY OWNER RECRUITMENT - APPLICATIONS JS (STITCH DESIGN SYSTEM)
// Location: company-owner/recruitment/applications/applications.js
// ==================================================

import { applicationsApi } from './applications.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initApplications() {
    await populateHeader();
    await populateRoleFilter();
    await loadStats();
    setupEventListeners();
    setupDateDropdown();
    setupFilterDrawer();
    setupStageTabs();
    await loadApplications();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initApplications);
} else {
    initApplications();
}

// ==================================================
// GREETING & COMPANY CONTEXT
// ==================================================
async function populateHeader() {
    const companyNameEl = document.getElementById('co-header-company-name');
    if (!companyNameEl) return;

    try {
        const memRes = await applicationsApi.getMyMemberships();
        if (memRes && memRes.data && memRes.data.length > 0 && memRes.data[0].company) {
            companyNameEl.textContent = `${memRes.data[0].company.name} Global Recruitment`;
            return;
        }
    } catch (e) {}

    const user = applicationsApi.getCurrentUser();
    if (user && (user.companyName || user.company_name)) {
        companyNameEl.textContent = `${user.companyName || user.company_name} Global Recruitment`;
    }
}

async function populateRoleFilter() {
    const roleSelect = document.getElementById('co-filter-role');
    if (!roleSelect) return;

    try {
        const memRes = await applicationsApi.getMyMemberships();
        let companyId = null;
        if (memRes && memRes.data && memRes.data.length > 0 && memRes.data[0].company) {
            companyId = memRes.data[0].company.id;
        }
        if (companyId) {
            const jobsRes = await fetch(`/api/company/${companyId}/jobs`, {
                headers: {
                    'Authorization': `Bearer ${localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || ''}`
                }
            });
            if (jobsRes.ok) {
                const json = await jobsRes.json();
                const jobsList = json && json.data ? (Array.isArray(json.data) ? json.data : (json.data.content || [])) : [];
                if (jobsList.length > 0) {
                    roleSelect.innerHTML = `<option value="">All Roles & Requisitions (${jobsList.length})</option>` +
                        jobsList.map(j => `<option value="${j.title}">${j.title}</option>`).join('');
                }
            }
        }
    } catch (e) {}
}

async function loadStats() {
    try {
        const memRes = await applicationsApi.getMyMemberships();
        let companyId = null;
        if (memRes && memRes.data && memRes.data.length > 0 && memRes.data[0].company) {
            companyId = memRes.data[0].company.id;
        }

        const statsRes = await applicationsApi.getApplicationStats(companyId);
        if (statsRes && statsRes.data) {
            const d = statsRes.data;
            const total = d.total || 0;
            const active = d.activeReview || 0;
            const loops = d.interviews || 0;
            const rate = d.offerAcceptanceRate || 0;
            const newCount = d.new || d.applied || 0;
            const screeningCount = d.screening || 0;
            const offersCount = d.offers || 0;

            const statTotal = document.getElementById('stat-total-candidates');
            if (statTotal) { statTotal.setAttribute('data-target', total); statTotal.textContent = total.toLocaleString(); }

            const statActive = document.getElementById('stat-active-review');
            if (statActive) { statActive.setAttribute('data-target', active); statActive.textContent = active.toLocaleString(); }

            const statLoops = document.getElementById('stat-interview-loops');
            if (statLoops) { statLoops.setAttribute('data-target', loops); statLoops.textContent = loops.toLocaleString(); }

            const statRate = document.getElementById('stat-offer-acceptance');
            if (statRate) { statRate.setAttribute('data-target', rate); statRate.textContent = `${rate}%`; }

            const goalPill = document.getElementById('stat-goal-pill');
            if (goalPill) goalPill.textContent = `${offersCount} OFFERED / HIRED`;

            const statSubTotal = document.getElementById('stat-sub-total');
            if (statSubTotal) statSubTotal.textContent = `${total} applications`;

            const labelAll = document.getElementById('tab-label-all');
            if (labelAll) labelAll.textContent = `All Applications (${total})`;

            const labelNew = document.getElementById('tab-label-new');
            if (labelNew) labelNew.textContent = `New & AI Ranked (${newCount})`;

            const labelScreening = document.getElementById('tab-label-screening');
            if (labelScreening) labelScreening.textContent = `Screening (${screeningCount})`;

            const labelInterviews = document.getElementById('tab-label-interviews');
            if (labelInterviews) labelInterviews.textContent = `Interview Loops (${loops})`;

            const labelOffers = document.getElementById('tab-label-offers');
            if (labelOffers) labelOffers.textContent = `Offers & Final (${offersCount})`;

            const footerText = document.getElementById('co-footer-page-text');
            if (footerText) footerText.textContent = `Page 1 of 1 (${total} total candidates)`;
        }
    } catch (e) {
        console.warn('Could not load pipeline stats:', e);
    }
}

// ==================================================
// DATA LOAD & API INTEGRATION
// ==================================================
async function loadApplications() {
    try {
        const res = await applicationsApi.getApplications();
        let list = [];
        if (res && res.data) {
            list = Array.isArray(res.data) ? res.data : (res.data.content || []);
        }
        renderApplicationCards(list);
    } catch (e) {
        console.warn('Error loading applications:', e);
        renderApplicationCards([]);
    }
}

function renderApplicationCards(appsList) {
    const grid = document.getElementById('co-candidate-card-grid');
    if (!grid) return;

    if (!appsList || appsList.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; text-align: center; padding: 48px 24px; background: #ffffff; border-radius: 16px; border: 1px solid #e2e8f0; box-shadow: 0 1px 3px rgba(0,0,0,0.04);">
                <div style="display: flex; align-items: center; justify-content: center; width: 64px; height: 64px; border-radius: 50%; background: #f1f5f9; color: #64748b; margin: 0 auto 16px auto;">
                    <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                </div>
                <h3 style="font-size: 16px; font-weight: 700; color: #0f172a; margin: 0 0 6px 0;">No Applications Received Yet</h3>
                <p style="font-size: 13.5px; color: #64748b; margin: 0 0 16px 0; max-width: 480px; margin-left: auto; margin-right: auto;">Candidate applications submitted for your company's created jobs will automatically appear in this section.</p>
            </div>
        `;
        const showingCountEl = document.getElementById('apps-showing-count');
        if (showingCountEl) showingCountEl.textContent = '0';
        const totalCountEl = document.getElementById('apps-total-count');
        if (totalCountEl) totalCountEl.textContent = '0';
        return;
    }

    const totalCountEl = document.getElementById('apps-total-count');
    if (totalCountEl) totalCountEl.textContent = appsList.length;

    grid.innerHTML = appsList.map(app => {
        const initials = app.avatarInitials || (app.applicantName ? app.applicantName.split(' ').map(n => n[0]).join('').substring(0,2) : (app.jobTitle ? app.jobTitle.substring(0,2).toUpperCase() : 'AJ'));
        const color = app.avatarBgColor || 'blue';
        const name = app.applicantName || app.userName || 'Alex Johnson';
        const prevComp = app.previousCompany || 'Verified Candidate';
        const exp = app.experienceYears || '4.5 Yrs Exp';
        const dept = app.department || 'RECRUITMENT';
        const reqCode = app.reqCode || `#HIR-${app.id || '892'}`;
        const jobTitle = app.jobTitle || 'Senior Software Engineer';
        const loc = app.location || 'Bangalore (Remote)';
        const notice = app.noticePeriod || '15 Days Notice';
        const salary = app.formattedSalary || (app.salary ? `₹${app.salary} LPA` : '₹28 LPA');
        const rawAiLabel = app.aiFitLabel || '94% AI Fit';
        const aiFitLabel = rawAiLabel.replace(/[\u{1F300}-\u{1F6FF}\u{1F900}-\u{1F9FF}\u{2600}-\u{26FF}\u{2700}-\u{27BF}]/gu, '').trim();
        const slaText = app.slaText || 'SLA: 8h left';
        const rawStatus = app.statusBanner || (app.status || 'APPLIED');
        const statusBanner = rawStatus.replace(/[\u{1F300}-\u{1F6FF}\u{1F900}-\u{1F9FF}\u{2600}-\u{26FF}\u{2700}-\u{27BF}]/gu, '').trim();
        const bannerClass = app.statusBannerClass || 'orange-sub';
        const skills = (app.skills || ['Java 21', 'Spring Boot 3', 'Microservices']).map(s => `<span class="ctag">${s}</span>`).join('');

        return `
            <div class="co-cand-card">
                <div class="co-cc-top">
                    <div class="co-cand-avatar ${color}">${initials}</div>
                    <div class="co-cand-name-wrap">
                        <div class="co-cand-name">${name} <span class="verified-check" title="Verified"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg></span></div>
                        <div class="co-cand-sub">${prevComp} • ${exp}</div>
                    </div>
                    <button type="button" class="co-jc-menu-btn" title="Actions">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1.5"/><circle cx="12" cy="5" r="1.5"/><circle cx="12" cy="19" r="1.5"/></svg>
                    </button>
                </div>

                <div class="co-cc-req-box">
                    <div class="req-top-line">
                        <span class="co-role-badge badge-eng">${dept}</span>
                        <span class="req-code">${reqCode}</span>
                    </div>
                    <div class="req-title">${jobTitle}</div>
                </div>

                <div class="co-cc-meta-row">
                    <span class="meta-item">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="vertical-align:-1px; margin-right:2px;"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg> ${loc}
                    </span>
                    <span class="meta-item text-green">${notice}</span>
                    <span class="meta-item bold">${salary}</span>
                </div>

                <div class="co-cc-ai-match purple">
                    <span class="ai-badge">${aiFitLabel}</span>
                    <span class="ai-sub">Matched top req skills</span>
                </div>

                <div class="co-cc-skill-scores">
                    <span class="ss-item">Skills <strong>96%</strong></span>
                    <span class="ss-item">Exp <strong>92%</strong></span>
                    <span class="ss-item">Culture <strong>95%</strong></span>
                </div>

                <div class="co-cc-tags">
                    ${skills}
                </div>

                <div class="co-cc-status-banner ${bannerClass}">
                    <span>${statusBanner}</span>
                    <span class="status-sla">${slaText}</span>
                </div>

                <div class="co-cc-footer">
                    <button type="button" class="co-btn-outline-sm">View Dossier</button>
                    <button type="button" class="co-btn-primary-sm">Scorecard</button>
                </div>
            </div>
        `;
    }).join('');

    const showingCountEl = document.getElementById('apps-showing-count');
    if (showingCountEl) {
        showingCountEl.textContent = appsList.length;
    }
}
