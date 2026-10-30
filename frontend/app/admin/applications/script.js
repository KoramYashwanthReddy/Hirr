import { adminApplicationsApi } from './api.js';

/* ==========================================================================
   APPLICATIONS AUDIT VIEW MODULE
   ========================================================================== */
export let appApplicationsData = [];
export let appActiveId = null;
export let appCurrentPage = 1;
export let appPageSize = 10;
export let appCurrentFilteredList = [];
export let appSelectModeActive = false;

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getInitials(name) {
    if (!name) return 'A';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return name.substring(0, 2).toUpperCase();
}

export async function loadApplicationsView() {
    const viewContainer = document.getElementById('view-applications');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'applications/index.html',
            './applications/index.html',
            'admin/applications/index.html',
            '/app/admin/applications/index.html',
            'applications/applications.html',
            './applications/applications.html',
            'admin/applications/applications.html',
            '/app/admin/applications/applications.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-applications');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    if (typeof initApplicationsViewContent === 'function') {
        try { await initApplicationsViewContent(); } catch(e) { console.warn('applications init error:', e); }
    }
}
window.loadApplicationsView = loadApplicationsView;

export async function initApplicationsViewContent() {
    initAppEventsOnce();

    try {
        const fetchApps = (adminApplicationsApi && typeof adminApplicationsApi.getApplications === 'function')
            ? adminApplicationsApi.getApplications(0, 1000).catch(e => { console.warn('Could not fetch apps:', e); return null; })
            : Promise.resolve(null);

        const fetchAnalytics = (adminApplicationsApi && typeof adminApplicationsApi.getAuditAnalytics === 'function')
            ? adminApplicationsApi.getAuditAnalytics().catch(e => { console.warn('Could not fetch analytics:', e); return null; })
            : Promise.resolve(null);

        const fetchSummary = (adminApplicationsApi && typeof adminApplicationsApi.getAuditSummary === 'function')
            ? adminApplicationsApi.getAuditSummary().catch(e => { console.warn('Could not fetch summary:', e); return null; })
            : Promise.resolve(null);

        const [appsRes, analyticsRes, summaryRes] = await Promise.all([fetchApps, fetchAnalytics, fetchSummary]);

        if (summaryRes && (summaryRes.data || summaryRes)) {
            const sum = summaryRes.data || summaryRes;
            const setTxt = (id, val) => { const el = document.getElementById(id); if (el && val != null) el.textContent = val; };
            setTxt('app-stat-total', sum.totalApplications);
            setTxt('app-stat-review', sum.underReview);
            setTxt('app-stat-shortlisted', sum.shortlisted);
            setTxt('app-stat-rejected', sum.rejected);
            setTxt('app-stat-progress', sum.inProgress);
        }

        let rawItems = [];
        if (appsRes) {
            const dataObj = appsRes.data || appsRes;
            rawItems = dataObj.content || dataObj.items || (Array.isArray(dataObj) ? dataObj : []);
        }

        if (Array.isArray(rawItems) && rawItems.length > 0) {
            appApplicationsData = rawItems.map(item => {
                let appliedOnStr = 'Jan 12, 2024';
                if (item.appliedDate) {
                    appliedOnStr = item.appliedDate;
                } else if (item.createdAt) {
                    try {
                        appliedOnStr = new Date(item.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
                    } catch(e) { appliedOnStr = String(item.createdAt).slice(0, 10); }
                }

                const candName = item.applicantName || item.candidateName || `Candidate #${item.id}`;
                const companyName = item.companyName || item.company || 'Hyrr Partner';
                const jobTitle = item.jobTitle || 'Software Engineer';
                const rawStatus = (item.status || 'APPLIED').toString().toUpperCase();

                let stageStr = item.stage;
                if (!stageStr) {
                    if (rawStatus === 'APPLIED') stageStr = 'Applied';
                    else if (rawStatus === 'SCREENING') stageStr = 'Screening';
                    else if (rawStatus === 'INTERVIEW') stageStr = 'Interview';
                    else if (rawStatus === 'OFFER') stageStr = 'Offer';
                    else if (rawStatus === 'REJECTED') stageStr = 'Rejected';
                    else stageStr = 'Screening';
                }

                return {
                    id: item.id,
                    candidateName: candName,
                    candidateEmail: item.applicantEmail || item.candidateEmail || `candidate${item.id}@example.com`,
                    candidatePhone: item.candidatePhone || '+91 98765 43210',
                    jobTitle: jobTitle,
                    jobType: item.employmentType || item.jobType || 'FULL_TIME',
                    company: companyName,
                    appliedOn: appliedOnStr,
                    stage: stageStr,
                    status: (rawStatus === 'REJECTED' || rawStatus === 'WITHDRAWN') ? 'INACTIVE' : 'ACTIVE',
                    assignedName: item.assignedName || 'Rahul Mehta',
                    assignedInitials: item.assignedInitials || 'RM',
                    assignedRole: 'Recruiter',
                    avatarBg: '#2563EB',
                    companyIconBg: '#0D9488',
                    assignedBg: '#8B5CF6',
                    summary: item.notes || `Application #${item.id} for ${jobTitle} at ${companyName}.`
                };
            });
        }

        renderApplicationsTable(appApplicationsData, true);

        const analyticsData = analyticsRes ? (analyticsRes.data || analyticsRes) : null;
        renderApplicationsCharts(analyticsData, appApplicationsData);
    } catch(e) {
        console.warn("Error initializing applications view content", e);
    }
}
window.initApplicationsViewContent = initApplicationsViewContent;

export function toggleTopAppDateDropdown(e) {
    if (e) e.stopPropagation();
    const dropdown = document.getElementById('top-app-date-dropdown');
    if (dropdown) {
        const isHidden = dropdown.style.display === 'none' || !dropdown.style.display;
        dropdown.style.display = isHidden ? 'block' : 'none';
    }
}

export function handleTopAppDatePresetChange() {
    const presetSelect = document.getElementById('top-app-date-preset');
    const customBox = document.getElementById('top-app-custom-dates');
    if (presetSelect && customBox) {
        customBox.style.display = presetSelect.value === 'custom' ? 'block' : 'none';
    }
}

export function resetTopAppDateFilter() {
    const presetSelect = document.getElementById('top-app-date-preset');
    const customBox = document.getElementById('top-app-custom-dates');
    const label = document.getElementById('lbl-top-app-date');
    const dropdown = document.getElementById('top-app-date-dropdown');

    if (presetSelect) presetSelect.value = 'all';
    if (customBox) customBox.style.display = 'none';
    if (label) label.textContent = 'All Time';
    if (dropdown) dropdown.style.display = 'none';

    renderApplicationsTable(appApplicationsData, true);
    renderApplicationsCharts(null, appApplicationsData);
}

export function applyTopAppDateFilter() {
    const presetSelect = document.getElementById('top-app-date-preset');
    const label = document.getElementById('lbl-top-app-date');
    const dropdown = document.getElementById('top-app-date-dropdown');
    const val = presetSelect ? presetSelect.value : 'all';

    let filtered = [...appApplicationsData];
    const now = new Date();
    let displayLabel = 'All Time';

    if (val === 'today') {
        displayLabel = 'Today';
        const todayStr = now.toISOString().slice(0, 10);
        filtered = appApplicationsData.filter(a => {
            if (!a.appliedOn) return true;
            const d = new Date(a.appliedOn);
            return !isNaN(d) && d.toISOString().slice(0, 10) === todayStr;
        });
    } else if (val === '7d') {
        displayLabel = 'Last 7 Days';
        const cut = new Date(now.getTime() - 7 * 24 * 60 * 60 * 1000);
        filtered = appApplicationsData.filter(a => {
            if (!a.appliedOn) return true;
            const d = new Date(a.appliedOn);
            return !isNaN(d) && d >= cut;
        });
    } else if (val === '30d') {
        displayLabel = 'Last 30 Days';
        const cut = new Date(now.getTime() - 30 * 24 * 60 * 60 * 1000);
        filtered = appApplicationsData.filter(a => {
            if (!a.appliedOn) return true;
            const d = new Date(a.appliedOn);
            return !isNaN(d) && d >= cut;
        });
    } else if (val === 'this_month') {
        displayLabel = 'This Month';
        const startMonth = new Date(now.getFullYear(), now.getMonth(), 1);
        filtered = appApplicationsData.filter(a => {
            if (!a.appliedOn) return true;
            const d = new Date(a.appliedOn);
            return !isNaN(d) && d >= startMonth;
        });
    } else if (val === 'custom') {
        const startInput = document.getElementById('top-app-start-date');
        const endInput = document.getElementById('top-app-end-date');
        const sVal = startInput ? startInput.value : '';
        const eVal = endInput ? endInput.value : '';

        if (sVal || eVal) {
            const sDate = sVal ? new Date(sVal) : new Date(0);
            const eDate = eVal ? new Date(eVal + 'T23:59:59') : new Date(8640000000000000);
            displayLabel = `${sVal || 'Start'} to ${eVal || 'End'}`;
            filtered = appApplicationsData.filter(a => {
                if (!a.appliedOn) return true;
                const d = new Date(a.appliedOn);
                return !isNaN(d) && d >= sDate && d <= eDate;
            });
        }
    }

    if (label) label.textContent = displayLabel;
    if (dropdown) dropdown.style.display = 'none';

    renderApplicationsTable(filtered, true);
    renderApplicationsCharts(null, filtered);
}

export function renderApplicationsCharts(analyticsData, appsData) {
    const donutTotalEl = document.getElementById('app-donut-total');
    const legendListEl = document.getElementById('app-donut-legend-list');
    const roleListEl = document.getElementById('app-role-bar-list');

    let statusDist = [];
    let topRoles = [];

    if (analyticsData) {
        statusDist = analyticsData.statusDistribution || [];
        topRoles = analyticsData.topJobRoles || [];
    } else if (appsData) {
        const counts = {};
        const roleCounts = {};
        appsData.forEach(a => {
            const st = a.stage || 'Screening';
            counts[st] = (counts[st] || 0) + 1;
            const r = a.jobTitle || 'Other';
            roleCounts[r] = (roleCounts[r] || 0) + 1;
        });
        const colorsMap = { 'Screening': '#3B82F6', 'Applied': '#3B82F6', 'Interview': '#A855F7', 'Technical Round': '#8B5CF6', 'HR Round': '#F59E0B', 'Offer': '#10B981', 'Rejected': '#EF4444', 'Withdrawn': '#64748B' };
        const localTotal = appsData ? appsData.length : 0;
        Object.keys(counts).forEach(st => {
            const cnt = counts[st];
            const pct = localTotal > 0 ? (cnt * 100 / localTotal).toFixed(1) : 0;
            statusDist.push({ status: st, count: cnt, percentage: pct, color: colorsMap[st] || '#2563EB' });
        });
        const roleColors = ['#2563EB', '#8B5CF6', '#F97316', '#0D9488', '#0284C7', '#2563EB', '#8B5CF6'];
        let cIdx = 0;
        Object.keys(roleCounts).forEach(r => {
            topRoles.push({ role: r, count: roleCounts[r], color: roleColors[cIdx % roleColors.length] });
            cIdx++;
        });
    }

    let total = statusDist.reduce((sum, item) => sum + (item.count || 0), 0);
    if (total === 0 && appsData) total = appsData.length;

    if (donutTotalEl) donutTotalEl.textContent = total;

    const ringEl = document.querySelector('.app-donut-ring');
    if (ringEl && statusDist.length > 0 && total > 0) {
        let currentPct = 0;
        const gradientStops = statusDist.map(item => {
            const pct = item.percentage != null ? parseFloat(item.percentage) : ((item.count / total) * 100);
            const startPct = currentPct;
            currentPct += pct;
            return `${item.color || '#2563EB'} ${startPct.toFixed(1)}% ${currentPct.toFixed(1)}%`;
        });
        ringEl.style.background = `conic-gradient(${gradientStops.join(', ')})`;
        ringEl.style.animation = 'none';
        void ringEl.offsetHeight;
        ringEl.style.animation = 'appDonutPopIn 0.65s cubic-bezier(0.34, 1.56, 0.64, 1) forwards';
    }

    if (legendListEl) {
        if (statusDist.length === 0 || total === 0) {
            legendListEl.innerHTML = `<div style="color:#64748B; padding:12px; font-size:0.875rem;">No application status data found</div>`;
        } else {
            legendListEl.innerHTML = statusDist.map(item => `
                <div class="legend-item">
                    <span style="display:flex; align-items:center;">
                        <span class="legend-dot" style="background:${item.color || '#2563EB'};"></span>
                        <span class="lbl-name">${escapeHtml(item.status)}</span>
                    </span>
                    <strong class="lbl-val">${item.count} (${item.percentage || 0}%)</strong>
                </div>
            `).join('');
        }
    }

    if (roleListEl) {
        if (topRoles.length === 0 || total === 0) {
            roleListEl.innerHTML = `<div style="color:#64748B; padding:12px; font-size:0.875rem;">No job role application data found</div>`;
        } else {
            const maxVal = Math.max(...topRoles.map(r => r.count || 0), 1);
            roleListEl.innerHTML = topRoles.map(item => {
                const widthPct = Math.round((item.count / maxVal) * 100);
                return `
                    <div class="role-bar-item">
                        <span class="role-name" title="${escapeHtml(item.role)}">${escapeHtml(item.role)}</span>
                        <div class="bar-track">
                            <div class="bar-fill" data-width="${widthPct}%" style="width: 0%; background:${item.color || '#2563EB'};"></div>
                        </div>
                        <span class="role-val">${item.count}</span>
                    </div>
                `;
            }).join('');

            setTimeout(() => {
                roleListEl.querySelectorAll('.bar-fill[data-width]').forEach(fill => {
                    fill.style.width = fill.getAttribute('data-width');
                });
            }, 60);
        }
    }
}

export function updateAppPagination(totalItems) {
    const infoEl = document.getElementById('app-pagination-info');
    const controlsEl = document.getElementById('app-pagination-controls');
    if (!controlsEl) return;

    const totalPages = Math.ceil(totalItems / appPageSize) || 1;
    if (appCurrentPage > totalPages) appCurrentPage = totalPages;
    if (appCurrentPage < 1) appCurrentPage = 1;

    const start = totalItems === 0 ? 0 : (appCurrentPage - 1) * appPageSize + 1;
    const end = Math.min(appCurrentPage * appPageSize, totalItems);

    if (infoEl) {
        infoEl.textContent = `Showing ${start} to ${end} of ${totalItems} applications`;
    }

    let pageBtnsHtml = '';
    pageBtnsHtml += `<button type="button" class="app-page-btn" id="btn-app-page-prev" ${appCurrentPage === 1 ? 'disabled style="opacity:0.5; cursor:not-allowed;"' : ''}>&lt;</button>`;

    let pageNumbers = [];
    if (totalPages <= 7) {
        for (let i = 1; i <= totalPages; i++) pageNumbers.push(i);
    } else {
        pageNumbers.push(1);
        if (appCurrentPage > 3) pageNumbers.push('...');
        let startPage = Math.max(2, appCurrentPage - 1);
        let endPage = Math.min(totalPages - 1, appCurrentPage + 1);

        if (appCurrentPage <= 3) endPage = 4;
        else if (appCurrentPage >= totalPages - 2) startPage = totalPages - 3;

        for (let i = startPage; i <= endPage; i++) pageNumbers.push(i);
        if (appCurrentPage < totalPages - 2) pageNumbers.push('...');
        pageNumbers.push(totalPages);
    }

    pageNumbers.forEach(p => {
        if (p === '...') {
            pageBtnsHtml += `<span class="app-pagination-ellipsis">…</span>`;
        } else {
            pageBtnsHtml += `<button type="button" class="app-page-btn ${p === appCurrentPage ? 'active' : ''}" data-page="${p}">${p}</button>`;
        }
    });

    pageBtnsHtml += `<button type="button" class="app-page-btn" id="btn-app-page-next" ${appCurrentPage === totalPages ? 'disabled style="opacity:0.5; cursor:not-allowed;"' : ''}>&gt;</button>`;

    pageBtnsHtml += `
        <select class="app-page-size-select" id="select-app-page-size">
            <option value="10" ${appPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="25" ${appPageSize === 25 ? 'selected' : ''}>25 per page</option>
            <option value="50" ${appPageSize === 50 ? 'selected' : ''}>50 per page</option>
        </select>
    `;

    controlsEl.innerHTML = pageBtnsHtml;

    const prevBtn = document.getElementById('btn-app-page-prev');
    if (prevBtn && appCurrentPage > 1) {
        prevBtn.onclick = () => {
            appCurrentPage--;
            renderApplicationsTable(appCurrentFilteredList, false);
        };
    }

    const nextBtn = document.getElementById('btn-app-page-next');
    if (nextBtn && appCurrentPage < totalPages) {
        nextBtn.onclick = () => {
            appCurrentPage++;
            renderApplicationsTable(appCurrentFilteredList, false);
        };
    }

    controlsEl.querySelectorAll('.app-page-btn[data-page]').forEach(btn => {
        btn.onclick = (e) => {
            const pageNum = parseInt(e.target.getAttribute('data-page'), 10);
            if (pageNum && pageNum !== appCurrentPage) {
                appCurrentPage = pageNum;
                renderApplicationsTable(appCurrentFilteredList, false);
            }
        };
    });

    const pageSizeSelect = document.getElementById('select-app-page-size');
    if (pageSizeSelect) {
        pageSizeSelect.onchange = (e) => {
            appPageSize = parseInt(e.target.value, 10) || 10;
            appCurrentPage = 1;
            renderApplicationsTable(appCurrentFilteredList, false);
        };
    }
}

export function renderApplicationsTable(list, resetPage = true) {
    const tbody = document.getElementById('tbl-admin-apps');
    if (!tbody) return;

    if (resetPage) {
        appCurrentPage = 1;
    }

    appCurrentFilteredList = list || appApplicationsData;

    const setTxt = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };

    const totalCount = appApplicationsData.length;
    const reviewCount = appApplicationsData.filter(a => {
        const st = (a.stage || '').toLowerCase();
        return st.includes('screen') || st.includes('applied') || st.includes('review');
    }).length;
    const shortlistedCount = appApplicationsData.filter(a => {
        const st = (a.stage || '').toLowerCase();
        return st.includes('tech') || st.includes('hr') || st.includes('shortlist');
    }).length;
    const rejectedCount = appApplicationsData.filter(a => {
        const st = (a.stage || '').toLowerCase();
        return st.includes('reject') || a.status === 'INACTIVE';
    }).length;
    const inProgressCount = appApplicationsData.filter(a => {
        const st = (a.stage || '').toLowerCase();
        return st.includes('offer') || st.includes('interview');
    }).length;

    setTxt('app-stat-total', totalCount);
    setTxt('app-stat-review', reviewCount);
    setTxt('app-stat-shortlisted', shortlistedCount);
    setTxt('app-stat-rejected', rejectedCount);
    setTxt('app-stat-progress', inProgressCount);

    if (!appCurrentFilteredList || appCurrentFilteredList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="10" style="text-align:center; padding:24px; color:#64748B;">No application records found</td></tr>`;
        updateAppPagination(0);
        return;
    }

    const startIndex = (appCurrentPage - 1) * appPageSize;
    const endIndex = Math.min(startIndex + appPageSize, appCurrentFilteredList.length);
    const pagedItems = appCurrentFilteredList.slice(startIndex, endIndex);

    tbody.innerHTML = pagedItems.map(item => {
        const initials = getInitials(item.candidateName);
        const stageClass = (item.stage || '').toLowerCase().replace(/\s+/g, '');
        let stagePillClass = 'screening';
        if (stageClass.includes('tech')) stagePillClass = 'technical';
        else if (stageClass.includes('hr')) stagePillClass = 'hr';
        else if (stageClass.includes('interview')) stagePillClass = 'interview';
        else if (stageClass.includes('offer')) stagePillClass = 'offer';
        else if (stageClass.includes('reject')) stagePillClass = 'rejected';

        const showCheckboxes = appSelectModeActive ? '' : 'display:none;';
        const formattedJobType = (item.jobType || 'Full-time')
            .replace(/_/g, ' ')
            .toLowerCase()
            .replace(/\b\w/g, l => l.toUpperCase());

        return `
            <tr onclick="window.openAppDetailDrawer(${item.id})">
                <td class="app-col-checkbox" style="text-align:center; ${showCheckboxes}" onclick="event.stopPropagation();">
                    <input type="checkbox" class="app-row-check" data-id="${item.id}">
                </td>
                <td style="font-weight:500; color:#64748B;">#${item.id}</td>
                <td>
                    <div class="app-cand-cell">
                        <div class="app-avatar-sm" style="background:${item.avatarBg || '#2563EB'};">${initials}</div>
                        <div>
                            <div class="app-cand-name">${escapeHtml(item.candidateName)}</div>
                            <div class="app-cand-sub">${escapeHtml(item.candidateEmail)}</div>
                        </div>
                    </div>
                </td>
                <td>
                    <div class="app-job-title">${escapeHtml(item.jobTitle)}</div>
                    <div class="app-job-sub">${escapeHtml(formattedJobType)}</div>
                </td>
                <td>
                    <div class="app-company-badge">
                        <div class="app-company-icon" style="background:${item.companyIconBg || '#2563EB'};">${item.company ? item.company.substring(0,1).toUpperCase() : 'C'}</div>
                        <span>${escapeHtml(item.company)}</span>
                    </div>
                </td>
                <td style="font-size:0.78125rem; color:#64748B; white-space:nowrap;">${escapeHtml(item.appliedOn)}</td>
                <td><span class="app-stage-pill ${stagePillClass}">${escapeHtml(item.stage)}</span></td>
                <td><span class="um-status-pill ${(item.status || '').toLowerCase() === 'inactive' ? 'inactive' : 'active'}">● ${escapeHtml((item.status === 'INACTIVE') ? 'INACTIVE' : 'ACTIVE')}</span></td>
                <td>
                    <div class="app-recruiter-cell">
                        <div class="app-recruiter-avatar" style="background:${item.assignedBg || '#2563EB'};">${item.assignedInitials || 'R'}</div>
                        <div>
                            <div class="app-recruiter-name">${escapeHtml(item.assignedName || 'Rahul Mehta')}</div>
                            <div class="app-recruiter-role">${escapeHtml(item.assignedRole || 'Recruiter')}</div>
                        </div>
                    </div>
                </td>
                <td style="text-align:right;" onclick="event.stopPropagation();">
                    <div class="app-actions-cell">
                        <button type="button" class="app-btn-view-direct" title="View Application Details" onclick="window.openAppDetailDrawer(${item.id})">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            <span>View</span>
                        </button>

                        <div class="app-action-dropdown-wrapper">
                            <button type="button" class="app-action-btn-sm" title="More Options" onclick="window.toggleAppActionMenu(${item.id}, event)">
                                <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                            </button>

                            <!-- THREE DOTS ACTION DROPDOWN MENU -->
                            <div class="app-action-menu" id="app-action-menu-${item.id}" style="display:none;">
                                <button type="button" class="app-action-item" onclick="window.openAppEditModal(${item.id})">
                                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    <span>Edit Application</span>
                                </button>
                                <button type="button" class="app-action-item" onclick="window.openAppStageModal(${item.id})">
                                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                                    <span>Change Stage</span>
                                </button>
                                <button type="button" class="app-action-item" onclick="window.openAppRecruiterModal(${item.id})">
                                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><polyline points="17 11 19 13 23 9"/></svg>
                                    <span>Assign Recruiter</span>
                                </button>
                                <button type="button" class="app-action-item" onclick="window.downloadAppResume(${item.id})">
                                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                    <span>Download Resume</span>
                                </button>
                                <div class="app-action-divider"></div>
                                <button type="button" class="app-action-item text-danger" onclick="window.deleteAppRecord(${item.id})">
                                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    <span>Delete Application</span>
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    document.querySelectorAll('.app-col-checkbox').forEach(el => {
        el.style.display = appSelectModeActive ? '' : 'none';
    });

    updateAppPagination(appCurrentFilteredList.length);
}

export function closeAppModals() {
    ['app-view-modal', 'app-edit-modal', 'app-stage-modal', 'app-recruiter-modal', 'app-delete-modal', 'app-side-drawer', 'app-side-drawer-backdrop', 'app-confirm-stage-modal', 'app-confirm-reject-modal', 'app-confirm-note-modal', 'app-confirm-share-modal'].forEach(id => {
        const modal = document.getElementById(id);
        if (modal) modal.style.display = 'none';
    });
}

export function openAppEditModal(id) {
    closeAppModals();
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    const editId = document.getElementById('app-edit-id');
    const editName = document.getElementById('app-edit-name');
    const editJob = document.getElementById('app-edit-job');
    const editCo = document.getElementById('app-edit-company');
    const editStage = document.getElementById('app-edit-stage');
    const editRec = document.getElementById('app-edit-recruiter');

    if (editId) editId.value = item.id;
    if (editName) editName.value = item.candidateName || '';
    if (editJob) editJob.value = item.jobTitle || '';
    if (editCo) editCo.value = item.company || '';
    if (editStage) editStage.value = item.stage || 'Screening';
    if (editRec) editRec.value = item.assignedName || 'Rahul Mehta';

    const modal = document.getElementById('app-edit-modal');
    if (modal) modal.style.display = 'flex';
}

export function saveAppEditForm() {
    const id = parseInt(document.getElementById('app-edit-id').value, 10);
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    item.candidateName = document.getElementById('app-edit-name').value || item.candidateName;
    item.jobTitle = document.getElementById('app-edit-job').value || item.jobTitle;
    item.company = document.getElementById('app-edit-company').value || item.company;
    item.stage = document.getElementById('app-edit-stage').value || item.stage;
    item.assignedName = document.getElementById('app-edit-recruiter').value || item.assignedName;
    item.assignedInitials = getInitials(item.assignedName);

    closeAppModals();
    renderApplicationsTable(appCurrentFilteredList, false);
}

export function openAppStageModal(id) {
    closeAppModals();
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    const stageId = document.getElementById('app-stage-id');
    const stageSelect = document.getElementById('app-stage-select');

    if (stageId) stageId.value = item.id;
    if (stageSelect) stageSelect.value = item.stage || 'Screening';

    const modal = document.getElementById('app-stage-modal');
    if (modal) modal.style.display = 'flex';
}

export function saveAppStageChange() {
    const id = parseInt(document.getElementById('app-stage-id').value, 10);
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    item.stage = document.getElementById('app-stage-select').value;
    closeAppModals();
    renderApplicationsTable(appCurrentFilteredList, false);
}

export function openAppRecruiterModal(id) {
    closeAppModals();
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    const recId = document.getElementById('app-recruiter-id');
    const recSelect = document.getElementById('app-recruiter-select');

    if (recId) recId.value = item.id;
    if (recSelect) recSelect.value = item.assignedName || 'Rahul Mehta';

    const modal = document.getElementById('app-recruiter-modal');
    if (modal) modal.style.display = 'flex';
}

export function saveAppRecruiterAssignment() {
    const id = parseInt(document.getElementById('app-recruiter-id').value, 10);
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    item.assignedName = document.getElementById('app-recruiter-select').value;
    item.assignedInitials = getInitials(item.assignedName);
    closeAppModals();
    renderApplicationsTable(appCurrentFilteredList, false);
}

export function downloadAppResume(id) {
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    const dummyContent = `Hyrr Candidate Profile Resume\nName: ${item.candidateName}\nEmail: ${item.candidateEmail}\nJob Title: ${item.jobTitle}\nCompany: ${item.company}\nStage: ${item.stage}`;
    const blob = new Blob([dummyContent], { type: 'text/plain' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${item.candidateName.replace(/\s+/g, '_')}_Resume.txt`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
}

export function deleteAppRecord(id) {
    closeAppModals();
    const item = appApplicationsData.find(a => a.id === id);
    if (!item) return;

    const delId = document.getElementById('app-delete-id');
    const msgEl = document.getElementById('app-delete-msg');
    if (delId) delId.value = item.id;
    if (msgEl) msgEl.textContent = `Are you sure you want to delete the application record for ${item.candidateName} (#${item.id})?`;

    const modal = document.getElementById('app-delete-modal');
    if (modal) modal.style.display = 'flex';
}

export function confirmAppDelete() {
    const id = parseInt(document.getElementById('app-delete-id').value, 10);
    appApplicationsData = appApplicationsData.filter(a => a.id !== id);
    appCurrentFilteredList = appCurrentFilteredList.filter(a => a.id !== id);

    closeAppModals();
    renderApplicationsTable(appCurrentFilteredList, false);
}

export function toggleAppActionMenu(id, e) {
    if (e) e.stopPropagation();

    document.querySelectorAll('#tbl-admin-apps tr').forEach(tr => {
        tr.style.zIndex = '';
        tr.style.position = '';
        tr.classList.remove('active-menu-row');
    });

    const allMenus = document.querySelectorAll('.app-action-menu');
    allMenus.forEach(m => {
        if (m.id !== `app-action-menu-${id}`) {
            m.style.display = 'none';
        }
    });

    const targetMenu = document.getElementById(`app-action-menu-${id}`);
    if (targetMenu) {
        const isVisible = targetMenu.style.display !== 'none';
        targetMenu.style.display = isVisible ? 'none' : 'flex';

        if (!isVisible) {
            const parentRow = targetMenu.closest('tr');
            if (parentRow) {
                parentRow.style.position = 'relative';
                parentRow.style.zIndex = '9999';
                parentRow.classList.add('active-menu-row');
            }
        }
    }
}

export function updateAppPipelineStepper(stage, status) {
    const stepper = document.querySelector('#app-side-drawer .app-pipeline-stepper');
    if (!stepper) return;

    const stages = ['Applied', 'Screening', 'Technical Round', 'HR Round', 'Offer'];
    let currentIdx = stages.findIndex(s => s.toLowerCase() === (stage || '').toLowerCase());
    if (currentIdx === -1) currentIdx = 1;

    const items = stepper.querySelectorAll('.step-item');
    const lines = stepper.querySelectorAll('.step-line');

    items.forEach((item, idx) => {
        item.classList.remove('completed', 'active');
        const numEl = item.querySelector('.step-num');
        const subEl = item.querySelector('.step-sub');

        if (idx < currentIdx) {
            item.classList.add('completed');
            if (numEl) numEl.innerHTML = '✓';
            if (subEl) subEl.textContent = 'Completed';
        } else if (idx === currentIdx) {
            item.classList.add('active');
            if (numEl) numEl.textContent = (idx + 1).toString();
            if (subEl) subEl.textContent = (status === 'INACTIVE' || stage === 'Rejected') ? 'Rejected' : 'In Progress';
        } else {
            if (numEl) numEl.textContent = (idx + 1).toString();
            if (subEl) subEl.textContent = 'Pending';
        }
    });

    lines.forEach((line, idx) => {
        if (idx < currentIdx) {
            line.classList.add('active');
        } else {
            line.classList.remove('active');
        }
    });
}

export async function openAppDetailDrawer(id) {
    appActiveId = id;
    let item = appApplicationsData.find(a => a.id === id);

    if (!item && appApplicationsData.length > 0) item = appApplicationsData[0];
    if (!item) return;

    const setTxt = (elId, val) => {
        const el = document.getElementById(elId);
        if (el) el.textContent = val || '';
    };

    setTxt('app-drawer-avatar', getInitials(item.candidateName));
    setTxt('app-drawer-candidate-name', item.candidateName);

    const subEl = document.getElementById('app-drawer-candidate-sub');
    if (subEl) {
        subEl.innerHTML = `<span>✉ ${escapeHtml(item.candidateEmail || 'candidate@example.com')}</span> <span>📞 ${escapeHtml(item.candidatePhone || '+91 98765 43210')}</span> <span>📍 Bengaluru, Karnataka, India</span>`;
    }

    setTxt('app-drawer-id', `#${item.id}`);
    setTxt('app-drawer-applied-on', item.appliedOn || 'Recent');
    setTxt('app-drawer-job-title', item.jobTitle || 'Backend Developer');
    setTxt('app-drawer-company', item.company || 'Hyrr Partner');
    setTxt('app-drawer-info-job', item.jobTitle || 'Backend Developer');
    setTxt('app-drawer-info-applied', item.appliedOn || 'Recent');
    setTxt('app-drawer-info-stage', item.stage || 'Screening');
    setTxt('app-drawer-summary-text', item.summary || `${item.candidateName} application profile record.`);

    const statusBadge = document.getElementById('app-drawer-status-badge');
    if (statusBadge) {
        statusBadge.textContent = `• ${(item.status || 'ACTIVE').toUpperCase()}`;
        if ((item.status || '').toLowerCase() === 'inactive' || (item.status || '').toLowerCase() === 'rejected') {
            statusBadge.style.background = '#FEE2E2';
            statusBadge.style.color = '#991B1B';
        } else {
            statusBadge.style.background = '#DCFCE7';
            statusBadge.style.color = '#166534';
        }
    }

    updateAppPipelineStepper(item.stage, item.status);

    closeAppModals();
    const sideDrawer = document.getElementById('app-side-drawer');
    const sideBackdrop = document.getElementById('app-side-drawer-backdrop');
    if (sideDrawer) sideDrawer.style.display = 'block';
    if (sideBackdrop) sideBackdrop.style.display = 'block';
}

export function closeAppDetailDrawer() {
    closeAppModals();
}

export function switchAppDrawerTab(btn) {
    if (!btn) return;
    const parent = btn.closest('.app-drawer-tabs');
    if (parent) {
        parent.querySelectorAll('.app-tab-btn').forEach(b => b.classList.remove('active'));
    }
    btn.classList.add('active');
}

export function promptAppNextStage() {
    const item = appApplicationsData.find(a => a.id === appActiveId) || appApplicationsData[0];
    if (!item) return;

    const stages = ['Applied', 'Screening', 'Technical Round', 'HR Round', 'Offer'];
    let currentIdx = stages.findIndex(s => s.toLowerCase() === (item.stage || '').toLowerCase());
    let nextStage = (currentIdx >= 0 && currentIdx < stages.length - 1) ? stages[currentIdx + 1] : 'Offer';

    const candNameEl = document.getElementById('app-confirm-stage-cand-name');
    if (candNameEl) candNameEl.textContent = item.candidateName || 'Candidate';

    const currStageEl = document.getElementById('app-confirm-stage-curr');
    if (currStageEl) currStageEl.textContent = item.stage || 'Screening';

    const nextStageEl = document.getElementById('app-confirm-stage-next');
    if (nextStageEl) nextStageEl.textContent = nextStage;

    const modal = document.getElementById('app-confirm-stage-modal');
    if (modal) modal.style.display = 'flex';
}

export async function confirmAppNextStage() {
    const item = appApplicationsData.find(a => a.id === appActiveId);
    if (!item) return;

    const stages = ['Applied', 'Screening', 'Technical Round', 'HR Round', 'Offer'];
    let currentIdx = stages.findIndex(s => s.toLowerCase() === (item.stage || '').toLowerCase());
    if (currentIdx >= 0 && currentIdx < stages.length - 1) {
        item.stage = stages[currentIdx + 1];
    } else {
        item.stage = 'Offer';
    }

    closeAppModals();
    renderApplicationsTable(appCurrentFilteredList, false);
    openAppDetailDrawer(item.id);
}

export function promptAppReject() {
    const item = appApplicationsData.find(a => a.id === appActiveId) || appApplicationsData[0];
    if (!item) return;

    const candNameEl = document.getElementById('app-confirm-reject-cand-name');
    if (candNameEl) candNameEl.textContent = item.candidateName || 'Candidate';

    const modal = document.getElementById('app-confirm-reject-modal');
    if (modal) modal.style.display = 'flex';
}

export async function confirmAppReject() {
    const item = appApplicationsData.find(a => a.id === appActiveId);
    if (!item) return;

    item.status = 'INACTIVE';
    item.stage = 'Rejected';

    closeAppModals();
    renderApplicationsTable(appCurrentFilteredList, false);
    openAppDetailDrawer(item.id);
}

export function promptAppAddNote() {
    const item = appApplicationsData.find(a => a.id === appActiveId) || appApplicationsData[0];
    if (!item) return;

    const noteInput = document.getElementById('app-note-input');
    if (noteInput) noteInput.value = '';

    const modal = document.getElementById('app-confirm-note-modal');
    if (modal) modal.style.display = 'flex';
}

export async function confirmAppAddNote() {
    const item = appApplicationsData.find(a => a.id === appActiveId);
    const noteInput = document.getElementById('app-note-input');
    if (item && noteInput && noteInput.value.trim()) {
        const noteText = noteInput.value.trim();
        item.summary = (item.summary || '') + `\nRecruiter Note: ${noteText}`;
    }
    closeAppModals();
    if (item) openAppDetailDrawer(item.id);
}

export function promptAppShare() {
    const item = appApplicationsData.find(a => a.id === appActiveId) || appApplicationsData[0];
    if (!item) return;

    const shareInput = document.getElementById('app-share-url-input');
    if (shareInput) shareInput.value = `https://hyrr.app/app/admin/applications/${item.id}`;

    const modal = document.getElementById('app-confirm-share-modal');
    if (modal) modal.style.display = 'flex';
}

export function confirmAppShare() {
    const shareInput = document.getElementById('app-share-url-input');
    if (shareInput) {
        if (navigator.clipboard) {
            navigator.clipboard.writeText(shareInput.value).catch(() => {});
        }
        alert('Share link copied to clipboard!');
    }
    closeAppModals();
}

export function exportAppApplicationsCSV() {
    if (!appApplicationsData || appApplicationsData.length === 0) {
        alert('No application data available to export.');
        return;
    }
    let csv = 'ID,Candidate Name,Candidate Email,Candidate Phone,Job Title,Job Type,Company,Applied On,Stage,Status,Assigned Recruiter\n';
    appApplicationsData.forEach(a => {
        csv += `"${a.id}","${a.candidateName}","${a.candidateEmail}","${a.candidatePhone}","${a.jobTitle}","${a.jobType}","${a.company}","${a.appliedOn}","${a.stage}","${a.status}","${a.assignedName}"\n`;
    });
    const blob = new Blob([csv], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `Applications_Audit_Report_${new Date().toISOString().slice(0,10)}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
}

let appEventsInitialized = false;
function initAppEventsOnce() {
    if (appEventsInitialized) return;
    appEventsInitialized = true;

    const searchInput = document.getElementById('app-search-input');
    const filterStatus = document.getElementById('app-filter-status');
    const filterJob = document.getElementById('app-filter-job');
    const filterCompany = document.getElementById('app-filter-company');
    const filterRecruiter = document.getElementById('app-filter-recruiter');
    const filterDate = document.getElementById('app-filter-date');

    const filterBtn = document.getElementById('btn-app-filter-toggle');
    const filterPanel = document.getElementById('app-filter-panel');
    const filterCloseBtn = document.getElementById('btn-app-filter-close');
    const filterApplyBtn = document.getElementById('btn-app-filter-apply');
    const filterResetBtn = document.getElementById('btn-app-filter-reset');
    const filterBadge = document.getElementById('app-filter-count-badge');

    const dateBtn = document.getElementById('btn-app-date-toggle');
    const datePanel = document.getElementById('app-date-panel');
    const dateCloseBtn = document.getElementById('btn-app-date-close');
    const dateApplyBtn = document.getElementById('btn-app-date-apply');
    const dateResetBtn = document.getElementById('btn-app-date-reset');
    const datePresetSelect = document.getElementById('app-date-preset-select');
    const dateStartInput = document.getElementById('app-date-start-input');
    const dateEndInput = document.getElementById('app-date-end-input');
    const customDateContainer = document.getElementById('app-custom-date-container');
    const dateBadge = document.getElementById('app-date-count-badge');

    const selectToggleBtn = document.getElementById('btn-app-select-toggle');
    const headerCheck = document.getElementById('app-header-check');
    const bulkBar = document.getElementById('app-bulk-bar');
    const bulkCount = document.getElementById('app-bulk-count');
    const bulkClearBtn = document.getElementById('btn-app-bulk-clear');
    const bulkExportBtn = document.getElementById('btn-app-bulk-export');

    let activeSelectedDatePreset = '';
    let activeCustomStart = '';
    let activeCustomEnd = '';

    const updateFilterBadge = () => {
        let count = 0;
        if (filterStatus && filterStatus.value) count++;
        if (filterJob && filterJob.value) count++;
        if (filterCompany && filterCompany.value) count++;
        if (filterRecruiter && filterRecruiter.value) count++;
        if (filterDate && filterDate.value) count++;

        if (filterBadge) {
            if (count > 0) {
                filterBadge.textContent = count;
                filterBadge.style.display = 'inline-flex';
            } else {
                filterBadge.style.display = 'none';
            }
        }
    };

    const updateDateBadge = () => {
        if (dateBadge) {
            if (activeSelectedDatePreset || activeCustomStart || activeCustomEnd) {
                dateBadge.textContent = '1';
                dateBadge.style.display = 'inline-flex';
            } else {
                dateBadge.style.display = 'none';
            }
        }
    };

    const updateAppBulkBarState = () => {
        const checkedCount = document.querySelectorAll('.app-row-check:checked').length;
        if (bulkCount) bulkCount.textContent = checkedCount;
        if (bulkBar) {
            bulkBar.style.display = (checkedCount > 0 && appSelectModeActive) ? 'flex' : 'none';
        }
    };

    const applyFilters = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const statusVal = filterStatus ? filterStatus.value : '';
        const jobVal = filterJob ? filterJob.value : '';
        const companyVal = filterCompany ? filterCompany.value : '';
        const recruiterVal = filterRecruiter ? filterRecruiter.value : '';
        const dateVal = activeSelectedDatePreset || (filterDate ? filterDate.value : '');

        const filtered = appApplicationsData.filter(a => {
            const matchesQuery = !query || 
                a.candidateName.toLowerCase().includes(query) ||
                a.jobTitle.toLowerCase().includes(query) ||
                a.company.toLowerCase().includes(query);
            const matchesStatus = !statusVal || (a.stage === statusVal);
            const matchesJob = !jobVal || (a.jobTitle === jobVal);
            const matchesCompany = !companyVal || (a.company === companyVal);
            const matchesRecruiter = !recruiterVal || (a.assignedName === recruiterVal);
            
            let matchesDate = true;
            if (dateVal === 'today') {
                matchesDate = a.appliedOn ? (a.appliedOn.includes('4 Sept') || a.appliedOn.includes('Today')) : true;
            } else if (dateVal === '7d') {
                matchesDate = a.appliedOn ? a.appliedOn.includes('Sept') : true;
            } else if (dateVal === '30d' || dateVal === 'this_month') {
                matchesDate = true;
            } else if (dateVal === 'custom' && (activeCustomStart || activeCustomEnd)) {
                matchesDate = true;
            }

            return matchesQuery && matchesStatus && matchesJob && matchesCompany && matchesRecruiter && matchesDate;
        });

        updateFilterBadge();
        updateDateBadge();
        renderApplicationsTable(filtered);
    };

    if (filterBtn && filterPanel) {
        filterBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (datePanel) datePanel.style.display = 'none';
            const isVisible = filterPanel.style.display !== 'none';
            filterPanel.style.display = isVisible ? 'none' : 'block';
        });
    }

    if (filterCloseBtn && filterPanel) {
        filterCloseBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            filterPanel.style.display = 'none';
        });
    }

    if (filterApplyBtn) {
        filterApplyBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            applyFilters();
            if (filterPanel) filterPanel.style.display = 'none';
        });
    }

    if (filterResetBtn) {
        filterResetBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (filterStatus) filterStatus.value = '';
            if (filterJob) filterJob.value = '';
            if (filterCompany) filterCompany.value = '';
            if (filterRecruiter) filterRecruiter.value = '';
            if (filterDate) filterDate.value = '';
            applyFilters();
            if (filterPanel) filterPanel.style.display = 'none';
        });
    }

    if (dateBtn && datePanel) {
        dateBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (filterPanel) filterPanel.style.display = 'none';
            const isVisible = datePanel.style.display !== 'none';
            datePanel.style.display = isVisible ? 'none' : 'block';
        });
    }

    if (dateCloseBtn && datePanel) {
        dateCloseBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            datePanel.style.display = 'none';
        });
    }

    if (datePresetSelect) {
        datePresetSelect.addEventListener('change', (e) => {
            if (customDateContainer) {
                customDateContainer.style.display = (e.target.value === 'custom') ? 'block' : 'none';
            }
        });
    }

    if (dateApplyBtn) {
        dateApplyBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            activeSelectedDatePreset = datePresetSelect ? datePresetSelect.value : '';
            activeCustomStart = dateStartInput ? dateStartInput.value : '';
            activeCustomEnd = dateEndInput ? dateEndInput.value : '';
            applyFilters();
            if (datePanel) datePanel.style.display = 'none';
        });
    }

    if (dateResetBtn) {
        dateResetBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (datePresetSelect) datePresetSelect.value = '';
            if (dateStartInput) dateStartInput.value = '';
            if (dateEndInput) dateEndInput.value = '';
            if (customDateContainer) customDateContainer.style.display = 'none';
            activeSelectedDatePreset = '';
            activeCustomStart = '';
            activeCustomEnd = '';
            applyFilters();
            if (datePanel) datePanel.style.display = 'none';
        });
    }

    if (selectToggleBtn) {
        selectToggleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            appSelectModeActive = !appSelectModeActive;

            const spanEl = selectToggleBtn.querySelector('span');
            if (appSelectModeActive) {
                selectToggleBtn.classList.add('active-select');
                if (spanEl) spanEl.textContent = 'Hide Checkboxes';
            } else {
                selectToggleBtn.classList.remove('active-select');
                if (spanEl) spanEl.textContent = 'Select';
                document.querySelectorAll('.app-row-check, #app-header-check').forEach(cb => cb.checked = false);
            }

            document.querySelectorAll('.app-col-checkbox').forEach(el => {
                el.style.display = appSelectModeActive ? '' : 'none';
            });

            updateAppBulkBarState();
        });
    }

    if (headerCheck) {
        headerCheck.addEventListener('change', (e) => {
            document.querySelectorAll('.app-row-check').forEach(cb => cb.checked = e.target.checked);
            updateAppBulkBarState();
        });
    }

    const tbodyApps = document.getElementById('tbl-admin-apps');
    if (tbodyApps) {
        tbodyApps.addEventListener('change', (e) => {
            if (e.target && e.target.classList.contains('app-row-check')) {
                updateAppBulkBarState();
            }
        });
    }

    if (bulkClearBtn) {
        bulkClearBtn.addEventListener('click', () => {
            document.querySelectorAll('.app-row-check, #app-header-check').forEach(cb => cb.checked = false);
            updateAppBulkBarState();
        });
    }

    if (bulkExportBtn) {
        bulkExportBtn.addEventListener('click', () => {
            exportAppApplicationsCSV();
        });
    }

    document.addEventListener('click', (e) => {
        if (filterPanel && filterPanel.style.display !== 'none') {
            const wrapper = filterBtn ? filterBtn.closest('.app-filter-popover-wrapper') : null;
            if (wrapper && !wrapper.contains(e.target)) {
                filterPanel.style.display = 'none';
            }
        }

        if (datePanel && datePanel.style.display !== 'none') {
            const wrapper = dateBtn ? dateBtn.closest('.app-date-popover-wrapper') : null;
            if (wrapper && !wrapper.contains(e.target)) {
                datePanel.style.display = 'none';
            }
        }

        if (!e.target.closest('.app-action-dropdown-wrapper')) {
            document.querySelectorAll('.app-action-menu').forEach(m => m.style.display = 'none');
            document.querySelectorAll('#tbl-admin-apps tr').forEach(tr => {
                tr.style.zIndex = '';
                tr.style.position = '';
                tr.classList.remove('active-menu-row');
            });
        }
    });

    ['app-view-modal', 'app-edit-modal', 'app-stage-modal', 'app-recruiter-modal', 'app-delete-modal'].forEach(id => {
        const modal = document.getElementById(id);
        if (modal) {
            modal.addEventListener('click', (e) => {
                if (e.target === modal) {
                    closeAppModals();
                }
            });
        }
    });

    if (searchInput) searchInput.addEventListener('input', applyFilters);
}

// Bind to window for global access
if (typeof window !== 'undefined') {
    window.loadApplicationsView = loadApplicationsView;
    window.toggleTopAppDateDropdown = toggleTopAppDateDropdown;
    window.handleTopAppDatePresetChange = handleTopAppDatePresetChange;
    window.resetTopAppDateFilter = resetTopAppDateFilter;
    window.applyTopAppDateFilter = applyTopAppDateFilter;
    window.renderApplicationsTable = renderApplicationsTable;
    window.closeAppModals = closeAppModals;
    window.openAppEditModal = openAppEditModal;
    window.saveAppEditForm = saveAppEditForm;
    window.openAppStageModal = openAppStageModal;
    window.saveAppStageChange = saveAppStageChange;
    window.openAppRecruiterModal = openAppRecruiterModal;
    window.saveAppRecruiterAssignment = saveAppRecruiterAssignment;
    window.downloadAppResume = downloadAppResume;
    window.deleteAppRecord = deleteAppRecord;
    window.confirmAppDelete = confirmAppDelete;
    window.toggleAppActionMenu = toggleAppActionMenu;
    window.openAppDetailDrawer = openAppDetailDrawer;
    window.closeAppDetailDrawer = closeAppDetailDrawer;
    window.switchAppDrawerTab = switchAppDrawerTab;
    window.promptAppNextStage = promptAppNextStage;
    window.confirmAppNextStage = confirmAppNextStage;
    window.promptAppReject = promptAppReject;
    window.confirmAppReject = confirmAppReject;
    window.promptAppAddNote = promptAppAddNote;
    window.confirmAppAddNote = confirmAppAddNote;
    window.promptAppShare = promptAppShare;
    window.confirmAppShare = confirmAppShare;
    window.exportAppApplicationsCSV = exportAppApplicationsCSV;
}

window.ensureApplicationsViewLoaded = typeof ensureApplicationsViewLoaded === 'function' ? ensureApplicationsViewLoaded : window.loadApplicationsView;