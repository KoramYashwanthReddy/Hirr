import { adminRolesPermissionsApi } from './api.js';

if (typeof window !== 'undefined') window.__rpModuleLoaded = true;

const EMBEDDED_RP_HTML = `<div class="rp-view-wrapper">
    <!-- TOP HEADER ROW -->
    <div class="rp-header-row">
        <div>
            <div class="rp-category-tag">ROLES & PERMISSIONS</div>
            <h1 class="rp-title">Roles & Permissions</h1>
            <p class="rp-subtitle">Manage user roles, permissions, and access control across the platform.</p>
        </div>
        <div class="rp-header-actions">
            <button type="button" class="rp-btn-outline" id="rp-btn-toggle-select" onclick="window.toggleRpBulkSelectMode()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                <span id="rp-select-btn-text">Select Rows</span>
            </button>
            <button type="button" class="rp-btn-outline" onclick="window.exportRpData()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                <span>Export</span>
            </button>
            <button type="button" class="rp-btn-outline" onclick="window.openRpMatrixModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>
                <span>Permission Matrix</span>
            </button>
            <button type="button" class="rp-btn-primary" onclick="window.openRpCreateRoleModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                <span>+ Create Role</span>
            </button>
        </div>
    </div>

    <!-- 4 KPI STAT CARDS ROW -->
    <div class="rp-kpi-grid-4">
        <!-- Stat 1: Total Roles -->
        <div class="rp-kpi-card">
            <div class="rp-kpi-top">
                <div class="rp-kpi-icon-box blue">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                </div>
                <div class="rp-kpi-content">
                    <span class="rp-kpi-label">Total Roles</span>
                    <span class="rp-kpi-num" id="rp-stat-roles">12</span>
                </div>
            </div>
            <div class="rp-kpi-bottom">
                <span class="rp-trend-up">↑ +20% <span class="rp-trend-sub">from last month</span></span>
            </div>
        </div>

        <!-- Stat 2: Total Permissions -->
        <div class="rp-kpi-card">
            <div class="rp-kpi-top">
                <div class="rp-kpi-icon-box green">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                </div>
                <div class="rp-kpi-content">
                    <span class="rp-kpi-label">Total Permissions</span>
                    <span class="rp-kpi-num" id="rp-stat-permissions">148</span>
                </div>
            </div>
            <div class="rp-kpi-bottom">
                <span class="rp-trend-up">↑ +8% <span class="rp-trend-sub">from last month</span></span>
            </div>
        </div>

        <!-- Stat 3: Active Users -->
        <div class="rp-kpi-card">
            <div class="rp-kpi-top">
                <div class="rp-kpi-icon-box purple">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                </div>
                <div class="rp-kpi-content">
                    <span class="rp-kpi-label">Active Users</span>
                    <span class="rp-kpi-num" id="rp-stat-active-users">1,248</span>
                </div>
            </div>
            <div class="rp-kpi-bottom">
                <span class="rp-trend-up">↑ +12% <span class="rp-trend-sub">from last month</span></span>
            </div>
        </div>

        <!-- Stat 4: Pending Access Requests -->
        <div class="rp-kpi-card">
            <div class="rp-kpi-top">
                <div class="rp-kpi-icon-box orange">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                </div>
                <div class="rp-kpi-content">
                    <span class="rp-kpi-label">Pending Access Requests</span>
                    <span class="rp-kpi-num" id="rp-stat-requests">7</span>
                </div>
            </div>
            <div class="rp-kpi-bottom">
                <span class="rp-trend-down">↓ -30% <span class="rp-trend-sub">from last month</span></span>
            </div>
        </div>
    </div>

    <!-- TABS BAR -->
    <div class="rp-tabs-bar">
        <button type="button" class="rp-tab-btn active" onclick="window.switchRpTab(this, 'roles')">Roles</button>
        <button type="button" class="rp-tab-btn" onclick="window.switchRpTab(this, 'permissions')">Permissions</button>
        <button type="button" class="rp-tab-btn" onclick="window.switchRpTab(this, 'user-access')">User Access</button>
        <button type="button" class="rp-tab-btn" onclick="window.switchRpTab(this, 'access-requests')">Access Requests</button>
        <button type="button" class="rp-tab-btn" onclick="window.switchRpTab(this, 'audit-log')">Audit Log</button>
    </div>

    <!-- TAB 1: ROLES -->
    <div class="rp-tab-pane active" id="rp-tab-roles">
        <!-- FILTERS CARD -->
        <div class="rp-filter-card">
            <div class="rp-search-box">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <input type="text" id="rp-search-input" placeholder="Search roles by name or description..." onkeyup="window.filterRpTable()">
            </div>
            <div class="rp-filter-group">
                <select id="rp-filter-status" class="rp-select" onchange="window.filterRpTable()">
                    <option value="all">All Statuses</option>
                    <option value="active">Active</option>
                    <option value="inactive">Inactive</option>
                </select>
            </div>
            <div class="rp-filter-group">
                <select id="rp-filter-type" class="rp-select" onchange="window.filterRpTable()">
                    <option value="all">All Role Types</option>
                    <option value="system">System</option>
                    <option value="custom">Custom</option>
                </select>
            </div>
            <div class="rp-filter-actions">
                <button type="button" class="rp-btn-apply" onclick="window.filterRpTable()">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
                    <span>Apply Filters</span>
                </button>
                <button type="button" class="rp-btn-reset" onclick="window.resetRpFilters()">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 4v6h-6"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                    <span>Reset</span>
                </button>
            </div>
        </div>

        <!-- MAIN FULL-WIDTH TABLE GRID -->
        <div class="rp-main-grid">
            <!-- ROLES TABLE CARD -->
            <div class="rp-table-card">
                <!-- FLOATING BULK ACTION BAR -->
                <div class="rp-bulk-bar" id="rp-bulk-bar" style="display: none;">
                    <div class="rp-bulk-info">
                        <span class="rp-bulk-badge" id="rp-bulk-count">0</span>
                        <span class="rp-bulk-label" id="rp-bulk-label">roles selected</span>
                    </div>
                    <div class="rp-bulk-actions">
                        <button type="button" class="rp-bulk-btn success" onclick="window.bulkActivateRpRoles()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                            <span>Activate</span>
                        </button>
                        <button type="button" class="rp-bulk-btn warning" onclick="window.bulkDeactivateRpRoles()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                            <span>Deactivate</span>
                        </button>
                        <button type="button" class="rp-bulk-btn danger" onclick="window.bulkDeleteRpRoles()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            <span>Delete</span>
                        </button>
                        <button type="button" class="rp-bulk-btn outline" onclick="window.exportSelectedRpRoles()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                            <span>Export</span>
                        </button>
                        <button type="button" class="rp-bulk-btn-close" onclick="window.clearRpSelections()">Deselect All</button>
                    </div>
                </div>

                <div class="rp-table-wrapper">
                    <table class="rp-table" id="rp-roles-table">
                        <thead>
                            <tr>
                                <th class="rp-col-cb" style="width: 38px;"><input type="checkbox" id="rp-select-all" onclick="window.toggleRpSelectAll(this)"></th>
                                <th>ROLE NAME</th>
                                <th>DESCRIPTION</th>
                                <th>USERS</th>
                                <th>PERMISSIONS</th>
                                <th>TYPE</th>
                                <th>STATUS</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody id="rp-table-tbody">
                            <!-- Table Rows dynamically initialized -->
                        </tbody>
                    </table>
                </div>

                <!-- BOTTOM PAGINATION BAR -->
                <div class="rp-table-top-bar" style="border-top: 1px solid #E2E8F0; border-bottom: none; background: #FAFAFA; border-bottom-left-radius: 12px; border-bottom-right-radius: 12px;">
                    <span class="rp-rows-count" id="rp-showing-count">Showing 1–10 of 12 roles</span>
                    <div class="rp-pagination-controls">
                        <label>Rows per page</label>
                        <select class="rp-select-sm" id="rp-page-size-select" onchange="window.changeRpPageSize && window.changeRpPageSize(this.value)">
                            <option value="10" selected>10</option>
                            <option value="25">25</option>
                            <option value="50">50</option>
                        </select>
                        <div class="rp-page-btn-group" id="rp-page-btn-group">
                            <button type="button" class="rp-page-btn" disabled>‹</button>
                            <button type="button" class="rp-page-btn active">1</button>
                            <button type="button" class="rp-page-btn">2</button>
                            <button type="button" class="rp-page-btn">›</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- TAB 2: PERMISSIONS -->
    <div class="rp-tab-pane" id="rp-tab-permissions" style="display: none;">
        <div class="rp-filter-card">
            <div class="rp-search-box">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <input type="text" placeholder="Search permissions by key or module...">
            </div>
            <div class="rp-filter-group">
                <select class="rp-select">
                    <option value="all">All Modules</option>
                    <option value="users">User Management</option>
                    <option value="billing">Billing & Subscriptions</option>
                    <option value="company">Company Management</option>
                    <option value="automation">Automation</option>
                    <option value="security">Security</option>
                </select>
            </div>
            <div class="rp-filter-actions">
                <button type="button" class="rp-btn-apply"><span>Apply Filters</span></button>
                <button type="button" class="rp-btn-reset"><span>Reset</span></button>
            </div>
        </div>

        <div class="rp-main-grid">
            <div class="rp-table-card">
                <div class="rp-table-wrapper">
                    <table class="rp-table">
                        <thead>
                            <tr>
                                <th>MODULE / CATEGORY</th>
                                <th>PERMISSION NAME</th>
                                <th>KEY / CODE</th>
                                <th>DESCRIPTION</th>
                                <th>ACCESS LEVEL</th>
                                <th>ROLES ASSIGNED</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">User Management</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">View Users Directory</span></td>
                                <td><code>users.read</code></td>
                                <td style="color:#64748B;">Ability to view all user profiles and platform directory</td>
                                <td><span class="rp-status-pill active">Read Only</span></td>
                                <td>8 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">User Management</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">Manage Users & Roles</span></td>
                                <td><code>users.write</code></td>
                                <td style="color:#64748B;">Create, edit, suspend, and delete user accounts</td>
                                <td><span class="rp-status-pill active" style="background:#EFF6FF; color:#2563EB;">Full Control</span></td>
                                <td>3 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">Billing</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">View Subscriptions</span></td>
                                <td><code>billing.read</code></td>
                                <td style="color:#64748B;">View platform subscriptions, plans, and revenue metrics</td>
                                <td><span class="rp-status-pill active">Read Only</span></td>
                                <td>5 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">Billing</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">Manage Gateways & Refunds</span></td>
                                <td><code>billing.manage</code></td>
                                <td style="color:#64748B;">Configure payment gateways, issue refunds, edit pricing</td>
                                <td><span class="rp-status-pill active" style="background:#EFF6FF; color:#2563EB;">Full Control</span></td>
                                <td>2 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">Company Management</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">Register & Verify Companies</span></td>
                                <td><code>company.manage</code></td>
                                <td style="color:#64748B;">Onboard new enterprise accounts and verify domains</td>
                                <td><span class="rp-status-pill active" style="background:#FEF3C7; color:#D97706;">Write</span></td>
                                <td>4 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">Automation</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">Workflow Engine Admin</span></td>
                                <td><code>automation.admin</code></td>
                                <td style="color:#64748B;">Configure system automation rules and webhooks</td>
                                <td><span class="rp-status-pill active" style="background:#F3E8FF; color:#7C3AED;">Admin</span></td>
                                <td>2 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                            <tr>
                                <td><span style="font-weight:600; color:#0F172A;">Security</span></td>
                                <td><span style="font-weight:700; color:#2563EB;">Audit Log Access</span></td>
                                <td><code>security.audit</code></td>
                                <td style="color:#64748B;">View system audit logs, security events, and compliance</td>
                                <td><span class="rp-status-pill active" style="background:#E0F2FE; color:#0369A1;">Audit</span></td>
                                <td>4 Roles</td>
                                <td><button type="button" class="bs-btn-view">View</button></td>
                            </tr>
                        </tbody>
                    </table>
                </div>

                <div class="rp-table-top-bar" style="border-top: 1px solid #E2E8F0; border-bottom: none; background: #FAFAFA; border-bottom-left-radius: 12px; border-bottom-right-radius: 12px;">
                    <span class="rp-rows-count">Showing 1–7 of 148 permissions</span>
                    <div class="rp-pagination-controls">
                        <label>Rows per page</label>
                        <select class="rp-select-sm"><option value="10" selected>10</option></select>
                        <div class="rp-page-btn-group">
                            <button type="button" class="rp-page-btn" disabled>‹</button>
                            <button type="button" class="rp-page-btn active">1</button>
                            <button type="button" class="rp-page-btn">2</button>
                            <button type="button" class="rp-page-btn">›</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- TAB 3: USER ACCESS -->
    <div class="rp-tab-pane" id="rp-tab-user-access" style="display: none;">
        <div class="rp-filter-card">
            <div class="rp-search-box">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <input type="text" placeholder="Search user access by name or email...">
            </div>
            <div class="rp-filter-group">
                <select class="rp-select">
                    <option value="all">All Roles</option>
                    <option value="super-admin">Super Admin</option>
                    <option value="admin">Admin</option>
                    <option value="hr">HR Manager</option>
                </select>
            </div>
            <div class="rp-filter-actions">
                <button type="button" class="rp-btn-apply"><span>Apply Filters</span></button>
            </div>
        </div>

        <div class="rp-main-grid">
            <div class="rp-table-card">
                <div class="rp-table-wrapper">
                    <table class="rp-table">
                        <thead>
                            <tr>
                                <th>USER</th>
                                <th>EMAIL</th>
                                <th>PRIMARY ROLE</th>
                                <th>ADDITIONAL ROLES</th>
                                <th>DEPT / SCOPE</th>
                                <th>STATUS</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td><div style="font-weight:700; color:#0F172A;">Koram Charanya (KC)</div></td>
                                <td><code>admin@hyrr.com</code></td>
                                <td><span class="rp-type-badge system">Super Admin</span></td>
                                <td>Billing Manager</td>
                                <td>Platform Wide</td>
                                <td><span class="rp-status-pill active">• Active</span></td>
                                <td><button type="button" class="bs-btn-view">Manage Access</button></td>
                            </tr>
                            <tr>
                                <td><div style="font-weight:700; color:#0F172A;">Sarah Jenkins (SJ)</div></td>
                                <td><code>s.jenkins@technova.com</code></td>
                                <td><span class="rp-type-badge system">Admin</span></td>
                                <td>None</td>
                                <td>TechNova Solutions</td>
                                <td><span class="rp-status-pill active">• Active</span></td>
                                <td><button type="button" class="bs-btn-view">Manage Access</button></td>
                            </tr>
                            <tr>
                                <td><div style="font-weight:700; color:#0F172A;">David Miller (DM)</div></td>
                                <td><code>d.miller@acme.com</code></td>
                                <td><span class="rp-type-badge custom">HR Manager</span></td>
                                <td>Interviewer</td>
                                <td>Acme Corp</td>
                                <td><span class="rp-status-pill active">• Active</span></td>
                                <td><button type="button" class="bs-btn-view">Manage Access</button></td>
                            </tr>
                            <tr>
                                <td><div style="font-weight:700; color:#0F172A;">Elena Rostova (ER)</div></td>
                                <td><code>elena@globallogistics.com</code></td>
                                <td><span class="rp-type-badge custom">Billing Manager</span></td>
                                <td>Analyst</td>
                                <td>GlobalLogistics</td>
                                <td><span class="rp-status-pill active">• Active</span></td>
                                <td><button type="button" class="bs-btn-view">Manage Access</button></td>
                            </tr>
                            <tr>
                                <td><div style="font-weight:700; color:#0F172A;">Marcus Chen (MC)</div></td>
                                <td><code>m.chen@cloudscale.io</code></td>
                                <td><span class="rp-type-badge custom">Interviewer</span></td>
                                <td>None</td>
                                <td>CloudScale Labs</td>
                                <td><span class="rp-status-pill active">• Active</span></td>
                                <td><button type="button" class="bs-btn-view">Manage Access</button></td>
                            </tr>
                        </tbody>
                    </table>
                </div>

                <div class="rp-table-top-bar" style="border-top: 1px solid #E2E8F0; border-bottom: none; background: #FAFAFA; border-bottom-left-radius: 12px; border-bottom-right-radius: 12px;">
                    <span class="rp-rows-count">Showing 1–5 of 1,248 active user accesses</span>
                    <div class="rp-pagination-controls">
                        <label>Rows per page</label>
                        <select class="rp-select-sm"><option value="10" selected>10</option></select>
                        <div class="rp-page-btn-group">
                            <button type="button" class="rp-page-btn" disabled>‹</button>
                            <button type="button" class="rp-page-btn active">1</button>
                            <button type="button" class="rp-page-btn">2</button>
                            <button type="button" class="rp-page-btn">›</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- TAB 4: ACCESS REQUESTS -->
    <div class="rp-tab-pane" id="rp-tab-access-requests" style="display: none;">
        <div class="rp-filter-card">
            <div class="rp-search-box">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <input type="text" placeholder="Search access requests...">
            </div>
            <div class="rp-filter-group">
                <select class="rp-select">
                    <option value="all">All Statuses</option>
                    <option value="pending">Pending</option>
                    <option value="approved">Approved</option>
                    <option value="rejected">Rejected</option>
                </select>
            </div>
        </div>

        <div class="rp-main-grid">
            <div class="rp-table-card">
                <div class="rp-table-wrapper">
                    <table class="rp-table">
                        <thead>
                            <tr>
                                <th>REQUEST ID</th>
                                <th>REQUESTER</th>
                                <th>REQUESTED ROLE</th>
                                <th>JUSTIFICATION</th>
                                <th>DATE</th>
                                <th>STATUS</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td><code>REQ-1042</code></td>
                                <td><span style="font-weight:700; color:#0F172A;">Alex Rivera</span> (Developer)</td>
                                <td><span class="rp-type-badge custom">Automation Engine Admin</span></td>
                                <td style="color:#64748B;">Need access to debug webhook retries for Stripe integration</td>
                                <td>Oct 24, 2024</td>
                                <td><span class="rp-status-pill pending" style="background:#FEF3C7; color:#B45309;">PENDING</span></td>
                                <td>
                                    <button type="button" class="bs-btn-view" style="background:#DCFCE7; color:#15803D; border-color:#86EFAC;">Approve</button>
                                    <button type="button" class="bs-btn-view" style="background:#FEE2E2; color:#B91C1C; border-color:#FCA5A5;">Reject</button>
                                </td>
                            </tr>
                            <tr>
                                <td><code>REQ-1041</code></td>
                                <td><span style="font-weight:700; color:#0F172A;">Priya Sharma</span> (Finance)</td>
                                <td><span class="rp-type-badge custom">Billing Manager</span></td>
                                <td style="color:#64748B;">Quarterly audit reporting requirements</td>
                                <td>Oct 22, 2024</td>
                                <td><span class="rp-status-pill active">• APPROVED</span></td>
                                <td><button type="button" class="bs-btn-view">View Details</button></td>
                            </tr>
                            <tr>
                                <td><code>REQ-1040</code></td>
                                <td><span style="font-weight:700; color:#0F172A;">James Wilson</span> (Support)</td>
                                <td><span class="rp-type-badge custom">Security Auditor</span></td>
                                <td style="color:#64748B;">Customer data compliance inspection</td>
                                <td>Oct 20, 2024</td>
                                <td><span class="rp-status-pill cancelled" style="background:#FEE2E2; color:#B91C1C;">REJECTED</span></td>
                                <td><button type="button" class="bs-btn-view">View Details</button></td>
                            </tr>
                            <tr>
                                <td><code>REQ-1039</code></td>
                                <td><span style="font-weight:700; color:#0F172A;">Mei Ling</span> (Recruiter)</td>
                                <td><span class="rp-type-badge custom">HR Manager</span></td>
                                <td style="color:#64748B;">Promoted to lead talent partner</td>
                                <td>Oct 18, 2024</td>
                                <td><span class="rp-status-pill active">• APPROVED</span></td>
                                <td><button type="button" class="bs-btn-view">View Details</button></td>
                            </tr>
                        </tbody>
                    </table>
                </div>

                <div class="rp-table-top-bar" style="border-top: 1px solid #E2E8F0; border-bottom: none; background: #FAFAFA; border-bottom-left-radius: 12px; border-bottom-right-radius: 12px;">
                    <span class="rp-rows-count">Showing 1–4 of 7 access requests</span>
                    <div class="rp-pagination-controls">
                        <label>Rows per page</label>
                        <select class="rp-select-sm"><option value="10" selected>10</option></select>
                        <div class="rp-page-btn-group">
                            <button type="button" class="rp-page-btn" disabled>‹</button>
                            <button type="button" class="rp-page-btn active">1</button>
                            <button type="button" class="rp-page-btn">›</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- TAB 5: AUDIT LOG -->
    <div class="rp-tab-pane" id="rp-tab-audit-log" style="display: none;">
        <div class="rp-filter-card">
            <div class="rp-search-box">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <input type="text" placeholder="Search audit logs by actor or event...">
            </div>
        </div>

        <div class="rp-main-grid">
            <div class="rp-table-card">
                <div class="rp-table-wrapper">
                    <table class="rp-table">
                        <thead>
                            <tr>
                                <th>TIMESTAMP</th>
                                <th>ACTOR</th>
                                <th>ACTION / EVENT</th>
                                <th>TARGET ROLE / USER</th>
                                <th>IP ADDRESS</th>
                                <th>STATUS</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td>Oct 26, 2024 10:42 AM</td>
                                <td><span style="font-weight:700; color:#0F172A;">Koram Charanya</span> (Admin)</td>
                                <td><span style="font-weight:600; color:#2563EB;">Role Created: Recruiter</span></td>
                                <td>Recruiter (RECRUITER)</td>
                                <td><code>192.168.1.1</code></td>
                                <td><span class="rp-status-pill active">SUCCESS</span></td>
                            </tr>
                            <tr>
                                <td>Oct 25, 2024 04:15 PM</td>
                                <td><span style="font-weight:700; color:#0F172A;">System Automation</span></td>
                                <td><span style="font-weight:600; color:#2563EB;">Permissions Granted: billing.read</span></td>
                                <td>Analyst</td>
                                <td><code>10.0.0.4</code></td>
                                <td><span class="rp-status-pill active">SUCCESS</span></td>
                            </tr>
                            <tr>
                                <td>Oct 24, 2024 02:30 PM</td>
                                <td><span style="font-weight:700; color:#0F172A;">Sarah Jenkins</span></td>
                                <td><span style="font-weight:600; color:#2563EB;">User Role Changed: DM -&gt; HR Manager</span></td>
                                <td>David Miller</td>
                                <td><code>172.16.0.12</code></td>
                                <td><span class="rp-status-pill active">SUCCESS</span></td>
                            </tr>
                            <tr>
                                <td>Oct 22, 2024 09:10 AM</td>
                                <td><span style="font-weight:700; color:#0F172A;">Koram Charanya</span> (Admin)</td>
                                <td><span style="font-weight:600; color:#2563EB;">Access Request Approved: REQ-1041</span></td>
                                <td>Priya Sharma</td>
                                <td><code>192.168.1.1</code></td>
                                <td><span class="rp-status-pill active">SUCCESS</span></td>
                            </tr>
                        </tbody>
                    </table>
                </div>

                <div class="rp-table-top-bar" style="border-top: 1px solid #E2E8F0; border-bottom: none; background: #FAFAFA; border-bottom-left-radius: 12px; border-bottom-right-radius: 12px;">
                    <span class="rp-rows-count">Showing 1–4 of 542 audit logs</span>
                    <div class="rp-pagination-controls">
                        <label>Rows per page</label>
                        <select class="rp-select-sm"><option value="10" selected>10</option></select>
                        <div class="rp-page-btn-group">
                            <button type="button" class="rp-page-btn" disabled>‹</button>
                            <button type="button" class="rp-page-btn active">1</button>
                            <button type="button" class="rp-page-btn">2</button>
                            <button type="button" class="rp-page-btn">›</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>

<!-- ROLE VIEW DETAIL POP-UP MODAL OVERLAY -->
<div class="um-modal-overlay" id="rp-modal-view-role" style="display:none;" onclick="window.closeUmModal('rp-modal-view-role')">
    <div class="bs-modal-card-pop" onclick="event.stopPropagation()">
        <!-- MODAL HEADER -->
        <div class="bs-modal-pop-header">
            <div class="bs-modal-pop-header-left">
                <div class="rp-detail-avatar red" id="rp-pop-avatar">SA</div>
                <div>
                    <div class="bs-pop-title-row">
                        <h3 class="bs-pop-company-name" id="rp-pop-role-name">Super Admin</h3>
                        <span class="rp-status-pill active" id="rp-pop-status-pill">• Active</span>
                    </div>
                    <p class="bs-pop-meta" id="rp-pop-role-desc">Full access to all system features and settings</p>
                </div>
            </div>
            <button type="button" class="ae-close-btn" onclick="window.closeUmModal('rp-modal-view-role')">&times;</button>
        </div>

        <!-- MODAL SUB-TABS -->
        <div class="rp-sub-tabs" style="padding: 12px 24px 0 24px; background: #F8FAFC; border-bottom: 1px solid #E2E8F0;">
            <button type="button" class="rp-sub-tab active" onclick="window.switchRpPopSubTab(this, 'pop-overview')">Overview</button>
            <button type="button" class="rp-sub-tab" onclick="window.switchRpPopSubTab(this, 'pop-permissions')">Permissions</button>
            <button type="button" class="rp-sub-tab" onclick="window.switchRpPopSubTab(this, 'pop-users')">Assigned Users</button>
            <button type="button" class="rp-sub-tab" onclick="window.switchRpPopSubTab(this, 'pop-activity')">Activity Audit</button>
        </div>

        <!-- MODAL BODY CONTENT -->
        <div class="bs-modal-pop-body" style="padding: 24px; max-height: 520px; overflow-y: auto;">
            <!-- TAB 1: OVERVIEW -->
            <div class="rp-pop-tab-content" id="rp-pop-tab-overview">
                <div class="rp-detail-section">
                    <div class="rp-sec-header">
                        <h4 class="rp-sec-title">Role Information</h4>
                        <a href="javascript:void(0)" class="rp-link" onclick="window.editRpRole()">Edit Role ›</a>
                    </div>
                    <div class="rp-info-grid">
                        <div class="rp-info-item"><span class="lbl">Role Name</span><span class="val bold" id="rp-pop-dt-name">Super Admin</span></div>
                        <div class="rp-info-item full-width"><span class="lbl">Description</span><span class="val" id="rp-pop-dt-desc">Full access to all system features and settings</span></div>
                        <div class="rp-info-item"><span class="lbl">Role Type</span><span class="val" id="rp-pop-dt-type">System Role</span></div>
                        <div class="rp-info-item"><span class="lbl">Created On</span><span class="val" id="rp-pop-dt-created">Jan 15, 2024</span></div>
                        <div class="rp-info-item"><span class="lbl">Last Updated</span><span class="val" id="rp-pop-dt-updated">Sep 10, 2024</span></div>
                        <div class="rp-info-item"><span class="lbl">Created By</span><span class="val" id="rp-pop-dt-by">System</span></div>
                        <div class="rp-info-item"><span class="lbl">Status</span><span class="rp-status-pill active" id="rp-pop-dt-status">• Active</span></div>
                    </div>
                </div>

                <!-- QUICK STATS -->
                <div class="rp-detail-section" style="margin-top: 20px;">
                    <h4 class="rp-sec-title">Role Metrics & Capabilities</h4>
                    <div class="rp-quick-stats-grid">
                        <div class="rp-qs-card">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                            <div>
                                <span class="num" id="rp-pop-qs-users">4</span>
                                <span class="lbl">Users Assigned</span>
                            </div>
                        </div>
                        <div class="rp-qs-card">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#8B5CF6" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                            <div>
                                <span class="num" id="rp-pop-qs-perms">148</span>
                                <span class="lbl">Permissions</span>
                            </div>
                        </div>
                        <div class="rp-qs-card">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#0D9488" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>
                            <div>
                                <span class="num" id="rp-pop-qs-modules">32</span>
                                <span class="lbl">Modules</span>
                            </div>
                        </div>
                        <div class="rp-qs-card">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#D97706" stroke-width="2"><path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/></svg>
                            <div>
                                <span class="num" id="rp-pop-qs-api">12</span>
                                <span class="lbl">API Access</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- TAB 2: PERMISSIONS -->
            <div class="rp-pop-tab-content" id="rp-pop-tab-permissions" style="display:none;">
                <div class="rp-detail-section">
                    <h4 class="rp-sec-title">Configured Module Permissions</h4>
                    <div style="display:flex; flex-wrap:wrap; gap:8px; margin-top:10px;">
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">User Management: Full Access</span>
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">Billing & Subscriptions: Manage</span>
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">Applications Audit: Audit & Approve</span>
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">Automation Engine: Admin</span>
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">Security Center: Root Level</span>
                    </div>
                </div>
            </div>

            <!-- TAB 3: USERS -->
            <div class="rp-pop-tab-content" id="rp-pop-tab-users" style="display:none;">
                <div class="rp-detail-section">
                    <h4 class="rp-sec-title">Users Assigned to this Role</h4>
                    <div class="rp-activity-list" style="margin-top:10px;">
                        <div class="rp-act-item"><span class="dot blue"></span><div class="content"><span class="title">Admin User (admin@careertrack.com)</span><span class="time">Primary Super Admin</span></div></div>
                        <div class="rp-act-item"><span class="dot green"></span><div class="content"><span class="title">Sarah Jenkins (s.jenkins@careertrack.com)</span><span class="time">Lead Systems Admin</span></div></div>
                    </div>
                </div>
            </div>

            <!-- TAB 4: ACTIVITY -->
            <div class="rp-pop-tab-content" id="rp-pop-tab-activity" style="display:none;">
                <div class="rp-detail-section">
                    <h4 class="rp-sec-title">Audit Log Trail</h4>
                    <div class="rp-activity-list">
                        <div class="rp-act-item"><span class="dot red"></span><div class="content"><span class="title">Permission updated: Manage Users</span><span class="time">2 hours ago</span></div></div>
                        <div class="rp-act-item"><span class="dot blue"></span><div class="content"><span class="title">User assigned: John Doe</span><span class="time">1 day ago</span></div></div>
                        <div class="rp-act-item"><span class="dot yellow"></span><div class="content"><span class="title">Role settings modified</span><span class="time">3 days ago</span></div></div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>`;

export const sampleRpRoles = [
    {
        id: "ROLE-001",
        name: "Super Admin",
        iconClass: "red",
        iconSymbol: "SA",
        description: "Full access to all system features and settings",
        users: 4,
        permissions: 148,
        type: "System",
        status: "Active",
        roleType: "System Role",
        createdOn: "Jan 15, 2024",
        lastUpdated: "Sep 10, 2024",
        createdBy: "System",
        modules: 32,
        apiAccess: 12
    },
    {
        id: "ROLE-002",
        name: "Admin",
        iconClass: "blue",
        iconSymbol: "AD",
        description: "Administrative access to most features",
        users: 18,
        permissions: 120,
        type: "System",
        status: "Active",
        roleType: "System Role",
        createdOn: "Jan 18, 2024",
        lastUpdated: "Sep 08, 2024",
        createdBy: "System",
        modules: 28,
        apiAccess: 10
    },
    {
        id: "ROLE-003",
        name: "HR Manager",
        iconClass: "purple",
        iconSymbol: "HR",
        description: "Manage recruitment, candidates and interviews",
        users: 24,
        permissions: 86,
        type: "Custom",
        status: "Active",
        roleType: "Custom Role",
        createdOn: "Feb 02, 2024",
        lastUpdated: "Sep 01, 2024",
        createdBy: "Admin User",
        modules: 18,
        apiAccess: 6
    },
    {
        id: "ROLE-004",
        name: "Interviewer",
        iconClass: "green",
        iconSymbol: "IN",
        description: "Conduct and manage interviews",
        users: 56,
        permissions: 42,
        type: "Custom",
        status: "Active",
        roleType: "Custom Role",
        createdOn: "Feb 10, 2024",
        lastUpdated: "Aug 25, 2024",
        createdBy: "HR Manager",
        modules: 12,
        apiAccess: 4
    },
    {
        id: "ROLE-005",
        name: "Analyst",
        iconClass: "orange",
        iconSymbol: "AN",
        description: "View reports and analytics",
        users: 32,
        permissions: 38,
        type: "Custom",
        status: "Active",
        roleType: "Custom Role",
        createdOn: "Mar 01, 2024",
        lastUpdated: "Aug 15, 2024",
        createdBy: "Admin User",
        modules: 10,
        apiAccess: 4
    },
    {
        id: "ROLE-006",
        name: "Billing Manager",
        iconClass: "pink",
        iconSymbol: "BM",
        description: "Manage subscriptions and billing",
        users: 8,
        permissions: 54,
        type: "Custom",
        status: "Active",
        roleType: "Custom Role",
        createdOn: "Mar 12, 2024",
        lastUpdated: "Sep 05, 2024",
        createdBy: "Super Admin",
        modules: 14,
        apiAccess: 8
    },
    {
        id: "ROLE-007",
        name: "System Operator",
        iconClass: "dark",
        iconSymbol: "SO",
        description: "Monitor system health and operations",
        users: 12,
        permissions: 46,
        type: "System",
        status: "Active",
        roleType: "System Role",
        createdOn: "Apr 05, 2024",
        lastUpdated: "Aug 30, 2024",
        createdBy: "System",
        modules: 16,
        apiAccess: 12
    },
    {
        id: "ROLE-008",
        name: "Security Auditor",
        iconClass: "teal",
        iconSymbol: "SE",
        description: "Access audit logs and security information",
        users: 6,
        permissions: 40,
        type: "Custom",
        status: "Active",
        roleType: "Custom Role",
        createdOn: "May 10, 2024",
        lastUpdated: "Aug 20, 2024",
        createdBy: "Super Admin",
        modules: 14,
        apiAccess: 6
    },
    {
        id: "ROLE-009",
        name: "Support Agent",
        iconClass: "yellow",
        iconSymbol: "SU",
        description: "Handle support tickets and feedback",
        users: 14,
        permissions: 28,
        type: "Custom",
        status: "Active",
        roleType: "Custom Role",
        createdOn: "Jun 01, 2024",
        lastUpdated: "Jul 18, 2024",
        createdBy: "HR Manager",
        modules: 8,
        apiAccess: 2
    },
    {
        id: "ROLE-010",
        name: "Read Only",
        iconClass: "lightblue",
        iconSymbol: "RO",
        description: "View-only access to basic information",
        users: 28,
        permissions: 12,
        type: "System",
        status: "Active",
        roleType: "System Role",
        createdOn: "Jan 15, 2024",
        lastUpdated: "Jun 10, 2024",
        createdBy: "System",
        modules: 6,
        apiAccess: 1
    }
];

let selectedRpRoleId = "ROLE-001";
let isBulkSelectActive = false;
let selectedRoleIds = new Set();

export function loadRolesPermissionsView() {
    const viewContainer = document.getElementById('view-roles-permissions');
    if (viewContainer && (!viewContainer.children || viewContainer.children.length === 0)) {
        viewContainer.innerHTML = EMBEDDED_RP_HTML;
    }

    renderRpTable(sampleRpRoles);
    selectRpRow(selectedRpRoleId);
}

export function toggleRpBulkSelectMode() {
    isBulkSelectActive = !isBulkSelectActive;
    const tableCard = document.querySelector('.rp-table-card');
    const btn = document.getElementById('rp-btn-toggle-select');
    const btnText = document.getElementById('rp-select-btn-text');

    if (tableCard) {
        tableCard.classList.toggle('rp-bulk-active', isBulkSelectActive);
    }
    if (btn) {
        btn.classList.toggle('active', isBulkSelectActive);
    }
    if (btnText) {
        btnText.textContent = isBulkSelectActive ? 'Cancel Selection' : 'Select Rows';
    }

    if (!isBulkSelectActive) {
        clearRpSelections();
    }
}

export function renderRpTable(items) {
    const tbody = document.getElementById('rp-table-tbody');
    const showingCount = document.getElementById('rp-showing-count');
    if (!tbody) return;

    if (showingCount) {
        showingCount.textContent = `Showing 1–${items.length} of ${sampleRpRoles.length} roles`;
    }

    if (items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: #64748B;">No roles match the selected filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map(item => {
        const isChecked = selectedRoleIds.has(item.id) ? 'checked' : '';
        const isSelected = item.id === selectedRpRoleId || selectedRoleIds.has(item.id) ? 'selected' : '';
        const typeClass = item.type.toLowerCase();
        const statusClass = item.status.toLowerCase();

        return `
            <tr class="${isSelected}" onclick="window.openRpViewRoleModal('${item.id}')">
                <td class="rp-col-cb" onclick="event.stopPropagation()">
                    <input type="checkbox" class="rp-row-cb" data-role-id="${item.id}" ${isChecked} onchange="window.toggleRpRowSelection('${item.id}', this, event)">
                </td>
                <td>
                    <div class="rp-role-cell">
                        <div class="rp-role-icon ${item.iconClass}">${item.iconSymbol}</div>
                        <span class="rp-role-name">${item.name}</span>
                    </div>
                </td>
                <td><span class="rp-desc-text" title="${item.description}">${item.description}</span></td>
                <td>${item.users}</td>
                <td>${item.permissions}</td>
                <td><span class="rp-type-badge ${typeClass}">${item.type}</span></td>
                <td><span class="rp-status-pill ${statusClass}">• ${item.status}</span></td>
                <td>
                    <div class="rp-action-cell">
                        <button type="button" class="rp-btn-view" onclick="event.stopPropagation(); window.openRpViewRoleModal('${item.id}')">View</button>
                        <button type="button" class="rp-btn-more" onclick="event.stopPropagation(); if (window.showToast) window.showToast('Actions for ' + '${item.name}')" title="More options" aria-label="More options"><svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="1.5"/><circle cx="19" cy="12" r="1.5"/><circle cx="5" cy="12" r="1.5"/></svg></button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    updateRpMasterCheckbox();
    updateRpBulkBar();
}

export function toggleRpRowSelection(roleId, cb, event) {
    if (event) event.stopPropagation();
    if (cb.checked) {
        selectedRoleIds.add(roleId);
    } else {
        selectedRoleIds.delete(roleId);
    }
    updateRpBulkBar();
    updateRpMasterCheckbox();
}

export function toggleRpSelectAll(masterCb) {
    const rowCbs = document.querySelectorAll('#rp-table-tbody .rp-row-cb');
    rowCbs.forEach(cb => {
        cb.checked = masterCb.checked;
        const roleId = cb.getAttribute('data-role-id');
        if (roleId) {
            if (masterCb.checked) selectedRoleIds.add(roleId);
            else selectedRoleIds.delete(roleId);
        }
    });
    updateRpBulkBar();
}

export function updateRpMasterCheckbox() {
    const masterCb = document.getElementById('rp-select-all');
    if (!masterCb) return;
    const rowCbs = Array.from(document.querySelectorAll('#rp-table-tbody .rp-row-cb'));
    if (rowCbs.length === 0) {
        masterCb.checked = false;
        masterCb.indeterminate = false;
        return;
    }
    const checkedCount = rowCbs.filter(cb => cb.checked).length;
    if (checkedCount === 0) {
        masterCb.checked = false;
        masterCb.indeterminate = false;
    } else if (checkedCount === rowCbs.length) {
        masterCb.checked = true;
        masterCb.indeterminate = false;
    } else {
        masterCb.checked = false;
        masterCb.indeterminate = true;
    }
}

export function updateRpBulkBar() {
    const bulkBar = document.getElementById('rp-bulk-bar');
    const countBadge = document.getElementById('rp-bulk-count');
    const countLabel = document.getElementById('rp-bulk-label');

    const count = selectedRoleIds.size;
    if (countBadge) countBadge.textContent = count;
    if (countLabel) countLabel.textContent = count === 1 ? 'role selected' : 'roles selected';

    if (bulkBar) {
        bulkBar.style.display = count > 0 ? 'flex' : 'none';
    }
}

export function clearRpSelections() {
    selectedRoleIds.clear();
    const masterCb = document.getElementById('rp-select-all');
    if (masterCb) {
        masterCb.checked = false;
        masterCb.indeterminate = false;
    }
    const rowCbs = document.querySelectorAll('#rp-table-tbody .rp-row-cb');
    rowCbs.forEach(cb => cb.checked = false);
    updateRpBulkBar();
}

export function bulkActivateRpRoles() {
    if (selectedRoleIds.size === 0) return;
    const count = selectedRoleIds.size;
    sampleRpRoles.forEach(r => {
        if (selectedRoleIds.has(r.id)) r.status = 'Active';
    });
    const msg = `Activated ${count} selected role(s).`;
    if (window.showToast) window.showToast(msg);
    else if (window.showAlToast) window.showAlToast(msg);
    clearRpSelections();
    filterRpTable();
}

export function bulkDeactivateRpRoles() {
    if (selectedRoleIds.size === 0) return;
    const count = selectedRoleIds.size;
    sampleRpRoles.forEach(r => {
        if (selectedRoleIds.has(r.id)) r.status = 'Inactive';
    });
    const msg = `Deactivated ${count} selected role(s).`;
    if (window.showToast) window.showToast(msg);
    else if (window.showAlToast) window.showAlToast(msg);
    clearRpSelections();
    filterRpTable();
}

export function bulkDeleteRpRoles() {
    if (selectedRoleIds.size === 0) return;
    const count = selectedRoleIds.size;
    const updated = sampleRpRoles.filter(r => !selectedRoleIds.has(r.id));
    sampleRpRoles.length = 0;
    sampleRpRoles.push(...updated);
    const msg = `Deleted ${count} selected role(s).`;
    if (window.showToast) window.showToast(msg);
    else if (window.showAlToast) window.showAlToast(msg);
    clearRpSelections();
    filterRpTable();
}

export function exportSelectedRpRoles() {
    if (selectedRoleIds.size === 0) return;
    const count = selectedRoleIds.size;
    const msg = `Exported ${count} selected role(s) to CSV.`;
    if (window.showToast) window.showToast(msg);
    else if (window.showAlToast) window.showAlToast(msg);
}

export function openRpViewRoleModal(roleId) {
    selectRpRow(roleId);
    const item = sampleRpRoles.find(r => r.id === roleId) || sampleRpRoles[0];
    if (!item) return;

    const avatar = document.getElementById('rp-pop-avatar');
    if (avatar) {
        avatar.className = `rp-detail-avatar ${item.iconClass}`;
        avatar.textContent = item.iconSymbol;
    }

    const nameEl = document.getElementById('rp-pop-role-name');
    if (nameEl) nameEl.textContent = item.name;

    const statusPill = document.getElementById('rp-pop-status-pill');
    if (statusPill) {
        statusPill.className = `rp-status-pill ${item.status.toLowerCase()}`;
        statusPill.textContent = `• ${item.status}`;
    }

    const descMeta = document.getElementById('rp-pop-role-desc');
    if (descMeta) descMeta.textContent = item.description;

    const dtName = document.getElementById('rp-pop-dt-name');
    if (dtName) dtName.textContent = item.name;

    const dtDesc = document.getElementById('rp-pop-dt-desc');
    if (dtDesc) dtDesc.textContent = item.description;

    const dtType = document.getElementById('rp-pop-dt-type');
    if (dtType) dtType.textContent = item.roleType;

    const dtCreated = document.getElementById('rp-pop-dt-created');
    if (dtCreated) dtCreated.textContent = item.createdOn;

    const dtUpdated = document.getElementById('rp-pop-dt-updated');
    if (dtUpdated) dtUpdated.textContent = item.lastUpdated;

    const dtBy = document.getElementById('rp-pop-dt-by');
    if (dtBy) dtBy.textContent = item.createdBy;

    const dtStat = document.getElementById('rp-pop-dt-status');
    if (dtStat) {
        dtStat.className = `rp-status-pill ${item.status.toLowerCase()}`;
        dtStat.textContent = `• ${item.status}`;
    }

    const qsUsers = document.getElementById('rp-pop-qs-users');
    if (qsUsers) qsUsers.textContent = item.users;

    const qsPerms = document.getElementById('rp-pop-qs-perms');
    if (qsPerms) qsPerms.textContent = item.permissions;

    const qsModules = document.getElementById('rp-pop-qs-modules');
    if (qsModules) qsModules.textContent = item.modules;

    const qsApi = document.getElementById('rp-pop-qs-api');
    if (qsApi) qsApi.textContent = item.apiAccess;

    if (typeof window.openUmModal === 'function') {
        window.openUmModal('rp-modal-view-role');
    }
}

export function selectRpRow(roleId) {
    selectedRpRoleId = roleId;
    const item = sampleRpRoles.find(r => r.id === roleId) || sampleRpRoles[0];

    const rows = document.querySelectorAll('#rp-roles-table tbody tr');
    rows.forEach(r => r.classList.remove('selected'));
    rows.forEach(r => {
        if (r.querySelector('.rp-role-name')?.textContent === item.name) {
            r.classList.add('selected');
        }
    });
}

export function switchRpTab(btn, tabName) {
    const tabs = document.querySelectorAll('.rp-tabs-bar .rp-tab-btn');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) {
        btn.classList.add('active');
    } else {
        const matchingBtn = Array.from(tabs).find(t => t.getAttribute('onclick')?.includes(`'${tabName}'`));
        if (matchingBtn) matchingBtn.classList.add('active');
    }

    const panes = document.querySelectorAll('.rp-tab-pane');
    panes.forEach(pane => {
        pane.classList.remove('active');
        pane.style.display = 'none';
    });

    const targetPane = document.getElementById(`rp-tab-${tabName}`);
    if (targetPane) {
        targetPane.classList.add('active');
        targetPane.style.display = 'block';
    }

    const toastFn = window.showToast || window.showAlToast || window.aeShowToast;
    if (toastFn) toastFn(`Switched to tab: ${tabName}`, 'info');
}

export function switchRpSubTab(btn, tabName) {
    const tabs = document.querySelectorAll('.rp-sub-tabs .rp-sub-tab');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    if (window.showToast) window.showToast(`Viewing section: ${tabName}`);
}

export function filterRpTable() {
    const searchVal = (document.getElementById('rp-search-input')?.value || '').toLowerCase();
    const statusVal = document.getElementById('rp-filter-status')?.value || 'all';
    const typeVal = document.getElementById('rp-filter-type')?.value || 'all';

    const filtered = sampleRpRoles.filter(item => {
        const matchesSearch = !searchVal || 
            item.name.toLowerCase().includes(searchVal) || 
            item.description.toLowerCase().includes(searchVal);
        
        const matchesStatus = statusVal === 'all' || item.status.toLowerCase() === statusVal;
        const matchesType = typeVal === 'all' || item.type.toLowerCase() === typeVal;

        return matchesSearch && matchesStatus && matchesType;
    });

    renderRpTable(filtered);
}

export function resetRpFilters() {
    const sInput = document.getElementById('rp-search-input');
    if (sInput) sInput.value = '';

    const stFilter = document.getElementById('rp-filter-status');
    if (stFilter) stFilter.value = 'all';

    const tyFilter = document.getElementById('rp-filter-type');
    if (tyFilter) tyFilter.value = 'all';

    renderRpTable(sampleRpRoles);
}

export function exportRpData() {
    if (window.showToast) window.showToast("Exporting roles and permissions data...");
    else if (window.showAlToast) window.showAlToast("Exporting roles and permissions data...");
}

export function openRpMatrixModal() {
    if (window.showToast) window.showToast("Opening Permission Matrix modal...");
}

export function openRpCreateRoleModal() {
    const modal = document.getElementById('rp-modal-create-role');
    const form = document.getElementById('form-rp-create-role');
    if (form) form.reset();

    // Reset defaults
    if (typeof window.selectRpCrType === 'function') window.selectRpCrType('system');
    const charCountEl = document.getElementById('rp-cr-char-count');
    const descEl = document.getElementById('rp-cr-desc');
    if (descEl && charCountEl) {
        charCountEl.textContent = `${descEl.value.length}/500`;
    }

    if (typeof window.rpCrSetStep === 'function') window.rpCrSetStep(1);

    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
}

export function editRpRole() {
    if (window.showToast) window.showToast(`Editing role ${selectedRpRoleId}...`);
}

export function viewAllRpActivity() {
    if (window.showToast) window.showToast("Viewing all activity logs for this role...");
}

/* ==========================================================================
   CREATE NEW ROLE WIZARD MODAL LOGIC (.rp-cr-*)
   ========================================================================== */
let rpCrCurrentStep = 1;

window.rpCrSetStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 4) return;
    rpCrCurrentStep = stepNum;

    for (let i = 1; i <= 4; i++) {
        const stepEl = document.getElementById(`rp-cr-step-${i}`);
        const paneEl = document.getElementById(`rp-cr-pane-${i}`);

        if (stepEl) {
            if (i === stepNum) {
                stepEl.classList.add('active');
                stepEl.classList.remove('completed');
            } else if (i < stepNum) {
                stepEl.classList.remove('active');
                stepEl.classList.add('completed');
            } else {
                stepEl.classList.remove('active', 'completed');
            }
        }

        if (paneEl) {
            if (i === stepNum) {
                paneEl.classList.add('active');
                paneEl.style.display = 'block';
            } else {
                paneEl.classList.remove('active');
                paneEl.style.display = 'none';
            }
        }
    }

    // Update buttons
    const btnBack = document.getElementById('rp-cr-btn-back');
    const btnNext = document.getElementById('rp-cr-btn-next');
    const btnSubmit = document.getElementById('rp-cr-btn-submit');

    if (btnBack) btnBack.style.display = (stepNum > 1) ? 'inline-block' : 'none';
    if (btnNext) btnNext.style.display = (stepNum < 4) ? 'inline-block' : 'none';
    if (btnSubmit) btnSubmit.style.display = (stepNum === 4) ? 'inline-block' : 'none';

    // If on Step 4 (Review), populate review fields
    if (stepNum === 4) {
        window.populateRpCrReview();
    }
};

window.rpCrGoNext = function() {
    if (rpCrCurrentStep < 4) {
        window.rpCrSetStep(rpCrCurrentStep + 1);
    }
};

window.rpCrGoPrev = function() {
    if (rpCrCurrentStep > 1) {
        window.rpCrSetStep(rpCrCurrentStep - 1);
    }
};

window.updateRpCrCharCount = function(textarea) {
    if (!textarea) return;
    const countEl = document.getElementById('rp-cr-char-count');
    if (countEl) countEl.textContent = `${textarea.value.length}/500`;
};

window.selectRpCrType = function(type) {
    const types = ['system', 'custom', 'temporary'];
    types.forEach(t => {
        const labelEl = document.getElementById(`rp-cr-type-card-${t}`);
        const radioEl = labelEl ? labelEl.querySelector('input[type="radio"]') : null;
        const iconBox = labelEl ? labelEl.querySelector('.rp-cr-type-icon-box') : null;
        if (labelEl) {
            if (t === type) {
                labelEl.classList.add('active');
                if (radioEl) radioEl.checked = true;
                if (iconBox) { iconBox.classList.add('blue'); iconBox.classList.remove('gray'); }
            } else {
                labelEl.classList.remove('active');
                if (radioEl) radioEl.checked = false;
                if (iconBox) { iconBox.classList.remove('blue'); iconBox.classList.add('gray'); }
            }
        }
    });
};

window.updateRpCrStatusLabel = function(checkbox) {
    const txtEl = document.getElementById('rp-cr-status-txt');
    if (txtEl) txtEl.textContent = checkbox && checkbox.checked ? 'Active' : 'Inactive';
};

window.populateRpCrReview = function() {
    const nameVal = document.getElementById('rp-cr-name')?.value.trim() || 'Recruiter';
    const codeVal = document.getElementById('rp-cr-code')?.value.trim() || 'RECRUITER';
    const descVal = document.getElementById('rp-cr-desc')?.value.trim() || 'Custom role for managing candidate pipelines.';
    const scopeVal = document.getElementById('rp-cr-scope')?.value || 'All Companies (Platform Wide)';
    const statusChecked = document.getElementById('rp-cr-status')?.checked;

    let typeVal = 'System Role';
    const activeRadio = document.querySelector('input[name="rp_cr_type"]:checked');
    if (activeRadio) {
        if (activeRadio.value === 'custom') typeVal = 'Custom Role';
        else if (activeRadio.value === 'temporary') typeVal = 'Temporary Role';
    }

    const revName = document.getElementById('rp-cr-rev-name');
    const revType = document.getElementById('rp-cr-rev-type');
    const revScope = document.getElementById('rp-cr-rev-scope');
    const revStatus = document.getElementById('rp-cr-rev-status');
    const revDesc = document.getElementById('rp-cr-rev-desc');

    if (revName) revName.textContent = `${nameVal} (${codeVal.toUpperCase()})`;
    if (revType) revType.textContent = typeVal;
    if (revScope) revScope.textContent = scopeVal;
    if (revStatus) {
        revStatus.textContent = statusChecked ? 'Active' : 'Inactive';
        revStatus.className = statusChecked ? 'val green bold' : 'val red bold';
    }
    if (revDesc) revDesc.textContent = descVal;
};

window.submitRpCreateRole = function(e) {
    if (e) e.preventDefault();

    const nameVal = document.getElementById('rp-cr-name')?.value.trim() || 'Recruiter';
    const codeVal = document.getElementById('rp-cr-code')?.value.trim() || 'RECRUITER';
    const descVal = document.getElementById('rp-cr-desc')?.value.trim() || 'Custom role for managing candidate pipelines.';

    let typeVal = 'Custom';
    const activeRadio = document.querySelector('input[name="rp_cr_type"]:checked');
    if (activeRadio) {
        if (activeRadio.value === 'system') typeVal = 'System';
        else if (activeRadio.value === 'temporary') typeVal = 'Temporary';
    }

    const newRole = {
        id: `role-${Date.now()}`,
        name: nameVal,
        code: codeVal.toUpperCase(),
        description: descVal,
        usersCount: 0,
        permissionsCount: 15,
        type: typeVal,
        status: 'Active',
        avatarBg: 'blue'
    };

    if (window.sampleRpRoles) {
        window.sampleRpRoles.unshift(newRole);
        if (typeof window.renderRpTable === 'function') {
            window.renderRpTable(window.sampleRpRoles);
        }
    }

    const modal = document.getElementById('rp-modal-create-role');
    if (modal) {
        modal.style.display = 'none';
        modal.classList.remove('active');
    }

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) {
        toastFn(`Role "${nameVal}" created successfully!`, 'success');
    } else {
        alert(`Role "${nameVal}" created successfully!`);
    }
};

if (typeof window !== 'undefined') {
    window.sampleRpRoles = sampleRpRoles;
    window.loadRolesPermissionsView = loadRolesPermissionsView;
    window.toggleRpBulkSelectMode = toggleRpBulkSelectMode;
    window.renderRpTable = renderRpTable;
    window.selectRpRow = selectRpRow;
    window.openRpViewRoleModal = openRpViewRoleModal;
    window.switchRpTab = switchRpTab;
    window.switchRpSubTab = switchRpSubTab;
    window.filterRpTable = filterRpTable;
    window.resetRpFilters = resetRpFilters;
    window.toggleRpSelectAll = toggleRpSelectAll;
    window.toggleRpRowSelection = toggleRpRowSelection;
    window.clearRpSelections = clearRpSelections;
    window.bulkActivateRpRoles = bulkActivateRpRoles;
    window.bulkDeactivateRpRoles = bulkDeactivateRpRoles;
    window.bulkDeleteRpRoles = bulkDeleteRpRoles;
    window.exportSelectedRpRoles = exportSelectedRpRoles;
    window.exportRpData = exportRpData;
    window.openRpMatrixModal = openRpMatrixModal;
    window.openRpCreateRoleModal = openRpCreateRoleModal;
    window.editRpRole = editRpRole;
    window.viewAllRpActivity = viewAllRpActivity;

    window.switchRpPopSubTab = function(btn, tabId) {
        const tabs = document.querySelectorAll('#rp-modal-view-role .rp-sub-tab');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');

        const contents = document.querySelectorAll('#rp-modal-view-role .rp-pop-tab-content');
        contents.forEach(c => c.style.display = 'none');

        const target = document.getElementById(`rp-${tabId}`);
        if (target) target.style.display = 'block';
        else {
            const first = document.getElementById('rp-pop-tab-overview');
            if (first) first.style.display = 'block';
        }
    };
}

if (typeof window.loadRolesPermissionsView === 'function') {
    window.ensureRolesPermissionsViewLoaded = window.loadRolesPermissionsView;
}

window.changeRpPageSize = function(val) {
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Rows per page set to ${val}`, 'info');
};