import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { jobsApi } from './jobs.api.js';

let allJobs = [];
let activeTab = 'All';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const res = await jobsApi.getJobs();
        allJobs = res.jobs || [];
        renderJobsGrid(allJobs);
        setupEventListeners();
    } catch (e) {
        console.error('Failed to load jobs data:', e);
    }
});

function renderJobsGrid(jobs) {
    const container = document.getElementById('ca-jobs-grid-container');
    const showingCount = document.getElementById('ca-showing-count');
    if (!container) return;

    if (showingCount) {
        showingCount.textContent = `${jobs.length} of 42`;
    }

    if (!jobs || jobs.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px 24px; text-align: center; background: #FFFFFF; border-radius: 10px; border: 1px solid #E2E8F0; color: #64748B;">
                <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="margin: 0 auto 10px auto; display: block;"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <h3 style="font-size: 0.9375rem; font-weight: 600; color: #0F172A; margin: 0 0 4px 0;">No matching jobs found</h3>
                <p style="font-size: 0.8125rem; margin: 0;">Try adjusting your search terms or filters.</p>
            </div>
        `;
        return;
    }

    container.innerHTML = jobs.map(j => `
        <div class="ca-job-card" data-id="${j.id}">
            <!-- Top Row -->
            <div class="ca-job-card-top">
                <span class="ca-job-code-pill">${j.code}</span>
                <div style="display: flex; align-items: center; gap: 6px;">
                    <span class="ca-job-status-pill ${j.statusClass}">● ${j.statusLabel}</span>
                    <button type="button" class="ca-action-menu-btn" title="More Options">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                    </button>
                </div>
            </div>

            <!-- Main Content -->
            <div class="ca-job-card-main">
                <h3 class="ca-job-card-title">${j.title}</h3>
                <div class="ca-job-card-dept">
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M9 8h1"/><path d="M9 12h1"/><path d="M9 16h1"/><path d="M14 8h1"/><path d="M14 12h1"/><path d="M14 16h1"/><path d="M5 21V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16"/></svg>
                    <span>${j.department}</span>
                </div>
                <div class="ca-job-pills-row">
                    <span class="ca-pill-type ${j.type.toLowerCase()}">${j.type}</span>
                    <span class="ca-pill-mode ${j.mode.toLowerCase().replace('-', '')}">${j.mode}</span>
                    <span class="ca-pill-loc">
                        <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        ${j.location}
                    </span>
                </div>
            </div>

            <!-- Stats & Progress -->
            <div class="ca-job-card-stats">
                <div class="ca-job-stats-meta">
                    <span style="display: flex; align-items: center; gap: 5px;">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                        <strong style="font-weight: 600;">${j.applications}</strong> applicants
                    </span>
                    <span style="font-size: 0.725rem; color: #64748B; display: flex; align-items: center; gap: 4px;">
                        <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        ${j.deadline}
                    </span>
                </div>
                <div class="ca-job-progress-track">
                    <div class="ca-job-progress-bar" style="width: ${j.progressPct}%; background-color: ${j.progressColor};"></div>
                </div>
                <div class="ca-job-stats-sub">
                    <span>Posted: ${j.postedDate}</span>
                    <span class="status-sub-text ${j.statusClass}">${j.statusText}</span>
                </div>
            </div>

            <!-- Footer Owner & Action Buttons Group -->
            <div class="ca-job-card-footer">
                <div class="ca-job-owner">
                    <div class="ca-job-owner-avatar">${j.ownerAvatar}</div>
                    <div class="ca-job-owner-info">
                        <span class="ca-job-owner-name">${j.ownerName}</span>
                        <span class="ca-job-owner-role">${j.ownerRole}</span>
                    </div>
                </div>
                <div class="ca-card-actions-group">
                    <button type="button" class="ca-btn-view-details" data-id="${j.id}">View Details</button>
                    <button type="button" class="ca-btn-card-action">${j.actionLabel}</button>
                </div>
            </div>
        </div>
    `).join('');

    // Attach View Details click listeners
    container.querySelectorAll('.ca-btn-view-details').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const jobId = Number(e.target.getAttribute('data-id'));
            const job = allJobs.find(item => item.id === jobId);
            if (job) openJobModal(job);
        });
    });
}

function openJobModal(job) {
    const backdrop = document.getElementById('ca-job-modal-backdrop');
    const modalCode = document.getElementById('modal-job-code');
    const modalTitle = document.getElementById('modal-job-title');
    const modalBody = document.getElementById('modal-job-body');

    if (modalCode) modalCode.textContent = job.code;
    if (modalTitle) modalTitle.textContent = job.title;
    if (modalBody) {
        modalBody.innerHTML = `
            <div class="ca-job-detail-grid">
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Department</span>
                    <span class="ca-detail-val">${job.department}</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Status</span>
                    <span class="ca-detail-val">${job.statusLabel} (${job.statusText})</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Employment Type</span>
                    <span class="ca-detail-val">${job.type} (${job.mode})</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Location</span>
                    <span class="ca-detail-val">${job.location}</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Applications</span>
                    <span class="ca-detail-val">${job.applications} Total Applicants</span>
                </div>
                <div class="ca-detail-box">
                    <span class="ca-detail-lbl">Hiring Lead</span>
                    <span class="ca-detail-val">${job.ownerName} (${job.ownerRole})</span>
                </div>
            </div>
            <div style="margin-top: 14px; background-color: #F8FAFC; border-radius: 8px; padding: 10px 12px; font-size: 0.8125rem; color: #475569; line-height: 1.4;">
                <strong style="color: #0F172A;">Job Overview:</strong> Seeking an experienced ${job.title} to join the ${job.department} team in ${job.location}. Position closes on ${job.deadline}.
            </div>
        `;
    }

    if (backdrop) backdrop.style.display = 'flex';
}

function setupEventListeners() {
    const searchInput = document.getElementById('ca-jobs-search');
    const filterDept = document.getElementById('filter-department');
    const filterSort = document.getElementById('filter-sort');
    const clearBtn = document.getElementById('ca-btn-clear-filters');
    const tabBtns = document.querySelectorAll('#ca-jobs-tabs .ca-tab-btn');

    // Drawer Elements
    const openDrawerBtn = document.getElementById('ca-btn-open-filters');
    const closeDrawerBtn = document.getElementById('ca-close-filter-drawer');
    const drawerBackdrop = document.getElementById('ca-filter-drawer-backdrop');
    const drawerPanel = document.getElementById('ca-filter-drawer');
    const drawerSearch = document.getElementById('drawer-search-input');
    const drawerDept = document.getElementById('drawer-filter-dept');
    const drawerLoc = document.getElementById('drawer-filter-loc');
    const drawerType = document.getElementById('drawer-filter-type');
    const drawerMode = document.getElementById('drawer-filter-mode');
    const drawerStatus = document.getElementById('drawer-filter-status');
    const drawerResetBtn = document.getElementById('ca-btn-drawer-reset');
    const drawerApplyBtn = document.getElementById('ca-btn-drawer-apply');

    // Modal Close Buttons
    const closeJobModalBtn1 = document.getElementById('ca-close-job-modal');
    const closeJobModalBtn2 = document.getElementById('ca-close-job-modal-btn');
    const jobModalBackdrop = document.getElementById('ca-job-modal-backdrop');

    function applyFilters() {
        const query = (searchInput?.value || drawerSearch?.value || '').toLowerCase();
        const dept = filterDept?.value !== 'All' ? filterDept?.value : (drawerDept?.value || 'All');
        const loc = drawerLoc?.value || 'All';
        const type = drawerType?.value || 'All';
        const mode = drawerMode?.value || 'All';
        const status = drawerStatus?.value || 'All';

        const filtered = allJobs.filter(j => {
            const matchesQuery = j.title.toLowerCase().includes(query) || j.department.toLowerCase().includes(query) || j.code.toLowerCase().includes(query);
            const matchesTab = activeTab === 'All' || j.statusLabel.toLowerCase() === activeTab.toLowerCase();
            const matchesDept = dept === 'All' || j.department === dept;
            const matchesLoc = loc === 'All' || j.location.includes(loc);
            const matchesType = type === 'All' || j.type === type;
            const matchesMode = mode === 'All' || j.mode === mode;
            const matchesStatus = status === 'All' || j.statusLabel.toLowerCase() === status.toLowerCase();

            return matchesQuery && matchesTab && matchesDept && matchesLoc && matchesType && matchesMode && matchesStatus;
        });

        renderJobsGrid(filtered);
    }

    if (searchInput) searchInput.addEventListener('input', applyFilters);
    if (filterDept) filterDept.addEventListener('change', applyFilters);
    if (filterSort) filterSort.addEventListener('change', applyFilters);

    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            activeTab = btn.getAttribute('data-status') || 'All';
            applyFilters();
        });
    });

    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (filterDept) filterDept.value = 'All';
            if (filterSort) filterSort.value = 'latest';

            if (drawerSearch) drawerSearch.value = '';
            if (drawerDept) drawerDept.value = 'All';
            if (drawerLoc) drawerLoc.value = 'All';
            if (drawerType) drawerType.value = 'All';
            if (drawerMode) drawerMode.value = 'All';
            if (drawerStatus) drawerStatus.value = 'All';

            tabBtns.forEach(b => b.classList.remove('active'));
            const firstTab = document.querySelector('#ca-jobs-tabs .ca-tab-btn[data-status="All"]');
            if (firstTab) firstTab.classList.add('active');
            activeTab = 'All';

            applyFilters();
        });
    }

    // Drawer Open & Close logic
    function openDrawer() {
        if (drawerBackdrop) drawerBackdrop.classList.add('open');
        if (drawerPanel) drawerPanel.classList.add('open');
    }

    function closeDrawer() {
        if (drawerBackdrop) drawerBackdrop.classList.remove('open');
        if (drawerPanel) drawerPanel.classList.remove('open');
    }

    if (openDrawerBtn) openDrawerBtn.addEventListener('click', openDrawer);
    if (closeDrawerBtn) closeDrawerBtn.addEventListener('click', closeDrawer);
    if (drawerBackdrop) drawerBackdrop.addEventListener('click', closeDrawer);

    if (drawerApplyBtn) {
        drawerApplyBtn.addEventListener('click', () => {
            if (filterDept && drawerDept) filterDept.value = drawerDept.value;
            if (searchInput && drawerSearch) searchInput.value = drawerSearch.value;
            applyFilters();
            closeDrawer();
        });
    }

    if (drawerResetBtn) {
        drawerResetBtn.addEventListener('click', () => {
            if (drawerSearch) drawerSearch.value = '';
            if (drawerDept) drawerDept.value = 'All';
            if (drawerLoc) drawerLoc.value = 'All';
            if (drawerType) drawerType.value = 'All';
            if (drawerMode) drawerMode.value = 'All';
            if (drawerStatus) drawerStatus.value = 'All';

            if (filterDept) filterDept.value = 'All';
            if (searchInput) searchInput.value = '';

            applyFilters();
        });
    }

    // Modal Close
    function closeModal() {
        if (jobModalBackdrop) jobModalBackdrop.style.display = 'none';
    }

    if (closeJobModalBtn1) closeJobModalBtn1.addEventListener('click', closeModal);
    if (closeJobModalBtn2) closeJobModalBtn2.addEventListener('click', closeModal);
    if (jobModalBackdrop) {
        jobModalBackdrop.addEventListener('click', (e) => {
            if (e.target === jobModalBackdrop) closeModal();
        });
    }
}
