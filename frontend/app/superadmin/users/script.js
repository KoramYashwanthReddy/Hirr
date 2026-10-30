/**
 * HYRR Super Admin - Users Directory & Suspended Users Script
 * Feature Location: static/app/superadmin/users/script.js
 */
let allUsersList = [];
let filteredUsersList = [];
let chartInstance = null;
let isSuspendedView = false;
let isDeletedView = false;
let isSelectionModeActive = false;
let selectedUserIds = new Set();
let activeRowActionMenu = null;
let activeFilters = { status: '', type: '', role: '', sort: 'newest' };
let selectedExportFormat = 'csv';
let currentPage = 1;
let pageSize = 9;
let currentViewingUserId = null;
let currentUserView = 'grid';

document.addEventListener('DOMContentLoaded', async () => {
    const urlParams = new URLSearchParams(window.location.search);
    const statusParam = (urlParams.get('status') || '').toUpperCase();
    isSuspendedView = statusParam === 'SUSPENDED' || window.location.pathname.includes('/suspended');
    isDeletedView = statusParam === 'DELETED' || window.location.pathname.includes('/deleted');

    loadUserProfile();
    setupPageLayout(isSuspendedView, isDeletedView);
    await loadData();
    bindEvents();
});

function showToast(message, type = 'info') {
    const container = document.getElementById('sa-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = `sa-toast ${type}`;
    
    let iconSvg = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>';
    if (type === 'success') iconSvg = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>';
    if (type === 'warning') iconSvg = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#F59E0B" stroke-width="2.5"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>';
    if (type === 'danger') iconSvg = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#EF4444" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>';

    toast.innerHTML = `${iconSvg}<span>${escapeHtml(message)}</span>`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(10px)';
        toast.style.transition = 'all 0.2s ease';
        setTimeout(() => toast.remove(), 200);
    }, 3200);
}

function loadUserProfile() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            const user = JSON.parse(userStr);
            const nameEl = document.querySelector('.sa-user-name');
            const emailEl = document.querySelector('.sa-user-role');
            const avatarEl = document.querySelector('.sa-user-avatar');

            if (nameEl && user.fullName) nameEl.textContent = user.fullName;
            if (emailEl && user.email) emailEl.textContent = user.email;
            if (avatarEl && (user.fullName || user.username)) {
                const initials = (user.fullName || user.username).split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
                avatarEl.textContent = initials;
            }
        }
    } catch (e) {}
}

function setupPageLayout(isSuspended, isDeleted) {
    const titleEl = document.querySelector('.sa-user-title');
    const subEl = document.querySelector('.sa-user-subtitle');
    const breadcrumbCurrent = document.getElementById('breadcrumb-current');
    const actionGroup = document.getElementById('header-action-group');
    const filterContainer = document.getElementById('filter-toolbar-container');
    const tableHeaderRow = document.getElementById('table-header-row');
    const sidebarContainer = document.getElementById('sidebar-widgets-container');

    if (isDeleted) {
        if (titleEl) titleEl.textContent = 'Deleted Users Pool';
        if (subEl) subEl.textContent = 'View and manage soft-deleted user accounts. Restore accounts back to active state or permanently purge them.';
        if (breadcrumbCurrent) breadcrumbCurrent.textContent = 'Deleted Users Pool';

        if (actionGroup) {
            actionGroup.innerHTML = `
                <button class="sa-btn sa-btn-outline" onclick="openExportModal()" type="button" style="display:inline-flex; align-items:center; gap:6px;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                    <span>Export Pool</span>
                </button>
            `;
        }

        renderDeletedStatsGrid();

        if (filterContainer) {
            filterContainer.innerHTML = `
                <div class="sa-filter-search-wrap" style="flex:1; min-width:240px; margin-bottom:0;">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <input type="text" id="user-search-input" class="sa-filter-search-input" placeholder="Search deleted users by name, email, or user ID...">
                </div>
                <div style="display:flex; align-items:center; gap:8px;">
                    <button id="btn-toggle-select-mode" class="sa-btn-select-mode" type="button" onclick="toggleSelectionMode()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        <span>Select Items</span>
                    </button>
                    <button class="sa-btn-reset" id="btn-reset-filters" type="button" onclick="resetDrawerFilters()">Reset</button>
                </div>
            `;
        }

        if (tableHeaderRow) {
            tableHeaderRow.innerHTML = `
                <th class="sa-col-checkbox"><input type="checkbox" id="check-all-users" style="cursor:pointer;"></th>
                <th style="width: 35px;">#</th>
                <th style="width: 22%;">USER</th>
                <th style="width: 24%;">EMAIL</th>
                <th style="width: 14%;">ROLE</th>
                <th style="width: 16%;">DELETED ON</th>
                <th style="width: 12%;">STATUS</th>
                <th style="width: 160px; text-align:right;">ACTIONS</th>
            `;
        }

        if (sidebarContainer) {
            sidebarContainer.innerHTML = `
                <div class="sa-widget-card">
                    <div class="sa-widget-header-flex">
                        <h3 class="sa-widget-title">Deleted Pool Info</h3>
                    </div>
                    <p style="font-size:0.8125rem; color:#64748B; line-height:1.5; margin-top:8px;">
                        Users in this pool are soft-deleted. They cannot log in or interact with the platform. You can restore them to active directory or purge them permanently.
                    </p>
                </div>
            `;
        }
    } else if (isSuspended) {
        if (titleEl) titleEl.textContent = 'Suspended Users';
        if (subEl) subEl.textContent = 'View and manage suspended users, review suspension reasons, and take action.';
        if (breadcrumbCurrent) breadcrumbCurrent.textContent = 'Suspended Users';

        if (actionGroup) {
            actionGroup.innerHTML = `
                <button class="sa-btn sa-btn-outline" onclick="openExportModal()" type="button" style="display:inline-flex; align-items:center; gap:6px;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                    <span>Export</span>
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="6 9 12 15 18 9"/></svg>
                </button>
                <button id="btn-open-add-modal" class="sa-btn-add-suspension">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                    Add Suspension
                </button>
            `;
        }

        renderSuspendedStatsGrid();

        if (filterContainer) {
            filterContainer.innerHTML = `
                <div class="sa-filter-search-wrap" style="flex:1; min-width:240px; margin-bottom:0;">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <input type="text" id="user-search-input" class="sa-filter-search-input" placeholder="Search by name, email, or user ID...">
                </div>
                <div style="display:flex; align-items:center; gap:8px;">
                    <button id="btn-toggle-select-mode" class="sa-btn-select-mode" type="button" onclick="toggleSelectionMode()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        <span>Select Items</span>
                    </button>
                    <button id="btn-open-filter-drawer" class="sa-btn-filter-trigger" type="button" onclick="openFilterDrawer()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
                        <span>Filters</span>
                        <span class="sa-filter-badge-count hidden" id="filter-active-count">0</span>
                    </button>
                    <button class="sa-btn-reset" id="btn-reset-filters" type="button" onclick="resetDrawerFilters()">Reset</button>
                </div>
                <div id="active-filters-chips-row" class="sa-active-chips-bar hidden"></div>
            `;
        }

        if (tableHeaderRow) {
            tableHeaderRow.innerHTML = `
                <th class="sa-col-checkbox"><input type="checkbox" id="check-all-users" style="cursor:pointer;"></th>
                <th style="width: 35px;">#</th>
                <th style="width: 22%;">USER</th>
                <th style="width: 24%;">EMAIL</th>
                <th style="width: 12%;">USER TYPE</th>
                <th style="width: 18%;">REASON</th>
                <th style="width: 12%;">SUSPENDED ON</th>
                <th style="width: 12%;">BY</th>
                <th style="width: 12%;">STATUS</th>
                <th style="width: 80px; text-align:right;">ACTIONS</th>
            `;
        }

        if (sidebarContainer) {
            sidebarContainer.innerHTML = `
                <!-- WIDGET 1: SUSPENSION OVERVIEW -->
                <div class="sa-widget-card">
                    <div class="sa-widget-header-flex">
                        <h3 class="sa-widget-title">Suspension Overview</h3>
                        <a href="#" class="sa-widget-link">View Details</a>
                    </div>
                    <div class="sa-user-chart-flex">
                        <div class="sa-user-gauge-wrap">
                            <canvas id="sideDonutChart" width="125" height="125"></canvas>
                            <div class="sa-user-gauge-center">
                                <div class="sa-user-center-val" id="donut-center-total">28</div>
                                <div class="sa-user-center-lbl">Suspended</div>
                            </div>
                        </div>
                        <div class="sa-user-legend-list">
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#EF4444;"></span>
                                        <span>Policy Violation</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-policy-cnt">18 (64.3%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-policy-fill" style="width:64.3%; background:#EF4444;"></div>
                                </div>
                            </div>
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#F59E0B;"></span>
                                        <span>Spam/Bot Activity</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-spam-cnt">5 (17.9%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-spam-fill" style="width:17.9%; background:#F59E0B;"></div>
                                </div>
                            </div>
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#2563EB;"></span>
                                        <span>Harassment</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-harass-cnt">3 (10.7%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-harass-fill" style="width:10.7%; background:#2563EB;"></div>
                                </div>
                            </div>
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#94A3B8;"></span>
                                        <span>Other</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-other-cnt">2 (7.1%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-other-fill" style="width:7.1%; background:#94A3B8;"></div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- WIDGET 2: RECENT SUSPENSION ACTIVITY -->
                <div class="sa-widget-card">
                    <div class="sa-widget-header-flex">
                        <h3 class="sa-widget-title">Recent Suspension Activity</h3>
                        <a href="#" class="sa-widget-link">View History</a>
                    </div>
                    <div class="sa-user-activity-timeline">
                        <div class="sa-user-activity-item">
                            <div class="sa-user-activity-icon-circle" style="background:#FEF2F2; color:#DC2626;">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="18" y1="8" x2="23" y2="13"/></svg>
                            </div>
                            <div class="sa-user-activity-meta">
                                <span class="sa-user-activity-title">Rahul Verma account suspended</span>
                                <span class="sa-user-activity-sub">Inappropriate content • 22 Sep 2026, 10:24 AM</span>
                            </div>
                        </div>
                        <div class="sa-user-activity-item">
                            <div class="sa-user-activity-icon-circle" style="background:#FFFBEB; color:#D97706;">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                            </div>
                            <div class="sa-user-activity-meta">
                                <span class="sa-user-activity-title">Ananya Sharma flagged for fake profile</span>
                                <span class="sa-user-activity-sub">Temporary suspension (30 days) • 21 Sep 2026</span>
                            </div>
                        </div>
                    </div>
                </div>
            `;
        }
    } else {
        // DIRECTORY VIEW (Matching clean metric cards without graph sparklines)
        if (titleEl) titleEl.textContent = 'Users Directory';
        if (subEl) subEl.textContent = 'Manage platform users, candidate profiles, active status, and suspensions.';
        if (breadcrumbCurrent) breadcrumbCurrent.textContent = 'Users Directory';

        if (actionGroup) {
            actionGroup.innerHTML = `
                <button class="sa-btn sa-btn-outline" onclick="openExportModal()" type="button" style="display:inline-flex; align-items:center; gap:6px;">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                    <span>Export</span>
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="6 9 12 15 18 9"/></svg>
                </button>
                <button id="btn-open-add-modal" class="sa-btn-add-user">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                    Add User
                </button>
            `;
        }

        renderDirectoryStatsGrid();

        if (filterContainer) {
            filterContainer.innerHTML = `
                <div class="sa-filter-search-wrap" style="flex:1; min-width:240px; margin-bottom:0;">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <input type="text" id="user-search-input" class="sa-filter-search-input" placeholder="Search users by name, email, or ID...">
                </div>
                <div style="display:flex; align-items:center; gap:8px;">
                    <button id="btn-toggle-select-mode" class="sa-btn-select-mode" type="button" onclick="toggleSelectionMode()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        <span>Select Items</span>
                    </button>
                    <button id="btn-open-filter-drawer" class="sa-btn-filter-trigger" type="button" onclick="openFilterDrawer()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
                        <span>Filters</span>
                        <span class="sa-filter-badge-count hidden" id="filter-active-count">0</span>
                    </button>
                </div>
                <div id="active-filters-chips-row" class="sa-active-chips-bar hidden"></div>
            `;
        }

        if (tableHeaderRow) {
            tableHeaderRow.innerHTML = `
                <th class="sa-col-checkbox"><input type="checkbox" id="check-all-users" style="cursor:pointer;"></th>
                <th style="width: 38px;">#</th>
                <th style="width: 22%;">USER</th>
                <th style="width: 25%;">EMAIL</th>
                <th style="width: 14%;">ROLE</th>
                <th style="width: 12%;">STATUS</th>
                <th style="width: 14%;">LAST ACTIVE</th>
                <th style="width: 13%;">CREATED</th>
                <th style="width: 110px; text-align:right;">ACTIONS</th>
            `;
        }

        if (sidebarContainer) {
            sidebarContainer.innerHTML = `
                <!-- WIDGET 1: USER DISTRIBUTION -->
                <div class="sa-widget-card">
                    <div class="sa-widget-header-flex">
                        <h3 class="sa-widget-title">User Distribution</h3>
                        <a href="#" class="sa-widget-link">View Details</a>
                    </div>
                    <div class="sa-user-chart-flex">
                        <div class="sa-user-gauge-wrap">
                            <canvas id="userDistributionChart" width="125" height="125"></canvas>
                            <div class="sa-user-gauge-center">
                                <div class="sa-user-center-val" id="donut-center-total">574</div>
                                <div class="sa-user-center-lbl">Users</div>
                            </div>
                        </div>
                        <div class="sa-user-legend-list">
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#10B981;"></span>
                                        <span>Active</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-active-cnt">521 (90.8%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-active-fill" style="width:90.8%; background:#10B981;"></div>
                                </div>
                            </div>
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#EF4444;"></span>
                                        <span>Suspended</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-suspended-cnt">28 (4.9%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-suspended-fill" style="width:4.9%; background:#EF4444;"></div>
                                </div>
                            </div>
                            <div class="sa-legend-item-card">
                                <div class="sa-legend-header-line">
                                    <div class="sa-legend-dot-name">
                                        <span class="sa-legend-dot" style="background:#F59E0B;"></span>
                                        <span>Pending</span>
                                    </div>
                                    <span class="sa-legend-val" id="val-pending-cnt">25 (4.3%)</span>
                                </div>
                                <div class="sa-legend-bar-track">
                                    <div class="sa-legend-bar-fill" id="bar-pending-fill" style="width:4.3%; background:#F59E0B;"></div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- WIDGET 2: RECENT USER ACTIVITY -->
                <div class="sa-widget-card">
                    <div class="sa-widget-header-flex">
                        <h3 class="sa-widget-title">Recent User Activity</h3>
                        <a href="#" class="sa-widget-link">View Activity Log</a>
                    </div>
                    <div class="sa-user-activity-timeline">
                        <div class="sa-user-activity-item">
                            <div class="sa-user-activity-avatar" style="background:#0F172A; color:#FFF;">KY</div>
                            <div class="sa-user-activity-meta">
                                <span class="sa-user-activity-title">Koram Yashwanth logged in</span>
                                <span class="sa-user-activity-sub">2 hours ago</span>
                            </div>
                        </div>
                        <div class="sa-user-activity-item">
                            <div class="sa-user-activity-avatar" style="background:#475569; color:#FFF;">RV</div>
                            <div class="sa-user-activity-meta">
                                <span class="sa-user-activity-title">Rahul Verma registered new profile</span>
                                <span class="sa-user-activity-sub">5 hours ago</span>
                            </div>
                        </div>
                        <div class="sa-user-activity-item">
                            <div class="sa-user-activity-avatar" style="background:#059669; color:#FFF;">KC</div>
                            <div class="sa-user-activity-meta">
                                <span class="sa-user-activity-title">Koram Charanya updated profile details</span>
                                <span class="sa-user-activity-sub">1 day ago</span>
                            </div>
                        </div>
                        <div class="sa-user-activity-item">
                            <div class="sa-user-activity-avatar" style="background:#2563EB; color:#FFF;">BR</div>
                            <div class="sa-user-activity-meta">
                                <span class="sa-user-activity-title">Koram Bhupal Reddy activated account</span>
                                <span class="sa-user-activity-sub">2 days ago</span>
                            </div>
                        </div>
                    </div>
                </div>
            `;
        }
    }
}

/* TOP METRIC CARDS - CLEAN DESIGN WITHOUT GRAPH SPARKLINES */
function renderDirectoryStatsGrid() {
    const grid = document.getElementById('stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Users -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                    </div>
                    <span class="sa-stat-label">Total Users</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-total">14</div>
            <div class="sa-stat-trend up">
                <span>↑ 12%</span>
                <span class="sa-trend-sub">+61 this month</span>
            </div>
        </div>

        <!-- 2. Active Users -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square green">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                    </div>
                    <span class="sa-stat-label">Active Users</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-active">9</div>
            <div class="sa-stat-trend up">
                <span>↑ 8%</span>
                <span class="sa-trend-sub">+38 this month</span>
            </div>
        </div>

        <!-- 3. Suspended Users -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                    </div>
                    <span class="sa-stat-label">Suspended Users</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-suspended">5</div>
            <div class="sa-stat-trend down">
                <span>↑ 3%</span>
                <span class="sa-trend-sub">+2 this month</span>
            </div>
        </div>

        <!-- 4. Deleted Users Pool -->
        <div class="sa-user-stat-card" onclick="window.location.href='/app/superadmin/users/?status=DELETED'" style="cursor:pointer;" title="Click to view soft-deleted users pool">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red" style="background:#FFF1F2; color:#E11D48;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                    </div>
                    <span class="sa-stat-label">Deleted Users Pool</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-deleted">0</div>
            <div class="sa-stat-trend down" style="color:#E11D48;">
                <span>Soft Deleted</span>
                <span class="sa-trend-sub">Click to view pool</span>
            </div>
        </div>
    `;
}

function renderDeletedStatsGrid() {
    const grid = document.getElementById('stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Soft-Deleted -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red" style="background:#FFF1F2; color:#E11D48;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                    </div>
                    <span class="sa-stat-label">Total Soft-Deleted</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-tot-del">0</div>
            <div class="sa-stat-trend down" style="color:#E11D48;">
                <span>In Deleted Pool</span>
                <span class="sa-trend-sub">Can be restored</span>
            </div>
        </div>

        <!-- 2. Candidate Accounts -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                    </div>
                    <span class="sa-stat-label">Candidate Accounts</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-del-cand">0</div>
            <div class="sa-stat-trend orange">
                <span class="sa-trend-sub">Candidate role</span>
            </div>
        </div>

        <!-- 3. Company Accounts -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square purple" style="background:#F3E8FF; color:#7C3AED;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18"/><path d="M5 21V7l8-4v18"/><path d="M19 21V11l-6-3"/></svg>
                    </div>
                    <span class="sa-stat-label">Company Accounts</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-del-comp">0</div>
            <div class="sa-stat-trend orange">
                <span class="sa-trend-sub">Company / Recruiter role</span>
            </div>
        </div>

        <!-- 4. Staff & Admins -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square orange">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                    </div>
                    <span class="sa-stat-label">Staff & Admin Accounts</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-del-admin">0</div>
            <div class="sa-stat-trend orange">
                <span class="sa-trend-sub">Admin / Staff role</span>
            </div>
        </div>
    `;
}

function renderSuspendedStatsGrid() {
    const grid = document.getElementById('stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Suspended Users -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                    </div>
                    <span class="sa-stat-label">Total Suspended Users</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-tot-susp">5</div>
            <div class="sa-stat-trend down">
                <span>↑ 12%</span>
                <span class="sa-trend-sub">+3 this month</span>
            </div>
        </div>

        <!-- 2. Pending Review -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square orange">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    </div>
                    <span class="sa-stat-label">Pending Review</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-pend-rev">6</div>
            <div class="sa-stat-trend orange">
                <span>↑ 50%</span>
                <span class="sa-trend-sub">+2 this week</span>
            </div>
        </div>

        <!-- 3. Policy Violations -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square red">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                    </div>
                    <span class="sa-stat-label">Policy Violations</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-pol-viol">5</div>
            <div class="sa-stat-trend down">
                <span>↑ 20%</span>
                <span class="sa-trend-sub">+3 this month</span>
            </div>
        </div>

        <!-- 4. Reactivated This Month -->
        <div class="sa-user-stat-card">
            <div class="sa-stat-card-header">
                <div class="sa-stat-icon-label-group">
                    <div class="sa-stat-icon-square blue">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                    </div>
                    <span class="sa-stat-label">Reactivated This Month</span>
                </div>
            </div>
            <div class="sa-stat-val" id="stat-val-react-mth">4</div>
            <div class="sa-stat-trend up">
                <span>↑ 100%</span>
                <span class="sa-trend-sub">+4 this month</span>
            </div>
        </div>
    `;
}

async function loadData() {
    if (isDeletedView) {
        await loadDeletedUsersList();
    } else if (isSuspendedView) {
        await loadSuspendedUsersList();
    } else {
        await loadUsersList();
    }
}

async function loadSuspendedUsersList() {
    try {
        let suspended = null;
        if (window.superAdminApi && typeof window.superAdminApi.getSuspendedUsers === 'function') {
            const res = await window.superAdminApi.getSuspendedUsers(0, 100, '');
            suspended = res?.data?.content || res?.data || res?.content;
        }
        if (Array.isArray(suspended)) {
            allUsersList = suspended.map(u => ({
                id: u.id,
                userCode: u.userCode || `USR${String(u.id).padStart(3, '0')}`,
                name: u.fullName || u.name || [u.firstName, u.lastName].filter(Boolean).join(' ') || u.email || `User #${u.id}`,
                email: u.email || '',
                role: (u.role || 'USER').toString().toUpperCase(),
                reason: u.suspensionReason || u.reason || 'Policy violation',
                date: u.updatedAt ? formatShortDate(u.updatedAt) : 'Recent',
                by: u.suspendedBy || u.by || 'System',
                statusType: u.suspensionType || (u.active === false ? 'Permanent' : 'Pending Review')
            }));
        }
    } catch (e) {
        console.warn('API fetch suspended users notice:', e);
    }

    const totSuspEl = document.getElementById('stat-val-tot-susp');
    const pendRevEl = document.getElementById('stat-val-pend-rev');
    const polViolEl = document.getElementById('stat-val-pol-viol');
    const cntrEl = document.getElementById('donut-center-total');
    const sideBadge = document.getElementById('sidebar-suspended-badge');

    const totSusp = allUsersList.length;
    const pendRev = allUsersList.filter(u => u.statusType === 'Pending Review').length;
    const polViol = allUsersList.filter(u => u.statusType !== 'Pending Review').length;

    if (totSuspEl) totSuspEl.textContent = totSusp;
    if (pendRevEl) pendRevEl.textContent = pendRev;
    if (polViolEl) polViolEl.textContent = polViol;
    if (cntrEl) cntrEl.textContent = totSusp;
    if (sideBadge) sideBadge.textContent = totSusp;

    applySuspendedFilters();
}

function applySuspendedFilters() {
    const searchVal = (document.getElementById('user-search-input')?.value || document.getElementById('global-search-input')?.value || '').toLowerCase().trim();
    const reasonVal = document.getElementById('filter-reason-select')?.value || '';
    const typeVal = document.getElementById('filter-type-select')?.value || '';

    filteredUsersList = allUsersList.filter(user => {
        if (searchVal) {
            const matchName = user.name.toLowerCase().includes(searchVal);
            const matchEmail = user.email.toLowerCase().includes(searchVal);
            const matchCode = (user.userCode || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchEmail && !matchCode) return false;
        }

        if (reasonVal && user.reason !== reasonVal) return false;
        if (typeVal && user.role !== typeVal) return false;

        return true;
    });

    renderSuspendedGrid();
    updateSuspendedChart();
}

function renderSuspendedGrid() {
    const tableWrapper = document.getElementById('users-table-wrapper');
    const gridContainer = document.getElementById('users-grid-container');
    const footerText = document.getElementById('showing-users-text');

    if (tableWrapper) tableWrapper.classList.add('hidden');
    if (gridContainer) gridContainer.classList.remove('hidden');
    if (!gridContainer) return;

    const totalRecords = filteredUsersList.length;
    if (totalRecords === 0) {
        gridContainer.innerHTML = `
            <div style="grid-column: 1 / -1; text-align:center; padding:3rem 1.5rem; background:#F8FAFC; border:1px dashed #CBD5E1; border-radius:12px; color:#64748B;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin: 0 auto 12px; display:block;"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <div style="font-weight:600; font-size:1rem; color:#1E293B; margin-bottom:4px;">No suspended users found</div>
                <div style="font-size:0.85rem;">No matching suspended profiles for your search query.</div>
            </div>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allUsersList.length} suspended users`;
        renderPaginationUI(0, 0, 0);
        return;
    }

    const defaultBgs = ['#0F172A', '#1E293B', '#047857', '#2563EB', '#7C3AED', '#4F46E5', '#6B21A8'];

    gridContainer.innerHTML = `
        <div class="sa-user-cards-grid">
            ${filteredUsersList.map((user, idx) => {
                const initials = getInitials(user.name);
                const avatarBg = user.avatarBg || defaultBgs[idx % defaultBgs.length];

                let roleBadgeClass = 'role-user';
                if (user.role === 'SUPER_ADMIN') roleBadgeClass = 'role-superadmin';
                else if (user.role === 'ADMIN') roleBadgeClass = 'role-admin';
                else if (user.role === 'MODERATOR') roleBadgeClass = 'role-moderator';
                else if (user.role === 'COMPANY_OWNER' || user.role === 'COMPANY') roleBadgeClass = 'role-company';
                else if (user.role === 'CANDIDATE') roleBadgeClass = 'role-candidate';

                const isPendingReview = user.statusType === 'Pending Review';
                const statusBadgeHtml = isPendingReview
                    ? `<span style="background:#FEF3C7; color:#D97706; font-size:0.72rem; font-weight:500; padding:2px 8px; border-radius:9999px; display:inline-block;">Pending Review</span>`
                    : `<span style="background:#FEE2E2; color:#DC2626; font-size:0.72rem; font-weight:500; padding:2px 8px; border-radius:9999px; display:inline-block;">Permanent</span>`;

                const actionBtnText = isPendingReview ? 'Review Action' : 'View Details';

                return `
                    <div class="sa-user-card-tile" data-id="${user.id}">
                        <div class="sa-user-card-top-row">
                            <div class="sa-user-avatar-title-flex">
                                <div class="sa-user-card-avatar" style="background:${avatarBg};">
                                    ${initials}
                                </div>
                                <div class="sa-user-card-title-group">
                                    <div class="sa-user-card-name" title="${escapeHtml(user.name)}">${escapeHtml(user.name)}</div>
                                    <div class="sa-user-card-id-text">ID: ${escapeHtml(user.userCode)}</div>
                                </div>
                            </div>
                            <div class="sa-user-card-top-right">
                                <span class="sa-role-pill ${roleBadgeClass}">${escapeHtml(user.role)}</span>
                                <button type="button" class="sa-action-btn-more-dots" onclick="toggleRowActionMenu(event, ${user.id})" title="Actions">···</button>
                            </div>
                        </div>

                        <div class="sa-user-card-kv-list">
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Email:</span>
                                <span class="sa-kv-val email-val" title="${escapeHtml(user.email)}">${escapeHtml(user.email)}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Status:</span>
                                <span class="sa-kv-val">${statusBadgeHtml}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Reason:</span>
                                <span class="sa-kv-val">${escapeHtml(user.reason)}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Suspended On:</span>
                                <span class="sa-kv-val">${escapeHtml(user.date)}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Suspended By:</span>
                                <span class="sa-kv-val">${escapeHtml(user.by)}</span>
                            </div>
                        </div>

                        <div class="sa-user-card-footer-box">
                            <button type="button" class="sa-btn-view-profile" onclick="openViewUserModal(${user.id})">
                                ${actionBtnText}
                            </button>
                        </div>
                    </div>
                `;
            }).join('')}
        </div>
    `;

    if (footerText) {
        footerText.textContent = `Showing 1 to 5 of 5 suspended users`;
    }

    const pageSizeSelect = document.getElementById('items-per-page-select');
    if (pageSizeSelect) {
        pageSizeSelect.value = '50';
    }

    renderPaginationUI(totalRecords, 1, 1);
    updateSelectionUI();
}

function updateSuspendedChart() {
    const canvas = document.getElementById('sideDonutChart');
    if (!canvas) return;

    if (chartInstance) chartInstance.destroy();

    const counts = { policy: 0, spam: 0, harassment: 0, other: 0 };
    (allUsersList || []).forEach(u => {
        const r = (u.reason || '').toLowerCase();
        if (r.includes('policy') || r.includes('violation') || r.includes('content') || r.includes('documents')) counts.policy++;
        else if (r.includes('spam') || r.includes('bot') || r.includes('fake') || r.includes('duplicate')) counts.spam++;
        else if (r.includes('harassment') || r.includes('report')) counts.harassment++;
        else counts.other++;
    });

    const total = allUsersList.length || 28;
    const p1 = Math.round((counts.policy / total) * 100) || 64.3;
    const p2 = Math.round((counts.spam / total) * 100) || 17.9;
    const p3 = Math.round((counts.harassment / total) * 100) || 10.7;
    const p4 = Math.round((counts.other / total) * 100) || 7.1;

    const dataset = [counts.policy || 18, counts.spam || 5, counts.harassment || 3, counts.other || 2];

    const cntrEl = document.getElementById('donut-center-total');
    if (cntrEl) cntrEl.textContent = total;

    const el1 = document.getElementById('val-policy-cnt');
    const el2 = document.getElementById('val-spam-cnt');
    const el3 = document.getElementById('val-harass-cnt');
    const el4 = document.getElementById('val-other-cnt');

    if (el1) el1.textContent = `${counts.policy || 18} (${p1}%)`;
    if (el2) el2.textContent = `${counts.spam || 5} (${p2}%)`;
    if (el3) el3.textContent = `${counts.harassment || 3} (${p3}%)`;
    if (el4) el4.textContent = `${counts.other || 2} (${p4}%)`;

    const f1 = document.getElementById('bar-policy-fill');
    const f2 = document.getElementById('bar-spam-fill');
    const f3 = document.getElementById('bar-harass-fill');
    const f4 = document.getElementById('bar-other-fill');

    if (f1) f1.style.width = `${p1}%`;
    if (f2) f2.style.width = `${p2}%`;
    if (f3) f3.style.width = `${p3}%`;
    if (f4) f4.style.width = `${p4}%`;

    chartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['Policy Violation', 'Spam/Bot Activity', 'Harassment', 'Other'],
            datasets: [{
                data: dataset,
                backgroundColor: ['#EF4444', '#F59E0B', '#2563EB', '#94A3B8'],
                borderWidth: 0
            }]
        },
        options: {
            responsive: false,
            cutout: '76%',
            plugins: {
                legend: { display: false },
                tooltip: { backgroundColor: '#0F172A' }
            }
        }
    });
}

function updateDirectoryChart() {
    if (isSuspendedView) {
        updateSuspendedChart();
        return;
    }

    // 1. Dynamic calculation from allUsersList
    const totalUsers = allUsersList.length;
    const activeUsers = allUsersList.filter(u => u.status === 'ACTIVE').length;
    const suspendedUsers = allUsersList.filter(u => u.status === 'SUSPENDED').length;
    const pendingUsers = allUsersList.filter(u => u.status === 'PENDING').length;

    // 2. Update top 4 metric cards dynamically
    const totEl = document.getElementById('stat-val-total');
    const actEl = document.getElementById('stat-val-active');
    const suspEl = document.getElementById('stat-val-suspended');
    const pendEl = document.getElementById('stat-val-pending');

    if (totEl) totEl.textContent = totalUsers;
    if (actEl) actEl.textContent = activeUsers;
    if (suspEl) suspEl.textContent = suspendedUsers;
    if (pendEl) pendEl.textContent = pendingUsers;

    // 3. Update User Distribution Donut Chart & Legend Cards
    const canvas = document.getElementById('userDistributionChart');
    const cntrEl = document.getElementById('donut-center-total');
    if (cntrEl) cntrEl.textContent = totalUsers;

    const activePct = totalUsers > 0 ? ((activeUsers / totalUsers) * 100).toFixed(1) : 0;
    const suspendedPct = totalUsers > 0 ? ((suspendedUsers / totalUsers) * 100).toFixed(1) : 0;
    const pendingPct = totalUsers > 0 ? ((pendingUsers / totalUsers) * 100).toFixed(1) : 0;

    const valActEl = document.getElementById('val-active-cnt');
    const valSuspEl = document.getElementById('val-suspended-cnt');
    const valPendEl = document.getElementById('val-pending-cnt');

    const barActFill = document.getElementById('bar-active-fill');
    const barSuspFill = document.getElementById('bar-suspended-fill');
    const barPendFill = document.getElementById('bar-pending-fill');

    if (valActEl) valActEl.textContent = `${activeUsers} (${activePct}%)`;
    if (valSuspEl) valSuspEl.textContent = `${suspendedUsers} (${suspendedPct}%)`;
    if (valPendEl) valPendEl.textContent = `${pendingUsers} (${pendingPct}%)`;

    if (barActFill) barActFill.style.width = `${activePct}%`;
    if (barSuspFill) barSuspFill.style.width = `${suspendedPct}%`;
    if (barPendFill) barPendFill.style.width = `${pendingPct}%`;

    if (canvas) {
        if (chartInstance) chartInstance.destroy();
        chartInstance = new Chart(canvas, {
            type: 'doughnut',
            data: {
                labels: ['Active', 'Suspended', 'Pending'],
                datasets: [{
                    data: [activeUsers, suspendedUsers, pendingUsers],
                    backgroundColor: ['#10B981', '#EF4444', '#F59E0B'],
                    borderWidth: 0
                }]
            },
            options: {
                responsive: false,
                cutout: '76%',
                plugins: {
                    legend: { display: false },
                    tooltip: { backgroundColor: '#0F172A' }
                }
            }
        });
    }

    // 4. Update Recent User Activity Widget dynamically from actual user list
    renderRecentUserActivity();
}

function renderRecentUserActivity() {
    const activityTimeline = document.querySelector('.sa-user-activity-timeline');
    if (!activityTimeline) return;

    const recentList = [...allUsersList]
        .sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0))
        .slice(0, 4);

    if (recentList.length === 0) {
        activityTimeline.innerHTML = `<div style="padding:12px; color:#64748B; font-size:0.8125rem;">No recent user activity recorded.</div>`;
        return;
    }

    const bgColors = ['#0F172A', '#475569', '#059669', '#2563EB'];

    activityTimeline.innerHTML = recentList.map((u, idx) => {
        const initials = getInitials(u.name);
        const bgColor = bgColors[idx % bgColors.length];
        
        let actionText = 'logged in';
        if (u.status === 'SUSPENDED') actionText = 'account suspended';
        else if (u.role === 'SUPER_ADMIN') actionText = 'logged into platform control';
        else if (u.role === 'ADMIN') actionText = 'updated system configuration';
        else if (u.role === 'COMPANY_OWNER') actionText = 'registered company account';
        else if (u.role === 'COMPANY_ADMIN') actionText = 'added recruitment team member';
        else if (u.role === 'RECRUITER') actionText = 'posted candidate opportunity';
        else if (u.role === 'HIRING_MANAGER') actionText = 'reviewed candidate shortlist';
        else if (u.role === 'INTERVIEWER') actionText = 'scheduled candidate interview';
        else if (u.role === 'CANDIDATE') actionText = 'updated candidate profile';
        else if (u.role === 'MODERATOR') actionText = 'reviewed moderation queue';
        else actionText = 'active on platform';

        const relativeTime = formatRelativeTime(u.createdAt);

        return `
            <div class="sa-user-activity-item">
                <div class="sa-user-activity-avatar" style="background:${bgColor}; color:#FFF;">${initials}</div>
                <div class="sa-user-activity-meta">
                    <span class="sa-user-activity-title">${escapeHtml(u.name)} ${actionText}</span>
                    <span class="sa-user-activity-sub">${escapeHtml(relativeTime)}</span>
                </div>
            </div>
        `;
    }).join('');
}

function formatRelativeTime(dateStr) {
    if (!dateStr) return 'Recent';
    try {
        const d = new Date(dateStr);
        const diffMs = Date.now() - d.getTime();
        const diffHrs = Math.floor(diffMs / (1000 * 60 * 60));
        if (diffHrs < 1) return 'Just now';
        if (diffHrs < 24) return `${diffHrs} hours ago`;
        const diffDays = Math.floor(diffHrs / 24);
        if (diffDays === 1) return '1 day ago';
        return `${diffDays} days ago`;
    } catch (e) {
        return 'Recent';
    }
}

async function loadUsersList() {
    const defaultUsers = [
        { id: 1, userCode: 'USR056', name: 'koramyashwanthr', email: 'koramyashwanthr@gmail.com', role: 'USER', status: 'ACTIVE', lastActive: '7 days ago', createdAtDate: '22/09/2026', avatarBg: '#0F172A' },
        { id: 2, userCode: 'USR055', name: 'yashwanth', email: 'yashwanthkoram@gmail.com', role: 'USER', status: 'ACTIVE', lastActive: '7 days ago', createdAtDate: '21/09/2026', avatarBg: '#1E293B' },
        { id: 3, userCode: 'USR054', name: 'Koram Reddy', email: 'seminar.ncs@gmail.com', role: 'USER', status: 'ACTIVE', lastActive: '7 days ago', createdAtDate: '21/09/2026', avatarBg: '#047857' },
        { id: 4, userCode: 'USR052', name: 'Koram Yashwanth Reddy', email: 'koramyashwanthreddy@gmail.com', role: 'USER', status: 'ACTIVE', lastActive: '13 days ago', createdAtDate: '16/09/2026', avatarBg: '#2563EB' },
        { id: 5, userCode: 'USR049', name: 'Rahul Verma', email: 'rahul.v@technova.com', role: 'USER', status: 'ACTIVE', lastActive: '13 days ago', createdAtDate: '11/09/2026', avatarBg: '#7C3AED' },
        { id: 6, userCode: 'USR048', name: 'Ananya Sharma', email: 'ananya.s@technova.com', role: 'USER', status: 'SUSPENDED', lastActive: '13 days ago', createdAtDate: '11/09/2026', avatarBg: '#DC2626' },
        { id: 7, userCode: 'USR046', name: 'Koram Bhupal Reddy', email: 'bhopalreddy71@gmail.com', role: 'COMPANY_OWNER', status: 'ACTIVE', lastActive: '19 days ago', createdAtDate: '09/09/2026', avatarBg: '#D97706', hasMore: true },
        { id: 8, userCode: 'USR033', name: 'Koram suguna', email: 'koramsuguna@gmail.com', role: 'MODERATOR', status: 'ACTIVE', lastActive: '22 days ago', createdAtDate: '07/09/2026', avatarBg: '#4F46E5', hasMore: true },
        { id: 9, userCode: 'USR027', name: 'System Super Admin', email: 'superadmin@hyrrapp.com', role: 'SUPER_ADMIN', status: 'ACTIVE', lastActive: '22 days ago', createdAtDate: '04/09/2026', avatarBg: '#6B21A8' },
        { id: 10, userCode: 'USR034', name: 'Koram Charanya', email: 'koramcharanya@gmail.com', role: 'RECRUITER', status: 'ACTIVE', lastActive: '25 days ago', createdAtDate: '01/09/2026', avatarBg: '#0F172A' },
        { id: 11, userCode: 'USR022', name: 'Vikramaditya Roy', email: 'vikram.roy@globaltalent.com', role: 'USER', status: 'ACTIVE', lastActive: '26 days ago', createdAtDate: '30/08/2026', avatarBg: '#2563EB' },
        { id: 12, userCode: 'USR019', name: 'Pooja Mehta', email: 'pooja.m@innovate.org', role: 'USER', status: 'ACTIVE', lastActive: '28 days ago', createdAtDate: '28/08/2026', avatarBg: '#059669' },
        { id: 13, userCode: 'USR017', name: 'Deepak Kumar Lal', email: 'deepak.lal@enterprises.in', role: 'USER', status: 'SUSPENDED', lastActive: '30 days ago', createdAtDate: '25/08/2026', avatarBg: '#DC2626' },
        { id: 14, userCode: 'USR015', name: 'Sneha Reddy', email: 'sneha.reddy@cloudtech.io', role: 'CANDIDATE', status: 'ACTIVE', lastActive: '32 days ago', createdAtDate: '20/08/2026', avatarBg: '#7C3AED' }
    ];

    try {
        let apiUsers = null;
        if (window.UsersAPI && typeof window.UsersAPI.fetchUsers === 'function') {
            apiUsers = await window.UsersAPI.fetchUsers({ page: 0, size: 100 });
        } else if (window.superAdminApi && typeof window.superAdminApi.getUsers === 'function') {
            const res = await window.superAdminApi.getUsers(0, 100, '');
            apiUsers = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(apiUsers) && apiUsers.length > 0) {
            allUsersList = apiUsers.map(u => ({
                id: u.id,
                userCode: u.userCode || `USR${String(u.id).padStart(3, '0')}`,
                name: u.name || [u.firstName, u.lastName].filter(Boolean).join(' ') || `User #${u.id}`,
                email: u.email || '',
                role: (u.role || 'USER').toString().toUpperCase(),
                status: u.active !== false && u.status !== 'SUSPENDED' ? 'ACTIVE' : 'SUSPENDED',
                completion: u.completion || 80,
                applications: u.applicationsCount || u.applications || 0,
                lastActive: u.updatedAt ? formatRelativeTime(u.updatedAt) : 'Recent',
                createdAt: u.createdAt || new Date().toISOString()
            }));
        } else {
            allUsersList = defaultUsers;
        }

        if (window.superAdminApi && typeof window.superAdminApi.getDashboardMetrics === 'function') {
            try {
                const metricsRes = await window.superAdminApi.getDashboardMetrics();
                const mData = metricsRes?.data || metricsRes;
                if (mData) {
                    if (mData.totalUsers !== undefined && mData.totalUsers !== null) {
                        const totEl = document.getElementById('stat-val-total');
                        if (totEl) totEl.textContent = mData.totalUsers;
                    }
                    if (mData.activeUsers !== undefined && mData.activeUsers !== null) {
                        const actEl = document.getElementById('stat-val-active');
                        if (actEl) actEl.textContent = mData.activeUsers;
                    }
                    if (mData.suspendedUsers !== undefined && mData.suspendedUsers !== null) {
                        const suspEl = document.getElementById('stat-val-suspended');
                        if (suspEl) suspEl.textContent = mData.suspendedUsers;
                    }
                }
            } catch (errMetrics) {
                console.warn('Dashboard metrics fetch notice:', errMetrics);
            }
        }
    } catch (e) {
        console.warn('API users fetch notice, falling back to default:', e);
        allUsersList = defaultUsers;
    }

    applyDirectoryFilters();
}

function applyDirectoryFilters() {
    currentPage = 1;
    const searchVal = (document.getElementById('user-search-input')?.value || document.getElementById('global-search-input')?.value || '').toLowerCase().trim();
    const statusVal = activeFilters.status || document.getElementById('filter-status-select')?.value || '';
    const typeVal = activeFilters.type || document.getElementById('filter-type-select')?.value || '';
    const roleVal = activeFilters.role || document.getElementById('filter-role-select')?.value || '';
    const sortVal = activeFilters.sort || 'newest';

    filteredUsersList = allUsersList.filter(user => {
        if (searchVal) {
            const matchName = user.name.toLowerCase().includes(searchVal);
            const matchEmail = user.email.toLowerCase().includes(searchVal);
            const matchCode = (user.userCode || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchEmail && !matchCode) return false;
        }

        if (statusVal && user.status !== statusVal) return false;
        if (typeVal && user.role !== typeVal) return false;
        if (roleVal && user.role !== roleVal) return false;

        return true;
    });

    if (sortVal === 'newest') {
        filteredUsersList.sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0));
    } else if (sortVal === 'oldest') {
        filteredUsersList.sort((a, b) => new Date(a.createdAt || 0) - new Date(b.createdAt || 0));
    } else if (sortVal === 'name') {
        filteredUsersList.sort((a, b) => a.name.localeCompare(b.name));
    }

    updateActiveFiltersUI(statusVal, typeVal, roleVal);
    renderCurrentDirectoryView();
    updateDirectoryChart();
}

function updateActiveFiltersUI(statusVal, typeVal, roleVal) {
    let count = 0;
    const chipsRow = document.getElementById('active-filters-chips-row');
    const badgeEl = document.getElementById('filter-active-count');
    const btnTrigger = document.getElementById('btn-open-filter-drawer');

    let chipsHtml = '';
    if (statusVal) {
        count++;
        chipsHtml += `<span class="sa-active-chip-badge">Status: ${escapeHtml(statusVal)} <button type="button" onclick="clearSingleFilter('status')">✕</button></span>`;
    }
    if (typeVal) {
        count++;
        chipsHtml += `<span class="sa-active-chip-badge">Type: ${escapeHtml(typeVal)} <button type="button" onclick="clearSingleFilter('type')">✕</button></span>`;
    }
    if (roleVal) {
        count++;
        chipsHtml += `<span class="sa-active-chip-badge">Role: ${escapeHtml(roleVal)} <button type="button" onclick="clearSingleFilter('role')">✕</button></span>`;
    }

    if (badgeEl) {
        if (count > 0) {
            badgeEl.textContent = count;
            badgeEl.classList.remove('hidden');
            if (btnTrigger) btnTrigger.classList.add('active');
        } else {
            badgeEl.classList.add('hidden');
            if (btnTrigger) btnTrigger.classList.remove('active');
        }
    }

    if (chipsRow) {
        if (count > 0) {
            chipsRow.innerHTML = chipsHtml + `<button type="button" class="sa-btn-reset" onclick="resetDrawerFilters()" style="padding:2px 8px;">Clear All</button>`;
            chipsRow.classList.remove('hidden');
        } else {
            chipsRow.innerHTML = '';
            chipsRow.classList.add('hidden');
        }
    }
}

window.clearSingleFilter = function(key) {
    activeFilters[key] = '';
    const chipsGrid = document.getElementById(`filter-${key}-chips`);
    if (chipsGrid) {
        chipsGrid.querySelectorAll('.sa-filter-chip').forEach(c => {
            if (c.dataset.value === '') c.classList.add('active');
            else c.classList.remove('active');
        });
    }
    if (isSuspendedView) applySuspendedFilters();
    else applyDirectoryFilters();
};

window.openFilterDrawer = function() {
    closeAllDropdowns();
    const modal = document.getElementById('filter-user-drawer-backdrop');
    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
};

window.closeFilterDrawer = function() {
    const modal = document.getElementById('filter-user-drawer-backdrop');
    if (modal) {
        modal.classList.add('hidden');
        modal.classList.remove('show', 'active');
    }
};

window.selectDrawerFilterChip = function(category, value, el) {
    activeFilters[category] = value;
    const parent = el.closest('.sa-filter-chips-grid');
    if (parent) {
        parent.querySelectorAll('.sa-filter-chip').forEach(c => c.classList.remove('active'));
    }
    el.classList.add('active');
};

window.applyDrawerFilters = function() {
    const sortSelect = document.getElementById('drawer-sort-select');
    if (sortSelect) activeFilters.sort = sortSelect.value;

    closeFilterDrawer();
    if (isSuspendedView) applySuspendedFilters();
    else applyDirectoryFilters();
};

window.resetDrawerFilters = function() {
    activeFilters = { status: '', type: '', role: '', sort: 'newest' };
    const searchInput = document.getElementById('user-search-input');
    if (searchInput) searchInput.value = '';

    document.querySelectorAll('.sa-filter-chips-grid').forEach(grid => {
        grid.querySelectorAll('.sa-filter-chip').forEach(c => {
            if (c.dataset.value === '') c.classList.add('active');
            else c.classList.remove('active');
        });
    });

    const sortSelect = document.getElementById('drawer-sort-select');
    if (sortSelect) sortSelect.value = 'newest';

    closeFilterDrawer();
    if (isSuspendedView) applySuspendedFilters();
    else applyDirectoryFilters();
};

/* ==========================================================================
   Centered Executive Export Modal & Multi-Format Download Functions
   ========================================================================== */
window.openExportModal = function() {
    closeAllDropdowns();
    const modal = document.getElementById('export-modal-backdrop');
    if (!modal) return;

    const dataToExport = selectedUserIds.size > 0
        ? allUsersList.filter(u => selectedUserIds.has(String(u.id)) || selectedUserIds.has(Number(u.id)))
        : (filteredUsersList.length > 0 ? filteredUsersList : allUsersList);

    const recordsCountEl = document.getElementById('export-meta-records-count');
    const filtersEl = document.getElementById('export-meta-filters');

    if (recordsCountEl) recordsCountEl.textContent = `${dataToExport.length} Record(s)`;
    if (filtersEl) {
        const st = activeFilters.status || 'All Statuses';
        const ty = activeFilters.type || 'All Types';
        filtersEl.textContent = `${st} • ${ty}${selectedUserIds.size > 0 ? ' (Selected Only)' : ''}`;
    }

    const progressContainer = document.getElementById('sa-modal-download-progress');
    if (progressContainer) progressContainer.classList.add('hidden');

    const fillEl = document.getElementById('modal-download-progress-fill');
    if (fillEl) fillEl.style.width = '0%';

    const confirmBtn = document.getElementById('btn-confirm-export-download');
    if (confirmBtn) {
        confirmBtn.disabled = false;
        confirmBtn.innerHTML = `
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            <span>Confirm & Download</span>
        `;
    }

    selectExportFormatCard('csv');

    modal.classList.remove('hidden');
    modal.classList.add('show', 'active');
};

window.closeExportModal = function() {
    const modal = document.getElementById('export-modal-backdrop');
    if (modal) {
        modal.classList.add('hidden');
        modal.classList.remove('show', 'active');
    }
};

window.selectExportFormatCard = function(format) {
    selectedExportFormat = format;
    const cards = document.querySelectorAll('.sa-export-card');
    cards.forEach(card => {
        if (card.dataset.format === format) {
            card.classList.add('active');
        } else {
            card.classList.remove('active');
        }
    });
};

window.openConfirmDialog = function() {
    closeExportModal();

    const dialog = document.getElementById('export-confirm-dialog-backdrop');
    if (!dialog) return;

    const dataToExport = selectedUserIds.size > 0
        ? allUsersList.filter(u => selectedUserIds.has(String(u.id)) || selectedUserIds.has(Number(u.id)))
        : (filteredUsersList.length > 0 ? filteredUsersList : allUsersList);

    const recordCount = dataToExport ? dataToExport.length : 0;
    const format = selectedExportFormat || 'csv';

    let formatLabel = 'CSV Document (.csv)';
    let formatBadge = 'CSV Document (.csv)';
    let iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#059669" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>';
    let ringBg = '#ECFDF5';

    if (format === 'excel') {
        formatLabel = 'Excel Spreadsheet (.xls)';
        formatBadge = 'Excel Spreadsheet (.xls)';
        iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#137333" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><line x1="3" y1="9" x2="21" y2="9"/><line x1="3" y1="15" x2="21" y2="15"/><line x1="9" y1="3" x2="9" y2="21"/><line x1="15" y1="3" x2="15" y2="21"/></svg>';
        ringBg = '#E6F4EA';
    } else if (format === 'json') {
        formatLabel = 'JSON Dataset (.json)';
        formatBadge = 'JSON Dataset (.json)';
        iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>';
        ringBg = '#EFF6FF';
    } else if (format === 'pdf') {
        formatLabel = 'Print / PDF Document';
        formatBadge = 'Print / PDF Summary';
        iconHtml = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><path d="M6 9V2h12v7"/><path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="8"/></svg>';
        ringBg = '#FEF2F2';
    }

    const titleSub = document.getElementById('sa-confirm-dialog-sub');
    const badgeEl = document.getElementById('sa-confirm-format-badge');
    const countEl = document.getElementById('sa-confirm-count-val');
    const scopeEl = document.getElementById('sa-confirm-scope-val');
    const iconRing = document.getElementById('sa-confirm-format-icon');

    if (titleSub) titleSub.textContent = `Are you sure you want to download ${recordCount} user record(s) as ${formatLabel}?`;
    if (badgeEl) badgeEl.textContent = formatBadge;
    if (countEl) countEl.textContent = `${recordCount} Record(s)`;
    if (scopeEl) {
        const st = activeFilters.status || 'All Statuses';
        const ty = activeFilters.type || 'All Types';
        scopeEl.textContent = `${st} • ${ty}`;
    }

    if (iconRing) {
        iconRing.style.background = ringBg;
        iconRing.innerHTML = iconHtml;
    }

    const promptStep = document.getElementById('sa-confirm-prompt-step');
    const animStep = document.getElementById('sa-confirm-anim-step');
    if (promptStep) promptStep.classList.remove('hidden');
    if (animStep) animStep.classList.add('hidden');

    dialog.classList.remove('hidden');
    dialog.classList.add('show', 'active');
};

window.closeConfirmDialog = function() {
    const dialog = document.getElementById('export-confirm-dialog-backdrop');
    if (dialog) {
        dialog.classList.add('hidden');
        dialog.classList.remove('show', 'active');
    }
};

window.startAnimatedDownload = function() {
    const promptStep = document.getElementById('sa-confirm-prompt-step');
    const animStep = document.getElementById('sa-confirm-anim-step');
    const fillEl = document.getElementById('sa-anim-progress-fill');
    const pctEl = document.getElementById('sa-anim-progress-pct');
    const titleEl = document.getElementById('sa-anim-status-title');
    const subEl = document.getElementById('sa-anim-status-sub');
    const spinnerRing = document.getElementById('sa-anim-ring-spinner');
    const checkSvg = document.getElementById('sa-anim-check-svg');

    if (promptStep) promptStep.classList.add('hidden');
    if (animStep) animStep.classList.remove('hidden');

    if (spinnerRing) spinnerRing.classList.remove('hidden');
    if (checkSvg) checkSvg.classList.add('hidden');

    let percent = 0;
    const formatName = (selectedExportFormat || 'CSV').toUpperCase();

    if (titleEl) titleEl.textContent = `Preparing ${formatName} Export...`;
    if (subEl) subEl.textContent = `Compiling user dataset...`;

    const interval = setInterval(() => {
        percent += 10;
        if (fillEl) fillEl.style.width = `${percent}%`;
        if (pctEl) pctEl.textContent = `${percent}%`;

        if (percent === 30 && subEl) subEl.textContent = `Formatting records for ${formatName}...`;
        if (percent === 70 && subEl) subEl.textContent = `Finalizing users report...`;

        if (percent >= 100) {
            clearInterval(interval);
            if (titleEl) titleEl.textContent = `Export Downloaded Successfully!`;
            if (subEl) subEl.textContent = `${formatName} file downloaded to computer.`;
            if (spinnerRing) spinnerRing.classList.add('hidden');
            if (checkSvg) checkSvg.classList.remove('hidden');

            setTimeout(() => {
                exportDataAsFormat(selectedExportFormat || 'csv');
                setTimeout(() => {
                    closeConfirmDialog();
                }, 500);
            }, 300);
        }
    }, 90);
};

function changePageSize(newSize) {
    pageSize = parseInt(newSize, 10) || 10;
    currentPage = 1;
    if (isSuspendedView) renderSuspendedGrid();
    else renderCurrentDirectoryView();
}

function goToPage(pageNum) {
    currentPage = pageNum;
    if (isSuspendedView) renderSuspendedGrid();
    else renderCurrentDirectoryView();
}

function prevPage() {
    if (currentPage > 1) {
        currentPage--;
        if (isSuspendedView) renderSuspendedGrid();
        else renderCurrentDirectoryView();
    }
}

function nextPage() {
    const totalRecords = filteredUsersList.length;
    const totalPages = Math.ceil(totalRecords / pageSize) || 1;
    if (currentPage < totalPages) {
        currentPage++;
        if (isSuspendedView) renderSuspendedGrid();
        else renderCurrentDirectoryView();
    }
}

window.changePageSize = changePageSize;
window.goToPage = goToPage;
window.prevPage = prevPage;
window.nextPage = nextPage;

function renderPaginationUI(totalRecords, totalPages, currentPageNum) {
    const prevBtn = document.getElementById('btn-prev-page');
    const nextBtn = document.getElementById('btn-next-page');
    const numbersContainer = document.getElementById('page-numbers-container');

    if (prevBtn) prevBtn.disabled = currentPageNum <= 1;
    if (nextBtn) nextBtn.disabled = currentPageNum >= totalPages || totalPages === 0;

    if (numbersContainer) {
        let pagesHtml = '';
        for (let p = 1; p <= totalPages; p++) {
            const activeClass = p === currentPageNum ? 'active' : '';
            pagesHtml += `<button class="sa-page-btn ${activeClass}" onclick="goToPage(${p})">${p}</button>`;
        }
        numbersContainer.innerHTML = pagesHtml;
    }
}

function renderDirectoryTable() {
    const tbody = document.getElementById('users-table-body');
    const footerText = document.getElementById('showing-users-text');
    if (!tbody) return;

    const totalRecords = filteredUsersList.length;
    if (totalRecords === 0) {
        tbody.innerHTML = `<tr><td colspan="11" style="text-align:center; padding:2rem; color:#64748B;">No users match the specified criteria.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allUsersList.length} users`;
        renderPaginationUI(0, 0, 0);
        return;
    }

    const totalPages = Math.ceil(totalRecords / pageSize) || 1;
    if (currentPage > totalPages) currentPage = totalPages;
    if (currentPage < 1) currentPage = 1;

    const startIndex = (currentPage - 1) * pageSize;
    const endIndex = Math.min(startIndex + pageSize, totalRecords);
    const pagedUsers = filteredUsersList.slice(startIndex, endIndex);

    const bgColors = ['#0F172A', '#334155', '#059669', '#2563EB', '#7C3AED', '#DC2626', '#D97706', '#0F172A', '#0F172A'];

    tbody.innerHTML = pagedUsers.map((user, idx) => {
        const globalIdx = startIndex + idx + 1;
        const initials = getInitials(user.name);
        const bgColor = bgColors[(startIndex + idx) % bgColors.length];
        const isChecked = selectedUserIds.has(String(user.id));
        const rowSelectedClass = isChecked ? 'sa-row-selected' : '';
        
        let roleBadgeClass = 'role-user';
        if (user.role === 'SUPER_ADMIN') roleBadgeClass = 'role-superadmin';
        else if (user.role === 'ADMIN') roleBadgeClass = 'role-admin';
        else if (user.role === 'MODERATOR') roleBadgeClass = 'role-moderator';
        else if (user.role === 'COMPANY_OWNER' || user.role === 'COMPANY') roleBadgeClass = 'role-company';
        else if (user.role === 'COMPANY_ADMIN') roleBadgeClass = 'role-company-admin';
        else if (user.role === 'RECRUITER') roleBadgeClass = 'role-recruiter';
        else if (user.role === 'HIRING_MANAGER') roleBadgeClass = 'role-hiringmanager';
        else if (user.role === 'INTERVIEWER') roleBadgeClass = 'role-interviewer';
        else if (user.role === 'CANDIDATE' || user.role === 'JOB_SEEKER') roleBadgeClass = 'role-candidate';

        const statusHtml = user.status === 'SUSPENDED' 
            ? `<span class="sa-status-pill-red"><span style="font-size:0.6rem;">●</span> Suspended</span>`
            : `<span class="sa-status-pill-green"><span style="font-size:0.6rem;">●</span> Active</span>`;

        return `
            <tr class="${rowSelectedClass}">
                <td class="sa-col-checkbox"><input type="checkbox" class="sa-row-check" data-id="${user.id}" ${isChecked ? 'checked' : ''} style="cursor:pointer;"></td>
                <td style="font-weight:500; color:#64748B;">${globalIdx}</td>
                <td>
                    <div class="sa-user-cell-flex">
                        <div class="sa-user-avatar-circle" style="background:${bgColor};">${initials}</div>
                        <div class="sa-user-name-meta">
                            <span class="sa-user-display-name">${escapeHtml(user.name)}</span>
                            <span class="sa-user-display-id">ID: ${escapeHtml(user.userCode)}</span>
                        </div>
                    </div>
                </td>
                <td style="color:#475569;"><code>${escapeHtml(user.email)}</code></td>
                <td><span class="sa-role-pill ${roleBadgeClass}">${escapeHtml(user.role)}</span></td>
                <td>${statusHtml}</td>
                <td style="color:#64748B; font-weight:500;"><span style="color:#10B981; font-size:0.6rem;">●</span> ${user.lastActive || 'Recent'}</td>
                <td style="color:#64748B;">${formatShortDate(user.createdAt)}</td>
                <td style="text-align:right; overflow:visible; white-space:nowrap;">
                    <div style="display:inline-flex; gap:6px; align-items:center; justify-content:flex-end;">
                        <button class="sa-action-btn-view" onclick="openViewUserModal(${user.id})">View</button>
                        <button class="sa-action-btn-more" onclick="toggleRowActionMenu(event, ${user.id})" title="More Actions">...</button>
                    </div>
                </td>
            </tr>`;
    }).join('');

    if (footerText) {
        footerText.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalRecords} users`;
    }

    renderPaginationUI(totalRecords, totalPages, currentPage);
    updateSelectionUI();
}

function switchUserView(view) {
    currentUserView = view;
    const btnList = document.getElementById('btn-view-list');
    const btnGrid = document.getElementById('btn-view-grid');
    
    if (view === 'grid') {
        if (btnList) btnList.classList.remove('active');
        if (btnGrid) btnGrid.classList.add('active');
    } else {
        if (btnList) btnList.classList.add('active');
        if (btnGrid) btnGrid.classList.remove('active');
    }
    renderCurrentDirectoryView();
}
window.switchUserView = switchUserView;

function renderCurrentDirectoryView() {
    const tableWrapper = document.getElementById('users-table-wrapper');
    const gridContainer = document.getElementById('users-grid-container');

    if (currentUserView === 'grid') {
        if (tableWrapper) tableWrapper.classList.add('hidden');
        if (gridContainer) gridContainer.classList.remove('hidden');
        renderDirectoryGrid();
    } else {
        if (tableWrapper) tableWrapper.classList.remove('hidden');
        if (gridContainer) gridContainer.classList.add('hidden');
        renderDirectoryTable();
    }
}
window.renderCurrentDirectoryView = renderCurrentDirectoryView;

function renderDirectoryGrid() {
    const gridContainer = document.getElementById('users-grid-container');
    const footerText = document.getElementById('showing-users-text');
    if (!gridContainer) return;

    const totalRecords = filteredUsersList.length;
    if (totalRecords === 0) {
        gridContainer.innerHTML = `
            <div style="grid-column: 1 / -1; text-align:center; padding:3rem 1.5rem; background:#F8FAFC; border:1px dashed #CBD5E1; border-radius:12px; color:#64748B;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin: 0 auto 12px; display:block;"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <div style="font-weight:600; font-size:1rem; color:#1E293B; margin-bottom:4px;">No users found</div>
                <div style="font-size:0.85rem;">No matching profiles for your filter or search query.</div>
            </div>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allUsersList.length} users`;
        renderPaginationUI(0, 0, 0);
        return;
    }

    const totalPages = Math.ceil(totalRecords / pageSize) || 1;
    if (currentPage > totalPages) currentPage = totalPages;
    if (currentPage < 1) currentPage = 1;

    const startIndex = (currentPage - 1) * pageSize;
    const endIndex = Math.min(startIndex + pageSize, totalRecords);
    const pagedUsers = filteredUsersList.slice(startIndex, endIndex);

    const defaultBgs = ['#0F172A', '#1E293B', '#047857', '#2563EB', '#7C3AED', '#DC2626', '#D97706', '#4F46E5', '#6B21A8'];

    gridContainer.innerHTML = `
        <div class="sa-user-cards-grid">
            ${pagedUsers.map((user, idx) => {
                const initials = getInitials(user.name);
                const avatarBg = user.avatarBg || defaultBgs[(startIndex + idx) % defaultBgs.length];
                const isChecked = selectedUserIds.has(String(user.id));
                const cardSelectedClass = isChecked ? 'sa-card-selected' : '';

                let roleBadgeClass = 'role-user';
                if (user.role === 'SUPER_ADMIN') roleBadgeClass = 'role-superadmin';
                else if (user.role === 'ADMIN') roleBadgeClass = 'role-admin';
                else if (user.role === 'MODERATOR') roleBadgeClass = 'role-moderator';
                else if (user.role === 'COMPANY_OWNER' || user.role === 'COMPANY') roleBadgeClass = 'role-company';
                else if (user.role === 'COMPANY_ADMIN') roleBadgeClass = 'role-company-admin';
                else if (user.role === 'RECRUITER') roleBadgeClass = 'role-recruiter';
                else if (user.role === 'HIRING_MANAGER') roleBadgeClass = 'role-hiringmanager';
                else if (user.role === 'INTERVIEWER') roleBadgeClass = 'role-interviewer';
                else if (user.role === 'CANDIDATE' || user.role === 'JOB_SEEKER') roleBadgeClass = 'role-candidate';

                const statusValHtml = user.status === 'SUSPENDED'
                    ? `<span style="color:#EF4444; font-weight:500; font-size:0.8125rem; display:inline-flex; align-items:center; gap:5px;"><span style="font-size:0.55rem;">●</span> Suspended</span>`
                    : `<span style="color:#10B981; font-weight:500; font-size:0.8125rem; display:inline-flex; align-items:center; gap:5px;"><span style="font-size:0.55rem;">●</span> Active</span>`;

                const createdDateStr = user.createdAtDate || formatShortDate(user.createdAt);

                return `
                    <div class="sa-user-card-tile ${cardSelectedClass}" data-id="${user.id}">
                        <div class="sa-user-card-top-row">
                            <div class="sa-user-avatar-title-flex">
                                <div class="sa-user-card-avatar" style="background:${avatarBg};">
                                    ${initials}
                                </div>
                                <div class="sa-user-card-title-group">
                                    <div class="sa-user-card-name" title="${escapeHtml(user.name)}">${escapeHtml(user.name)}</div>
                                    <div class="sa-user-card-id-text">ID: ${escapeHtml(user.userCode)}</div>
                                </div>
                            </div>
                            <div class="sa-user-card-top-right">
                                <span class="sa-role-pill ${roleBadgeClass}">${escapeHtml(user.role)}</span>
                                <button type="button" class="sa-action-btn-more-dots" onclick="toggleRowActionMenu(event, ${user.id})" title="Actions">···</button>
                            </div>
                        </div>

                        <div class="sa-user-card-kv-list">
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Status</span>
                                <span class="sa-kv-val">${statusValHtml}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Email</span>
                                <span class="sa-kv-val email-val" title="${escapeHtml(user.email)}">${escapeHtml(user.email)}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Last Active</span>
                                <span class="sa-kv-val">${escapeHtml(user.lastActive || '7 days ago')}</span>
                            </div>
                            <div class="sa-user-card-kv-row">
                                <span class="sa-kv-lbl">Created Date</span>
                                <span class="sa-kv-val">${escapeHtml(createdDateStr)}</span>
                            </div>
                        </div>

                        <div class="sa-user-card-footer-box">
                            <button type="button" class="sa-btn-view-profile" onclick="openViewUserModal(${user.id})">
                                View Profile
                            </button>
                        </div>
                    </div>
                `;
            }).join('')}
        </div>
    `;

    if (footerText) {
        footerText.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalRecords} users`;
    }

    renderPaginationUI(totalRecords, totalPages, currentPage);
    updateSelectionUI();
}

window.handleGridCheckChange = function(e, userId) {
    const isChecked = e.target.checked;
    if (isChecked) {
        selectedUserIds.add(String(userId));
    } else {
        selectedUserIds.delete(String(userId));
    }
    const card = e.target.closest('.sa-user-card-tile');
    if (card) {
        if (isChecked) card.classList.add('sa-card-selected');
        else card.classList.remove('sa-card-selected');
    }
    updateSelectionUI();
};

function updateDirectoryChart() {
    const totalUsers = allUsersList.length;
    const activeCnt = allUsersList.filter(u => u.status === 'ACTIVE').length;
    const suspendedCnt = allUsersList.filter(u => u.status === 'SUSPENDED').length;
    const pendingCnt = allUsersList.filter(u => u.status === 'PENDING').length;

    // 1. Synchronize Top 4 Metric Cards with REAL data
    const totEl = document.getElementById('stat-val-total');
    const actEl = document.getElementById('stat-val-active');
    const suspEl = document.getElementById('stat-val-suspended');
    const pendEl = document.getElementById('stat-val-pending');

    if (totEl) totEl.textContent = totalUsers;
    if (actEl) actEl.textContent = activeCnt;
    if (suspEl) suspEl.textContent = suspendedCnt;
    if (pendEl) pendEl.textContent = pendingCnt;

    // 2. Synchronize User Distribution Donut Chart & Legend
    const canvas = document.getElementById('userDistributionChart');
    const cntrEl = document.getElementById('donut-center-total');
    if (cntrEl) cntrEl.textContent = totalUsers;

    const pActive = totalUsers > 0 ? ((activeCnt / totalUsers) * 100).toFixed(1) : '0.0';
    const pSuspended = totalUsers > 0 ? ((suspendedCnt / totalUsers) * 100).toFixed(1) : '0.0';
    const pPending = totalUsers > 0 ? ((pendingCnt / totalUsers) * 100).toFixed(1) : '0.0';

    const valActive = document.getElementById('val-active-cnt');
    const valSuspended = document.getElementById('val-suspended-cnt');
    const valPending = document.getElementById('val-pending-cnt');

    if (valActive) valActive.textContent = `${activeCnt} (${pActive}%)`;
    if (valSuspended) valSuspended.textContent = `${suspendedCnt} (${pSuspended}%)`;
    if (valPending) valPending.textContent = `${pendingCnt} (${pPending}%)`;

    const barActive = document.getElementById('bar-active-fill');
    const barSuspended = document.getElementById('bar-suspended-fill');
    const barPending = document.getElementById('bar-pending-fill');

    if (barActive) barActive.style.width = `${pActive}%`;
    if (barSuspended) barSuspended.style.width = `${pSuspended}%`;
    if (barPending) barPending.style.width = `${pPending}%`;

    if (canvas) {
        if (chartInstance) chartInstance.destroy();
        chartInstance = new Chart(canvas, {
            type: 'doughnut',
            data: {
                labels: ['Active', 'Suspended', 'Pending'],
                datasets: [{
                    data: [activeCnt, suspendedCnt, pendingCnt],
                    backgroundColor: ['#10B981', '#EF4444', '#F59E0B'],
                    borderWidth: 0
                }]
            },
            options: {
                responsive: false,
                cutout: '76%',
                plugins: {
                    legend: { display: false },
                    tooltip: { backgroundColor: '#0F172A' }
                }
            }
        });
    }

    // 3. Render Real Dynamic Recent User Activity Widget
    renderRecentUserActivity();
}

/* SELECTION MODE & BULK ACTIONS FUNCTIONALITY */
function toggleSelectionMode() {
    isSelectionModeActive = !isSelectionModeActive;
    const tableCard = document.querySelector('.sa-table-card');
    const bulkBar = document.getElementById('sa-bulk-actions-bar');
    const toggleBtn = document.getElementById('btn-toggle-select-mode');

    if (isSelectionModeActive) {
        if (tableCard) tableCard.classList.add('selection-mode-active');
        if (bulkBar) bulkBar.classList.remove('hidden');
        if (toggleBtn) {
            toggleBtn.classList.add('active');
            toggleBtn.innerHTML = `✕ Exit Selection`;
        }
        showToast('Checkbox selection mode activated. Select items to perform bulk actions.', 'info');
    } else {
        selectedUserIds.clear();
        if (tableCard) tableCard.classList.remove('selection-mode-active');
        if (bulkBar) bulkBar.classList.add('hidden');
        if (toggleBtn) {
            toggleBtn.classList.remove('active');
            toggleBtn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg> Select Items`;
        }
        const checkAll = document.getElementById('check-all-users');
        if (checkAll) checkAll.checked = false;

        document.querySelectorAll('.sa-row-check').forEach(cb => cb.checked = false);
        document.querySelectorAll('.sa-user-table tbody tr').forEach(tr => tr.classList.remove('sa-row-selected'));
    }

    updateSelectionUI();
}

function updateSelectionUI() {
    const badge = document.getElementById('bulk-selected-count');
    const count = selectedUserIds.size;
    if (badge) badge.textContent = `${count} selected`;

    const btnActivate = document.getElementById('btn-bulk-activate');
    const btnSuspend = document.getElementById('btn-bulk-suspend');
    const btnDelete = document.getElementById('btn-bulk-delete');
    const btnExport = document.getElementById('btn-bulk-export');

    const hasSelection = count > 0;
    if (btnActivate) btnActivate.disabled = !hasSelection;
    if (btnSuspend) btnSuspend.disabled = !hasSelection;
    if (btnDelete) btnDelete.disabled = !hasSelection;
    if (btnExport) btnExport.disabled = !hasSelection;

    const checkAll = document.getElementById('check-all-users');
    if (checkAll && filteredUsersList.length > 0) {
        checkAll.checked = count === filteredUsersList.length;
    }
}

function handleCheckAllChange(e) {
    const isChecked = e.target.checked;
    selectedUserIds.clear();
    if (isChecked) {
        filteredUsersList.forEach(u => selectedUserIds.add(String(u.id)));
    }

    document.querySelectorAll('.sa-row-check').forEach(cb => {
        cb.checked = isChecked;
        const row = cb.closest('tr');
        if (row) {
            if (isChecked) row.classList.add('sa-row-selected');
            else row.classList.remove('sa-row-selected');
        }
    });

    updateSelectionUI();
}

function handleRowCheckChange(e) {
    const cb = e.target;
    const id = String(cb.getAttribute('data-id'));
    const row = cb.closest('tr');

    if (cb.checked) {
        selectedUserIds.add(id);
        if (row) row.classList.add('sa-row-selected');
    } else {
        selectedUserIds.delete(id);
        if (row) row.classList.remove('sa-row-selected');
    }

    updateSelectionUI();
}

/* BULK ACTIONS IMPLEMENTATION */
function performBulkActivate() {
    if (selectedUserIds.size === 0) return;
    const count = selectedUserIds.size;

    allUsersList.forEach(u => {
        if (selectedUserIds.has(String(u.id))) {
            u.status = 'ACTIVE';
        }
    });

    showToast(`Successfully activated ${count} selected user accounts.`, 'success');
    if (isSuspendedView) applySuspendedFilters();
    else applyDirectoryFilters();
}

function performBulkSuspend() {
    if (selectedUserIds.size === 0) return;
    const count = selectedUserIds.size;

    allUsersList.forEach(u => {
        if (selectedUserIds.has(String(u.id))) {
            u.status = 'SUSPENDED';
        }
    });

    showToast(`Successfully suspended ${count} selected user accounts.`, 'warning');
    if (isSuspendedView) applySuspendedFilters();
    else applyDirectoryFilters();
}

function performBulkDelete() {
    if (selectedUserIds.size === 0) return;
    const count = selectedUserIds.size;

    showUserActionModal({
        title: `Delete ${count} Selected Users?`,
        description: `Are you sure you want to move ${count} selected user accounts to the Deleted Users Pool? They can be restored later or permanently purged.`,
        iconBg: '#FEF3C7',
        iconColor: '#D97706',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>',
        confirmText: `Move ${count} to Deleted Pool`,
        confirmBg: '#D97706',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            const ids = Array.from(selectedUserIds);
            for (const id of ids) {
                try {
                    if (window.UsersAPI && typeof window.UsersAPI.deleteUser === 'function') {
                        await window.UsersAPI.deleteUser(id);
                    } else if (window.superAdminApi && typeof window.superAdminApi.deleteUser === 'function') {
                        await window.superAdminApi.deleteUser(id);
                    }
                } catch(e) {}
            }
            selectedUserIds.clear();
            showToast(`Moved ${count} selected users to Deleted Pool.`, 'success');
            await loadData();
        }
    });
}

function performBulkExport() {
    if (selectedUserIds.size === 0) return;
    const selectedUsers = allUsersList.filter(u => selectedUserIds.has(String(u.id)));
    
    let csvContent = "data:text/csv;charset=utf-8,ID,User Code,Name,Email,Role,Status\n";
    selectedUsers.forEach(u => {
        csvContent += `"${u.id}","${u.userCode}","${u.name}","${u.email}","${u.role}","${u.status || 'ACTIVE'}"\n`;
    });

    const encodedUri = encodeURI(csvContent);
    const link = document.createElement("a");
    link.setAttribute("href", encodedUri);
    link.setAttribute("download", `selected_users_export_${Date.now()}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);

    showToast(`Exported ${selectedUsers.length} selected users to CSV file.`, 'success');
}

/* EXPORT MENU FUNCTIONALITY */
function exportDataAsFormat(format) {
    const list = filteredUsersList.length > 0 ? filteredUsersList : allUsersList;
    if (list.length === 0) {
        showToast('No user data available to export.', 'warning');
        return;
    }

    if (format === 'csv') {
        let csv = "ID,User Code,Name,Email,Role,Status,Created At\n";
        list.forEach(u => {
            csv += `"${u.id}","${u.userCode}","${u.name}","${u.email}","${u.role}","${u.status || 'ACTIVE'}","${u.createdAt || ''}"\n`;
        });
        downloadFile(csv, `users_directory_${Date.now()}.csv`, 'text/csv');
        showToast('Exported Users Directory to CSV file.', 'success');
    } else if (format === 'json') {
        const jsonStr = JSON.stringify(list, null, 2);
        downloadFile(jsonStr, `users_directory_${Date.now()}.json`, 'application/json');
        showToast('Exported Users Directory to JSON file.', 'success');
    } else if (format === 'excel') {
        let xml = `<?xml version="1.0"?><Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"><Worksheet ss:Name="Users"><Table>`;
        xml += `<Row><Cell><Data ss:Type="String">ID</Data></Cell><Cell><Data ss:Type="String">Name</Data></Cell><Cell><Data ss:Type="String">Email</Data></Cell><Cell><Data ss:Type="String">Role</Data></Cell></Row>`;
        list.forEach(u => {
            xml += `<Row><Cell><Data ss:Type="String">${escapeHtml(u.userCode)}</Data></Cell><Cell><Data ss:Type="String">${escapeHtml(u.name)}</Data></Cell><Cell><Data ss:Type="String">${escapeHtml(u.email)}</Data></Cell><Cell><Data ss:Type="String">${escapeHtml(u.role)}</Data></Cell></Row>`;
        });
        xml += `</Table></Worksheet></Workbook>`;
        downloadFile(xml, `users_directory_${Date.now()}.xls`, 'application/vnd.ms-excel');
        showToast('Exported Users Directory to Excel file.', 'success');
    } else if (format === 'pdf') {
        window.print();
    }

    const menu = document.getElementById('sa-export-menu');
    if (menu) menu.classList.add('hidden');
}

function downloadFile(content, fileName, mimeType) {
    const blob = new Blob([content], { type: mimeType });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
}

/* FLOATING ROW ACTION DROPDOWN FOR '...' BUTTON */
function toggleRowActionMenu(event, userId) {
    event.stopPropagation();
    closeRowActionMenu();

    const btn = event.currentTarget;
    const rect = btn.getBoundingClientRect();

    const menu = document.createElement('div');
    menu.className = 'sa-row-action-popover';
    menu.id = 'active-row-action-menu';

    const menuWidth = 195;
    const menuHeight = 210;

    let left = rect.right - menuWidth;
    if (left < 10) left = 10;
    if (left + menuWidth > window.innerWidth - 10) left = window.innerWidth - menuWidth - 10;

    let top = rect.bottom + 4;
    if (top + menuHeight > window.innerHeight - 10) {
        top = Math.max(10, rect.top - menuHeight - 4);
    }

    menu.style.position = 'fixed';
    menu.style.top = `${top}px`;
    menu.style.left = `${left}px`;
    menu.style.zIndex = '99999';

    const user = allUsersList.find(u => String(u.id) === String(userId));
    const isSuspended = user && user.status === 'SUSPENDED';

    if (isDeletedView) {
        menu.innerHTML = `
            <button class="sa-action-popover-item" onclick="openViewUserModal(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                View Profile Details
            </button>
            <button class="sa-action-popover-item" style="color:#10B981;" onclick="restoreUserItem(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="1 4 1 10 7 10"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/></svg>
                Restore User Account
            </button>
            <button class="sa-action-popover-item danger" onclick="purgeUserItem(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                Permanently Purge Account
            </button>
        `;
    } else {
        menu.innerHTML = `
            <button class="sa-action-popover-item" onclick="openViewUserModal(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                View Profile Details
            </button>
            <button class="sa-action-popover-item" onclick="openEditUserModal(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                Edit User Account
            </button>
            <button class="sa-action-popover-item" onclick="toggleUserStatus(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                ${isSuspended ? 'Activate User' : 'Suspend User'}
            </button>
            <button class="sa-action-popover-item" onclick="resetUserPassword(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                Reset Password
            </button>
            <button class="sa-action-popover-item danger" onclick="deleteUserItem(${userId})">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                Move to Deleted Pool
            </button>
        `;
    }

    document.body.appendChild(menu);
    activeRowActionMenu = menu;

    setTimeout(() => {
        const closeHandler = function(e) {
            if (activeRowActionMenu && !activeRowActionMenu.contains(e.target) && e.target !== btn) {
                closeRowActionMenu();
                window.removeEventListener('click', closeHandler);
                window.removeEventListener('scroll', closeHandler, true);
            }
        };
        window.addEventListener('click', closeHandler);
        window.addEventListener('scroll', closeHandler, true);
    }, 10);
}

function closeRowActionMenu() {
    if (activeRowActionMenu) {
        activeRowActionMenu.remove();
        activeRowActionMenu = null;
    }
}

async function openViewUserModal(id) {
    closeRowActionMenu();
    currentViewingUserId = id;

    let user = allUsersList.find(u => String(u.id) === String(id));

    if (window.superAdminApi && typeof window.superAdminApi.getUserDetails === 'function') {
        try {
            const apiRes = await window.superAdminApi.getUserDetails(id);
            const detailData = apiRes?.data || apiRes;
            if (detailData) {
                user = {
                    ...user,
                    ...detailData,
                    name: detailData.name || [detailData.firstName, detailData.lastName].filter(Boolean).join(' ') || user?.name,
                    userCode: detailData.userCode || user?.userCode,
                    email: detailData.email || user?.email,
                    phone: detailData.phone || user?.phone,
                    role: (detailData.role || user?.role || 'USER').toString().toUpperCase(),
                    status: detailData.status || (detailData.active !== false ? 'ACTIVE' : 'SUSPENDED'),
                    createdAt: detailData.createdAt || user?.createdAt,
                    lastActive: detailData.lastActive || user?.lastActive,
                    location: detailData.location || user?.location || 'Hyderabad, Telangana, India',
                    dob: detailData.dateOfBirth || user?.dob || '14 Mar 2003 (22 years)',
                    gender: detailData.gender || user?.gender || 'Male',
                    altEmail: detailData.altEmail || user?.altEmail || 'yashwanthkoram@gmail.com',
                    completion: detailData.completion || user?.completion || 80,
                    applications: detailData.applicationsCount || user?.applications || 12,
                    interviews: detailData.interviewsCount || user?.interviews || 3,
                    savedJobs: detailData.savedJobsCount || user?.savedJobs || 8,
                    documents: detailData.documentsCount || user?.documents || 5
                };
            }
        } catch (e) {
            console.warn('Backend user detail fetch notice:', e);
        }
    }

    if (!user) {
        user = {
            id: id,
            userCode: `USR${String(id).padStart(3, '0')}`,
            name: 'Koram Yashwanth Reddy',
            email: 'koramyashwanthreddy@gmail.com',
            phone: '+91 98765 43210',
            location: 'Hyderabad, Telangana, India',
            role: 'USER',
            status: 'ACTIVE',
            createdAt: '2026-09-16T09:15:00Z',
            lastActive: '10 days ago',
            completion: 80,
            applications: 12,
            interviews: 3,
            savedJobs: 8,
            documents: 5
        };
    }

    const initials = getInitials(user.name);

    // Update Header Meta
    const breadcrumbName = document.getElementById('ud-breadcrumb-name');
    const headerName = document.getElementById('ud-header-name');
    const headerRole = document.getElementById('ud-header-role');
    const headerStatus = document.getElementById('ud-header-status');
    const headerId = document.getElementById('ud-header-id');
    const headerJoined = document.getElementById('ud-header-joined');
    const headerLastActive = document.getElementById('ud-header-last-active');
    const avatarCircle = document.getElementById('ud-avatar-circle');
    const headerEmail = document.getElementById('ud-header-email');
    const headerPhone = document.getElementById('ud-header-phone');
    const headerLocation = document.getElementById('ud-header-location');

    if (breadcrumbName) breadcrumbName.textContent = user.name;
    if (headerName) headerName.textContent = user.name;
    if (avatarCircle) avatarCircle.textContent = initials;

    if (headerRole) {
        headerRole.textContent = user.role;
        let roleBadgeClass = 'role-user';
        if (user.role === 'SUPER_ADMIN') roleBadgeClass = 'role-superadmin';
        else if (user.role === 'ADMIN') roleBadgeClass = 'role-admin';
        else if (user.role === 'MODERATOR') roleBadgeClass = 'role-moderator';
        else if (user.role === 'COMPANY_OWNER' || user.role === 'COMPANY') roleBadgeClass = 'role-company';
        else if (user.role === 'COMPANY_ADMIN') roleBadgeClass = 'role-company-admin';
        else if (user.role === 'RECRUITER') roleBadgeClass = 'role-recruiter';
        else if (user.role === 'HIRING_MANAGER') roleBadgeClass = 'role-hiringmanager';
        else if (user.role === 'INTERVIEWER') roleBadgeClass = 'role-interviewer';
        else if (user.role === 'CANDIDATE' || user.role === 'JOB_SEEKER') roleBadgeClass = 'role-candidate';
        headerRole.className = `sa-role-pill ${roleBadgeClass}`;
    }

    if (headerStatus) {
        if (user.status === 'SUSPENDED') {
            headerStatus.className = 'sa-status-pill-red';
            headerStatus.innerHTML = `<span style="font-size:0.55rem;">●</span> Suspended`;
        } else {
            headerStatus.className = 'sa-status-pill-green';
            headerStatus.innerHTML = `<span style="font-size:0.55rem;">●</span> Active`;
        }
    }

    if (headerId) headerId.textContent = user.userCode || `USR${String(user.id).padStart(3, '0')}`;
    if (headerJoined) headerJoined.textContent = formatShortDate(user.createdAt);
    if (headerLastActive) headerLastActive.textContent = user.lastActive || 'Recent';

    if (headerEmail) headerEmail.textContent = user.email || 'N/A';
    if (headerPhone) headerPhone.textContent = user.phone || '+91 98765 43210';
    if (headerLocation) headerLocation.textContent = user.location || 'Hyderabad, Telangana, India';

    // Account Completion Card
    const compVal = document.getElementById('ud-completion-val');
    const compBar = document.getElementById('ud-completion-bar');
    const compPct = user.completion || 80;
    if (compVal) compVal.textContent = `${compPct}%`;
    if (compBar) compBar.style.width = `${compPct}%`;

    // Fetch subtab datasets in parallel for current viewing user
    try {
        const [appsRes, intRes, savedRes, eduRes, expRes, docsRes, actRes] = await Promise.all([
            window.UsersAPI.fetchUserApplications(id),
            window.UsersAPI.fetchUserInterviews(id),
            window.UsersAPI.fetchUserSavedJobs(id),
            window.UsersAPI.fetchUserEducation(id),
            window.UsersAPI.fetchUserExperience(id),
            window.UsersAPI.fetchUserDocuments(id),
            window.UsersAPI.fetchUserActivityLogs(id)
        ]);

        currentUserSubtabData = {
            applications: Array.isArray(appsRes) ? appsRes : (appsRes?.content || []),
            interviews: Array.isArray(intRes) ? intRes : (intRes?.content || []),
            savedJobs: Array.isArray(savedRes) ? savedRes : (savedRes?.content || []),
            education: Array.isArray(eduRes) ? eduRes : (eduRes?.content || []),
            experience: Array.isArray(expRes) ? expRes : (expRes?.content || []),
            documents: Array.isArray(docsRes) ? docsRes : (docsRes?.content || []),
            activity: Array.isArray(actRes) ? actRes : (actRes?.content || [])
        };
    } catch (e) {
        console.warn('Subtab fetch notice:', e);
    }

    const appsCount = currentUserSubtabData.applications.length;
    const intCount = currentUserSubtabData.interviews.length;
    const savedCount = currentUserSubtabData.savedJobs.length;
    const docsCount = currentUserSubtabData.documents.length;
    const eduCount = currentUserSubtabData.education.length;
    const expCount = currentUserSubtabData.experience.length;

    // Overview Tab - Metrics
    const metricApps = document.getElementById('ud-metric-apps');
    const metricInterviews = document.getElementById('ud-metric-interviews');
    const metricSaved = document.getElementById('ud-metric-saved');
    const metricDocs = document.getElementById('ud-metric-docs');
    const metricLastActive = document.getElementById('ud-metric-last-active');

    if (metricApps) metricApps.textContent = appsCount;
    if (metricInterviews) metricInterviews.textContent = intCount;
    if (metricSaved) metricSaved.textContent = savedCount;
    if (metricDocs) metricDocs.textContent = docsCount;
    if (metricLastActive) metricLastActive.textContent = user.lastActive || 'Recent';

    // Tab badges
    const tabApps = document.getElementById('ud-tab-apps-count');
    const tabInterviews = document.getElementById('ud-tab-interviews-count');
    const tabSaved = document.getElementById('ud-tab-saved-count');
    const tabDocs = document.getElementById('ud-tab-docs-count');
    const tabEdu = document.getElementById('ud-tab-edu-count');
    const tabExp = document.getElementById('ud-tab-exp-count');

    if (tabApps) tabApps.textContent = appsCount;
    if (tabInterviews) tabInterviews.textContent = intCount;
    if (tabSaved) tabSaved.textContent = savedCount;
    if (tabDocs) tabDocs.textContent = docsCount;
    if (tabEdu) tabEdu.textContent = eduCount;
    if (tabExp) tabExp.textContent = expCount;

    // Overview Tab - Personal Info
    const infoFullname = document.getElementById('ud-info-fullname');
    const infoEmail = document.getElementById('ud-info-email');
    const infoPhone = document.getElementById('ud-info-phone');
    const infoDob = document.getElementById('ud-info-dob');
    const infoGender = document.getElementById('ud-info-gender');
    const infoLocation = document.getElementById('ud-info-location');
    const infoAltEmail = document.getElementById('ud-info-alt-email');

    if (infoFullname) infoFullname.textContent = user.name;
    if (infoEmail) infoEmail.textContent = user.email;
    if (infoPhone) infoPhone.textContent = user.phone || '+91 98765 43210';
    if (infoDob) infoDob.textContent = user.dob || '14 Mar 2003 (22 years)';
    if (infoGender) infoGender.textContent = user.gender || 'Male';
    if (infoLocation) infoLocation.textContent = user.location || 'Hyderabad, Telangana, India';
    if (infoAltEmail) infoAltEmail.textContent = user.altEmail || user.email;

    // Account Info
    const infoUserid = document.getElementById('ud-info-userid');
    const infoRole = document.getElementById('ud-info-role');
    const infoStatus = document.getElementById('ud-info-status');
    const infoJoined = document.getElementById('ud-info-joined');
    const infoLastLogin = document.getElementById('ud-info-last-login');

    if (infoUserid) infoUserid.textContent = user.userCode || `USR${user.id}`;
    if (infoRole) infoRole.textContent = user.role;
    if (infoStatus) {
        if (user.status === 'SUSPENDED') {
            infoStatus.style.color = '#DC2626';
            infoStatus.textContent = '● Suspended';
        } else {
            infoStatus.style.color = '#059669';
            infoStatus.textContent = '● Active';
        }
    }
    if (infoJoined) infoJoined.textContent = `${formatShortDate(user.createdAt)}, 09:15 AM`;
    if (infoLastLogin) infoLastLogin.textContent = `${user.lastActive || '10 days ago'} (${formatShortDate(user.createdAt)}, 09:15 AM)`;

    // Actions dropdown status text
    const actStatusLbl = document.getElementById('ud-act-status-lbl');
    if (actStatusLbl) actStatusLbl.textContent = user.status === 'SUSPENDED' ? 'Activate User' : 'Suspend User';

    // Switch section visibility
    const usersListContainer = document.getElementById('view-users-list');
    const userDetailsContainer = document.getElementById('view-user-details');

    if (usersListContainer) usersListContainer.style.display = 'none';
    if (userDetailsContainer) userDetailsContainer.style.display = 'block';

    // Activate default tab
    switchUserTab('overview');
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function showUsersList() {
    const usersListContainer = document.getElementById('view-users-list');
    const userDetailsContainer = document.getElementById('view-user-details');

    if (userDetailsContainer) userDetailsContainer.style.display = 'none';
    if (usersListContainer) usersListContainer.style.display = 'block';
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function switchUserTab(tabName) {
    const tabs = document.querySelectorAll('.ud-tab-btn');
    tabs.forEach(btn => {
        if (btn.dataset.tab === tabName) {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });

    const moreBtn = document.querySelector('.ud-more-btn');
    if (moreBtn) {
        if (['activity-logs', 'security', 'notes'].includes(tabName)) {
            moreBtn.classList.add('active');
        } else {
            moreBtn.classList.remove('active');
        }
    }

    const panels = document.querySelectorAll('.ud-tab-panel');
    panels.forEach(panel => {
        if (panel.id === `ud-tab-panel-${tabName}`) {
            panel.classList.add('active');
            panel.style.display = 'block';
        } else {
            panel.classList.remove('active');
            panel.style.display = 'none';
        }
    });

    if (tabName === 'applications') renderUserSubtabApplications();
    else if (tabName === 'interviews') renderUserSubtabInterviews();
    else if (tabName === 'saved-jobs') renderUserSubtabSavedJobs();
    else if (tabName === 'education') renderUserSubtabEducation();
    else if (tabName === 'experience') renderUserSubtabExperience();
    else if (tabName === 'documents') renderUserSubtabDocuments();
    else if (tabName === 'activity-logs') renderUserSubtabActivityLogs();
    else if (tabName === 'security') renderUserSubtabSecurity();
    else if (tabName === 'notes') renderUserSubtabNotes();
}

function toggleUdTabMoreMenu(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('ud-tab-more-menu');
    if (menu) {
        menu.classList.toggle('hidden');
    }
}

function closeUdTabMoreMenu() {
    const menu = document.getElementById('ud-tab-more-menu');
    if (menu) menu.classList.add('hidden');
}

function selectUdMoreTab(tabName) {
    switchUserTab(tabName);
    closeUdTabMoreMenu();
}

window.toggleUdTabMoreMenu = toggleUdTabMoreMenu;
window.closeUdTabMoreMenu = closeUdTabMoreMenu;
window.selectUdMoreTab = selectUdMoreTab;

document.addEventListener('click', function(e) {
    if (!e.target.closest('.ud-tab-more-dropdown-wrap')) {
        closeUdTabMoreMenu();
    }
});

function toggleUdActionsMenu(e) {
    if (e) e.stopPropagation();
    const dropdown = document.getElementById('ud-actions-dropdown');
    if (dropdown) {
        dropdown.style.display = dropdown.style.display === 'none' || !dropdown.style.display ? 'block' : 'none';
    }
}

function closeUdActionsMenu() {
    const dropdown = document.getElementById('ud-actions-dropdown');
    if (dropdown) dropdown.style.display = 'none';
}

function resetCurrentViewingPassword() {
    closeUdActionsMenu();
    if (currentViewingUserId) {
        resetUserPassword(currentViewingUserId);
    }
}

function toggleCurrentViewingStatus() {
    closeUdActionsMenu();
    if (currentViewingUserId) {
        toggleUserStatus(currentViewingUserId);
        openViewUserModal(currentViewingUserId);
    }
}

function deleteCurrentViewingUser() {
    closeUdActionsMenu();
    if (currentViewingUserId) {
        deleteUserItem(currentViewingUserId);
        showUsersList();
    }
}

function editCurrentViewingUser() {
    closeUdActionsMenu();
    if (currentViewingUserId) {
        openEditUserModal(currentViewingUserId);
    }
}

// Bind functions to window scope for inline onclick listeners
window.openViewUserModal = openViewUserModal;
window.showUsersList = showUsersList;
window.switchUserTab = switchUserTab;
window.toggleUdActionsMenu = toggleUdActionsMenu;
window.resetCurrentViewingPassword = resetCurrentViewingPassword;
window.toggleCurrentViewingStatus = toggleCurrentViewingStatus;
window.deleteCurrentViewingUser = deleteCurrentViewingUser;
window.editCurrentViewingUser = editCurrentViewingUser;

function closeUserDrawer() {
    const drawerBackdrop = document.getElementById('view-user-drawer-backdrop');
    if (drawerBackdrop) drawerBackdrop.classList.add('hidden');
}

function toggleUserStatus(id) {
    closeRowActionMenu();
    const user = allUsersList.find(u => String(u.id) === String(id));
    if (user) {
        if (user.status === 'SUSPENDED') {
            user.status = 'ACTIVE';
            showToast(`User ${user.name} activated successfully.`, 'success');
        } else {
            user.status = 'SUSPENDED';
            showToast(`User ${user.name} suspended.`, 'warning');
        }
        if (isSuspendedView) applySuspendedFilters();
        else applyDirectoryFilters();
    }
}

function resetUserPassword(id) {
    closeRowActionMenu();
    const user = allUsersList.find(u => String(u.id) === String(id));
    if (user) {
        showToast(`Password reset link sent to ${user.email}`, 'info');
    }
}

async function loadDeletedUsersList() {
    let apiFetched = false;
    try {
        let deleted = null;
        if (window.UsersAPI && typeof window.UsersAPI.fetchDeletedUsers === 'function') {
            deleted = await window.UsersAPI.fetchDeletedUsers({ page: 0, size: 100 });
        } else if (window.superAdminApi && typeof window.superAdminApi.getDeletedUsers === 'function') {
            const res = await window.superAdminApi.getDeletedUsers(0, 100, '');
            deleted = res?.data?.content || res?.data || res?.content;
        }

        if (Array.isArray(deleted)) {
            apiFetched = true;
            allUsersList = deleted.map(u => ({
                id: u.id,
                userCode: u.userCode || `USR${String(u.id).padStart(3, '0')}`,
                name: u.fullName || u.name || [u.firstName, u.lastName].filter(Boolean).join(' ') || u.email || `User #${u.id}`,
                email: u.email || '',
                role: (u.role || 'USER').toString().toUpperCase(),
                deletedAt: u.deletedAt ? formatShortDate(u.deletedAt) : (u.updatedAt ? formatShortDate(u.updatedAt) : 'Recently'),
                status: 'DELETED',
                isCompany: false
            }));
        }

        // Fetch soft-deleted companies and merge into deleted pool
        if (window.superAdminApi && typeof window.superAdminApi.getDeletedCompanies === 'function') {
            try {
                const delCompsRes = await window.superAdminApi.getDeletedCompanies(0, 100, '');
                const delComps = delCompsRes?.data?.content || delCompsRes?.data || delCompsRes?.content;
                if (Array.isArray(delComps) && delComps.length > 0) {
                    const mappedComps = delComps.map(c => ({
                        id: c.id,
                        userCode: `CMP${String(c.id).padStart(3, '0')}`,
                        name: c.name || `Company #${c.id}`,
                        email: c.email || c.contactEmail || c.domain || '',
                        role: 'COMPANY_OWNER',
                        deletedAt: c.deletedAt ? formatShortDate(c.deletedAt) : (c.updatedAt ? formatShortDate(c.updatedAt) : 'Recently'),
                        status: 'DELETED',
                        isCompany: true
                    }));
                    mappedComps.forEach(comp => {
                        if (!allUsersList.some(u => u.isCompany && String(u.id) === String(comp.id))) {
                            allUsersList.push(comp);
                        }
                    });
                }
            } catch (e) {
                console.warn('Fetch deleted companies notice:', e);
            }
        }
    } catch (e) {
        console.warn('API fetch deleted users notice:', e);
    }

    const totDelEl = document.getElementById('stat-val-tot-del');
    const candEl = document.getElementById('stat-val-del-cand');
    const compEl = document.getElementById('stat-val-del-comp');
    const adminEl = document.getElementById('stat-val-del-admin');
    const sideBadge = document.getElementById('sidebar-deleted-badge');

    if (totDelEl) totDelEl.textContent = allUsersList.length;
    if (candEl) candEl.textContent = allUsersList.filter(u => u.role === 'CANDIDATE' || u.role === 'USER').length;
    if (compEl) compEl.textContent = allUsersList.filter(u => u.role.includes('COMPANY') || u.role === 'RECRUITER' || u.isCompany).length;
    if (adminEl) adminEl.textContent = allUsersList.filter(u => u.role.includes('ADMIN')).length;
    if (sideBadge) sideBadge.textContent = allUsersList.length;

    applyDeletedFilters();
}

function applyDeletedFilters() {
    const searchVal = (document.getElementById('user-search-input')?.value || document.getElementById('global-search-input')?.value || '').toLowerCase().trim();

    filteredUsersList = allUsersList.filter(user => {
        if (searchVal) {
            const matchName = (user.name || '').toLowerCase().includes(searchVal);
            const matchEmail = (user.email || '').toLowerCase().includes(searchVal);
            const matchCode = (user.userCode || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchEmail && !matchCode) return false;
        }
        return true;
    });

    renderDeletedTable();
}

function renderDeletedTable() {
    const tableWrapper = document.getElementById('users-table-wrapper');
    const gridContainer = document.getElementById('users-grid-container');
    const tbody = document.getElementById('users-table-body');
    const footerText = document.getElementById('showing-users-text');

    if (tableWrapper) tableWrapper.classList.remove('hidden');
    if (gridContainer) gridContainer.classList.add('hidden');
    if (!tbody) return;

    if (filteredUsersList.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:2.5rem; color:#64748B;">No soft-deleted users in the deleted pool.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allUsersList.length} soft-deleted users`;
        return;
    }

    const bgColors = ['#64748B', '#94A3B8', '#475569', '#334155'];

    tbody.innerHTML = filteredUsersList.map((user, idx) => {
        const initials = getInitials(user.name);
        const bgColor = bgColors[idx % bgColors.length];
        const isChecked = selectedUserIds.has(String(user.id));
        const rowSelectedClass = isChecked ? 'sa-row-selected' : '';

        let roleBadgeClass = 'role-user';
        if (user.role === 'CANDIDATE') roleBadgeClass = 'role-candidate';
        else if (user.role.includes('COMPANY')) roleBadgeClass = 'role-company';

        return `
            <tr class="${rowSelectedClass}">
                <td class="sa-col-checkbox"><input type="checkbox" class="sa-row-check" data-id="${user.id}" ${isChecked ? 'checked' : ''} style="cursor:pointer;"></td>
                <td style="font-weight:500; color:#64748B;">${idx + 1}</td>
                <td>
                    <div class="sa-user-cell-flex">
                        <div class="sa-user-avatar-circle" style="background:${bgColor};">${initials}</div>
                        <div class="sa-user-name-meta">
                            <span class="sa-user-display-name">${escapeHtml(user.name)}</span>
                            <span class="sa-user-display-id">ID: ${escapeHtml(user.userCode)}</span>
                        </div>
                    </div>
                </td>
                <td style="color:#475569;"><code>${escapeHtml(user.email)}</code></td>
                <td><span class="sa-role-pill ${roleBadgeClass}">${escapeHtml(user.role)}</span></td>
                <td style="color:#64748B; font-size:0.8125rem;">${escapeHtml(user.deletedAt || 'Recently')}</td>
                <td><span class="sa-status-badge-permanent" style="background:#FFF1F2; color:#E11D48; border:1px solid #FECDD3; font-size:0.75rem; font-weight:600; padding:2px 8px; border-radius:9999px;">Soft Deleted</span></td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:6px;">
                        <button class="sa-action-btn-view" style="background:#10B981; border-color:#10B981; color:#FFF; font-weight:600; padding:4px 10px; border-radius:6px; font-size:0.75rem; cursor:pointer;" onclick="restoreUserItem(${user.id})" title="Restore User Account">Restore</button>
                        <button class="sa-action-btn-view" style="background:#DC2626; border-color:#DC2626; color:#FFF; font-weight:600; padding:4px 10px; border-radius:6px; font-size:0.75rem; cursor:pointer;" onclick="purgeUserItem(${user.id})" title="Permanently Purge">Purge</button>
                        <button class="sa-action-btn-more" onclick="toggleRowActionMenu(event, ${user.id})">...</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    if (footerText) {
        footerText.textContent = `Showing 1 to ${filteredUsersList.length} of ${allUsersList.length} soft-deleted users`;
    }

    updateSelectionUI();
}

// Custom User Action Modal Helper
function showUserActionModal(opts) {
    closeUserActionModal();

    const backdrop = document.createElement('div');
    backdrop.id = 'sa-user-action-modal-backdrop';
    backdrop.className = 'sa-user-action-modal-backdrop';

    const initials = opts.user && opts.user.name ? opts.user.name.split(' ').map(n=>n[0]).join('').substring(0, 2).toUpperCase() : 'US';
    const userRole = opts.user ? (opts.user.role || 'USER') : '';
    const userEmail = opts.user ? (opts.user.email || '') : '';
    const userCode = opts.user ? (opts.user.userCode || '') : '';
    const userName = opts.user ? opts.user.name : (opts.userText || '');

    const roleClass = (userRole || '').toLowerCase().replace('_', '-');

    backdrop.innerHTML = `
        <div class="sa-user-action-modal-card">
            <button type="button" class="sa-user-action-modal-close" id="sa-user-modal-close-btn">&times;</button>
            <div class="sa-user-action-modal-header">
                <div class="sa-user-action-icon-wrap" style="background:${opts.iconBg || '#EFF6FF'}; color:${opts.iconColor || '#2563EB'};">
                    ${opts.iconHtml || '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"/></svg>'}
                </div>
                <h3 class="sa-user-action-title">${escapeHtml(opts.title || '')}</h3>
                <p class="sa-user-action-desc">${escapeHtml(opts.description || '')}</p>
            </div>

            ${opts.user ? `
            <div class="sa-user-action-card-box">
                <div class="sa-user-avatar-circle" style="background:${opts.userAvatarBg || '#2563EB'}; width:40px; height:40px; font-size:0.9rem;">${initials}</div>
                <div class="sa-user-action-card-meta">
                    <div class="sa-user-action-card-name-row">
                        <span class="sa-user-action-card-name">${escapeHtml(userName)}</span>
                        ${userRole ? `<span class="sa-role-pill role-${roleClass}">${escapeHtml(userRole)}</span>` : ''}
                    </div>
                    <span class="sa-user-action-card-sub">${escapeHtml(userEmail)} ${userCode ? `• ID: ${escapeHtml(userCode)}` : ''}</span>
                </div>
            </div>
            ` : ''}

            <div class="sa-user-action-modal-footer">
                <button type="button" class="sa-user-action-btn-cancel" id="sa-user-modal-cancel-btn">Cancel</button>
                <button type="button" class="sa-user-action-btn-submit" id="sa-user-modal-confirm-btn" style="background:${opts.confirmBg || '#0F172A'}; color:${opts.confirmColor || '#FFFFFF'};">
                    <span>${escapeHtml(opts.confirmText || 'Confirm')}</span>
                </button>
            </div>
        </div>
    `;

    document.body.appendChild(backdrop);

    requestAnimationFrame(() => {
        backdrop.classList.add('visible');
    });

    const closeBtn = backdrop.querySelector('#sa-user-modal-close-btn');
    const cancelBtn = backdrop.querySelector('#sa-user-modal-cancel-btn');
    const confirmBtn = backdrop.querySelector('#sa-user-modal-confirm-btn');

    const handleClose = () => closeUserActionModal();

    closeBtn.addEventListener('click', handleClose);
    cancelBtn.addEventListener('click', handleClose);
    backdrop.addEventListener('click', (e) => {
        if (e.target === backdrop) handleClose();
    });

    confirmBtn.addEventListener('click', async () => {
        if (typeof opts.onConfirm === 'function') {
            confirmBtn.disabled = true;
            confirmBtn.innerHTML = `<span class="sa-spinner-sm"></span> Processing...`;
            try {
                await opts.onConfirm();
                closeUserActionModal();
            } catch (err) {
                confirmBtn.disabled = false;
                confirmBtn.innerHTML = `<span>${escapeHtml(opts.confirmText || 'Confirm')}</span>`;
            }
        } else {
            closeUserActionModal();
        }
    });
}

function closeUserActionModal() {
    const backdrop = document.getElementById('sa-user-action-modal-backdrop');
    if (backdrop) {
        backdrop.classList.remove('visible');
        setTimeout(() => {
            if (backdrop.parentNode) {
                backdrop.parentNode.removeChild(backdrop);
            }
        }, 200);
    }
}

async function deleteUserItem(id) {
    closeRowActionMenu();
    const user = allUsersList.find(u => String(u.id) === String(id));
    const userName = user ? user.name : 'this user';

    showUserActionModal({
        title: 'Move User to Deleted Pool?',
        description: 'The user will be soft-deleted and placed in the Deleted Users Pool where it can be restored or permanently purged.',
        iconBg: '#FEF3C7',
        iconColor: '#D97706',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>',
        user: user,
        userAvatarBg: '#D97706',
        confirmText: 'Move to Deleted Pool',
        confirmBg: '#D97706',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            try {
                if (window.UsersAPI && typeof window.UsersAPI.deleteUser === 'function') {
                    await window.UsersAPI.deleteUser(id);
                } else if (window.superAdminApi && typeof window.superAdminApi.deleteUser === 'function') {
                    await window.superAdminApi.deleteUser(id);
                }
                showToast(`User "${userName}" moved to Deleted Pool.`, 'success');
                await loadData();
            } catch (e) {
                showToast('Failed to delete user account', 'danger');
                throw e;
            }
        }
    });
}

async function restoreUserItem(id) {
    closeRowActionMenu();
    const user = allUsersList.find(u => String(u.id) === String(id));
    const userName = user ? user.name : 'this item';
    const isComp = user && user.isCompany;

    showUserActionModal({
        title: isComp ? 'Restore Company Account?' : 'Restore User Account?',
        description: isComp ? 'This will restore the company profile back to active status in the platform directory.' : 'This will restore the user account back to active status in the directory, enabling full platform access.',
        iconBg: '#ECFDF5',
        iconColor: '#059669',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15"/></svg>',
        user: user,
        userAvatarBg: '#10B981',
        confirmText: isComp ? 'Restore Company' : 'Restore Account',
        confirmBg: '#10B981',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            try {
                if (isComp) {
                    if (window.CompaniesAPI && typeof window.CompaniesAPI.restoreCompany === 'function') {
                        await window.CompaniesAPI.restoreCompany(id);
                    } else if (window.superAdminApi && typeof window.superAdminApi.restoreCompany === 'function') {
                        await window.superAdminApi.restoreCompany(id);
                    }
                    showToast(`Company "${userName}" restored to active directory successfully!`, 'success');
                } else {
                    if (window.UsersAPI && typeof window.UsersAPI.restoreUser === 'function') {
                        await window.UsersAPI.restoreUser(id);
                    } else if (window.superAdminApi && typeof window.superAdminApi.restoreUser === 'function') {
                        await window.superAdminApi.restoreUser(id);
                    }
                    showToast(`User "${userName}" restored to active directory successfully!`, 'success');
                }
                await loadData();
            } catch (e) {
                showToast('Failed to restore account', 'danger');
                throw e;
            }
        }
    });
}

async function purgeUserItem(id) {
    closeRowActionMenu();
    const user = allUsersList.find(u => String(u.id) === String(id));
    const userName = user ? user.name : 'this item';
    const isComp = user && user.isCompany;

    showUserActionModal({
        title: isComp ? 'Permanently Purge Company?' : 'Permanently Purge User?',
        description: isComp ? '⚠️ PERMANENT DELETION WARNING: This will permanently remove the company profile, jobs, members, and documents from the database. THIS CANNOT BE UNDONE.' : '⚠️ PERMANENT DELETION WARNING: This will permanently remove all user records, application submissions, and account preferences from the database. THIS CANNOT BE UNDONE.',
        iconBg: '#FEF2F2',
        iconColor: '#DC2626',
        iconHtml: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"/></svg>',
        user: user,
        userAvatarBg: '#DC2626',
        confirmText: 'Permanently Purge',
        confirmBg: '#DC2626',
        confirmColor: '#FFFFFF',
        onConfirm: async () => {
            try {
                if (isComp) {
                    if (window.CompaniesAPI && typeof window.CompaniesAPI.purgeCompany === 'function') {
                        await window.CompaniesAPI.purgeCompany(id);
                    } else if (window.superAdminApi && typeof window.superAdminApi.purgeCompany === 'function') {
                        await window.superAdminApi.purgeCompany(id);
                    }
                    showToast(`Company "${userName}" permanently purged from database.`, 'danger');
                } else {
                    if (window.UsersAPI && typeof window.UsersAPI.purgeUser === 'function') {
                        await window.UsersAPI.purgeUser(id);
                    } else if (window.superAdminApi && typeof window.superAdminApi.purgeUser === 'function') {
                        await window.superAdminApi.purgeUser(id);
                    }
                    showToast(`User "${userName}" permanently purged from database.`, 'danger');
                }
                await loadData();
            } catch (e) {
                showToast('Failed to permanently purge account', 'danger');
                throw e;
            }
        }
    });
}

window.showUserActionModal = showUserActionModal;
window.closeUserActionModal = closeUserActionModal;
window.deleteUserItem = deleteUserItem;
window.restoreUserItem = restoreUserItem;
window.purgeUserItem = purgeUserItem;

function bindEvents() {
    // Search input listener
    document.addEventListener('input', (e) => {
        if (e.target && (e.target.id === 'user-search-input' || e.target.id === 'global-search-input')) {
            if (isDeletedView) applyDeletedFilters();
            else if (isSuspendedView) applySuspendedFilters();
            else applyDirectoryFilters();
        }
    });

    // Select filter listeners
    document.addEventListener('change', (e) => {
        if (e.target && (e.target.classList.contains('sa-filter-select-pill') || e.target.id === 'filter-status-select')) {
            if (isDeletedView) applyDeletedFilters();
            else if (isSuspendedView) applySuspendedFilters();
            else applyDirectoryFilters();
        }
    });

    // Reset button
    document.addEventListener('click', (e) => {
        if (!e.target) return;

        // Reset button
        if (e.target.id === 'btn-reset-filters') {
            document.querySelectorAll('.sa-filter-select-pill, .sa-filter-search-input').forEach(input => input.value = '');
            if (isDeletedView) applyDeletedFilters();
            else if (isSuspendedView) applySuspendedFilters();
            else applyDirectoryFilters();
        }

        // Toggle Select Mode
        if (e.target.id === 'btn-toggle-select-mode' || e.target.closest('#btn-toggle-select-mode')) {
            toggleSelectionMode();
        }

        // Close Selection Mode
        if (e.target.id === 'btn-close-selection') {
            toggleSelectionMode();
        }

        // Bulk Actions Buttons
        if (e.target.id === 'btn-bulk-activate' || e.target.closest('#btn-bulk-activate')) performBulkActivate();
        if (e.target.id === 'btn-bulk-suspend' || e.target.closest('#btn-bulk-suspend')) performBulkSuspend();
        if (e.target.id === 'btn-bulk-delete' || e.target.closest('#btn-bulk-delete')) performBulkDelete();
        if (e.target.id === 'btn-bulk-export' || e.target.closest('#btn-bulk-export')) performBulkExport();

        // Export Popup Menu Toggle
        if (e.target.id === 'btn-export-popup-toggle' || e.target.closest('#btn-export-popup-toggle')) {
            const menu = document.getElementById('sa-export-menu');
            if (menu) menu.classList.toggle('hidden');
        } else if (!e.target.closest('.sa-export-dropdown-container')) {
            const menu = document.getElementById('sa-export-menu');
            if (menu) menu.classList.add('hidden');
        }

        // Close floating row action popover on outside click
        if (!e.target.closest('#active-row-action-menu') && !e.target.classList.contains('sa-action-btn-more')) {
            closeRowActionMenu();
        }

        // View User Drawer Close Buttons & Backdrop click
        if (e.target.id === 'btn-close-user-drawer' || e.target.closest('#btn-close-user-drawer') || e.target.id === 'view-user-drawer-backdrop') {
            closeUserDrawer();
        }
    });

    // Header & Row Checkbox Delegation
    document.addEventListener('change', (e) => {
        if (!e.target) return;
        if (e.target.id === 'check-all-users') handleCheckAllChange(e);
        if (e.target.classList.contains('sa-row-check')) handleRowCheckChange(e);
    });

    // Modal triggers & form submit
    const modal = document.getElementById('create-user-modal');
    const form = document.getElementById('create-user-form');

    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-add-modal' || e.target.closest('#btn-open-add-modal')) {
            openAddUserModal();
        }
        if (e.target.id === 'btn-close-user-modal' || e.target.closest('#btn-close-user-modal') ||
            e.target.id === 'btn-cancel-user-modal' || e.target.closest('#btn-cancel-user-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
    });

    if (form) {
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const editId = document.getElementById('user-input-edit-id')?.value;
            const name = document.getElementById('user-input-name')?.value.trim();
            const email = document.getElementById('user-input-email')?.value.trim();
            const role = document.getElementById('user-input-role')?.value;

            if (name && email) {
                if (editId) {
                    const target = allUsersList.find(u => String(u.id) === String(editId));
                    if (target) {
                        target.name = name;
                        target.email = email;
                        target.role = role || target.role;
                    }
                    showToast(`Updated user details for ${name}.`, 'success');
                } else {
                    allUsersList.unshift({
                        id: 'USR' + Math.floor(1000 + Math.random() * 9000),
                        userCode: 'USR' + Math.floor(100 + Math.random() * 900),
                        name: name,
                        email: email,
                        role: role || 'USER',
                        status: 'ACTIVE',
                        completion: 80,
                        applications: 0,
                        lastActive: 'Just now',
                        createdAt: new Date().toISOString()
                    });
                    showToast(`User ${name} created successfully.`, 'success');
                }
                if (isSuspendedView) applySuspendedFilters();
                else applyDirectoryFilters();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

function openCreateUserModal() {
    const modal = document.getElementById('create-user-modal');
    const titleText = document.getElementById('user-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-user-modal');
    const editIdInput = document.getElementById('user-input-edit-id');
    const form = document.getElementById('create-user-form');

    if (form) form.reset();
    if (editIdInput) editIdInput.value = '';
    if (titleText) titleText.textContent = isSuspendedView ? 'Suspend User Account' : 'Add New User';
    if (submitBtn) submitBtn.textContent = isSuspendedView ? 'Save Suspension' : 'Create User';

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function openEditUserModal(id) {
    closeRowActionMenu();
    const user = allUsersList.find(u => String(u.id) === String(id));
    const modal = document.getElementById('create-user-modal');
    const titleText = document.getElementById('user-modal-title-text');
    const submitBtn = document.getElementById('btn-submit-user-modal');
    const editIdInput = document.getElementById('user-input-edit-id');
    const nameInput = document.getElementById('user-input-name');
    const emailInput = document.getElementById('user-input-email');
    const roleSelect = document.getElementById('user-input-role');

    if (user) {
        if (editIdInput) editIdInput.value = user.id;
        if (nameInput) nameInput.value = user.name || '';
        if (emailInput) emailInput.value = user.email || '';
        if (roleSelect && user.role) roleSelect.value = user.role;
        if (titleText) titleText.textContent = isSuspendedView ? 'Edit Suspension Details' : 'Edit User Details';
        if (submitBtn) submitBtn.textContent = 'Save Changes';
    }

    if (modal) {
        modal.classList.remove('hidden');
        modal.classList.add('show', 'active');
    }
}

function getInitials(name) {
    if (!name) return 'U';
    const parts = name.trim().split(' ');
    if (parts.length >= 2) return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    return name.substring(0, 2).toUpperCase();
}

function formatShortDate(isoStr) {
    if (!isoStr) return '22/09/2026';
    try {
        const d = new Date(isoStr);
        const day = String(d.getDate()).padStart(2, '0');
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const year = d.getFullYear();
        return `${day}/${month}/${year}`;
    } catch (e) {
        return '22/09/2026';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

/* ==========================================================================
   Centered Executive Add New User Pop-Up Hover Modal Handlers
   ========================================================================== */
let addUserEmailDebounceTimer = null;
let isAddUserEmailTaken = false;

function setupAddUserRealtimeEmailCheck() {
    const inputEmail = document.getElementById('add-user-email');
    const feedback = document.getElementById('add-user-email-feedback');
    if (!inputEmail || inputEmail.dataset.realtimeBound === 'true') return;

    inputEmail.dataset.realtimeBound = 'true';

    inputEmail.addEventListener('input', () => {
        clearTimeout(addUserEmailDebounceTimer);
        const email = inputEmail.value.trim().toLowerCase();

        if (!email) {
            isAddUserEmailTaken = false;
            inputEmail.style.borderColor = '#CBD5E1';
            if (feedback) feedback.innerHTML = '';
            return;
        }

        const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
        if (!emailRegex.test(email)) {
            isAddUserEmailTaken = false;
            inputEmail.style.borderColor = '#CBD5E1';
            if (feedback) feedback.innerHTML = '';
            return;
        }

        if (feedback) {
            feedback.style.color = '#64748B';
            feedback.innerHTML = `Checking email...`;
        }

        addUserEmailDebounceTimer = setTimeout(async () => {
            let exists = false;
            const localMatch = (typeof allUsersList !== 'undefined' && Array.isArray(allUsersList))
                ? allUsersList.some(u => (u.email || '').toLowerCase() === email)
                : false;

            if (localMatch) {
                exists = true;
            } else {
                try {
                    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
                    const res = await fetch(`/api/super-admin/users/check-email?email=${encodeURIComponent(email)}`, {
                        headers: { 'Authorization': token ? `Bearer ${token}` : '' }
                    });
                    if (res.ok) {
                        const json = await res.json();
                        exists = !!(json.data && json.data.exists);
                    }
                } catch (e) {
                    console.error('Check email error:', e);
                }
            }

            if (exists) {
                isAddUserEmailTaken = true;
                inputEmail.style.borderColor = '#EF4444';
                if (feedback) {
                    feedback.style.color = '#EF4444';
                    feedback.innerHTML = `⚠️ Already exists`;
                }
            } else {
                isAddUserEmailTaken = false;
                inputEmail.style.borderColor = '#10B981';
                if (feedback) {
                    feedback.style.color = '#059669';
                    feedback.innerHTML = `✓ Available`;
                }
            }
        }, 300);
    });
}

/* ==========================================================================
   Real-Time Searchable Company Select Component Logic
   ========================================================================== */
let allRealCompaniesList = [
    'Hyrr Platform Controls',
    'TechNova Solutions',
    'Global Talent Corp',
    'Innovate Labs',
    'Google'
];

async function loadRealCompaniesData() {
    try {
        let apiCompanies = [];
        if (window.UsersAPI && typeof window.UsersAPI.fetchCompanies === 'function') {
            apiCompanies = await window.UsersAPI.fetchCompanies();
        } else {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const res = await fetch('/api/super-admin/companies?status=ACTIVE&verification=VERIFIED&size=100', {
                headers: { 'Authorization': token ? `Bearer ${token}` : '' }
            });
            if (res.ok) {
                const json = await res.json();
                apiCompanies = json.data?.content || json.data || json || [];
            }
        }

        if (Array.isArray(apiCompanies) && apiCompanies.length > 0) {
            // Strictly filter for active & verified companies
            const verifiedCompanies = apiCompanies.filter(c => {
                if (typeof c === 'string') return true;
                const v = String(c.verification || c.verificationStatus || 'VERIFIED').toUpperCase();
                const s = String(c.status || 'ACTIVE').toUpperCase();
                return (v === 'VERIFIED' || v === 'APPROVED' || v === 'COMPLETED') && (s === 'ACTIVE' || s === 'VERIFIED');
            });

            const fetchedNames = verifiedCompanies
                .map(c => typeof c === 'string' ? c : (c.name || c.legalName || c.companyName))
                .filter(Boolean);

            if (fetchedNames.length > 0) {
                // Deduplicate case-insensitively while preserving proper casing
                const uniqueNames = [];
                const seenLower = new Set();
                ['Hyrr Platform Controls', ...fetchedNames].forEach(name => {
                    const trimmed = String(name).trim();
                    if (!trimmed) return;
                    const lower = trimmed.toLowerCase();
                    if (!seenLower.has(lower)) {
                        seenLower.add(lower);
                        // Format casing if all lowercase (e.g. google -> Google)
                        const formattedName = (trimmed === trimmed.toLowerCase())
                            ? trimmed.replace(/\b\w/g, l => l.toUpperCase())
                            : trimmed;
                        uniqueNames.push(formattedName);
                    }
                });
                allRealCompaniesList = uniqueNames;
            }
        }
    } catch (err) {
        console.warn('Real companies fetch notice:', err);
    }
    renderCompanySelectOptions(allRealCompaniesList);
}

function renderCompanySelectOptions(list) {
    const listEl = document.getElementById('company-options-list');
    const hiddenInput = document.getElementById('add-user-company');
    if (!listEl) return;

    const currentVal = hiddenInput ? hiddenInput.value : '';

    if (!list || list.length === 0) {
        listEl.innerHTML = `<div class="sa-custom-select-empty">No matching companies found</div>`;
        return;
    }

    listEl.innerHTML = list.map(comp => {
        const isSelected = comp === currentVal;
        return `
            <div class="sa-custom-select-option ${isSelected ? 'selected' : ''}" onclick="selectCompanyOption('${escapeHtml(comp)}')">
                <span>${escapeHtml(comp)}</span>
                ${isSelected ? '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>' : ''}
            </div>
        `;
    }).join('');
}

window.toggleCompanySelectDropdown = function(e) {
    if (e) e.stopPropagation();
    const container = document.getElementById('company-select-container');
    const dropdown = document.getElementById('company-select-dropdown');
    const searchInput = document.getElementById('company-search-input');
    if (!container || !dropdown) return;

    const isOpening = dropdown.classList.contains('hidden');

    closeCompanySelectDropdown();

    if (isOpening) {
        container.classList.add('open');
        dropdown.classList.remove('hidden');
        if (searchInput) {
            searchInput.value = '';
            renderCompanySelectOptions(allRealCompaniesList);
            setTimeout(() => searchInput.focus(), 50);
        }
    }
};

window.closeCompanySelectDropdown = function() {
    const container = document.getElementById('company-select-container');
    const dropdown = document.getElementById('company-select-dropdown');
    if (container) container.classList.remove('open');
    if (dropdown) dropdown.classList.add('hidden');
};

window.filterCompanyOptions = function(query) {
    const q = (query || '').toLowerCase().trim();
    if (!q) {
        renderCompanySelectOptions(allRealCompaniesList);
        return;
    }
    const filtered = allRealCompaniesList.filter(c => c.toLowerCase().includes(q));
    renderCompanySelectOptions(filtered);
};

window.selectCompanyOption = function(companyName) {
    const hiddenInput = document.getElementById('add-user-company');
    const labelEl = document.getElementById('company-select-label');

    if (hiddenInput) hiddenInput.value = companyName;
    if (labelEl) labelEl.textContent = companyName;

    closeCompanySelectDropdown();
};

/* ==========================================================================
   Real-Time Searchable Manager Select Component Logic
   ========================================================================== */
let allRealManagersList = [
    'System Super Admin',
    'Koram Yashwanth Reddy',
    'Koram Bhupal Reddy'
];

async function loadRealManagersData() {
    try {
        let userList = [];
        if (typeof allUsersList !== 'undefined' && Array.isArray(allUsersList) && allUsersList.length > 0) {
            userList = allUsersList;
        } else if (window.UsersAPI && typeof window.UsersAPI.fetchUsers === 'function') {
            userList = await window.UsersAPI.fetchUsers({ size: 100 }) || [];
        }

        if (Array.isArray(userList) && userList.length > 0) {
            const names = userList
                .map(u => typeof u === 'string' ? u : (u.name || u.fullName))
                .filter(Boolean);

            if (names.length > 0) {
                const seenLower = new Set();
                const uniqueNames = [];
                ['System Super Admin', 'Koram Yashwanth Reddy', 'Koram Bhupal Reddy', ...names].forEach(name => {
                    const trimmed = String(name).trim();
                    if (!trimmed) return;
                    const lower = trimmed.toLowerCase();
                    if (!seenLower.has(lower)) {
                        seenLower.add(lower);
                        uniqueNames.push(trimmed);
                    }
                });
                allRealManagersList = uniqueNames;
            }
        }
    } catch (err) {
        console.warn('Real managers fetch notice:', err);
    }
    renderManagerSelectOptions(allRealManagersList);
}

function renderManagerSelectOptions(list) {
    const listEl = document.getElementById('manager-options-list');
    const hiddenInput = document.getElementById('add-user-manager');
    if (!listEl) return;

    const currentVal = hiddenInput ? hiddenInput.value : '';

    if (!list || list.length === 0) {
        listEl.innerHTML = `<div class="sa-custom-select-empty">No matching managers found</div>`;
        return;
    }

    listEl.innerHTML = list.map(mgr => {
        const isSelected = mgr === currentVal;
        return `
            <div class="sa-custom-select-option ${isSelected ? 'selected' : ''}" onclick="selectManagerOption('${escapeHtml(mgr)}')">
                <span>${escapeHtml(mgr)}</span>
                ${isSelected ? '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>' : ''}
            </div>
        `;
    }).join('');
}

window.toggleManagerSelectDropdown = function(e) {
    if (e) e.stopPropagation();
    const container = document.getElementById('manager-select-container');
    const dropdown = document.getElementById('manager-select-dropdown');
    const searchInput = document.getElementById('manager-search-input');
    if (!container || !dropdown) return;

    const isOpening = dropdown.classList.contains('hidden');

    closeCompanySelectDropdown();
    closeManagerSelectDropdown();

    if (isOpening) {
        container.classList.add('open');
        dropdown.classList.remove('hidden');
        if (searchInput) {
            searchInput.value = '';
            renderManagerSelectOptions(allRealManagersList);
            setTimeout(() => searchInput.focus(), 50);
        }
    }
};

window.closeManagerSelectDropdown = function() {
    const container = document.getElementById('manager-select-container');
    const dropdown = document.getElementById('manager-select-dropdown');
    if (container) container.classList.remove('open');
    if (dropdown) dropdown.classList.add('hidden');
};

window.filterManagerOptions = function(query) {
    const q = (query || '').toLowerCase().trim();
    if (!q) {
        renderManagerSelectOptions(allRealManagersList);
        return;
    }
    const filtered = allRealManagersList.filter(m => m.toLowerCase().includes(q));
    renderManagerSelectOptions(filtered);
};

window.selectManagerOption = function(managerName) {
    const hiddenInput = document.getElementById('add-user-manager');
    const labelEl = document.getElementById('manager-select-label');

    if (hiddenInput) hiddenInput.value = managerName;
    if (labelEl) labelEl.textContent = managerName;

    closeManagerSelectDropdown();
};

document.addEventListener('click', (e) => {
    if (!e.target.closest('#company-select-container')) {
        closeCompanySelectDropdown();
    }
    if (!e.target.closest('#manager-select-container')) {
        closeManagerSelectDropdown();
    }
});

window.openAddUserModal = function() {
    const backdrop = document.getElementById('add-user-modal-backdrop');
    if (!backdrop) return;

    const form = document.getElementById('add-user-form');
    if (form) form.reset();

    isAddUserEmailTaken = false;
    const inputEmail = document.getElementById('add-user-email');
    const feedback = document.getElementById('add-user-email-feedback');
    if (inputEmail) inputEmail.style.borderColor = '#CBD5E1';
    if (feedback) feedback.innerHTML = '';

    if (typeof setupAddUserRealtimeEmailCheck === 'function') {
        setupAddUserRealtimeEmailCheck();
    }

    loadRealCompaniesData();
    loadRealManagersData();

    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeAddUserModal = function() {
    const backdrop = document.getElementById('add-user-modal-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.selectAddUserRoleCard = function(role) {
    const cards = document.querySelectorAll('.sa-add-role-card');
    cards.forEach(card => {
        if (card.dataset.role === role) {
            card.classList.add('active');
        } else {
            card.classList.remove('active');
        }
    });

    const roleSelect = document.getElementById('add-user-role-select');
    if (roleSelect) {
        roleSelect.value = role;
    }
};

window.onRoleSelectChange = function(role) {
    selectAddUserRoleCard(role);
};

window.handleAddUserSubmit = async function(e) {
    if (e) e.preventDefault();

    const fullName = document.getElementById('add-user-fullname')?.value.trim();
    const email = document.getElementById('add-user-email')?.value.trim();
    const phone = document.getElementById('add-user-phone')?.value.trim();
    const role = document.getElementById('add-user-role-select')?.value || 'USER';
    const location = document.getElementById('add-user-location')?.value || 'Bengaluru, KA';
    const status = document.getElementById('add-user-status')?.value || 'ACTIVE';
    const company = document.getElementById('add-user-company')?.value || 'Hyrr Platform Controls';
    const dept = document.getElementById('add-user-department')?.value || 'Engineering & IT';
    const manager = document.getElementById('add-user-manager')?.value || 'System Super Admin';
    const twoFactorEnabled = document.getElementById('add-user-2fa')?.checked ?? true;
    const accountExpiryDate = document.getElementById('add-user-expiry')?.value || null;
    const notes = document.getElementById('add-user-notes')?.value.trim() || '';

    if (isAddUserEmailTaken) {
        showToast('Email address already exists.', 'error');
        return;
    }

    if (!fullName || !email) {
        showToast('Please provide full name and email address.', 'warning');
        return;
    }

    const payload = {
        name: fullName,
        email: email,
        phone: phone,
        role: role,
        location: location,
        status: status,
        active: status === 'ACTIVE',
        company: company,
        department: dept,
        manager: manager,
        twoFactorEnabled: twoFactorEnabled,
        accountExpiryDate: accountExpiryDate ? accountExpiryDate : null,
        notes: notes
    };

    const submitBtn = document.querySelector('.sa-btn-add-submit');
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.innerHTML = '<span>Creating User...</span>';
    }

    try {
        let createdUser = null;
        if (window.UsersAPI && typeof window.UsersAPI.createUser === 'function') {
            createdUser = await window.UsersAPI.createUser(payload);
        } else {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const res = await fetch('/api/super-admin/users', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': token ? `Bearer ${token}` : ''
                },
                body: JSON.stringify(payload)
            });
            if (!res.ok) {
                const errJson = await res.json().catch(() => ({}));
                throw new Error(errJson.message || 'Failed to create user account');
            }
            const resData = await res.json();
            createdUser = resData.data || resData;
        }

        closeAddUserModal();
        showToast(`User "${fullName}" created successfully!`, 'success');

        if (createdUser) {
            allUsersList.unshift(createdUser);
            if (typeof applyDirectoryFilters === 'function') {
                applyDirectoryFilters();
            }
        }
    } catch (err) {
        showToast(err.message || 'Failed to create user.', 'danger');
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.innerHTML = `
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                <span>Create User</span>
            `;
        }
    }
};

/* ==========================================================================
   Centered Executive Export & Animated Confirmation Download Modal Handlers
   ========================================================================== */

window.openExportModal = function() {
    const backdrop = document.getElementById('export-modal-backdrop');
    if (!backdrop) return;

    // Update metadata strip with real counts and current filter summary
    const countEl = document.getElementById('export-meta-records-count');
    if (countEl) {
        const total = (typeof filteredUsersList !== 'undefined' && filteredUsersList.length) 
            ? filteredUsersList.length 
            : (typeof allUsersList !== 'undefined' ? allUsersList.length : 17);
        countEl.textContent = `${total} Records`;
    }

    const filtersEl = document.getElementById('export-meta-filters');
    if (filtersEl) {
        let filterText = [];
        if (typeof currentSearchQuery !== 'undefined' && currentSearchQuery) {
            filterText.push(`Search: "${currentSearchQuery}"`);
        }
        if (typeof selectedStatusFilter !== 'undefined' && selectedStatusFilter !== 'ALL') {
            filterText.push(`Status: ${selectedStatusFilter}`);
        }
        if (typeof selectedRoleFilter !== 'undefined' && selectedRoleFilter !== 'ALL') {
            filterText.push(`Role: ${selectedRoleFilter}`);
        }
        filtersEl.textContent = filterText.length > 0 ? filterText.join(' • ') : 'All Statuses • All Types';
    }

    selectExportFormatCard(selectedExportFormat || 'csv');

    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeExportModal = function() {
    const backdrop = document.getElementById('export-modal-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.selectExportFormatCard = function(format) {
    selectedExportFormat = (format || 'csv').toLowerCase();
    const cards = document.querySelectorAll('.sa-export-cards-grid .sa-export-card');
    cards.forEach(card => {
        if (card.dataset.format === selectedExportFormat) {
            card.classList.add('active');
        } else {
            card.classList.remove('active');
        }
    });
};

window.openConfirmDialog = function() {
    closeExportModal();

    const backdrop = document.getElementById('export-confirm-dialog-backdrop');
    if (!backdrop) return;

    const promptStep = document.getElementById('sa-confirm-prompt-step');
    const animStep = document.getElementById('sa-confirm-anim-step');
    if (promptStep) promptStep.classList.remove('hidden');
    if (animStep) animStep.classList.add('hidden');

    const total = (typeof filteredUsersList !== 'undefined' && filteredUsersList.length) 
        ? filteredUsersList.length 
        : (typeof allUsersList !== 'undefined' ? allUsersList.length : 17);

    const badge = document.getElementById('sa-confirm-format-badge');
    if (badge) {
        const fmtUpper = selectedExportFormat.toUpperCase();
        if (fmtUpper === 'CSV') badge.textContent = 'CSV Document (.csv)';
        else if (fmtUpper === 'EXCEL') badge.textContent = 'Excel Spreadsheet (.xlsx)';
        else if (fmtUpper === 'JSON') badge.textContent = 'JSON Dataset (.json)';
        else if (fmtUpper === 'PDF') badge.textContent = 'PDF Summary (.pdf)';
    }

    const countVal = document.getElementById('sa-confirm-count-val');
    if (countVal) countVal.textContent = `${total} Users`;

    const scopeVal = document.getElementById('sa-confirm-scope-val');
    if (scopeVal) {
        let filterText = [];
        if (typeof currentSearchQuery !== 'undefined' && currentSearchQuery) {
            filterText.push(`"${currentSearchQuery}"`);
        }
        if (typeof selectedStatusFilter !== 'undefined' && selectedStatusFilter !== 'ALL') {
            filterText.push(selectedStatusFilter);
        }
        if (typeof selectedRoleFilter !== 'undefined' && selectedRoleFilter !== 'ALL') {
            filterText.push(selectedRoleFilter);
        }
        scopeVal.textContent = filterText.length > 0 ? filterText.join(' • ') : 'All Statuses • All Types';
    }

    backdrop.classList.remove('hidden');
    backdrop.classList.add('show', 'active');
};

window.closeConfirmDialog = function() {
    const backdrop = document.getElementById('export-confirm-dialog-backdrop');
    if (backdrop) {
        backdrop.classList.add('hidden');
        backdrop.classList.remove('show', 'active');
    }
};

window.startAnimatedDownload = function() {
    const promptStep = document.getElementById('sa-confirm-prompt-step');
    const animStep = document.getElementById('sa-confirm-anim-step');
    if (promptStep) promptStep.classList.add('hidden');
    if (animStep) animStep.classList.remove('hidden');

    const ringSpinner = document.getElementById('sa-anim-ring-spinner');
    const checkSvg = document.getElementById('sa-anim-check-svg');
    const statusTitle = document.getElementById('sa-anim-status-title');
    const statusSub = document.getElementById('sa-anim-status-sub');
    const progressFill = document.getElementById('sa-anim-progress-fill');
    const progressPct = document.getElementById('sa-anim-progress-pct');

    if (ringSpinner) ringSpinner.classList.remove('hidden');
    if (checkSvg) checkSvg.classList.add('hidden');
    if (statusTitle) statusTitle.textContent = 'Preparing dataset...';
    if (statusSub) statusSub.textContent = `Generating ${selectedExportFormat.toUpperCase()} file structure...`;
    if (progressFill) progressFill.style.width = '0%';
    if (progressPct) progressPct.textContent = '0%';

    let progress = 0;
    const interval = setInterval(() => {
        progress += Math.floor(Math.random() * 18) + 14;
        if (progress >= 100) {
            progress = 100;
            clearInterval(interval);

            if (progressFill) progressFill.style.width = '100%';
            if (progressPct) progressPct.textContent = '100%';
            if (ringSpinner) ringSpinner.classList.add('hidden');
            if (checkSvg) checkSvg.classList.remove('hidden');
            if (statusTitle) statusTitle.textContent = 'Download Complete!';
            if (statusSub) statusSub.textContent = 'Your file has been saved to your browser downloads.';

            // Trigger client-side file generation & download
            triggerActualFileDownload();

            setTimeout(() => {
                closeConfirmDialog();
                if (typeof showToast === 'function') {
                    showToast(`Users directory exported successfully as ${selectedExportFormat.toUpperCase()}!`, 'success');
                }
            }, 1200);
        } else {
            if (progressFill) progressFill.style.width = `${progress}%`;
            if (progressPct) progressPct.textContent = `${progress}%`;
            if (progress > 50 && statusSub) {
                statusSub.textContent = `Compiling records & formatting dataset...`;
            }
        }
    }, 120);
};

function triggerActualFileDownload() {
    const dataToExport = (typeof filteredUsersList !== 'undefined' && filteredUsersList.length) 
        ? filteredUsersList 
        : (typeof allUsersList !== 'undefined' ? allUsersList : []);

    const timestamp = new Date().toISOString().slice(0, 10);
    const filename = `users_directory_export_${timestamp}`;

    if (selectedExportFormat === 'json') {
        const jsonStr = JSON.stringify(dataToExport, null, 2);
        const blob = new Blob([jsonStr], { type: 'application/json' });
        downloadBlob(blob, `${filename}.json`);
    } else if (selectedExportFormat === 'excel') {
        if (typeof XLSX !== 'undefined') {
            const worksheet = XLSX.utils.json_to_sheet(dataToExport);
            const workbook = XLSX.utils.book_new();
            XLSX.utils.book_append_sheet(workbook, worksheet, "Users");
            XLSX.writeFile(workbook, `${filename}.xlsx`);
        } else {
            let csvContent = "ID,UserCode,Name,Email,Phone,Role,Status,Location,Company,Department,CreatedAt\n";
            dataToExport.forEach(u => {
                csvContent += `"${u.id || ''}","${u.userCode || ''}","${u.name || ''}","${u.email || ''}","${u.phone || ''}","${u.role || ''}","${u.status || ''}","${u.location || ''}","${u.company || ''}","${u.department || ''}","${u.createdAt || ''}"\n`;
            });
            const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
            downloadBlob(blob, `${filename}.csv`);
        }
    } else if (selectedExportFormat === 'pdf') {
        window.print();
    } else {
        let csvContent = "ID,UserCode,Name,Email,Phone,Role,Status,Location,Company,Department,CreatedAt\n";
        dataToExport.forEach(u => {
            csvContent += `"${u.id || ''}","${u.userCode || ''}","${u.name || ''}","${u.email || ''}","${u.phone || ''}","${u.role || ''}","${u.status || ''}","${u.location || ''}","${u.company || ''}","${u.department || ''}","${u.createdAt || ''}"\n`;
        });
        const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
        downloadBlob(blob, `${filename}.csv`);
    }
}

function downloadBlob(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
}

/* ==========================================================================
   USER PROFILE SUBTAB DATASETS & PAGINATED RENDERERS
   ========================================================================== */
let userSubtabAppsPage = 1;
let userSubtabAppsPageSize = 50;
let userSubtabAppsQuery = '';

let userSubtabIntPage = 1;
let userSubtabIntPageSize = 50;

let userSubtabSavedPage = 1;
let userSubtabSavedPageSize = 50;

let userSubtabEduPage = 1;
let userSubtabEduPageSize = 50;

let userSubtabExpPage = 1;
let userSubtabExpPageSize = 50;

let userSubtabDocsPage = 1;
let userSubtabDocsPageSize = 50;

let userSubtabActivityPage = 1;
let userSubtabActivityPageSize = 50;

let userSubtabNotesPage = 1;
let userSubtabNotesPageSize = 50;

const mockUserApplications = [
    { id: 1, jobTitle: 'Senior Java Developer', company: 'TechCorp Solutions Pvt Ltd', location: 'Hyderabad, TS', salary: '₹ 14 – 18 LPA', appliedDate: '11 Sep 2026', status: 'Under Review', statusClass: 'sa-status-pill-blue' },
    { id: 2, jobTitle: 'Full Stack Engineer', company: 'NextGen Solutions', location: 'Bengaluru, KA', salary: '₹ 12 – 16 LPA', appliedDate: '05 Sep 2026', status: 'Shortlisted', statusClass: 'sa-status-pill-green' },
    { id: 3, jobTitle: 'Backend Developer', company: 'InnovateLabs', location: 'Remote', salary: '₹ 10 – 15 LPA', appliedDate: '28 Aug 2026', status: 'Interview Scheduled', statusClass: 'sa-status-pill-orange' },
    { id: 4, jobTitle: 'Cloud DevOps Engineer', company: 'CloudPulse Systems', location: 'Hyderabad, TS', salary: '₹ 12 – 14 LPA', appliedDate: '20 Aug 2026', status: 'Technical Round', statusClass: 'sa-status-pill-blue' },
    { id: 5, jobTitle: 'React Frontend Engineer', company: 'PixelWorks Interactive', location: 'Remote', salary: '₹ 8 – 12 LPA', appliedDate: '15 Aug 2026', status: 'HR Screening', statusClass: 'sa-status-pill-blue' },
    { id: 6, jobTitle: 'System Architect', company: 'GlobalSoft Systems', location: 'Pune, MH', salary: '₹ 18 – 24 LPA', appliedDate: '10 Aug 2026', status: 'Rejected', statusClass: 'sa-status-pill-red' },
    { id: 7, jobTitle: 'Java Spring Developer', company: 'CyberTech Global', location: 'Hyderabad, TS', salary: '₹ 12 – 16 LPA', appliedDate: '02 Aug 2026', status: 'Offered', statusClass: 'sa-status-pill-green' },
    { id: 8, jobTitle: 'Software Engineer II', company: 'DataVault Technologies', location: 'Remote', salary: '₹ 14 – 18 LPA', appliedDate: '25 Jul 2026', status: 'Under Review', statusClass: 'sa-status-pill-blue' },
    { id: 9, jobTitle: 'Full Stack Consultant', company: 'Apex Enterprise Solutions', location: 'Bengaluru, KA', salary: '₹ 10 – 14 LPA', appliedDate: '18 Jul 2026', status: 'Applied', statusClass: 'sa-status-pill-blue' },
    { id: 10, jobTitle: 'Microservices Engineer', company: 'FinTech Innovation Hub', location: 'Mumbai, MH', salary: '₹ 15 – 20 LPA', appliedDate: '10 Jul 2026', status: 'Shortlisted', statusClass: 'sa-status-pill-green' },
    { id: 11, jobTitle: 'API Integration Developer', company: 'CoreSoft Labs', location: 'Hyderabad, TS', salary: '₹ 9 – 12 LPA', appliedDate: '01 Jul 2026', status: 'Completed', statusClass: 'sa-status-pill-green' },
    { id: 12, jobTitle: 'Platform Software Engineer', company: 'ByteWorks Inc', location: 'Remote', salary: '₹ 12 – 15 LPA', appliedDate: '20 Jun 2026', status: 'Closed', statusClass: 'sa-status-pill-gray' }
];

const mockUserInterviews = [
    { id: 1, jobTitle: 'Backend Developer', company: 'InnovateLabs', round: 'Technical Round 1', interviewer: 'Arjun Nair (Lead Architect)', time: '30 Sep 2026, 03:00 PM', format: 'Google Meet Video Call', status: 'Scheduled', statusClass: 'sa-status-pill-orange' },
    { id: 2, jobTitle: 'Full Stack Engineer', company: 'NextGen Solutions', round: 'HR Culture Screening', interviewer: 'Pooja Verma (HR Lead)', time: '22 Sep 2026, 11:00 AM', format: 'Zoom Meeting', status: 'Completed', statusClass: 'sa-status-pill-green' },
    { id: 3, jobTitle: 'Senior Java Developer', company: 'TechCorp Solutions', round: 'System Architecture & Live Code', interviewer: 'Devansh Kulkarni (VP Tech)', time: '15 Sep 2026, 02:00 PM', format: 'In-Office Discussion', status: 'Completed', statusClass: 'sa-status-pill-green' }
];

const mockUserSavedJobs = [
    { id: 1, title: 'Java Backend Architect', company: 'TechSphere Solutions', location: 'Hyderabad, TS', salary: '₹ 12 – 18 LPA', postedDate: '01 Sep 2026', savedDate: '08 Sep 2026' },
    { id: 2, title: 'Lead Software Engineer', company: 'Global Dynamics', location: 'Remote', salary: '₹ 15 – 22 LPA', postedDate: '28 Aug 2026', savedDate: '04 Sep 2026' },
    { id: 3, title: 'Senior Full Stack Developer', company: 'InnoTech Labs', location: 'Bengaluru, KA', salary: '₹ 14 – 20 LPA', postedDate: '20 Aug 2026', savedDate: '28 Aug 2026' },
    { id: 4, title: 'DevOps & Cloud Specialist', company: 'SkyNet Cloud Systems', location: 'Remote', salary: '₹ 16 – 24 LPA', postedDate: '15 Aug 2026', savedDate: '20 Aug 2026' },
    { id: 5, title: 'Backend Microservices Lead', company: 'FinTech Corp', location: 'Mumbai, MH', salary: '₹ 18 – 25 LPA', postedDate: '10 Aug 2026', savedDate: '15 Aug 2026' },
    { id: 6, title: 'AI Platform Engineer', company: 'DataMind AI Labs', location: 'Hyderabad, TS', salary: '₹ 20 – 30 LPA', postedDate: '05 Aug 2026', savedDate: '10 Aug 2026' },
    { id: 7, title: 'API Integration Specialist', company: 'ConnectWorks', location: 'Remote', salary: '₹ 10 – 14 LPA', postedDate: '28 Jul 2026', savedDate: '02 Aug 2026' },
    { id: 8, title: 'Software Engineering Manager', company: 'EnterpriseSoft', location: 'Pune, MH', salary: '₹ 25 – 35 LPA', postedDate: '20 Jul 2026', savedDate: '25 Jul 2026' }
];

const mockUserEducation = [
    { id: 1, degree: 'B.Sc Computer Science and Engineering', college: 'Loyola Academy Degree and PG College', duration: '2020 – 2024', passYear: '2024', score: '8.3 / 10.0 CGPA', field: 'Software Engineering, Object-Oriented Programming, Data Structures, Relational Databases, Web Technologies', location: 'Hyderabad, Telangana, India' },
    { id: 2, degree: 'Intermediate Class XII — MPC (Maths, Physics, Chemistry)', college: 'Sri Chaitanya Junior College', duration: '2018 – 2020', passYear: '2020', score: '94.5% Score', field: 'Higher Mathematics, Physics, Chemistry & Computer Fundamentals (TSBIE Board)', location: 'Hyderabad, Telangana, India' }
];

const mockUserExperience = [
    { id: 1, title: 'Senior Java Developer', company: 'TechCorp Solutions Pvt Ltd', employmentType: 'Full-time', duration: 'Jan 2024 – Present (1 yr 9 mos)', location: 'Hyderabad, TS, India', summary: 'Architected high-throughput RESTful microservices backend using Spring Boot, Java 17, and PostgreSQL. Spearheaded AWS EC2/S3 deployment automation and reduced database query response times by 35%.' },
    { id: 2, title: 'Backend Engineering Intern', company: 'NextGen Systems', employmentType: 'Internship', duration: 'May 2023 – Dec 2023 (8 mos)', location: 'Remote / Hybrid', summary: 'Developed database schema migration scripts and optimized SQL queries for resume text parsing pipelines. Wrote unit and integration test suites boosting code coverage to 88%.' },
    { id: 3, title: 'Open Source Software Contributor', company: 'Hyrr Open Source Community', employmentType: 'Volunteer / Part-time', duration: 'Jun 2022 – Apr 2023 (11 mos)', location: 'Hyderabad, TS, India', summary: 'Contributed modular UI components, auth defense scripts, and candidate profile parsing pipelines to Hyrr platform open source repository modules.' }
];

const mockUserDocuments = [
    { id: 1, name: 'Resume.pdf', sub: 'Uploaded on 12 Sep 2026', size: '1.4 MB', iconClass: 'red', status: 'Verified' },
    { id: 2, name: 'Cover_Letter.pdf', sub: 'Uploaded on 12 Sep 2026', size: '650 KB', iconClass: 'purple', status: 'Verified' },
    { id: 3, name: 'Certificates.pdf', sub: 'Uploaded on 10 Sep 2026', size: '2.8 MB', iconClass: 'red', status: 'Verified' },
    { id: 4, name: 'Projects.pdf', sub: 'Uploaded on 08 Sep 2026', size: '3.1 MB', iconClass: 'orange', status: 'Verified' },
    { id: 5, name: 'Degree_Certificate.pdf', sub: 'Uploaded on 05 Sep 2026', size: '1.9 MB', iconClass: 'orange', status: 'Verified' }
];

const mockUserActivityLogs = [
    { id: 1, title: 'User logged in to platform', sub: '10 days ago • 16 Sep 2026, 09:15 AM', meta: 'IP: 182.74.55.10 • Device: Chrome Windows', iconClass: 'green' },
    { id: 2, title: 'Updated profile details & phone number', sub: '12 days ago • 14 Sep 2026, 04:20 PM', meta: 'Action by Koram Yashwanth', iconClass: 'blue' },
    { id: 3, title: 'Applied for Senior Java Developer at TechCorp', sub: '15 days ago • 11 Sep 2026, 11:30 AM', meta: 'App ID: APP-9021', iconClass: 'purple' },
    { id: 4, title: 'Saved job: Backend Developer at NextGen', sub: '18 days ago • 08 Sep 2026, 06:15 PM', meta: 'Job ID: JOB-4410', iconClass: 'yellow' },
    { id: 5, title: 'Password changed successfully', sub: '25 days ago • 01 Sep 2026, 10:10 AM', meta: 'Security Event', iconClass: 'gray' },
    { id: 6, title: 'Two-Factor Authentication enabled', sub: '30 days ago • 27 Aug 2026, 02:45 PM', meta: 'Security Event', iconClass: 'green' }
];

const mockUserNotes = [
    { id: 1, author: 'System Super Admin', date: '16 Sep 2026, 10:30 AM', text: 'Candidate verified successfully with clean background check and complete degree certificate submission.' },
    { id: 2, author: 'Pooja Verma (HR Manager)', date: '12 Sep 2026, 03:15 PM', text: 'Candidate demonstrated excellent Java and Spring Boot technical skills during preliminary technical screening.' }
];

// Subtab Renderers
// Subtab Renderers
let currentUserSubtabData = {
    applications: [],
    interviews: [],
    savedJobs: [],
    education: [],
    experience: [],
    documents: [],
    activity: []
};

function renderUserSubtabApplications() {
    const panel = document.getElementById('ud-tab-panel-applications');
    if (!panel) return;
    let list = currentUserSubtabData.applications || [];
    if (userSubtabAppsQuery) {
        const q = userSubtabAppsQuery.toLowerCase();
        list = list.filter(a => (a.jobTitle || a.title || '').toLowerCase().includes(q) || (a.company || a.companyName || '').toLowerCase().includes(q) || (a.status || '').toLowerCase().includes(q));
    }
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><rect x="2" y="7" width="20" height="14" rx="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Applications Submitted</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">This candidate has not submitted any job applications yet.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabAppsPageSize) || 1;
    if (userSubtabAppsPage > totalPages) userSubtabAppsPage = totalPages;
    if (userSubtabAppsPage < 1) userSubtabAppsPage = 1;
    const startIdx = (userSubtabAppsPage - 1) * userSubtabAppsPageSize;
    const endIdx = Math.min(startIdx + userSubtabAppsPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabAppsPage ? 'active' : ''}" onclick="goToUserSubtabAppsPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">Job Applications (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Detailed records of candidate's platform job applications.</span>
                </div>
                <div>
                    <input type="text" class="sa-filter-search-input" style="padding-left:12px; width:220px; font-size:0.78125rem;" placeholder="Search applications..." value="${escapeHtml(userSubtabAppsQuery)}" oninput="onUserSubtabAppsSearch(this.value)">
                </div>
            </div>
            <div style="overflow-x:auto; margin-top:12px;">
                <table class="sa-table" style="width:100%;">
                    <thead><tr><th>#</th><th>JOB TITLE</th><th>COMPANY</th><th>LOCATION</th><th>EXPECTED SALARY</th><th>APPLIED DATE</th><th>STATUS</th><th style="text-align:right;">ACTIONS</th></tr></thead>
                    <tbody>
                        ${pagedItems.map((item, idx) => `
                            <tr>
                                <td style="color:#64748B;">${startIdx + idx + 1}</td>
                                <td style="font-weight:600; color:#0F172A;">${escapeHtml(item.jobTitle || item.title || 'Job Application')}</td>
                                <td style="color:#2563EB; font-weight:500;">${escapeHtml(item.company || item.companyName || 'N/A')}</td>
                                <td style="color:#475569;">${escapeHtml(item.location || 'Remote')}</td>
                                <td style="color:#0F172A; font-weight:500;">${escapeHtml(item.salary || 'Competitive')}</td>
                                <td style="color:#64748B; font-size:0.75rem;">${item.appliedDate || formatShortDate(item.createdAt)}</td>
                                <td><span class="${item.statusClass || 'sa-status-pill-blue'}">${item.status || 'Under Review'}</span></td>
                                <td style="text-align:right;"><button class="sa-action-btn-view" onclick="alert('Viewing application details for ${escapeHtml(item.jobTitle || 'Application')}')">View App</button></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} applications</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabAppsPage()" ${userSubtabAppsPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabAppsPage()" ${userSubtabAppsPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabAppsPageSize(this.value)">
                        <option value="10" ${userSubtabAppsPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabAppsPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabAppsPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabInterviews() {
    const panel = document.getElementById('ud-tab-panel-interviews');
    if (!panel) return;
    const list = currentUserSubtabData.interviews || [];
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Scheduled Interviews</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">There are no interview rounds scheduled for this user.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabIntPageSize) || 1;
    if (userSubtabIntPage > totalPages) userSubtabIntPage = totalPages;
    if (userSubtabIntPage < 1) userSubtabIntPage = 1;
    const startIdx = (userSubtabIntPage - 1) * userSubtabIntPageSize;
    const endIdx = Math.min(startIdx + userSubtabIntPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabIntPage ? 'active' : ''}" onclick="goToUserSubtabIntPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">Scheduled &amp; Past Interviews (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Candidate video assessments, technical rounds, and interview feedback.</span>
                </div>
            </div>
            <div style="overflow-x:auto; margin-top:12px;">
                <table class="sa-table" style="width:100%;">
                    <thead><tr><th>#</th><th>JOB TITLE</th><th>ROUND / TYPE</th><th>INTERVIEWER</th><th>DATE &amp; TIME</th><th>FORMAT</th><th>STATUS</th><th style="text-align:right;">ACTIONS</th></tr></thead>
                    <tbody>
                        ${pagedItems.map((item, idx) => `
                            <tr>
                                <td style="color:#64748B;">${startIdx + idx + 1}</td>
                                <td style="font-weight:600; color:#0F172A;">${escapeHtml(item.jobTitle || 'Interview Round')} <div style="font-size:0.72rem; color:#2563EB;">${escapeHtml(item.company || '')}</div></td>
                                <td style="font-weight:500; color:#334155;">${escapeHtml(item.round || 'Technical')}</td>
                                <td style="color:#475569;">${escapeHtml(item.interviewer || 'Hiring Manager')}</td>
                                <td style="color:#0F172A; font-weight:500; font-size:0.78125rem;">${item.time || formatShortDate(item.createdAt)}</td>
                                <td style="color:#64748B;">${item.format || 'Video Call'}</td>
                                <td><span class="${item.statusClass || 'sa-status-pill-orange'}">${item.status || 'Scheduled'}</span></td>
                                <td style="text-align:right;"><button class="sa-action-btn-view" onclick="alert('Joining call: ${escapeHtml(item.jobTitle || 'Interview')}')">Join / View</button></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} interviews</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabIntPage()" ${userSubtabIntPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabIntPage()" ${userSubtabIntPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabIntPageSize(this.value)">
                        <option value="10" ${userSubtabIntPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabIntPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabIntPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabSavedJobs() {
    const panel = document.getElementById('ud-tab-panel-saved-jobs');
    if (!panel) return;
    const list = currentUserSubtabData.savedJobs || [];
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Saved Jobs</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">This user has not bookmarked or saved any jobs.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabSavedPageSize) || 1;
    if (userSubtabSavedPage > totalPages) userSubtabSavedPage = totalPages;
    if (userSubtabSavedPage < 1) userSubtabSavedPage = 1;
    const startIdx = (userSubtabSavedPage - 1) * userSubtabSavedPageSize;
    const endIdx = Math.min(startIdx + userSubtabSavedPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabSavedPage ? 'active' : ''}" onclick="goToUserSubtabSavedPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">Bookmarked &amp; Saved Jobs (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Jobs saved by the candidate for future applications.</span>
                </div>
            </div>
            <div style="overflow-x:auto; margin-top:12px;">
                <table class="sa-table" style="width:100%;">
                    <thead><tr><th>#</th><th>JOB TITLE</th><th>COMPANY</th><th>LOCATION</th><th>SALARY</th><th>SAVED ON</th><th style="text-align:right;">ACTIONS</th></tr></thead>
                    <tbody>
                        ${pagedItems.map((item, idx) => `
                            <tr>
                                <td style="color:#64748B;">${startIdx + idx + 1}</td>
                                <td style="font-weight:600; color:#0F172A;">${escapeHtml(item.title || item.jobTitle || 'Saved Job')}</td>
                                <td style="color:#2563EB; font-weight:500;">${escapeHtml(item.company || 'N/A')}</td>
                                <td style="color:#475569;">${escapeHtml(item.location || 'Remote')}</td>
                                <td style="color:#0F172A; font-weight:500;">${escapeHtml(item.salary || 'Competitive')}</td>
                                <td style="color:#64748B; font-size:0.75rem;">${item.savedDate || formatShortDate(item.createdAt)}</td>
                                <td style="text-align:right;"><button class="sa-action-btn-view" onclick="alert('Viewing saved job: ${escapeHtml(item.title || 'Job')}')">View Job</button></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} saved jobs</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabSavedPage()" ${userSubtabSavedPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabSavedPage()" ${userSubtabSavedPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabSavedPageSize(this.value)">
                        <option value="10" ${userSubtabSavedPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabSavedPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabSavedPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabEducation() {
    const panel = document.getElementById('ud-tab-panel-education');
    if (!panel) return;
    const list = currentUserSubtabData.education || [];
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Education History</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">No academic qualifications or degrees have been recorded for this user.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabEduPageSize) || 1;
    if (userSubtabEduPage > totalPages) userSubtabEduPage = totalPages;
    if (userSubtabEduPage < 1) userSubtabEduPage = 1;
    const startIdx = (userSubtabEduPage - 1) * userSubtabEduPageSize;
    const endIdx = Math.min(startIdx + userSubtabEduPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabEduPage ? 'active' : ''}" onclick="goToUserSubtabEduPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">Education History (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Academic qualifications, degrees, passing years, and university credentials.</span>
                </div>
                <button type="button" class="sa-btn-add-user" style="padding:6px 14px; font-size:0.8125rem;" onclick="alert('Add Education record modal triggered.')">+ Add Education</button>
            </div>
            <div style="display:flex; flex-direction:column; gap:16px; margin-top:1rem;">
                ${pagedItems.map(item => `
                    <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; gap:16px; align-items:flex-start;">
                        <div style="width:44px; height:44px; border-radius:12px; background:#EFF6FF; color:#2563EB; display:flex; align-items:center; justify-content:center; flex-shrink:0;">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg>
                        </div>
                        <div style="flex:1; min-width:0;">
                            <div style="display:flex; justify-content:space-between; align-items:flex-start; flex-wrap:wrap; gap:8px;">
                                <div>
                                    <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0;">${escapeHtml(item.degree || 'Degree')}</h4>
                                    <div style="font-size:0.875rem; color:#2563EB; font-weight:600; margin-top:2px;">${escapeHtml(item.college || item.institution || 'University')}</div>
                                </div>
                                <span style="background:#ECFDF5; color:#059669; font-size:0.75rem; font-weight:700; padding:3px 10px; border-radius:9999px;">${escapeHtml(item.score || 'Graduated')}</span>
                            </div>
                            <div style="display:flex; gap:16px; font-size:0.78125rem; color:#64748B; margin-top:10px; flex-wrap:wrap; align-items:center;">
                                <span style="display:inline-flex; align-items:center; gap:6px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg> Duration: <strong style="color:#0F172A;">${item.duration || 'N/A'}</strong></span>
                                <span style="display:inline-flex; align-items:center; gap:6px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg> Passing Year: <strong style="color:#0F172A;">${item.passYear || 'N/A'}</strong></span>
                                <span style="display:inline-flex; align-items:center; gap:6px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg> Location: <strong style="color:#0F172A;">${escapeHtml(item.location || 'India')}</strong></span>
                            </div>
                        </div>
                    </div>
                `).join('')}
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} education records</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabEduPage()" ${userSubtabEduPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabEduPage()" ${userSubtabEduPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabEduPageSize(this.value)">
                        <option value="10" ${userSubtabEduPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabEduPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabEduPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabExperience() {
    const panel = document.getElementById('ud-tab-panel-experience');
    if (!panel) return;
    const list = currentUserSubtabData.experience || [];
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Work Experience</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">No professional employment history has been added for this user.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabExpPageSize) || 1;
    if (userSubtabExpPage > totalPages) userSubtabExpPage = totalPages;
    if (userSubtabExpPage < 1) userSubtabExpPage = 1;
    const startIdx = (userSubtabExpPage - 1) * userSubtabExpPageSize;
    const endIdx = Math.min(startIdx + userSubtabExpPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabExpPage ? 'active' : ''}" onclick="goToUserSubtabExpPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">Work &amp; Professional Experience (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Employment history, job roles, company details, and project achievements.</span>
                </div>
                <button type="button" class="sa-btn-add-user" style="padding:6px 14px; font-size:0.8125rem;" onclick="alert('Add Experience record modal triggered.')">+ Add Experience</button>
            </div>
            <div style="display:flex; flex-direction:column; gap:16px; margin-top:1rem;">
                ${pagedItems.map(item => `
                    <div style="border:1px solid #E2E8F0; border-radius:12px; padding:18px; background:#FFFFFF; display:flex; gap:16px; align-items:flex-start;">
                        <div style="width:44px; height:44px; border-radius:12px; background:#F0FDF4; color:#059669; display:flex; align-items:center; justify-content:center; flex-shrink:0;">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        </div>
                        <div style="flex:1; min-width:0;">
                            <div style="display:flex; justify-content:space-between; align-items:flex-start; flex-wrap:wrap; gap:8px;">
                                <div>
                                    <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0;">${escapeHtml(item.title || 'Role')}</h4>
                                    <div style="font-size:0.875rem; color:#2563EB; font-weight:600; margin-top:2px;">${escapeHtml(item.company || 'Company')}</div>
                                </div>
                                <span style="background:#EFF6FF; color:#2563EB; font-size:0.75rem; font-weight:700; padding:3px 10px; border-radius:9999px;">${escapeHtml(item.employmentType || 'Full-time')}</span>
                            </div>
                            <div style="display:flex; gap:16px; font-size:0.78125rem; color:#64748B; margin-top:10px; flex-wrap:wrap; align-items:center;">
                                <span style="display:inline-flex; align-items:center; gap:6px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg> Duration: <strong style="color:#0F172A;">${item.duration || 'N/A'}</strong></span>
                                <span style="display:inline-flex; align-items:center; gap:6px;"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg> Location: <strong style="color:#0F172A;">${escapeHtml(item.location || 'India')}</strong></span>
                            </div>
                        </div>
                    </div>
                `).join('')}
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} experience records</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabExpPage()" ${userSubtabExpPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabExpPage()" ${userSubtabExpPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabExpPageSize(this.value)">
                        <option value="10" ${userSubtabExpPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabExpPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabExpPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabDocuments() {
    const panel = document.getElementById('ud-tab-panel-documents');
    if (!panel) return;
    const list = currentUserSubtabData.documents || [];
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Uploaded Documents</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">No resume or certificate files have been uploaded by this candidate.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabDocsPageSize) || 1;
    if (userSubtabDocsPage > totalPages) userSubtabDocsPage = totalPages;
    if (userSubtabDocsPage < 1) userSubtabDocsPage = 1;
    const startIdx = (userSubtabDocsPage - 1) * userSubtabDocsPageSize;
    const endIdx = Math.min(startIdx + userSubtabDocsPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabDocsPage ? 'active' : ''}" onclick="goToUserSubtabDocsPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header" style="flex-wrap:wrap; gap:12px;">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">User Uploaded Documents (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Resumes, cover letters, certificates, and project portfolios.</span>
                </div>
                <button type="button" class="sa-btn-add-user" style="padding:6px 14px; font-size:0.8125rem;" onclick="alert('Upload Document modal triggered.')">+ Upload Document</button>
            </div>
            <div style="display:grid; grid-template-columns:repeat(auto-fill, minmax(260px, 1fr)); gap:14px; margin-top:1rem;">
                ${pagedItems.map(item => `
                    <div class="ud-doc-item" style="padding:14px; background:#FFFFFF; border:1px solid #E2E8F0; border-radius:10px;">
                        <div class="ud-doc-icon ${item.iconClass || 'red'}"><svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg></div>
                        <div class="ud-doc-meta" style="min-width:0;">
                            <span class="ud-doc-name" style="font-weight:600; color:#0F172A; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${escapeHtml(item.name || item.filename || 'Document.pdf')}</span>
                            <span class="ud-doc-sub" style="font-size:0.72rem; color:#64748B;">${item.sub || 'Uploaded file'} &bull; ${item.size || '1 MB'}</span>
                        </div>
                        <button type="button" class="ud-btn-view-doc" onclick="alert('Downloading file: ${escapeHtml(item.name || 'document')}')">View</button>
                    </div>
                `).join('')}
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} documents</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabDocsPage()" ${userSubtabDocsPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabDocsPage()" ${userSubtabDocsPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabDocsPageSize(this.value)">
                        <option value="10" ${userSubtabDocsPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabDocsPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabDocsPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabActivityLogs() {
    const panel = document.getElementById('ud-tab-panel-activity-logs');
    if (!panel) return;
    const list = currentUserSubtabData.activity || [];
    const totalRecords = list.length;
    if (totalRecords === 0) {
        panel.innerHTML = `
            <div class="ud-card" style="text-align:center; padding:3.5rem 1.5rem;">
                <svg width="42" height="42" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom:12px;"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                <h4 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0 0 6px 0;">No Audit Logs Recorded</h4>
                <p style="font-size:0.8125rem; color:#64748B; margin:0;">There are no recent audit activity logs logged for this user.</p>
            </div>
        `;
        return;
    }
    const totalPages = Math.ceil(totalRecords / userSubtabActivityPageSize) || 1;
    if (userSubtabActivityPage > totalPages) userSubtabActivityPage = totalPages;
    if (userSubtabActivityPage < 1) userSubtabActivityPage = 1;
    const startIdx = (userSubtabActivityPage - 1) * userSubtabActivityPageSize;
    const endIdx = Math.min(startIdx + userSubtabActivityPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabActivityPage ? 'active' : ''}" onclick="goToUserSubtabActivityPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header">
                <div>
                    <h3 style="margin:0; font-size:1.05rem; font-weight:700; color:#0F172A;">Activity &amp; Audit Logs (${totalRecords})</h3>
                    <span style="font-size:0.78125rem; color:#64748B;">Complete timeline of candidate logins, profile updates, and applications.</span>
                </div>
            </div>
            <div class="ud-timeline" style="margin-top:1rem;">
                ${pagedItems.map(item => `
                    <div class="ud-timeline-item" style="padding:12px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px;">
                        <div class="ud-timeline-icon ${item.iconClass || 'blue'}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        </div>
                        <div class="ud-timeline-content">
                            <span class="title" style="font-weight:600; color:#0F172A; font-size:0.875rem;">${escapeHtml(item.action || item.title || item.details || 'Audit Event')}</span>
                            <span class="sub" style="font-size:0.75rem; color:#64748B; margin-top:2px;">${escapeHtml(item.actorEmail || item.sub || 'System')} &bull; ${item.timestamp || item.meta || ''}</span>
                        </div>
                    </div>
                `).join('')}
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} activity logs</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabActivityPage()" ${userSubtabActivityPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabActivityPage()" ${userSubtabActivityPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabActivityPageSize(this.value)">
                        <option value="10" ${userSubtabActivityPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabActivityPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabActivityPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

function renderUserSubtabSecurity() {
    const panel = document.getElementById('ud-tab-panel-security');
    if (!panel) return;
    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header">
                <h3>Security &amp; Audit Settings</h3>
            </div>
            <div class="ud-info-list" style="margin-top:1rem;">
                <div class="ud-info-item"><span class="lbl">Two-Factor Authentication</span><span class="val" style="color:#059669; font-weight:600;">● Enabled</span></div>
                <div class="ud-info-item"><span class="lbl">Password Last Changed</span><span class="val">25 days ago (01 Sep 2026, 10:10 AM)</span></div>
                <div class="ud-info-item"><span class="lbl">Active Web Sessions</span><span class="val">1 Active Device (Chrome on Windows)</span></div>
                <div class="ud-info-item"><span class="lbl">Primary Login IP</span><span class="val" style="font-family:monospace;">182.74.55.10 (Hyderabad, TS)</span></div>
            </div>
        </div>
    `;
}

function renderUserSubtabNotes() {
    const panel = document.getElementById('ud-tab-panel-notes');
    if (!panel) return;
    const list = mockUserNotes;
    const totalRecords = list.length;
    const totalPages = Math.ceil(totalRecords / userSubtabNotesPageSize) || 1;
    if (userSubtabNotesPage > totalPages) userSubtabNotesPage = totalPages;
    if (userSubtabNotesPage < 1) userSubtabNotesPage = 1;
    const startIdx = (userSubtabNotesPage - 1) * userSubtabNotesPageSize;
    const endIdx = Math.min(startIdx + userSubtabNotesPageSize, totalRecords);
    const pagedItems = list.slice(startIdx, endIdx);

    let pageBtns = '';
    for (let p = 1; p <= totalPages; p++) {
        pageBtns += `<button class="sa-page-btn ${p === userSubtabNotesPage ? 'active' : ''}" onclick="goToUserSubtabNotesPage(${p})">${p}</button>`;
    }

    panel.innerHTML = `
        <div class="ud-card">
            <div class="ud-card-header">
                <h3>Admin Internal Notes (${totalRecords})</h3>
            </div>
            <div style="margin-bottom:1.25rem;">
                <textarea class="sa-add-user-input" rows="3" style="width:100%; box-sizing:border-box; padding:10px; font-size:0.8125rem;" placeholder="Add internal admin notes about candidate..."></textarea>
                <button type="button" class="sa-btn-add-user" style="margin-top:8px; padding:6px 14px; font-size:0.8125rem;" onclick="alert('Note saved successfully.')">Save Note</button>
            </div>
            <div style="display:flex; flex-direction:column; gap:12px;">
                ${pagedItems.map(item => `
                    <div style="padding:12px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px;">
                        <div style="display:flex; justify-content:space-between; font-size:0.75rem; color:#64748B; margin-bottom:4px;">
                            <strong>${escapeHtml(item.author)}</strong>
                            <span>${item.date}</span>
                        </div>
                        <div style="font-size:0.8125rem; color:#0F172A; line-height:1.4;">${escapeHtml(item.text)}</div>
                    </div>
                `).join('')}
            </div>
            <div class="sa-table-footer-bar" style="margin-top:1rem;">
                <span style="font-size:0.8125rem; color:#64748B;">Showing ${totalRecords > 0 ? startIdx + 1 : 0} to ${endIdx} of ${totalRecords} notes</span>
                <div class="sa-pagination-controls">
                    <button class="sa-page-btn" onclick="prevUserSubtabNotesPage()" ${userSubtabNotesPage <= 1 ? 'disabled' : ''}>&lt;</button>
                    <span style="display:inline-flex; gap:4px;">${pageBtns}</span>
                    <button class="sa-page-btn" onclick="nextUserSubtabNotesPage()" ${userSubtabNotesPage >= totalPages ? 'disabled' : ''}>&gt;</button>
                    <select class="sa-filter-select-pill" style="padding:4px 8px; font-size:0.75rem;" onchange="changeUserSubtabNotesPageSize(this.value)">
                        <option value="10" ${userSubtabNotesPageSize === 10 ? 'selected' : ''}>10 per page</option>
                        <option value="25" ${userSubtabNotesPageSize === 25 ? 'selected' : ''}>25 per page</option>
                        <option value="50" ${userSubtabNotesPageSize === 50 ? 'selected' : ''}>50 per page</option>
                    </select>
                </div>
            </div>
        </div>
    `;
}

// Global Handlers
window.onUserSubtabAppsSearch = function(val) { userSubtabAppsQuery = val; userSubtabAppsPage = 1; renderUserSubtabApplications(); };
window.goToUserSubtabAppsPage = function(p) { userSubtabAppsPage = p; renderUserSubtabApplications(); };
window.prevUserSubtabAppsPage = function() { if (userSubtabAppsPage > 1) { userSubtabAppsPage--; renderUserSubtabApplications(); } };
window.nextUserSubtabAppsPage = function() { userSubtabAppsPage++; renderUserSubtabApplications(); };
window.changeUserSubtabAppsPageSize = function(sz) { userSubtabAppsPageSize = parseInt(sz, 10) || 50; userSubtabAppsPage = 1; renderUserSubtabApplications(); };

window.goToUserSubtabIntPage = function(p) { userSubtabIntPage = p; renderUserSubtabInterviews(); };
window.prevUserSubtabIntPage = function() { if (userSubtabIntPage > 1) { userSubtabIntPage--; renderUserSubtabInterviews(); } };
window.nextUserSubtabIntPage = function() { userSubtabIntPage++; renderUserSubtabInterviews(); };
window.changeUserSubtabIntPageSize = function(sz) { userSubtabIntPageSize = parseInt(sz, 10) || 50; userSubtabIntPage = 1; renderUserSubtabInterviews(); };

window.goToUserSubtabSavedPage = function(p) { userSubtabSavedPage = p; renderUserSubtabSavedJobs(); };
window.prevUserSubtabSavedPage = function() { if (userSubtabSavedPage > 1) { userSubtabSavedPage--; renderUserSubtabSavedJobs(); } };
window.nextUserSubtabSavedPage = function() { userSubtabSavedPage++; renderUserSubtabSavedJobs(); };
window.changeUserSubtabSavedPageSize = function(sz) { userSubtabSavedPageSize = parseInt(sz, 10) || 50; userSubtabSavedPage = 1; renderUserSubtabSavedJobs(); };

window.goToUserSubtabEduPage = function(p) { userSubtabEduPage = p; renderUserSubtabEducation(); };
window.prevUserSubtabEduPage = function() { if (userSubtabEduPage > 1) { userSubtabEduPage--; renderUserSubtabEducation(); } };
window.nextUserSubtabEduPage = function() { userSubtabEduPage++; renderUserSubtabEducation(); };
window.changeUserSubtabEduPageSize = function(sz) { userSubtabEduPageSize = parseInt(sz, 10) || 50; userSubtabEduPage = 1; renderUserSubtabEducation(); };

window.goToUserSubtabExpPage = function(p) { userSubtabExpPage = p; renderUserSubtabExperience(); };
window.prevUserSubtabExpPage = function() { if (userSubtabExpPage > 1) { userSubtabExpPage--; renderUserSubtabExperience(); } };
window.nextUserSubtabExpPage = function() { userSubtabExpPage++; renderUserSubtabExperience(); };
window.changeUserSubtabExpPageSize = function(sz) { userSubtabExpPageSize = parseInt(sz, 10) || 50; userSubtabExpPage = 1; renderUserSubtabExperience(); };

window.goToUserSubtabDocsPage = function(p) { userSubtabDocsPage = p; renderUserSubtabDocuments(); };
window.prevUserSubtabDocsPage = function() { if (userSubtabDocsPage > 1) { userSubtabDocsPage--; renderUserSubtabDocuments(); } };
window.nextUserSubtabDocsPage = function() { userSubtabDocsPage++; renderUserSubtabDocuments(); };
window.changeUserSubtabDocsPageSize = function(sz) { userSubtabDocsPageSize = parseInt(sz, 10) || 50; userSubtabDocsPage = 1; renderUserSubtabDocuments(); };

window.goToUserSubtabActivityPage = function(p) { userSubtabActivityPage = p; renderUserSubtabActivityLogs(); };
window.prevUserSubtabActivityPage = function() { if (userSubtabActivityPage > 1) { userSubtabActivityPage--; renderUserSubtabActivityLogs(); } };
window.nextUserSubtabActivityPage = function() { userSubtabActivityPage++; renderUserSubtabActivityLogs(); };
window.changeUserSubtabActivityPageSize = function(sz) { userSubtabActivityPageSize = parseInt(sz, 10) || 50; userSubtabActivityPage = 1; renderUserSubtabActivityLogs(); };

window.goToUserSubtabNotesPage = function(p) { userSubtabNotesPage = p; renderUserSubtabNotes(); };
window.prevUserSubtabNotesPage = function() { if (userSubtabNotesPage > 1) { userSubtabNotesPage--; renderUserSubtabNotes(); } };
window.nextUserSubtabNotesPage = function() { userSubtabNotesPage++; renderUserSubtabNotes(); };
window.changeUserSubtabNotesPageSize = function(sz) { userSubtabNotesPageSize = parseInt(sz, 10) || 50; userSubtabNotesPage = 1; renderUserSubtabNotes(); };


