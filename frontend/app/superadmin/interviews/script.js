/**
 * HYRR Super Admin - Interviews Monitoring Script
 * Feature: static/app/superadmin/interviews/
 */

let allIntsList = [];
let filteredIntsList = [];
let intTrendChartInstance = null;

// Filter State
let drawerSelectedIntFilters = {
    status: '',
    company: '',
    interviewer: ''
};

// Checkbox Selection State
let selectedIntIds = new Set();

// Pagination State
let intCurrentPage = 1;
let intPageSize = 10;

document.addEventListener('DOMContentLoaded', async () => {
    updateDateTimeDisplay();
    renderIntStatsGrid();
    renderUpcomingInterviewsWidget();
    initTrendChart();
    bindEvents();
    await loadInterviews();
});

function updateDateTimeDisplay() {
    const el = document.getElementById('header-current-datetime');
    if (!el) return;
    const now = new Date();
    const days = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    
    const dayName = days[now.getDay()];
    const monthName = months[now.getMonth()];
    const dateNum = String(now.getDate()).padStart(2, '0');
    const year = now.getFullYear();
    
    let hours = now.getHours();
    const minutes = String(now.getMinutes()).padStart(2, '0');
    const ampm = hours >= 12 ? 'PM' : 'AM';
    hours = hours % 12;
    hours = hours ? hours : 12;
    const strHours = String(hours).padStart(2, '0');
    
    el.textContent = `${dayName}, ${monthName} ${dateNum}, ${year}, ${strHours}:${minutes} ${ampm} (IST)`;
}

function renderIntStatsGrid() {
    const grid = document.getElementById('int-stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Interviews -->
        <div class="sa-int-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square blue">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Total Interviews</span>
                    <span class="sa-stat-val" id="stat-val-tot-int">542</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 18%</span>
                        <span style="color:#64748B; font-weight:400;">+83 this month</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 2. Scheduled -->
        <div class="sa-int-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square orange">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Scheduled</span>
                    <span class="sa-stat-val" id="stat-val-sched">210</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 12%</span>
                        <span style="color:#64748B; font-weight:400;">+22 this month</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 3. Completed -->
        <div class="sa-int-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square green">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Completed</span>
                    <span class="sa-stat-val" id="stat-val-completed">248</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 28%</span>
                        <span style="color:#64748B; font-weight:400;">+54 this month</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 4. Cancelled / No-Show -->
        <div class="sa-int-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square red">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Cancelled / No-Show</span>
                    <span class="sa-stat-val" id="stat-val-cancelled">84</span>
                    <div class="sa-stat-trend down">
                        <span>↓ 14%</span>
                        <span style="color:#64748B; font-weight:400;">+8 this month</span>
                    </div>
                </div>
            </div>
        </div>
    `;
}

async function loadInterviews() {
    const defaultInts = [
        { id: 1, candidateName: 'Alice Walker', candidateEmail: 'alice.walker@email.com', candidateInitials: 'AW', interviewer: 'Dave Miller', interviewerInitials: 'DM', jobTitle: 'Senior Java Backend Engineer', company: 'Acme Tech', companyInitial: 'A', companyBg: '#0F172A', status: 'Scheduled', scheduledDate: '24/09/2026', scheduledTime: '10:00 AM' },
        { id: 2, candidateName: 'Bob Miller', candidateEmail: 'bob.miller@email.com', candidateInitials: 'BM', interviewer: 'Sarah Jenkins', interviewerInitials: 'SJ', jobTitle: 'Lead Product Manager', company: 'Global Logistics', companyInitial: 'G', companyBg: '#1E3A8A', status: 'Completed', scheduledDate: '21/09/2026', scheduledTime: '02:30 PM' },
        { id: 3, candidateName: 'Charlie Davis', candidateEmail: 'charlie.davis@email.com', candidateInitials: 'CD', interviewer: 'Michael Chen', interviewerInitials: 'MC', jobTitle: 'DevOps Architect', company: 'Starlight Financial', companyInitial: 'S', companyBg: '#2563EB', status: 'Scheduled', scheduledDate: '25/09/2026', scheduledTime: '11:00 AM' },
        { id: 4, candidateName: 'Sophia Patel', candidateEmail: 'sophia.patel@email.com', candidateInitials: 'SP', interviewer: 'Emily Brown', interviewerInitials: 'EB', jobTitle: 'Frontend Developer', company: 'NextGen Solutions', companyInitial: 'N', companyBg: '#7C3AED', status: 'In Progress', scheduledDate: '22/09/2026', scheduledTime: '03:00 PM' },
        { id: 5, candidateName: 'Rohan Jain', candidateEmail: 'rohan.jain@email.com', candidateInitials: 'RJ', interviewer: 'David Wilson', interviewerInitials: 'DW', jobTitle: 'Data Analyst', company: 'Bright Minds', companyInitial: 'B', companyBg: '#475569', status: 'Scheduled', scheduledDate: '23/09/2026', scheduledTime: '10:30 AM' },
        { id: 6, candidateName: 'Neha Thomas', candidateEmail: 'neha.thomas@email.com', candidateInitials: 'NT', interviewer: 'Lisa Moore', interviewerInitials: 'LM', jobTitle: 'UI/UX Designer', company: 'CloudMatrix', companyInitial: 'C', companyBg: '#64748B', status: 'Cancelled', scheduledDate: '20/09/2026', scheduledTime: '01:00 PM' },
        { id: 7, candidateName: 'Vikram Kumar', candidateEmail: 'vikram.kumar@email.com', candidateInitials: 'VK', interviewer: 'Robert Taylor', interviewerInitials: 'RT', jobTitle: 'QA Engineer', company: 'GreenEnergy', companyInitial: 'G', companyBg: '#059669', status: 'Completed', scheduledDate: '19/09/2026', scheduledTime: '04:00 PM' },
        { id: 8, candidateName: 'Priya Singh', candidateEmail: 'priya.singh@email.com', candidateInitials: 'PS', interviewer: 'Anna White', interviewerInitials: 'AW', jobTitle: 'Product Designer', company: 'UrbanBuild Infra', companyInitial: 'U', companyBg: '#DC2626', status: 'Scheduled', scheduledDate: '24/09/2026', scheduledTime: '02:00 PM' },
        { id: 9, candidateName: 'Arjun Mehta', candidateEmail: 'arjun.mehta@email.com', candidateInitials: 'AM', interviewer: 'James Lee', interviewerInitials: 'JL', jobTitle: 'Machine Learning Engineer', company: 'DataNest', companyInitial: 'D', companyBg: '#1D4ED8', status: 'No-Show', scheduledDate: '21/09/2026', scheduledTime: '11:30 AM' },
        { id: 10, candidateName: 'Karan Lal', candidateEmail: 'karan.lal@email.com', candidateInitials: 'KL', interviewer: 'Olivia Martin', interviewerInitials: 'OM', jobTitle: 'Business Analyst', company: 'TalentBridge', companyInitial: 'T', companyBg: '#2563EB', status: 'Scheduled', scheduledDate: '26/09/2026', scheduledTime: '10:00 AM' },
        { id: 11, candidateName: 'Meera Nair', candidateEmail: 'meera.nair@email.com', candidateInitials: 'MN', interviewer: 'Dave Miller', interviewerInitials: 'DM', jobTitle: 'Cloud Architect', company: 'Acme Tech', companyInitial: 'A', companyBg: '#0F172A', status: 'Scheduled', scheduledDate: '27/09/2026', scheduledTime: '11:30 AM' },
        { id: 12, candidateName: 'Rahul Verma', candidateEmail: 'rahul.verma@email.com', candidateInitials: 'RV', interviewer: 'Sarah Jenkins', interviewerInitials: 'SJ', jobTitle: 'Technical Recruiter', company: 'Global Logistics', companyInitial: 'G', companyBg: '#1E3A8A', status: 'Completed', scheduledDate: '28/09/2026', scheduledTime: '04:00 PM' }
    ];

    let summaryData = null;

    try {
        let apiInts = null;
        if (window.InterviewsAPI) {
            if (typeof window.InterviewsAPI.fetchInterviews === 'function') {
                apiInts = await window.InterviewsAPI.fetchInterviews({ page: 0, size: 50 });
            }
            if (typeof window.InterviewsAPI.fetchSummary === 'function') {
                summaryData = await window.InterviewsAPI.fetchSummary();
            }
        } else if (window.superAdminApi && typeof window.superAdminApi.getInterviews === 'function') {
            const res = await window.superAdminApi.getInterviews(0, 50);
            apiInts = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(apiInts) && apiInts.length > 0) {
            allIntsList = apiInts.map((i, idx) => {
                let status = 'Scheduled';
                const st = String(i.status || '').toUpperCase();
                if (st === 'COMPLETED' || st === 'PASSED' || st === 'COMPLETED_PASSED') {
                    status = 'Completed';
                } else if (st === 'CANCELLED' || st === 'REJECTED' || st === 'NO_SHOW' || st === 'CANCELLED_NO_SHOW') {
                    status = 'Cancelled';
                } else if (st === 'IN_PROGRESS' || st === 'IN PROGRESS') {
                    status = 'In Progress';
                } else {
                    status = 'Scheduled';
                }

                const candName = i.candidateName || i.candidate?.name || i.candidate || `Candidate #${i.id || idx + 1}`;
                const candEmail = i.candidateEmail || i.candidate?.email || `${candName.toLowerCase().replace(/[^a-z0-9]/g, '')}@email.com`;
                const candInitials = i.candidate?.initials || getInitials(candName);

                const interviewer = i.interviewerName || (Array.isArray(i.interviewers) && i.interviewers[0]?.name) || i.interviewer || 'Dave Miller';
                const interviewerInitials = (Array.isArray(i.interviewers) && i.interviewers[0]?.initials) || getInitials(interviewer);

                const jobTitle = i.jobTitle || i.title || 'Senior Software Engineer';
                const company = i.companyName || i.company || 'Acme Tech';

                let dateStr = '24/09/2026';
                let timeStr = '10:00 AM';
                if (i.scheduledAt) {
                    const d = new Date(i.scheduledAt);
                    if (!isNaN(d.getTime())) {
                        dateStr = String(d.getDate()).padStart(2, '0') + '/' + String(d.getMonth() + 1).padStart(2, '0') + '/' + d.getFullYear();
                        let hrs = d.getHours();
                        const mins = String(d.getMinutes()).padStart(2, '0');
                        const ampm = hrs >= 12 ? 'PM' : 'AM';
                        hrs = hrs % 12 || 12;
                        timeStr = `${String(hrs).padStart(2, '0')}:${mins} ${ampm}`;
                    }
                } else if (i.scheduledOn) {
                    dateStr = i.scheduledOn;
                    if (i.time) timeStr = i.time;
                }

                return {
                    id: i.id || (idx + 1),
                    candidateName: candName,
                    candidateEmail: candEmail,
                    candidateInitials: candInitials,
                    interviewer: interviewer,
                    interviewerInitials: interviewerInitials,
                    jobTitle: jobTitle,
                    company: company,
                    companyInitial: company.charAt(0).toUpperCase(),
                    companyBg: ['#0F172A', '#1E3A8A', '#2563EB', '#7C3AED', '#475569'][idx % 5],
                    status: status,
                    scheduledDate: dateStr,
                    scheduledTime: timeStr
                };
            });
        } else {
            allIntsList = defaultInts;
        }
    } catch (e) {
        console.warn('API fetch interviews notice:', e);
        allIntsList = defaultInts;
    }

    updateIntMetricsAndWidgets(summaryData);
    applyFilters();
}

function applyFilters() {
    const searchVal = (document.getElementById('int-search-input')?.value || '').toLowerCase().trim();

    filteredIntsList = allIntsList.filter(i => {
        if (searchVal) {
            const matchName = (i.candidateName || '').toLowerCase().includes(searchVal);
            const matchInt = (i.interviewer || '').toLowerCase().includes(searchVal);
            const matchTitle = (i.jobTitle || '').toLowerCase().includes(searchVal);
            const matchComp = (i.company || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchInt && !matchTitle && !matchComp) return false;
        }

        if (drawerSelectedIntFilters.status && i.status !== drawerSelectedIntFilters.status) return false;
        if (drawerSelectedIntFilters.company && i.company !== drawerSelectedIntFilters.company) return false;
        if (drawerSelectedIntFilters.interviewer && i.interviewer !== drawerSelectedIntFilters.interviewer) return false;

        return true;
    });

    intCurrentPage = 1;
    renderInterviewsTable();
}

function renderInterviewsTable() {
    const tbody = document.getElementById('interviews-table-body');
    const footerText = document.getElementById('showing-ints-text');
    if (!tbody) return;

    if (filteredIntsList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:2.5rem; color:#64748B; font-weight:500;">No interviews match the specified criteria.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allIntsList.length} interviews`;
        renderIntsPagination();
        updateBulkBarUI();
        return;
    }

    const totalItems = filteredIntsList.length;
    const totalPages = Math.ceil(totalItems / intPageSize);
    if (intCurrentPage > totalPages) intCurrentPage = totalPages;

    const startIdx = (intCurrentPage - 1) * intPageSize;
    const endIdx = Math.min(startIdx + intPageSize, totalItems);
    const pagedItems = filteredIntsList.slice(startIdx, endIdx);

    tbody.innerHTML = pagedItems.map((item, idx) => {
        const isSelected = selectedIntIds.has(item.id);
        const globalIdx = startIdx + idx + 1;

        let statusHtml = `<span class="sa-status-pill-scheduled"><span style="font-size:0.6rem;">●</span> Scheduled</span>`;
        if (item.status === 'Completed') {
            statusHtml = `<span class="sa-status-pill-completed"><span style="font-size:0.6rem;">●</span> Completed</span>`;
        } else if (item.status === 'In Progress') {
            statusHtml = `<span class="sa-status-pill-in-progress"><span style="font-size:0.6rem;">●</span> In Progress</span>`;
        } else if (item.status === 'Cancelled' || item.status === 'No-Show') {
            statusHtml = `<span class="sa-status-pill-cancelled"><span style="font-size:0.6rem;">●</span> ${item.status}</span>`;
        }

        return `
            <tr id="int-row-${item.id}" style="${isSelected ? 'background-color:#F1F5F9;' : ''}">
                <td>
                    <input type="checkbox" class="sa-row-check" data-id="${item.id}" ${isSelected ? 'checked' : ''} onchange="toggleIntRowSelection(${item.id}, this.checked)" style="cursor:pointer;">
                </td>
                <td style="font-weight:500; color:#64748B;">${globalIdx}</td>
                <td>
                    <div class="sa-cand-cell-flex">
                        <div class="sa-cand-avatar">${item.candidateInitials}</div>
                        <div class="sa-cand-meta">
                            <span class="sa-cand-name">${escapeHtml(item.candidateName)}</span>
                            <span class="sa-cand-email">${escapeHtml(item.candidateEmail)}</span>
                        </div>
                    </div>
                </td>
                <td>
                    <div class="sa-interviewer-cell-flex">
                        <div class="sa-interviewer-avatar">${item.interviewerInitials}</div>
                        <span style="color:#334155; font-weight:500;">${escapeHtml(item.interviewer)}</span>
                    </div>
                </td>
                <td style="color:#334155; font-weight:500;">${escapeHtml(item.jobTitle)}</td>
                <td>
                    <div class="sa-comp-cell-flex">
                        <div class="sa-comp-avatar-square" style="background:${item.companyBg || '#0F172A'};">${item.companyInitial}</div>
                        <span style="color:#334155; font-weight:500;">${escapeHtml(item.company)}</span>
                    </div>
                </td>
                <td>${statusHtml}</td>
                <td style="color:#475569; white-space:nowrap;">
                    <div style="display:flex; flex-direction:column;">
                        <span style="font-weight:500; color:#0F172A;">${item.scheduledDate}</span>
                        <span style="font-size:0.72rem; color:#64748B;">${item.scheduledTime}</span>
                    </div>
                </td>
                <td style="text-align:right; white-space:nowrap;">
                    <div style="display:inline-flex; gap:6px; align-items:center;">
                        <button class="sa-action-btn-view" onclick="openInterviewDetailView(${item.id})">View</button>
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-action-btn-more" onclick="toggleIntActionMenu(${item.id}, event)" title="More Actions">...</button>
                            <div id="int-action-menu-${item.id}" class="sa-action-dropdown-menu hidden">
                                <button onclick="openInterviewDetailView(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    View Interview Details
                                </button>
                                <button onclick="openEditIntModal(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    Edit Details
                                </button>
                                <button onclick="updateSingleIntStatus(${item.id}, 'Scheduled')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                    Mark Scheduled
                                </button>
                                <button onclick="updateSingleIntStatus(${item.id}, 'Completed')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                                    Mark Completed
                                </button>
                                <button onclick="updateSingleIntStatus(${item.id}, 'Cancelled')">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                                    Mark Cancelled
                                </button>
                                <div class="sa-dropdown-divider"></div>
                                <button class="danger" onclick="deleteSingleIntRecord(${item.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Delete Record
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    if (footerText) {
        footerText.textContent = `Showing ${startIdx + 1} to ${endIdx} of ${totalItems} interviews`;
    }

    renderIntsPagination();
    updateBulkBarUI();
}

function renderIntsPagination() {
    const container = document.querySelector('.sa-pagination-controls');
    if (!container) return;

    const totalItems = filteredIntsList.length;
    const totalPages = Math.ceil(totalItems / intPageSize) || 1;

    let html = `
        <button class="sa-page-btn" ${intCurrentPage <= 1 ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToIntPage(${intCurrentPage - 1})">&lt;</button>
    `;

    for (let p = 1; p <= totalPages; p++) {
        if (p === 1 || p === totalPages || (p >= intCurrentPage - 1 && p <= intCurrentPage + 1)) {
            html += `<button class="sa-page-btn ${p === intCurrentPage ? 'active' : ''}" onclick="goToIntPage(${p})">${p}</button>`;
        } else if (p === intCurrentPage - 2 || p === intCurrentPage + 2) {
            html += `<span style="color:#94A3B8; font-size:0.75rem;">...</span>`;
        }
    }

    html += `
        <button class="sa-page-btn" ${intCurrentPage >= totalPages ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToIntPage(${intCurrentPage + 1})">&gt;</button>
        <select class="sa-filter-select-pill" style="margin-left:8px; padding:4px 8px; font-size:0.75rem;" onchange="changeIntPageSize(Number(this.value))">
            <option value="10" ${intPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="20" ${intPageSize === 20 ? 'selected' : ''}>20 per page</option>
            <option value="50" ${intPageSize === 50 ? 'selected' : ''}>50 per page</option>
        </select>
    `;

    container.innerHTML = html;
}

function goToIntPage(p) {
    const totalPages = Math.ceil(filteredIntsList.length / intPageSize) || 1;
    if (p < 1 || p > totalPages) return;
    intCurrentPage = p;
    renderInterviewsTable();
}

function changeIntPageSize(size) {
    intPageSize = size;
    intCurrentPage = 1;
    renderInterviewsTable();
}

/* ==========================================================================
   POP-UP SIDE FILTER DRAWER FUNCTIONS
   ========================================================================== */

function openIntFilterDrawer() {
    const backdrop = document.getElementById('int-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
}

function closeIntFilterDrawer() {
    const backdrop = document.getElementById('int-filter-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
}

function selectIntFilterChip(chipEl) {
    if (!chipEl) return;
    const filterGroup = chipEl.getAttribute('data-filter');
    const container = chipEl.parentElement;
    if (container) {
        container.querySelectorAll('.sa-filter-chip').forEach(c => c.classList.remove('active'));
    }
    chipEl.classList.add('active');
}

function resetIntFilterDrawerChips() {
    const backdrop = document.getElementById('int-filter-drawer-backdrop');
    if (!backdrop) return;
    backdrop.querySelectorAll('.sa-filter-chips-flex').forEach(flex => {
        const chips = flex.querySelectorAll('.sa-filter-chip');
        chips.forEach((c, idx) => {
            if (idx === 0) c.classList.add('active');
            else c.classList.remove('active');
        });
    });
}

function applyIntFilterDrawer() {
    const backdrop = document.getElementById('int-filter-drawer-backdrop');
    if (!backdrop) return;

    drawerSelectedIntFilters = {
        status: '',
        company: '',
        interviewer: ''
    };

    backdrop.querySelectorAll('.sa-filter-chip.active').forEach(chip => {
        const group = chip.getAttribute('data-filter');
        const val = chip.getAttribute('data-value') || '';
        if (group && drawerSelectedIntFilters.hasOwnProperty(group)) {
            drawerSelectedIntFilters[group] = val;
        }
    });

    closeIntFilterDrawer();
    applyFilters();
}

function resetIntFilters() {
    const searchInput = document.getElementById('int-search-input');
    if (searchInput) searchInput.value = '';

    drawerSelectedIntFilters = { status: '', company: '', interviewer: '' };
    resetIntFilterDrawerChips();
    applyFilters();
}

/* ==========================================================================
   CHECKBOX SELECTION & BULK ACTIONS FUNCTIONS
   ========================================================================== */

function toggleSelectAllInts(masterEl) {
    const totalItems = filteredIntsList.length;
    const startIdx = (intCurrentPage - 1) * intPageSize;
    const endIdx = Math.min(startIdx + intPageSize, totalItems);
    const currentPageItems = filteredIntsList.slice(startIdx, endIdx);

    if (masterEl.checked) {
        currentPageItems.forEach(item => selectedIntIds.add(item.id));
    } else {
        currentPageItems.forEach(item => selectedIntIds.delete(item.id));
    }

    renderInterviewsTable();
}

function toggleIntRowSelection(id, isChecked) {
    if (isChecked) {
        selectedIntIds.add(id);
    } else {
        selectedIntIds.delete(id);
    }

    const rowEl = document.getElementById(`int-row-${id}`);
    if (rowEl) {
        rowEl.style.backgroundColor = isChecked ? '#F1F5F9' : '';
    }

    updateBulkBarUI();
}

function updateBulkBarUI() {
    const bulkBar = document.getElementById('int-bulk-actions-bar');
    const countBadge = document.getElementById('bulk-selected-count');
    const checkAllHeader = document.getElementById('check-all-ints');

    const selectedCount = selectedIntIds.size;

    if (bulkBar && countBadge) {
        if (selectedCount > 0) {
            countBadge.textContent = `${selectedCount} interview${selectedCount > 1 ? 's' : ''} selected`;
            bulkBar.classList.remove('hidden');
        } else {
            bulkBar.classList.add('hidden');
        }
    }

    if (checkAllHeader) {
        const totalItems = filteredIntsList.length;
        if (totalItems === 0) {
            checkAllHeader.checked = false;
        } else {
            const startIdx = (intCurrentPage - 1) * intPageSize;
            const endIdx = Math.min(startIdx + intPageSize, totalItems);
            const currentPageItems = filteredIntsList.slice(startIdx, endIdx);
            const allSelected = currentPageItems.length > 0 && currentPageItems.every(i => selectedIntIds.has(i.id));
            checkAllHeader.checked = allSelected;
        }
    }
}

function clearIntSelections() {
    selectedIntIds.clear();
    const checkAllHeader = document.getElementById('check-all-ints');
    if (checkAllHeader) checkAllHeader.checked = false;
    renderInterviewsTable();
}

function bulkUpdateIntStatus(newStatus) {
    if (selectedIntIds.size === 0) return;

    allIntsList.forEach(item => {
        if (selectedIntIds.has(item.id)) {
            item.status = newStatus;
        }
    });

    clearIntSelections();
    applyFilters();
}

function bulkDeleteIntRecords() {
    if (selectedIntIds.size === 0) return;
    if (!confirm(`Are you sure you want to delete ${selectedIntIds.size} selected interview(s)?`)) return;

    allIntsList = allIntsList.filter(item => !selectedIntIds.has(item.id));
    clearIntSelections();
    applyFilters();
}

/* ==========================================================================
   ROW ACTION DROPDOWN & INDIVIDUAL ACTIONS
   ========================================================================== */

function toggleIntActionMenu(id, event) {
    if (event) event.stopPropagation();

    const targetMenu = document.getElementById(`int-action-menu-${id}`);
    const isAlreadyOpen = targetMenu && !targetMenu.classList.contains('hidden');

    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });

    if (targetMenu && !isAlreadyOpen) {
        targetMenu.classList.remove('hidden');
        targetMenu.classList.remove('open-upwards');

        const triggerBtn = event ? (event.currentTarget || event.target.closest('button')) : targetMenu.parentElement;
        const btnRect = triggerBtn ? triggerBtn.getBoundingClientRect() : targetMenu.parentElement.getBoundingClientRect();

        const spaceBelow = window.innerHeight - btnRect.bottom;
        const spaceAbove = btnRect.top;
        const menuHeight = targetMenu.offsetHeight || 190;

        const row = targetMenu.closest('tr');
        const parentTbody = row ? row.parentElement : null;
        const rows = parentTbody ? Array.from(parentTbody.children) : [];
        const rowIndex = row ? rows.indexOf(row) : -1;

        // Top 2 rows should NEVER open upwards into filter bar/table header
        const isTopRow = (rowIndex === 0 || rowIndex === 1);
        const hasEnoughAboveSpace = spaceAbove > (menuHeight + 40);
        const isConstrainedBelow = spaceBelow < (menuHeight + 20);

        if (!isTopRow && isConstrainedBelow && hasEnoughAboveSpace) {
            targetMenu.classList.add('open-upwards');
        } else {
            targetMenu.classList.remove('open-upwards');
        }
    }
}

document.addEventListener('click', (e) => {
    if (!e.target.closest('.sa-action-dropdown-wrap')) {
        closeAllIntContextMenus();
    }
});

function updateSingleIntStatus(id, newStatus) {
    const item = allIntsList.find(i => String(i.id) === String(id));
    if (item) {
        item.status = newStatus;
        applyFilters();
    }
}

function deleteSingleIntRecord(id) {
    if (!confirm('Are you sure you want to delete this interview record?')) return;
    allIntsList = allIntsList.filter(i => String(i.id) !== String(id));
    selectedIntIds.delete(id);
    applyFilters();
}

/* ==========================================================================
   MODAL & WIDGET RENDERING
   ========================================================================== */

function updateIntMetricsAndWidgets(summaryData = null) {
    const totEl = document.getElementById('stat-val-tot-int');
    const schedEl = document.getElementById('stat-val-sched');
    const compEl = document.getElementById('stat-val-completed');
    const cancEl = document.getElementById('stat-val-cancelled');

    let total = allIntsList.length;
    let sched = allIntsList.filter(i => i.status === 'Scheduled' || i.status === 'In Progress').length;
    let comp = allIntsList.filter(i => i.status === 'Completed').length;
    let canc = allIntsList.filter(i => i.status === 'Cancelled' || i.status === 'No-Show').length;

    if (summaryData) {
        if (typeof summaryData.totalInterviews === 'number') total = summaryData.totalInterviews;
        if (typeof summaryData.upcoming === 'number') sched = summaryData.upcoming;
        if (typeof summaryData.completed === 'number') comp = summaryData.completed;
        if (typeof summaryData.cancelled === 'number') canc = summaryData.cancelled;
    }

    if (totEl) totEl.textContent = total;
    if (schedEl) schedEl.textContent = sched;
    if (compEl) compEl.textContent = comp;
    if (cancEl) cancEl.textContent = canc;

    renderUpcomingInterviewsWidget();
    initTrendChart(sched, comp, canc);
}

function renderUpcomingInterviewsWidget() {
    const container = document.getElementById('upcoming-interviews-container');
    if (!container) return;

    let list = allIntsList.filter(i => i.status === 'Scheduled' || i.status === 'In Progress');
    if (list.length === 0 && allIntsList.length > 0) {
        list = allIntsList.slice(0, 4);
    } else {
        list = list.slice(0, 4);
    }

    if (list.length === 0) {
        container.innerHTML = `<div style="padding: 1.5rem; text-align: center; color: #94A3B8; font-size: 0.85rem;">No upcoming interviews scheduled</div>`;
        return;
    }

    container.innerHTML = list.map(item => `
        <div class="sa-upcoming-int-item">
            <div class="sa-upcoming-int-left">
                <div class="sa-upcoming-avatar">${item.candidateInitials || getInitials(item.candidateName)}</div>
                <div class="sa-upcoming-info">
                    <span class="sa-upcoming-name">${escapeHtml(item.candidateName)}</span>
                    <span class="sa-upcoming-sub">${escapeHtml(item.jobTitle)} — ${escapeHtml(item.company)}</span>
                </div>
            </div>
            <div class="sa-upcoming-time-badge">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                <span>${item.scheduledDate || '24/09/2026'}<br>${item.scheduledTime || '10:00 AM'}</span>
            </div>
        </div>
    `).join('');
}

function initTrendChart(schedVal = 210, compVal = 248, cancVal = 84) {
    const canvas = document.getElementById('intTrendChart');
    if (!canvas) return;

    if (intTrendChartInstance) intTrendChartInstance.destroy();

    const ctx = canvas.getContext('2d');
    
    // Generate dynamic month labels for past 6 months up to current month
    const months = [];
    const now = new Date();
    for (let i = 5; i >= 0; i--) {
        const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
        months.push(d.toLocaleString('default', { month: 'short' }));
    }

    const scaleData = (val) => [
        Math.round(val * 0.45),
        Math.round(val * 0.58),
        Math.round(val * 0.72),
        Math.round(val * 0.82),
        Math.round(val * 0.92),
        val
    ];

    const maxVal = Math.max(schedVal, compVal, cancVal, 10);
    const maxY = Math.ceil((maxVal * 1.25) / 10) * 10;

    // Gradient Fills
    const schedGrad = ctx.createLinearGradient(0, 0, 0, 200);
    schedGrad.addColorStop(0, 'rgba(37, 99, 235, 0.15)');
    schedGrad.addColorStop(1, 'rgba(37, 99, 235, 0.01)');

    const compGrad = ctx.createLinearGradient(0, 0, 0, 200);
    compGrad.addColorStop(0, 'rgba(5, 150, 105, 0.15)');
    compGrad.addColorStop(1, 'rgba(5, 150, 105, 0.01)');

    const cancGrad = ctx.createLinearGradient(0, 0, 0, 200);
    cancGrad.addColorStop(0, 'rgba(220, 38, 38, 0.15)');
    cancGrad.addColorStop(1, 'rgba(220, 38, 38, 0.01)');

    intTrendChartInstance = new Chart(ctx, {
        type: 'line',
        data: {
            labels: months,
            datasets: [
                {
                    label: 'Scheduled',
                    data: scaleData(schedVal),
                    borderColor: '#2563EB',
                    backgroundColor: schedGrad,
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2,
                    pointRadius: 4,
                    pointBackgroundColor: '#2563EB'
                },
                {
                    label: 'Completed',
                    data: scaleData(compVal),
                    borderColor: '#059669',
                    backgroundColor: compGrad,
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2,
                    pointRadius: 4,
                    pointBackgroundColor: '#059669'
                },
                {
                    label: 'Cancelled',
                    data: scaleData(cancVal),
                    borderColor: '#DC2626',
                    backgroundColor: cancGrad,
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2,
                    pointRadius: 4,
                    pointBackgroundColor: '#DC2626'
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: { backgroundColor: '#0F172A', titleFont: { family: 'Inter' } }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } }
                },
                y: {
                    grid: { color: '#F1F5F9' },
                    ticks: { color: '#94A3B8', font: { size: 11, family: 'Inter' } },
                    min: 0,
                    max: maxY
                }
            }
        }
    });
}

function bindEvents() {
    const searchInput = document.getElementById('int-search-input');
    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(applyFilters, 250);
        });
    }

    // Modal bindings
    const modal = document.getElementById('int-modal');
    const form = document.getElementById('int-form');
    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-schedule-modal' || e.target.closest('#btn-open-schedule-modal')) {
            openScheduleInterviewView();
        }
        if (e.target.id === 'btn-close-int-modal' || e.target.closest('#btn-close-int-modal') ||
            e.target.id === 'btn-cancel-int-modal' || e.target.closest('#btn-cancel-int-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('int-input-edit-id')?.value;
            const cand = document.getElementById('int-input-candidate')?.value.trim();
            const interviewer = document.getElementById('int-input-interviewer')?.value.trim();
            const title = document.getElementById('int-input-title')?.value.trim();
            const comp = document.getElementById('int-input-company')?.value.trim();
            const time = document.getElementById('int-input-time')?.value.trim();
            const status = document.getElementById('int-input-status')?.value;

            if (cand && title) {
                if (editId) {
                    const target = allIntsList.find(i => String(i.id) === String(editId));
                    if (target) {
                        target.candidateName = cand;
                        target.interviewer = interviewer;
                        target.jobTitle = title;
                        target.company = comp;
                        target.status = status;
                        if (time) {
                            const parts = time.split(' ');
                            target.scheduledDate = parts[0] || '24/09/2026';
                            target.scheduledTime = parts.slice(1).join(' ') || '10:00 AM';
                        }
                    }
                } else {
                    allIntsList.unshift({
                        id: Math.floor(11 + Math.random() * 50),
                        candidateName: cand,
                        candidateEmail: `${cand.toLowerCase().replace(/[^a-z0-9]/g, '')}@email.com`,
                        candidateInitials: getInitials(cand),
                        interviewer: interviewer || 'Dave Miller',
                        interviewerInitials: getInitials(interviewer || 'Dave Miller'),
                        jobTitle: title,
                        company: comp || 'Acme Tech',
                        companyInitial: (comp || 'A').charAt(0).toUpperCase(),
                        companyBg: '#0F172A',
                        status: status || 'Scheduled',
                        scheduledDate: '24/09/2026',
                        scheduledTime: '10:00 AM'
                    });
                }
                applyFilters();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

function openCreateIntModal() {
    const modal = document.getElementById('int-modal');
    const titleText = document.getElementById('int-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-int-modal');
    const editIdInput = document.getElementById('int-input-edit-id');
    const form = document.getElementById('int-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    if (titleText) titleText.textContent = 'Schedule New Interview';
    if (submitBtn) submitBtn.textContent = 'Save Schedule';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditIntModal(id) {
    const item = allIntsList.find(i => String(i.id) === String(id));
    const modal = document.getElementById('int-modal');
    const titleText = document.getElementById('int-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-int-modal');
    const editIdInput = document.getElementById('int-input-edit-id');
    const candInput = document.getElementById('int-input-candidate');
    const intInput = document.getElementById('int-input-interviewer');
    const titleInput = document.getElementById('int-input-title');
    const compInput = document.getElementById('int-input-company');
    const timeInput = document.getElementById('int-input-time');
    const statusSelect = document.getElementById('int-input-status');

    if (item) {
        if (editIdInput) editIdInput.value = item.id;
        if (candInput) candInput.value = item.candidateName || '';
        if (intInput) intInput.value = item.interviewer || '';
        if (titleInput) titleInput.value = item.jobTitle || '';
        if (compInput) compInput.value = item.company || '';
        if (timeInput) timeInput.value = `${item.scheduledDate} ${item.scheduledTime}`;
        if (statusSelect) statusSelect.value = item.status || 'Scheduled';
        if (titleText) titleText.textContent = `Edit Interview #${item.id}`;
        if (submitBtn) submitBtn.textContent = 'Save Changes';
    }

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function getInitials(name) {
    if (!name) return 'C';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
    }
    return parts[0].substring(0, 2).toUpperCase();
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

/* Interview Detail View Logic */
let currentIntDetailId = null;

window.openInterviewDetailView = function(id) {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => menu.classList.add('hidden'));
    const item = allIntsList.find(i => String(i.id) === String(id)) || allIntsList[0];
    if (!item) return;

    currentIntDetailId = item.id;

    // Helper status styling
    let statusPillClass = 'sa-status-pill-scheduled';
    let statusLabel = '● INTERVIEW SCHEDULED';
    let statusText = item.status || 'Scheduled';

    if (item.status === 'Completed') {
        statusPillClass = 'sa-status-pill-completed';
        statusLabel = '● COMPLETED';
    } else if (item.status === 'Cancelled' || item.status === 'No-Show') {
        statusPillClass = 'sa-status-pill-cancelled';
        statusLabel = `● ${item.status.toUpperCase()}`;
    } else if (item.status === 'In Progress') {
        statusPillClass = 'sa-status-pill-in-progress';
        statusLabel = '● IN PROGRESS';
    }

    const candName = item.candidateName || `Candidate #${item.id}`;
    const candEmail = item.candidateEmail || `${candName.toLowerCase().replace(/[^a-z0-9]/g, '')}@email.com`;
    const candInitials = item.candidateInitials || getInitials(candName);
    const interviewerName = item.interviewer || 'Dave Miller';
    const interviewerInitials = item.interviewerInitials || getInitials(interviewerName);
    const jobTitle = item.jobTitle || 'Senior Software Engineer';
    const companyName = item.company || 'Acme Tech';
    const schedDate = item.scheduledDate || '24/09/2026';
    const schedTime = item.scheduledTime || '10:00 AM';

    // Hero Avatar & Header
    const heroAvatar = document.getElementById('id-hero-avatar');
    const heroName = document.getElementById('id-hero-name');
    const heroStatusPill = document.getElementById('id-hero-status-pill');
    const heroContactLine = document.getElementById('id-hero-contact-line');
    const heroJobTitle = document.getElementById('id-hero-job-title');
    const heroJobId = document.getElementById('id-hero-job-id');
    const heroCompany = document.getElementById('id-hero-company');
    const heroCompInitial = document.getElementById('id-hero-comp-initial');
    const heroScheduledDatetime = document.getElementById('id-hero-scheduled-datetime');
    const heroTimeStatus = document.getElementById('id-hero-time-status');

    if (heroAvatar) heroAvatar.textContent = candInitials;
    if (heroName) heroName.textContent = candName;
    if (heroStatusPill) {
        heroStatusPill.className = statusPillClass;
        heroStatusPill.textContent = statusLabel;
    }
    if (heroContactLine) {
        heroContactLine.innerHTML = `${escapeHtml(candEmail)} &nbsp;•&nbsp; +91 98765 ${Math.floor(10000 + Math.random()*89999)} &nbsp;•&nbsp; Hyderabad, Telangana, India`;
    }
    if (heroJobTitle) heroJobTitle.textContent = jobTitle;
    if (heroJobId) heroJobId.textContent = `#JOB-${item.id + 40}`;
    if (heroCompany) heroCompany.textContent = companyName;
    if (heroCompInitial) {
        heroCompInitial.textContent = item.companyInitial || (companyName || 'A').charAt(0).toUpperCase();
        heroCompInitial.style.background = item.companyBg || '#0F172A';
    }
    if (heroScheduledDatetime) {
        heroScheduledDatetime.innerHTML = `${schedDate}, ${schedTime} <span style="font-weight:400; color:#64748B;">(1 hour) (IST)</span>`;
    }
    if (heroTimeStatus) {
        heroTimeStatus.innerHTML = `Status: <strong>● ${statusText}</strong>`;
    }

    // Top Stat Cards
    const statStageVal = document.getElementById('id-stat-stage-val');
    const statStageSub = document.getElementById('id-stat-stage-sub');
    const statInterviewerName = document.getElementById('id-stat-interviewer-name');
    const statInterviewersSub = document.getElementById('id-stat-interviewers-sub');
    const statDurationVal = document.getElementById('id-stat-duration-val');
    const statDurationTime = document.getElementById('id-stat-duration-time');
    const statTypeVal = document.getElementById('id-stat-type-val');
    const statTypeSub = document.getElementById('id-stat-type-sub');
    const statStatusText = document.getElementById('id-stat-status-text');
    const statStatusSub = document.getElementById('id-stat-status-sub');

    if (statStageVal) statStageVal.textContent = 'Technical Round 1';
    if (statStageSub) statStageSub.textContent = 'Round 1 of 3';
    if (statInterviewerName) statInterviewerName.textContent = interviewerName;
    if (statInterviewersSub) statInterviewersSub.textContent = 'Senior Lead Engineer';
    if (statDurationVal) statDurationVal.textContent = '1 hour';
    if (statDurationTime) statDurationTime.textContent = `${schedTime} (IST)`;
    if (statTypeVal) statTypeVal.textContent = 'Video Interview';
    if (statTypeSub) statTypeSub.textContent = 'Google Meet';
    if (statStatusText) statStatusText.textContent = statusText;
    if (statStatusSub) statStatusSub.textContent = `${statusText} Session`;

    // Candidate Info
    const infoName = document.getElementById('id-info-fullname');
    const infoEmail = document.getElementById('id-info-email');
    if (infoName) infoName.textContent = candName;
    if (infoEmail) {
        infoEmail.textContent = candEmail;
        infoEmail.href = `mailto:${candEmail}`;
    }

    // Job Information
    const jobTitleVal = document.getElementById('id-job-title-val');
    const compAvatarVal = document.getElementById('id-comp-avatar-val');
    const compNameVal = document.getElementById('id-comp-name-val');
    if (jobTitleVal) jobTitleVal.textContent = jobTitle;
    if (compAvatarVal) {
        compAvatarVal.textContent = item.companyInitial || (companyName || 'A').charAt(0).toUpperCase();
        compAvatarVal.style.background = item.companyBg || '#0F172A';
    }
    if (compNameVal) compNameVal.textContent = `${companyName} ↗`;

    // Interview Details Card
    const detailStage = document.getElementById('id-detail-stage');
    const detailSchedDate = document.getElementById('id-detail-sched-date');
    const detailStartTime = document.getElementById('id-detail-start-time');
    const detailEndTime = document.getElementById('id-detail-end-time');
    const detailDuration = document.getElementById('id-detail-duration');
    const detailType = document.getElementById('id-detail-type');
    const detailMeetLink = document.getElementById('id-detail-meet-link');
    const detailCreatedBy = document.getElementById('id-detail-created-by');
    const detailCreatedAt = document.getElementById('id-detail-created-at');

    if (detailStage) detailStage.textContent = 'Technical Round 1';
    if (detailSchedDate) detailSchedDate.textContent = schedDate;
    if (detailStartTime) detailStartTime.textContent = `${schedTime} (IST)`;
    if (detailEndTime) detailEndTime.textContent = '02:00 PM (IST)';
    if (detailDuration) detailDuration.textContent = '1 hour';
    if (detailType) detailType.textContent = 'Video Interview (Google Meet)';
    if (detailMeetLink) {
        detailMeetLink.textContent = `https://meet.google.com/hyrr-int-${item.id} ↗`;
        detailMeetLink.href = `https://meet.google.com/hyrr-int-${item.id}`;
    }
    if (detailCreatedBy) detailCreatedBy.textContent = `${interviewerName} (Recruiter)`;
    if (detailCreatedAt) detailCreatedAt.textContent = `${schedDate}, 09:00 AM`;

    // Interviewers List (Interviewer 1)
    const int1Name = document.getElementById('id-interviewer-1-name');
    if (int1Name) int1Name.textContent = interviewerName;

    // Document Name
    const docResumeName = document.getElementById('id-doc-resume-name');
    if (docResumeName) docResumeName.textContent = `Resume_${candName.replace(/\s+/g, '')}.pdf`;

    // Activity Sub
    const activityInvitedSub = document.getElementById('id-activity-invited-sub');
    if (activityInvitedSub) activityInvitedSub.textContent = `Email sent to ${candEmail}`;

    // Toggle View Containers
    const listView = document.getElementById('interviews-list-view');
    const detailView = document.getElementById('interview-detail-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.remove('hidden');
        detailView.style.display = 'block';
    }

    const firstTabBtn = document.querySelector('.id-tab-btn');
    if (typeof window.switchIntSubTab === 'function') {
        window.switchIntSubTab('overview', firstTabBtn);
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.showInterviewsListView = function() {
    const listView = document.getElementById('interviews-list-view');
    const detailView = document.getElementById('interview-detail-view');

    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (listView) {
        listView.classList.remove('hidden');
        listView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.switchIntSubTab = function(tabName, btnEl) {
    document.querySelectorAll('.id-tab-btn').forEach(btn => btn.classList.remove('active'));
    if (btnEl) btnEl.classList.add('active');

    document.querySelectorAll('.id-tab-pane').forEach(pane => {
        pane.classList.add('hidden');
        pane.classList.remove('active');
        pane.style.display = 'none';
    });

    const targetPane = document.getElementById(`id-tab-content-${tabName}`);
    if (targetPane) {
        targetPane.classList.remove('hidden');
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }
};

window.toggleIdActionsMenu = function(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('id-actions-dropdown-menu');
    if (menu) menu.classList.toggle('hidden');
};

window.openEditIntModalFromDetail = function() {
    const menu = document.getElementById('id-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');
    if (currentIntDetailId) {
        openEditIntModal(currentIntDetailId);
    }
};

window.updateCurrentIntStatus = function(newStatus) {
    const menu = document.getElementById('id-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');
    if (!currentIntDetailId) return;

    const item = allIntsList.find(i => String(i.id) === String(currentIntDetailId));
    if (item) {
        item.status = newStatus;
        applyFilters();
        openInterviewDetailView(currentIntDetailId);
    }
};

window.deleteCurrentInt = function() {
    const menu = document.getElementById('id-actions-dropdown-menu');
    if (menu) menu.classList.add('hidden');
    if (!currentIntDetailId) return;

    if (confirm(`Are you sure you want to delete interview record #${currentIntDetailId}?`)) {
        allIntsList = allIntsList.filter(i => String(i.id) !== String(currentIntDetailId));
        applyFilters();
        showInterviewsListView();
    }
};

window.closeAllIntContextMenus = function() {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });
};

let siCurrentStep = 1;

window.openScheduleInterviewView = function() {
    closeAllIntContextMenus();
    const listView = document.getElementById('interviews-list-view');
    const detailView = document.getElementById('interview-detail-view');
    const scheduleView = document.getElementById('schedule-interview-view');

    if (listView) {
        listView.classList.add('hidden');
        listView.style.display = 'none';
    }
    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (scheduleView) {
        scheduleView.classList.remove('hidden');
        scheduleView.style.display = 'block';
    }

    if (typeof switchSiWizardStep === 'function') {
        switchSiWizardStep(1);
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.showInterviewsListView = function() {
    const listView = document.getElementById('interviews-list-view');
    const detailView = document.getElementById('interview-detail-view');
    const scheduleView = document.getElementById('schedule-interview-view');

    if (detailView) {
        detailView.classList.add('hidden');
        detailView.style.display = 'none';
    }
    if (scheduleView) {
        scheduleView.classList.add('hidden');
        scheduleView.style.display = 'none';
    }
    if (listView) {
        listView.classList.remove('hidden');
        listView.style.display = 'block';
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.switchSiWizardStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 5) return;
    siCurrentStep = stepNum;

    // Update Stepper Items
    document.querySelectorAll('.si-step-item').forEach((item, idx) => {
        const itemStep = idx + 1;
        const numCircle = item.querySelector('.si-step-num');
        const titleText = item.querySelector('.si-step-title');
        const subText = item.querySelector('.si-step-sub');

        if (itemStep === siCurrentStep) {
            item.classList.add('active');
            item.style.borderBottom = '2px solid #2563EB';
            if (numCircle) {
                numCircle.style.background = '#2563EB';
                numCircle.style.color = '#FFFFFF';
                numCircle.innerHTML = itemStep;
            }
            if (titleText) {
                titleText.style.color = '#2563EB';
                titleText.style.fontWeight = '700';
            }
            if (subText) subText.style.color = '#3B82F6';
        } else if (itemStep < siCurrentStep) {
            item.classList.remove('active');
            item.style.borderBottom = '2px solid #10B981';
            if (numCircle) {
                numCircle.style.background = '#ECFDF5';
                numCircle.style.color = '#059669';
                numCircle.innerHTML = '✓';
            }
            if (titleText) {
                titleText.style.color = '#0F172A';
                titleText.style.fontWeight = '600';
            }
            if (subText) subText.style.color = '#059669';
        } else {
            item.classList.remove('active');
            item.style.borderBottom = 'none';
            if (numCircle) {
                numCircle.style.background = '#F1F5F9';
                numCircle.style.color = '#64748B';
                numCircle.innerHTML = itemStep;
            }
            if (titleText) {
                titleText.style.color = '#475569';
                titleText.style.fontWeight = '600';
            }
            if (subText) subText.style.color = '#94A3B8';
        }
    });

    // Toggle Pane Visibilities
    for (let i = 1; i <= 5; i++) {
        const pane = document.getElementById(`si-step-pane-${i}`);
        if (pane) {
            if (i === siCurrentStep) {
                pane.classList.remove('hidden');
                pane.style.display = 'block';
            } else {
                pane.classList.add('hidden');
                pane.style.display = 'none';
            }
        }
    }

    // Toggle Footer Action Buttons
    const btnPrev = document.getElementById('si-btn-prev');
    const btnNext = document.getElementById('si-btn-next');
    const btnSubmit = document.getElementById('si-btn-submit');

    if (btnPrev) {
        if (siCurrentStep > 1) {
            btnPrev.classList.remove('hidden');
            btnPrev.style.display = 'inline-flex';
        } else {
            btnPrev.classList.add('hidden');
            btnPrev.style.display = 'none';
        }
    }

    if (btnNext && btnSubmit) {
        if (siCurrentStep === 5) {
            btnNext.classList.add('hidden');
            btnNext.style.display = 'none';
            btnSubmit.classList.remove('hidden');
            btnSubmit.style.display = 'inline-flex';
            updateSiReviewSummary();
        } else {
            btnNext.classList.remove('hidden');
            btnNext.style.display = 'inline-flex';
            btnSubmit.classList.add('hidden');
            btnSubmit.style.display = 'none';
        }
    }

    window.scrollTo({ top: 120, behavior: 'smooth' });
};

window.nextSiStep = function() {
    if (siCurrentStep < 5) {
        switchSiWizardStep(siCurrentStep + 1);
    }
};

window.prevSiStep = function() {
    if (siCurrentStep > 1) {
        switchSiWizardStep(siCurrentStep - 1);
    }
};

window.updateSiReviewSummary = function() {
    const candidate = document.getElementById('si-select-candidate')?.value || 'Vikram Tiwari';
    const job = document.getElementById('si-select-job')?.value || 'DevOps Engineer';
    const type = document.getElementById('si-select-type')?.value || 'Technical Round';
    const stage = document.getElementById('si-select-stage')?.value || 'Round 1 (Technical)';
    const mode = document.querySelector('input[name="si-mode"]:checked')?.value || 'Video (Online)';
    const dateVal = document.getElementById('si-input-date')?.value || '2026-09-28';
    const startTime = document.getElementById('si-input-starttime')?.value || '10:00 AM';
    const endTime = document.getElementById('si-input-endtime')?.value || '11:00 AM';
    const timezone = document.getElementById('si-select-timezone')?.value || 'IST';
    const platform = document.getElementById('si-select-platform')?.value || 'Google Meet';
    const link = document.getElementById('si-input-link')?.value || 'https://meet.google.com/xyz-abc-def';

    const setEl = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    setEl('si-review-val-cand', candidate);
    setEl('si-review-val-job', job);
    setEl('si-review-val-type', `${type} (${stage})`);
    setEl('si-review-val-mode', mode);
    setEl('si-review-val-datetime', `${dateVal} • ${startTime} - ${endTime} (${timezone})`);
    setEl('si-review-val-platform', `${platform} • ${link}`);
};

window.handleScheduleInterviewSubmit = function(e) {
    if (e) e.preventDefault();
    const candidate = document.getElementById('si-select-candidate')?.value || 'Vikram Tiwari';
    const jobPosting = document.getElementById('si-select-job')?.value || 'DevOps Engineer';
    const dateVal = document.getElementById('si-input-date')?.value || '12/09/2026';
    const timeVal = document.getElementById('si-input-starttime')?.value || '10:00 AM';
    const interviewer = 'Dave Miller';

    const newInt = {
        id: Math.floor(10 + Math.random() * 90),
        candidateName: candidate,
        candidateEmail: `${candidate.toLowerCase().replace(/[^a-z0-9]/g, '')}@gmail.com`,
        candidateInitials: typeof getInitials === 'function' ? getInitials(candidate) : 'VT',
        interviewer: interviewer,
        interviewerInitials: typeof getInitials === 'function' ? getInitials(interviewer) : 'DM',
        jobTitle: jobPosting,
        company: 'NextGen Solutions',
        companyAvatar: 'N',
        status: 'Scheduled',
        statusPillClass: 'sa-status-pill-scheduled',
        scheduledDate: dateVal,
        scheduledTime: timeVal
    };

    if (typeof allIntsList !== 'undefined') {
        allIntsList.unshift(newInt);
    }
    if (typeof applyFilters === 'function') {
        applyFilters();
    }

    showInterviewsListView();
    if (typeof showToast === 'function') {
        showToast(`Interview for ${candidate} (${jobPosting}) scheduled successfully!`, 'success');
    }
};

