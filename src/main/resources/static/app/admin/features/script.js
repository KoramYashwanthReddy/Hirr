import { adminFeaturesApi } from './api.js';

if (typeof window !== 'undefined') window.__fmModuleLoaded = true;

const EMBEDDED_FM_HTML = `<div class="fm-view-wrapper">
    <!-- TOP HEADER ROW -->
    <div class="fm-header-row">
        <div>
            <div class="fm-category-tag">FEATURE MANAGEMENT</div>
            <h1 class="fm-title">Feature Management</h1>
            <p class="fm-subtitle">Manage platform features, enable or disable modules, and control feature access across the organization.</p>
        </div>
        <div class="fm-header-actions">
            <button type="button" class="fm-btn-outline" id="fm-btn-select-toggle" onclick="window.toggleFmSelectionMode()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                <span>Select</span>
            </button>
            <button type="button" class="fm-btn-outline" onclick="window.openFmAuditLogModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                <span>Audit Log</span>
            </button>
            <button type="button" class="fm-btn-outline" onclick="window.openFmRequestsModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18h6"/><path d="M10 22h4"/><path d="M15.09 14c.18-.98.65-1.74 1.41-2.5A4.65 4.65 0 0 0 18 8 6 6 0 0 0 6 8c0 1.55.64 2.95 1.5 3.5.76.76 1.23 1.52 1.41 2.5h6.18z"/></svg>
                <span>Feature Requests</span>
            </button>
            <button type="button" class="fm-btn-primary" onclick="window.openFmCreateFeatureModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                <span>+ Add Feature</span>
            </button>
        </div>
    </div>

    <!-- 4 KPI STAT CARDS ROW -->
    <div class="fm-kpi-grid-4">
        <!-- Stat 1: Total Features -->
        <div class="fm-kpi-card">
            <div class="fm-kpi-top">
                <div class="fm-kpi-icon-box blue">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>
                </div>
                <div class="fm-kpi-content">
                    <span class="fm-kpi-label">Total Features</span>
                    <span class="fm-kpi-num" id="fm-stat-total">24</span>
                </div>
            </div>
            <div class="fm-kpi-bottom">
                <span class="fm-trend-up">↑ +9% <span class="fm-trend-sub">from last month</span></span>
            </div>
        </div>

        <!-- Stat 2: Enabled Features -->
        <div class="fm-kpi-card">
            <div class="fm-kpi-top">
                <div class="fm-kpi-icon-box green">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                </div>
                <div class="fm-kpi-content">
                    <span class="fm-kpi-label">Enabled Features</span>
                    <span class="fm-kpi-num" id="fm-stat-enabled">18</span>
                </div>
            </div>
            <div class="fm-kpi-bottom">
                <span class="fm-trend-up">↑ +12% <span class="fm-trend-sub">from last month</span></span>
            </div>
        </div>

        <!-- Stat 3: Disabled Features -->
        <div class="fm-kpi-card">
            <div class="fm-kpi-top">
                <div class="fm-kpi-icon-box orange">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="10" y1="15" x2="10" y2="9"/><line x1="14" y1="15" x2="14" y2="9"/></svg>
                </div>
                <div class="fm-kpi-content">
                    <span class="fm-kpi-label">Disabled Features</span>
                    <span class="fm-kpi-num" id="fm-stat-disabled">4</span>
                </div>
            </div>
            <div class="fm-kpi-bottom">
                <span class="fm-trend-down">↓ -33% <span class="fm-trend-sub">from last month</span></span>
            </div>
        </div>

        <!-- Stat 4: In Beta -->
        <div class="fm-kpi-card">
            <div class="fm-kpi-top">
                <div class="fm-kpi-icon-box purple">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 3v18l6-6 6 6V3z"/></svg>
                </div>
                <div class="fm-kpi-content">
                    <span class="fm-kpi-label">In Beta</span>
                    <span class="fm-kpi-num" id="fm-stat-beta">2</span>
                </div>
            </div>
            <div class="fm-kpi-bottom">
                <span class="fm-trend-flat">→ 0% <span class="fm-trend-sub">from last month</span></span>
            </div>
        </div>
    </div>

    <!-- TABS BAR -->
    <div class="fm-tabs-bar">
        <button type="button" class="fm-tab-btn active" onclick="window.switchFmTab(this, 'all')">All Features</button>
        <button type="button" class="fm-tab-btn" onclick="window.switchFmTab(this, 'core')">Core Platform</button>
        <button type="button" class="fm-tab-btn" onclick="window.switchFmTab(this, 'ai')">AI & Automation</button>
        <button type="button" class="fm-tab-btn" onclick="window.switchFmTab(this, 'integrations')">Integrations</button>
        <button type="button" class="fm-tab-btn" onclick="window.switchFmTab(this, 'communication')">Communication</button>
        <button type="button" class="fm-tab-btn" onclick="window.switchFmTab(this, 'security')">Security</button>
        <button type="button" class="fm-tab-btn" onclick="window.switchFmTab(this, 'beta')">Beta Features</button>
    </div>

    <!-- FILTERS CARD -->
    <div class="fm-filter-card">
        <div class="fm-search-box">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            <input type="text" id="fm-search-input" placeholder="Search features by name or description..." onkeyup="window.filterFmTable()">
        </div>
        <div class="fm-filter-group">
            <select id="fm-filter-status" class="fm-select" onchange="window.filterFmTable()">
                <option value="all">All Statuses</option>
                <option value="enabled">Enabled</option>
                <option value="disabled">Disabled</option>
                <option value="beta">Beta</option>
            </select>
        </div>
        <div class="fm-filter-group">
            <select id="fm-filter-category" class="fm-select" onchange="window.filterFmTable()">
                <option value="all">All Categories</option>
                <option value="core platform">Core Platform</option>
                <option value="ai & automation">AI & Automation</option>
                <option value="integrations">Integrations</option>
                <option value="communication">Communication</option>
                <option value="security">Security</option>
                <option value="reports & analytics">Reports & Analytics</option>
            </select>
        </div>
        <div class="fm-filter-group">
            <select id="fm-filter-env" class="fm-select" onchange="window.filterFmTable()">
                <option value="all">All Environments</option>
                <option value="production">Production</option>
                <option value="staging">Staging</option>
            </select>
        </div>
        <div class="fm-filter-actions">
            <button type="button" class="fm-btn-apply" onclick="window.filterFmTable()">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
                <span>Apply Filters</span>
            </button>
            <button type="button" class="fm-btn-reset" onclick="window.resetFmFilters()">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 4v6h-6"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                <span>Reset</span>
            </button>
        </div>
    </div>

    <!-- MAIN FULL-WIDTH TABLE GRID -->
    <div class="fm-main-grid">
        <!-- FEATURE TABLE CARD -->
        <div class="fm-table-card">
            <!-- BULK ACTIONS BAR (SHOWN WHEN SELECTION MODE IS ACTIVE) -->
            <div class="fm-bulk-bar" id="fm-bulk-bar" style="display: none;">
                <div class="fm-bulk-info">
                    <span class="fm-bulk-count" id="fm-selected-count">0 features selected</span>
                </div>
                <div class="fm-bulk-actions">
                    <button type="button" class="fm-btn-sm green" onclick="window.bulkFmAction('enable')">✓ Enable Selected</button>
                    <button type="button" class="fm-btn-sm orange" onclick="window.bulkFmAction('disable')">⏸ Disable Selected</button>
                    <button type="button" class="fm-btn-sm red" onclick="window.bulkFmAction('delete')">🗑 Delete Selected</button>
                    <button type="button" class="fm-btn-sm outline" onclick="window.bulkFmAction('export')">📥 Export Selected</button>
                </div>
            </div>

            <div class="fm-table-wrapper">
                <table class="fm-table" id="fm-features-table">
                    <thead>
                        <tr>
                            <th class="fm-col-checkbox" style="display: none; width: 36px;"><input type="checkbox" id="fm-select-all" onchange="window.toggleFmSelectAll(this)"></th>
                            <th>FEATURE NAME</th>
                            <th>CATEGORY</th>
                            <th>STATUS</th>
                            <th>ENVIRONMENT</th>
                            <th>LAST UPDATED</th>
                            <th>ACTIONS</th>
                        </tr>
                    </thead>
                    <tbody id="fm-table-tbody">
                        <!-- Table Rows dynamically initialized -->
                    </tbody>
                </table>
            </div>

            <!-- BOTTOM PAGINATION BAR -->
            <div class="fm-pagination-bar" id="fm-pagination-bar">
                <span class="fm-rows-count" id="fm-showing-count">Showing 1–10 of 24 features</span>
                <div class="fm-pagination-controls">
                    <label>Rows per page</label>
                    <select class="fm-select-sm" id="fm-page-size-select" onchange="window.changeFmPageSize(this.value)">
                        <option value="10" selected>10</option>
                        <option value="25">25</option>
                        <option value="50">50</option>
                    </select>
                    <div class="fm-page-btn-group">
                        <button type="button" class="fm-page-btn" disabled>‹</button>
                        <button type="button" class="fm-page-btn active">1</button>
                        <button type="button" class="fm-page-btn">2</button>
                        <button type="button" class="fm-page-btn">3</button>
                        <button type="button" class="fm-page-btn">›</button>
                    </div>
                </div>
            </div>
        </div>
    </div>

<!-- FEATURE VIEW DETAIL POP-UP MODAL OVERLAY -->
<div class="um-modal-overlay" id="fm-modal-view-feature" style="display:none;" onclick="window.closeUmModal('fm-modal-view-feature')">
    <div class="bs-modal-card-pop" onclick="event.stopPropagation()">
        <!-- MODAL HEADER -->
        <div class="bs-modal-pop-header">
            <div class="bs-modal-pop-header-left">
                <div class="fm-detail-avatar purple" id="fm-pop-avatar">AI</div>
                <div>
                    <div class="bs-pop-title-row">
                        <h3 class="bs-pop-company-name" id="fm-pop-name">AI Interview Assistant</h3>
                        <span class="fm-status-pill enabled" id="fm-pop-status-pill">• Enabled</span>
                    </div>
                    <p class="bs-pop-meta" id="fm-pop-desc">AI-powered interview assistant for automated screening and evaluation.</p>
                </div>
            </div>
            <button type="button" class="ae-close-btn" onclick="window.closeUmModal('fm-modal-view-feature')">&times;</button>
        </div>

        <!-- MODAL SUB-TABS -->
        <div class="fm-sub-tabs" style="padding: 12px 24px 0 24px; background: #F8FAFC; border-bottom: 1px solid #E2E8F0;">
            <button type="button" class="fm-sub-tab active" onclick="window.switchFmPopSubTab(this, 'pop-overview')">Overview</button>
            <button type="button" class="fm-sub-tab" onclick="window.switchFmPopSubTab(this, 'pop-configuration')">Configuration</button>
            <button type="button" class="fm-sub-tab" onclick="window.switchFmPopSubTab(this, 'pop-access-control')">Access Control</button>
            <button type="button" class="fm-sub-tab" onclick="window.switchFmPopSubTab(this, 'pop-activity')">Activity Audit</button>
        </div>

        <!-- MODAL BODY CONTENT -->
        <div class="bs-modal-pop-body" style="padding: 24px; max-height: 520px; overflow-y: auto;">
            <!-- TAB 1: OVERVIEW -->
            <div class="fm-pop-tab-content" id="fm-pop-tab-overview">
                <div class="fm-detail-section">
                    <div class="fm-sec-header">
                        <h4 class="fm-sec-title">Feature Specification</h4>
                        <a href="javascript:void(0)" class="fm-link" onclick="window.editFmFeature()">Edit Feature ›</a>
                    </div>
                    <div class="fm-info-grid">
                        <div class="fm-info-item"><span class="lbl">Feature Name</span><span class="val bold" id="fm-pop-dt-name">AI Interview Assistant</span></div>
                        <div class="fm-info-item"><span class="lbl">Category</span><span class="val" id="fm-pop-dt-category">AI & Automation</span></div>
                        <div class="fm-info-item"><span class="lbl">Status</span><span class="fm-status-pill enabled" id="fm-pop-dt-status">• Enabled</span></div>
                        <div class="fm-info-item"><span class="lbl">Environment</span><span class="val" id="fm-pop-dt-env">Production</span></div>
                        <div class="fm-info-item full-width"><span class="lbl">Description</span><span class="val" id="fm-pop-dt-desc">Uses AI to conduct, transcribe, and evaluate candidate interviews automatically.</span></div>
                        <div class="fm-info-item"><span class="lbl">Created On</span><span class="val" id="fm-pop-dt-created">Jan 15, 2024</span></div>
                        <div class="fm-info-item"><span class="lbl">Last Updated</span><span class="val" id="fm-pop-dt-updated">Sep 10, 2024</span></div>
                        <div class="fm-info-item"><span class="lbl">Created By</span><span class="val" id="fm-pop-dt-by">System</span></div>
                    </div>
                </div>

                <!-- QUICK ACTIONS -->
                <div class="fm-detail-section" style="margin-top: 20px;">
                    <h4 class="fm-sec-title">Feature Management Controls</h4>
                    <div class="fm-quick-actions-row">
                        <button type="button" class="fm-action-btn" onclick="window.openFmConfigModal()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l-.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                            <span>Configure Parameters</span>
                        </button>
                        <button type="button" class="fm-action-btn" onclick="window.viewFmUsage()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/><line x1="2" y1="20" x2="22" y2="20"/></svg>
                            <span>View Telemetry</span>
                        </button>
                        <button type="button" class="fm-action-btn" onclick="window.viewFmAuditLog()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                            <span>Audit Log</span>
                        </button>
                    </div>
                </div>
            </div>

            <!-- TAB 2: CONFIGURATION -->
            <div class="fm-pop-tab-content" id="fm-pop-tab-configuration" style="display:none;">
                <div class="fm-detail-section">
                    <h4 class="fm-sec-title">Feature Configuration Flag Settings</h4>
                    <div class="fm-info-grid" style="margin-top:10px;">
                        <div class="fm-info-item"><span class="lbl">Killswitch Status</span><span class="val bold green">Armed (Active)</span></div>
                        <div class="fm-info-item"><span class="lbl">Rollout Strategy</span><span class="val">100% Global Rollout</span></div>
                        <div class="fm-info-item full-width"><span class="lbl">Target Environments</span><span class="val">Production, Staging, Dev-Sandbox</span></div>
                    </div>
                </div>
            </div>

            <!-- TAB 3: ACCESS CONTROL -->
            <div class="fm-pop-tab-content" id="fm-pop-tab-access-control" style="display:none;">
                <div class="fm-detail-section">
                    <h4 class="fm-sec-title">Role-Based Feature Access</h4>
                    <div style="display:flex; flex-wrap:wrap; gap:8px; margin-top:10px;">
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">Super Admin: Full Access</span>
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">HR Manager: Enabled</span>
                        <span class="rp-type-badge system" style="font-size:0.75rem; padding:4px 10px;">Interviewer: Restricted</span>
                    </div>
                </div>
            </div>

            <!-- TAB 4: ACTIVITY -->
            <div class="fm-pop-tab-content" id="fm-pop-tab-activity" style="display:none;">
                <div class="fm-detail-section">
                    <h4 class="fm-sec-title">Feature Activity Audit</h4>
                    <div class="rp-activity-list" style="margin-top:10px;">
                        <div class="rp-act-item"><span class="dot green"></span><div class="content"><span class="title">Feature toggled ON for Production</span><span class="time">Sep 10, 2024</span></div></div>
                        <div class="rp-act-item"><span class="dot blue"></span><div class="content"><span class="title">Config parameters updated by System Admin</span><span class="time">Aug 28, 2024</span></div></div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>

<!-- FEATURE ACTION DROPDOWN MENU -->
<div class="fm-dropdown-menu" id="fm-more-dropdown" style="display: none;">
    <button type="button" class="fm-dropdown-item" onclick="window.triggerFmMoreAction('toggle')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18.36 6.64a9 9 0 1 1-12.73 0"/><line x1="12" y1="2" x2="12" y2="12"/></svg>
        <span id="fm-dd-toggle-text">Toggle Status</span>
    </button>
    <button type="button" class="fm-dropdown-item" onclick="window.triggerFmMoreAction('view')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
        <span>View Details Modal</span>
    </button>
    <button type="button" class="fm-dropdown-item" onclick="window.triggerFmMoreAction('config')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l-.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
        <span>Configure Parameters</span>
    </button>
    <button type="button" class="fm-dropdown-item" onclick="window.triggerFmMoreAction('telemetry')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/><line x1="2" y1="20" x2="22" y2="20"/></svg>
        <span>Telemetry & Usage</span>
    </button>
    <button type="button" class="fm-dropdown-item" onclick="window.triggerFmMoreAction('audit')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
        <span>Audit Trail</span>
    </button>
    <div class="fm-dropdown-divider"></div>
    <button type="button" class="fm-dropdown-item danger" onclick="window.triggerFmMoreAction('delete')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
        <span>Delete Feature</span>
    </button>
</div>

<!-- CREATE NEW FEATURE 5-STEP WIZARD MODAL OVERLAY -->
<div class="um-modal-overlay" id="fm-modal-create-feature" style="display:none;" onclick="window.closeUmModal('fm-modal-create-feature')">
    <div class="fm-wizard-modal-card" onclick="event.stopPropagation()">
        <!-- MODAL HEADER -->
        <div class="fm-wizard-modal-header">
            <div>
                <h3 class="fm-wizard-modal-title">Add New Feature</h3>
                <p class="fm-wizard-modal-subtitle">Create a new platform feature and configure its settings.</p>
            </div>
            <button type="button" class="ae-close-btn" onclick="window.closeUmModal('fm-modal-create-feature')">&times;</button>
        </div>

        <!-- MODAL BODY 2-COLUMN GRID -->
        <div class="fm-wizard-modal-body">
            <!-- LEFT STEPPER SIDEBAR -->
            <div class="fm-wizard-stepper-sidebar">
                <div class="fm-wizard-step active" id="fm-cf-step-1" onclick="window.fmCfSetStep(1)">
                    <div class="fm-wizard-step-num">1</div>
                    <div class="fm-wizard-step-text">
                        <span class="title">Basic Information</span>
                        <span class="sub">Name, description, category</span>
                    </div>
                </div>
                <div class="fm-wizard-step-line"></div>

                <div class="fm-wizard-step" id="fm-cf-step-2" onclick="window.fmCfSetStep(2)">
                    <div class="fm-wizard-step-num">2</div>
                    <div class="fm-wizard-step-text">
                        <span class="title">Configuration</span>
                        <span class="sub">Module, environment, status</span>
                    </div>
                </div>
                <div class="fm-wizard-step-line"></div>

                <div class="fm-wizard-step" id="fm-cf-step-3" onclick="window.fmCfSetStep(3)">
                    <div class="fm-wizard-step-num">3</div>
                    <div class="fm-wizard-step-text">
                        <span class="title">Access Control</span>
                        <span class="sub">Roles and permissions</span>
                    </div>
                </div>
                <div class="fm-wizard-step-line"></div>

                <div class="fm-wizard-step" id="fm-cf-step-4" onclick="window.fmCfSetStep(4)">
                    <div class="fm-wizard-step-num">4</div>
                    <div class="fm-wizard-step-text">
                        <span class="title">Additional Settings</span>
                        <span class="sub">Dependencies, metadata</span>
                    </div>
                </div>
                <div class="fm-wizard-step-line"></div>

                <div class="fm-wizard-step" id="fm-cf-step-5" onclick="window.fmCfSetStep(5)">
                    <div class="fm-wizard-step-num">5</div>
                    <div class="fm-wizard-step-text">
                        <span class="title">Review</span>
                        <span class="sub">Confirm and create</span>
                    </div>
                </div>
            </div>

            <!-- RIGHT STEP PANELS -->
            <div class="fm-wizard-content-panel">
                <form id="form-fm-create-feature" onsubmit="window.submitFmCreateFeature(event)">
                    <!-- STEP 1: BASIC INFORMATION -->
                    <div class="fm-wizard-pane active" id="fm-cf-pane-1">
                        <div class="fm-pane-header">
                            <h4 class="fm-pane-title">Basic Information</h4>
                            <p class="fm-pane-sub">Provide the basic details for this feature.</p>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Feature Name <span class="req">*</span></label>
                            <input type="text" class="fm-form-input" id="fm-cf-name" placeholder="e.g. Cover Letter Builder" value="Cover Letter Builder" required>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Feature Code <span class="req">*</span></label>
                            <input type="text" class="fm-form-input uppercase" id="fm-cf-code" placeholder="COVER_LETTER_BUILDER" value="COVER_LETTER_BUILDER" required>
                            <span class="fm-form-hint">Unique code (uppercase, no spaces, e.g., RESUME_BUILDER)</span>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Description <span class="req">*</span></label>
                            <textarea class="fm-form-textarea" id="fm-cf-desc" rows="3" placeholder="Describe what this feature does..." onkeyup="window.updateFmCfCharCount(this)" required>Allow users to create, edit, and manage personalized cover letters using templates and AI assistance.</textarea>
                            <div class="fm-form-char-count"><span id="fm-cf-char-count">82/500</span></div>
                        </div>

                        <div class="fm-form-row-2">
                            <div class="fm-form-group">
                                <label class="fm-form-label">Category <span class="req">*</span></label>
                                <select class="fm-form-select" id="fm-cf-category">
                                    <option value="Core Platform" selected>Core Platform</option>
                                    <option value="AI & Automation">AI & Automation</option>
                                    <option value="Integrations">Integrations</option>
                                    <option value="Communication">Communication</option>
                                    <option value="Security">Security</option>
                                    <option value="Reports & Analytics">Reports & Analytics</option>
                                </select>
                                <span class="fm-form-hint">Select the feature category</span>
                            </div>
                            <div class="fm-form-group">
                                <label class="fm-form-label">Module <span class="req">*</span></label>
                                <select class="fm-form-select" id="fm-cf-module">
                                    <option value="Career Tools" selected>Career Tools</option>
                                    <option value="User Management">User Management</option>
                                    <option value="Billing">Billing & Subscriptions</option>
                                    <option value="Applications">Applications Audit</option>
                                    <option value="Interviews">Interviews Audit</option>
                                    <option value="Automation Engine">Automation Engine</option>
                                </select>
                                <span class="fm-form-hint">Select the related module</span>
                            </div>
                        </div>

                        <div class="fm-form-group" style="margin-top: 16px;">
                            <label class="fm-form-label">Feature Type</label>
                            <div class="fm-type-cards-grid">
                                <label class="fm-type-card active" id="fm-cf-type-card-core" onclick="window.selectFmCfType('core')">
                                    <input type="radio" name="fm_cf_type" value="core" checked style="display:none;">
                                    <div class="fm-type-radio-dot"></div>
                                    <div class="fm-type-card-content">
                                        <span class="title">Core Feature</span>
                                        <span class="sub">Built-in platform feature</span>
                                    </div>
                                </label>
                                <label class="fm-type-card" id="fm-cf-type-card-integration" onclick="window.selectFmCfType('integration')">
                                    <input type="radio" name="fm_cf_type" value="integration" style="display:none;">
                                    <div class="fm-type-radio-dot"></div>
                                    <div class="fm-type-card-content">
                                        <span class="title">Integration</span>
                                        <span class="sub">External service integration</span>
                                    </div>
                                </label>
                                <label class="fm-type-card" id="fm-cf-type-card-experimental" onclick="window.selectFmCfType('experimental')">
                                    <input type="radio" name="fm_cf_type" value="experimental" style="display:none;">
                                    <div class="fm-type-radio-dot"></div>
                                    <div class="fm-type-card-content">
                                        <span class="title">Experimental</span>
                                        <span class="sub">Beta or experimental feature</span>
                                    </div>
                                </label>
                            </div>
                        </div>
                    </div>

                    <!-- STEP 2: CONFIGURATION -->
                    <div class="fm-wizard-pane" id="fm-cf-pane-2" style="display:none;">
                        <div class="fm-pane-header">
                            <h4 class="fm-pane-title">Configuration Settings</h4>
                            <p class="fm-pane-sub">Set environment, flag keys, and rollout status.</p>
                        </div>

                        <div class="fm-form-row-2">
                            <div class="fm-form-group">
                                <label class="fm-form-label">Target Environment <span class="req">*</span></label>
                                <select class="fm-form-select" id="fm-cf-env">
                                    <option value="Production" selected>Production</option>
                                    <option value="Staging">Staging</option>
                                    <option value="Development">Development</option>
                                </select>
                            </div>
                            <div class="fm-form-group">
                                <label class="fm-form-label">Initial Status <span class="req">*</span></label>
                                <select class="fm-form-select" id="fm-cf-status">
                                    <option value="Enabled" selected>Enabled</option>
                                    <option value="Disabled">Disabled</option>
                                    <option value="Beta">Beta</option>
                                </select>
                            </div>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Feature Flag Key</label>
                            <input type="text" class="fm-form-input" id="fm-cf-flag-key" value="flag_cover_letter_builder" placeholder="e.g. flag_cover_letter_builder">
                            <span class="fm-form-hint">Feature flag key used by API & frontend SDKs</span>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Rollout Strategy</label>
                            <select class="fm-form-select" id="fm-cf-rollout">
                                <option value="100% Global" selected>100% Global Rollout</option>
                                <option value="50% Phased">50% Phased Rollout</option>
                                <option value="10% Canary">10% Canary Opt-In</option>
                            </select>
                        </div>
                    </div>

                    <!-- STEP 3: ACCESS CONTROL -->
                    <div class="fm-wizard-pane" id="fm-cf-pane-3" style="display:none;">
                        <div class="fm-pane-header">
                            <h4 class="fm-pane-title">Access Control & Roles</h4>
                            <p class="fm-pane-sub">Select roles and permissions allowed to access this feature.</p>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Allowed User Roles</label>
                            <div class="fm-roles-checkbox-grid">
                                <label class="fm-checkbox-item"><input type="checkbox" checked> <span>Super Admin</span></label>
                                <label class="fm-checkbox-item"><input type="checkbox" checked> <span>Admin</span></label>
                                <label class="fm-checkbox-item"><input type="checkbox" checked> <span>HR Manager</span></label>
                                <label class="fm-checkbox-item"><input type="checkbox"> <span>Interviewer</span></label>
                                <label class="fm-checkbox-item"><input type="checkbox"> <span>Analyst</span></label>
                                <label class="fm-checkbox-item"><input type="checkbox"> <span>Billing Manager</span></label>
                            </div>
                        </div>
                    </div>

                    <!-- STEP 4: ADDITIONAL SETTINGS -->
                    <div class="fm-wizard-pane" id="fm-cf-pane-4" style="display:none;">
                        <div class="fm-pane-header">
                            <h4 class="fm-pane-title">Additional Settings & Metadata</h4>
                            <p class="fm-pane-sub">Specify feature dependencies and documentation link.</p>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Required Dependencies</label>
                            <input type="text" class="fm-form-input" id="fm-cf-deps" value="Resume Parser, AI OpenAI Assistant" placeholder="e.g. Resume Parser, AI Assistant">
                            <span class="fm-form-hint">Comma-separated list of required system services</span>
                        </div>

                        <div class="fm-form-group">
                            <label class="fm-form-label">Documentation URL</label>
                            <input type="url" class="fm-form-input" id="fm-cf-doc-url" value="https://docs.hyrr.com/features/cover-letter" placeholder="https://docs.hyrr.com/...">
                        </div>
                    </div>

                    <!-- STEP 5: REVIEW -->
                    <div class="fm-wizard-pane" id="fm-cf-pane-5" style="display:none;">
                        <div class="fm-pane-header">
                            <h4 class="fm-pane-title">Review & Confirm</h4>
                            <p class="fm-pane-sub">Verify feature details before creating.</p>
                        </div>

                        <div class="fm-review-card">
                            <div class="fm-rev-item"><span class="lbl">Feature Name</span><span class="val bold" id="fm-cf-rev-name">Cover Letter Builder</span></div>
                            <div class="fm-rev-item"><span class="lbl">Feature Code</span><span class="val badge" id="fm-cf-rev-code">COVER_LETTER_BUILDER</span></div>
                            <div class="fm-rev-item"><span class="lbl">Category</span><span class="val" id="fm-cf-rev-category">Core Platform</span></div>
                            <div class="fm-rev-item"><span class="lbl">Module</span><span class="val" id="fm-cf-rev-module">Career Tools</span></div>
                            <div class="fm-rev-item"><span class="lbl">Feature Type</span><span class="val" id="fm-cf-rev-type">Core Feature</span></div>
                            <div class="fm-rev-item"><span class="lbl">Status</span><span class="val green bold" id="fm-cf-rev-status">Enabled</span></div>
                            <div class="fm-rev-item"><span class="lbl">Environment</span><span class="val" id="fm-cf-rev-env">Production</span></div>
                            <div class="fm-rev-item full"><span class="lbl">Description</span><span class="val" id="fm-cf-rev-desc">Allow users to create, edit, and manage personalized cover letters using templates and AI assistance.</span></div>
                        </div>
                    </div>
                </form>
            </div>
        </div>

        <!-- MODAL FOOTER ACTION BAR -->
        <div class="fm-wizard-modal-footer">
            <button type="button" class="fm-btn-outline" onclick="window.closeUmModal('fm-modal-create-feature')">Cancel</button>
            <div class="fm-wizard-footer-right">
                <button type="button" class="fm-btn-outline" id="fm-cf-btn-prev" style="display:none;" onclick="window.fmCfGoPrev()">Back</button>
                <button type="button" class="fm-btn-primary" id="fm-cf-btn-next" onclick="window.fmCfGoNext()">Next →</button>
                <button type="button" class="fm-btn-primary" id="fm-cf-btn-submit" style="display:none;" onclick="window.submitFmCreateFeature()">+ Create Feature</button>
            </div>
        </div>
    </div>
</div>`;

export const sampleFmFeatures = [
    {
        id: "FEAT-001",
        name: "AI Interview Assistant",
        iconClass: "purple",
        iconSymbol: "AI",
        description: "AI-powered interview assistant for automated screening and evaluation.",
        category: "AI & Automation",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Sep 10, 2024",
        createdOn: "Jan 15, 2024",
        createdBy: "System",
        toggleState: true
    },
    {
        id: "FEAT-002",
        name: "Resume Parsing",
        iconClass: "blue",
        iconSymbol: "RP",
        description: "Automated candidate resume parsing and skill extraction engine.",
        category: "Core Platform",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Sep 08, 2024",
        createdOn: "Jan 18, 2024",
        createdBy: "System",
        toggleState: true
    },
    {
        id: "FEAT-003",
        name: "Auto-Scheduling",
        iconClass: "orange",
        iconSymbol: "AS",
        description: "Smart calendar sync for candidate and interviewer availability matching.",
        category: "AI & Automation",
        status: "Beta",
        env: "Staging",
        lastUpdated: "Sep 05, 2024",
        createdOn: "Feb 02, 2024",
        createdBy: "Admin User",
        toggleState: true
    },
    {
        id: "FEAT-004",
        name: "Email Notifications",
        iconClass: "red",
        iconSymbol: "EM",
        description: "Transactional email alerts for interview updates and reminders.",
        category: "Communication",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Aug 28, 2024",
        createdOn: "Feb 10, 2024",
        createdBy: "System",
        toggleState: true
    },
    {
        id: "FEAT-005",
        name: "SMS Notifications",
        iconClass: "green",
        iconSymbol: "SM",
        description: "Instant SMS candidate alerts and reminder messaging service.",
        category: "Communication",
        status: "Disabled",
        env: "Production",
        lastUpdated: "Aug 20, 2024",
        createdOn: "Mar 01, 2024",
        createdBy: "Admin User",
        toggleState: false
    },
    {
        id: "FEAT-006",
        name: "Video Interviewing",
        iconClass: "purple",
        iconSymbol: "VI",
        description: "Embedded HD video interview room with real-time transcription.",
        category: "Core Platform",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Aug 18, 2024",
        createdOn: "Mar 12, 2024",
        createdBy: "System",
        toggleState: true
    },
    {
        id: "FEAT-007",
        name: "Advanced Analytics",
        iconClass: "blue",
        iconSymbol: "AA",
        description: "Hiring velocity, pipeline conversion, and ROI reporting suite.",
        category: "Reports & Analytics",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Aug 12, 2024",
        createdOn: "Apr 05, 2024",
        createdBy: "System",
        toggleState: true
    },
    {
        id: "FEAT-008",
        name: "SSO (SAML/OAuth)",
        iconClass: "orange",
        iconSymbol: "SS",
        description: "Enterprise Single Sign-On integration supporting Okta and Azure AD.",
        category: "Security",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Aug 05, 2024",
        createdOn: "May 10, 2024",
        createdBy: "Super Admin",
        toggleState: true
    },
    {
        id: "FEAT-009",
        name: "API Access",
        iconClass: "teal",
        iconSymbol: "AP",
        description: "RESTful API endpoints and webhook subscriptions for ATS integration.",
        category: "Integrations",
        status: "Enabled",
        env: "Production",
        lastUpdated: "Aug 01, 2024",
        createdOn: "Jun 01, 2024",
        createdBy: "System",
        toggleState: true
    },
    {
        id: "FEAT-010",
        name: "White Label Portal",
        iconClass: "purple",
        iconSymbol: "WP",
        description: "Custom branding, custom domains, and logo portal customization.",
        category: "Core Platform",
        status: "Disabled",
        env: "Staging",
        lastUpdated: "Jul 28, 2024",
        createdOn: "Jan 15, 2024",
        createdBy: "Admin User",
        toggleState: false
    }
];

let selectedFmFeatureId = "FEAT-001";
let isFmSelectionModeActive = false;
let fmSelectedFeatureIds = new Set();
let fmCurrentData = [...sampleFmFeatures];

export async function loadFeaturesView() {
    const viewContainer = document.getElementById('view-features');
    if (!viewContainer) return;

    if (viewContainer.children.length === 0 || !document.getElementById('fm-features-table')) {
        try {
            let res = await fetch('features/index.html').then(r => r && r.ok ? r : fetch('admin/features/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/features/index.html').catch(() => null);
            if (!res || !res.ok) res = await fetch('features/features.html').then(r => r && r.ok ? r : fetch('admin/features/features.html')).catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-features');
                viewContainer.innerHTML = viewEl ? viewEl.innerHTML : text;
            } else if (typeof EMBEDDED_FM_HTML !== 'undefined') {
                viewContainer.innerHTML = EMBEDDED_FM_HTML;
            }
        } catch (e) {
            console.warn('Could not fetch features template, using embedded fallback:', e);
            if (typeof EMBEDDED_FM_HTML !== 'undefined') {
                viewContainer.innerHTML = EMBEDDED_FM_HTML;
            }
        }
    }

    renderFmTable(sampleFmFeatures);
    updateFmKpis();
    selectFmRow(selectedFmFeatureId);
}

export function renderFmTable(items) {
    fmCurrentData = items || [];
    const tbody = document.getElementById('fm-table-tbody');
    const showingCount = document.getElementById('fm-showing-count');
    if (!tbody) return;

    if (showingCount) {
        showingCount.textContent = `Showing 1–${fmCurrentData.length} of ${sampleFmFeatures.length} features`;
    }

    if (fmCurrentData.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding: 24px; color: #64748B;">No features match the selected filters.</td></tr>`;
        return;
    }

    tbody.innerHTML = fmCurrentData.map(item => {
        const isSelected = item.id === selectedFmFeatureId ? 'selected' : '';
        const statusClass = item.status.toLowerCase();
        const isChecked = fmSelectedFeatureIds.has(item.id) ? 'checked' : '';
        const displayCheckbox = isFmSelectionModeActive ? '' : 'style="display: none;"';

        return `
            <tr class="${isSelected}" onclick="window.openFmViewFeatureModal('${item.id}')">
                <td class="fm-col-checkbox" ${displayCheckbox} onclick="event.stopPropagation()">
                    <input type="checkbox" class="fm-row-checkbox" value="${item.id}" ${isChecked} onchange="window.onFmRowCheckboxChange('${item.id}', this.checked)">
                </td>
                <td>
                    <div class="fm-feature-cell">
                        <div class="fm-feature-icon ${item.iconClass}">${item.iconSymbol}</div>
                        <span class="fm-feature-name">${item.name}</span>
                    </div>
                </td>
                <td>${item.category}</td>
                <td><span class="fm-status-pill ${statusClass}">${item.status === 'Enabled' ? '• Enabled' : (item.status === 'Beta' ? '• Beta' : 'Disabled')}</span></td>
                <td>${item.env}</td>
                <td>${item.lastUpdated}</td>
                <td onclick="event.stopPropagation();" style="position: relative;">
                    <div class="fm-action-cell">
                        <button type="button" class="fm-btn-view" onclick="window.openFmViewFeatureModal('${item.id}')">View</button>
                        <label class="fm-switch" onclick="event.stopPropagation()" title="Toggle Enabled/Disabled">
                            <input type="checkbox" ${item.toggleState ? 'checked' : ''} onchange="window.toggleFmFeature('${item.id}', this.checked)">
                            <span class="fm-slider"></span>
                        </label>
                        <div class="fm-action-dropdown-wrapper">
                            <button type="button" class="fm-btn-more" onclick="window.toggleFmRowActionMenu('${item.id}', event)" title="More options">•••</button>
                            
                            <div class="fm-action-menu" id="fm-action-menu-${item.id}" style="display: none;" onclick="event.stopPropagation()">
                                <button type="button" class="fm-menu-item" onclick="window.openFmViewFeatureModal('${item.id}'); window.closeFmActionMenus();">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                    <span>View Details</span>
                                </button>
                                <button type="button" class="fm-menu-item" onclick="window.toggleFmFeature('${item.id}', ${!item.toggleState}); window.closeFmActionMenus();">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18.36 6.64a9 9 0 1 1-12.73 0"/><line x1="12" y1="2" x2="12" y2="12"/></svg>
                                    <span>${item.toggleState ? 'Disable Feature' : 'Enable Feature'}</span>
                                </button>
                                <button type="button" class="fm-menu-item" onclick="window.openFmConfigModal('${item.id}'); window.closeFmActionMenus();">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l-.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                                    <span>Configure Parameters</span>
                                </button>
                                <button type="button" class="fm-menu-item" onclick="window.viewFmUsage('${item.id}'); window.closeFmActionMenus();">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/><line x1="2" y1="20" x2="22" y2="20"/></svg>
                                    <span>Telemetry & Usage</span>
                                </button>
                                <div class="fm-menu-divider"></div>
                                <button type="button" class="fm-menu-item danger" onclick="window.deleteFmFeature('${item.id}'); window.closeFmActionMenus();">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    <span>Delete Feature</span>
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

export function closeFmActionMenus() {
    const menus = document.querySelectorAll('.fm-action-menu');
    menus.forEach(m => m.style.display = 'none');
}

export function toggleFmRowActionMenu(id, event) {
    if (event) event.stopPropagation();
    const targetMenu = document.getElementById(`fm-action-menu-${id}`);
    if (!targetMenu) return;

    const isVisible = targetMenu.style.display !== 'none';
    closeFmActionMenus();

    if (!isVisible) {
        targetMenu.style.display = 'flex';
    }
}

export function toggleFmSelectionMode() {
    isFmSelectionModeActive = !isFmSelectionModeActive;
    fmSelectedFeatureIds.clear();

    const selectBtn = document.getElementById('fm-btn-select-toggle');
    if (selectBtn) {
        if (isFmSelectionModeActive) {
            selectBtn.classList.add('active');
            selectBtn.querySelector('span').textContent = 'Cancel Selection';
        } else {
            selectBtn.classList.remove('active');
            selectBtn.querySelector('span').textContent = 'Select';
        }
    }

    const selectAllTh = document.querySelector('.fm-table th.fm-col-checkbox');
    const selectAllCb = document.getElementById('fm-select-all');
    if (selectAllCb) selectAllCb.checked = false;

    if (selectAllTh) {
        selectAllTh.style.display = isFmSelectionModeActive ? 'table-cell' : 'none';
    }

    const rowCbs = document.querySelectorAll('.fm-table td.fm-col-checkbox');
    rowCbs.forEach(td => {
        td.style.display = isFmSelectionModeActive ? 'table-cell' : 'none';
    });

    updateFmBulkBar();
}

export function toggleFmSelectAll(masterCb) {
    const isChecked = masterCb.checked;
    fmSelectedFeatureIds.clear();

    const checkboxes = document.querySelectorAll('.fm-row-checkbox');
    checkboxes.forEach(cb => {
        cb.checked = isChecked;
        if (isChecked) {
            fmSelectedFeatureIds.add(cb.value);
        }
    });

    updateFmBulkBar();
}

export function onFmRowCheckboxChange(id, isChecked) {
    if (isChecked) {
        fmSelectedFeatureIds.add(id);
    } else {
        fmSelectedFeatureIds.delete(id);
    }

    const masterCb = document.getElementById('fm-select-all');
    const allCbs = document.querySelectorAll('.fm-row-checkbox');
    if (masterCb && allCbs.length > 0) {
        masterCb.checked = fmSelectedFeatureIds.size === allCbs.length;
    }

    updateFmBulkBar();
}

export function updateFmBulkBar() {
    const bulkBar = document.getElementById('fm-bulk-bar');
    const countEl = document.getElementById('fm-selected-count');

    if (!bulkBar) return;

    if (isFmSelectionModeActive) {
        bulkBar.style.display = 'flex';
        if (countEl) {
            countEl.textContent = `${fmSelectedFeatureIds.size} feature${fmSelectedFeatureIds.size === 1 ? '' : 's'} selected`;
        }
    } else {
        bulkBar.style.display = 'none';
    }
}

export function bulkFmAction(action) {
    if (fmSelectedFeatureIds.size === 0) {
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn('Please select at least one feature', 'warning');
        return;
    }

    const selectedList = Array.from(fmSelectedFeatureIds);
    const toastFn = window.showToast || window.aeShowToast;

    if (action === 'enable') {
        selectedList.forEach(id => {
            const item = sampleFmFeatures.find(f => f.id === id);
            if (item) {
                item.status = 'Enabled';
                item.toggleState = true;
            }
        });
        filterFmTable();
        updateFmKpis();
        if (toastFn) toastFn(`Enabled ${selectedList.length} features`, 'success');
    } else if (action === 'disable') {
        selectedList.forEach(id => {
            const item = sampleFmFeatures.find(f => f.id === id);
            if (item) {
                item.status = 'Disabled';
                item.toggleState = false;
            }
        });
        filterFmTable();
        updateFmKpis();
        if (toastFn) toastFn(`Disabled ${selectedList.length} features`, 'info');
    } else if (action === 'delete') {
        if (confirm(`Are you sure you want to delete ${selectedList.length} selected features?`)) {
            const remaining = sampleFmFeatures.filter(f => !fmSelectedFeatureIds.has(f.id));
            sampleFmFeatures.length = 0;
            sampleFmFeatures.push(...remaining);
            fmSelectedFeatureIds.clear();
            filterFmTable();
            updateFmKpis();
            if (toastFn) toastFn(`Deleted ${selectedList.length} features`, 'warning');
        }
    } else if (action === 'export') {
        const selectedItems = sampleFmFeatures.filter(f => fmSelectedFeatureIds.has(f.id));
        const textContent = JSON.stringify(selectedItems, null, 2);
        const blob = new Blob([textContent], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Selected_Features_${Date.now()}.json`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);

        if (toastFn) toastFn(`Exported ${selectedList.length} features`, 'success');
    }
}

export function updateFmKpis() {
    const total = sampleFmFeatures.length;
    const enabled = sampleFmFeatures.filter(f => f.status === 'Enabled').length;
    const disabled = sampleFmFeatures.filter(f => f.status === 'Disabled').length;
    const beta = sampleFmFeatures.filter(f => f.status === 'Beta').length;

    const elTotal = document.getElementById('fm-stat-total');
    if (elTotal) elTotal.textContent = total;
    const elEnabled = document.getElementById('fm-stat-enabled');
    if (elEnabled) elEnabled.textContent = enabled;
    const elDisabled = document.getElementById('fm-stat-disabled');
    if (elDisabled) elDisabled.textContent = disabled;
    const elBeta = document.getElementById('fm-stat-beta');
    if (elBeta) elBeta.textContent = beta;
}

export function deleteFmFeature(id) {
    const item = sampleFmFeatures.find(f => f.id === id);
    if (!item) return;

    if (confirm(`Are you sure you want to delete feature "${item.name}"?`)) {
        const remaining = sampleFmFeatures.filter(f => f.id !== id);
        sampleFmFeatures.length = 0;
        sampleFmFeatures.push(...remaining);
        filterFmTable();
        updateFmKpis();
        const toastFn = window.showToast || window.aeShowToast;
        if (toastFn) toastFn(`Deleted feature "${item.name}"`, 'warning');
    }
}

export function openFmViewFeatureModal(featureId) {
    selectFmRow(featureId);
    const item = sampleFmFeatures.find(f => f.id === featureId) || sampleFmFeatures[0];
    if (!item) return;

    const avatar = document.getElementById('fm-pop-avatar');
    if (avatar) {
        avatar.className = `fm-detail-avatar ${item.iconClass}`;
        avatar.textContent = item.iconSymbol;
    }

    const nameEl = document.getElementById('fm-pop-name');
    if (nameEl) nameEl.textContent = item.name;

    const statusPill = document.getElementById('fm-pop-status-pill');
    if (statusPill) {
        statusPill.className = `fm-status-pill ${item.status.toLowerCase()}`;
        statusPill.textContent = item.status === 'Enabled' ? '• Enabled' : (item.status === 'Beta' ? '• Beta' : 'Disabled');
    }

    const descMeta = document.getElementById('fm-pop-desc');
    if (descMeta) descMeta.textContent = item.description;

    const dtName = document.getElementById('fm-pop-dt-name');
    if (dtName) dtName.textContent = item.name;

    const dtCategory = document.getElementById('fm-pop-dt-category');
    if (dtCategory) dtCategory.textContent = item.category;

    const dtStatus = document.getElementById('fm-pop-dt-status');
    if (dtStatus) {
        dtStatus.className = `fm-status-pill ${item.status.toLowerCase()}`;
        dtStatus.textContent = item.status === 'Enabled' ? '• Enabled' : (item.status === 'Beta' ? '• Beta' : 'Disabled');
    }

    const dtEnv = document.getElementById('fm-pop-dt-env');
    if (dtEnv) dtEnv.textContent = item.env;

    const dtDesc = document.getElementById('fm-pop-dt-desc');
    if (dtDesc) dtDesc.textContent = item.description;

    const dtCreated = document.getElementById('fm-pop-dt-created');
    if (dtCreated) dtCreated.textContent = item.createdOn;

    const dtUpdated = document.getElementById('fm-pop-dt-updated');
    if (dtUpdated) dtUpdated.textContent = item.lastUpdated;

    const dtBy = document.getElementById('fm-pop-dt-by');
    if (dtBy) dtBy.textContent = item.createdBy;

    if (typeof window.openUmModal === 'function') {
        window.openUmModal('fm-modal-view-feature');
    }
}

export function selectFmRow(featureId) {
    selectedFmFeatureId = featureId;
    const item = sampleFmFeatures.find(f => f.id === featureId) || sampleFmFeatures[0];

    const rows = document.querySelectorAll('#fm-features-table tbody tr');
    rows.forEach(r => r.classList.remove('selected'));
    rows.forEach(r => {
        if (r.querySelector('.fm-feature-name')?.textContent === item.name) {
            r.classList.add('selected');
        }
    });
}

export function toggleFmFeature(featureId, isChecked) {
    const item = sampleFmFeatures.find(f => f.id === featureId);
    if (item) {
        item.toggleState = isChecked;
        item.status = isChecked ? "Enabled" : "Disabled";
    }
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Feature ${item ? item.name : featureId} is now ${isChecked ? 'Enabled' : 'Disabled'}`, isChecked ? 'success' : 'info');

    filterFmTable();
    updateFmKpis();
}

export function switchFmTab(btn, tabName) {
    const tabs = document.querySelectorAll('.fm-tabs-bar .fm-tab-btn');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Switched to tab: ${tabName}`);
}

export function switchFmSubTab(btn, tabName) {
    const tabs = document.querySelectorAll('.fm-sub-tabs .fm-sub-tab');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Viewing section: ${tabName}`);
}

export function filterFmTable() {
    const searchVal = (document.getElementById('fm-search-input')?.value || '').toLowerCase();
    const statusVal = document.getElementById('fm-filter-status')?.value || 'all';
    const categoryVal = (document.getElementById('fm-filter-category')?.value || 'all').toLowerCase();
    const envVal = (document.getElementById('fm-filter-env')?.value || 'all').toLowerCase();

    const filtered = sampleFmFeatures.filter(item => {
        const matchesSearch = !searchVal || 
            item.name.toLowerCase().includes(searchVal) || 
            item.description.toLowerCase().includes(searchVal);

        const matchesStatus = statusVal === 'all' || item.status.toLowerCase() === statusVal;
        const matchesCategory = categoryVal === 'all' || item.category.toLowerCase() === categoryVal;
        const matchesEnv = envVal === 'all' || item.env.toLowerCase() === envVal;

        return matchesSearch && matchesStatus && matchesCategory && matchesEnv;
    });

    renderFmTable(filtered);
}

export function resetFmFilters() {
    const sInput = document.getElementById('fm-search-input');
    if (sInput) sInput.value = '';

    const stFilter = document.getElementById('fm-filter-status');
    if (stFilter) stFilter.value = 'all';

    const catFilter = document.getElementById('fm-filter-category');
    if (catFilter) catFilter.value = 'all';

    const envFilter = document.getElementById('fm-filter-env');
    if (envFilter) envFilter.value = 'all';

    renderFmTable(sampleFmFeatures);
}

export function openFmAuditLogModal() {
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn("Opening Feature Audit Log...", "info");
}

export function openFmRequestsModal() {
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn("Opening Feature Requests...", "info");
}

export function openFmCreateFeatureModal() {
    const modal = document.getElementById('fm-modal-create-feature');
    const form = document.getElementById('form-fm-create-feature');
    if (form) form.reset();

    // Reset defaults
    if (typeof window.selectFmCfType === 'function') window.selectFmCfType('core');
    const descEl = document.getElementById('fm-cf-desc');
    const charCountEl = document.getElementById('fm-cf-char-count');
    if (descEl && charCountEl) {
        charCountEl.textContent = `${descEl.value.length}/500`;
    }

    if (typeof window.fmCfSetStep === 'function') window.fmCfSetStep(1);

    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
}

let fmCfCurrentStep = 1;

window.fmCfSetStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 5) return;
    fmCfCurrentStep = stepNum;

    for (let i = 1; i <= 5; i++) {
        const stepEl = document.getElementById(`fm-cf-step-${i}`);
        const paneEl = document.getElementById(`fm-cf-pane-${i}`);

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

    const btnPrev = document.getElementById('fm-cf-btn-prev');
    const btnNext = document.getElementById('fm-cf-btn-next');
    const btnSubmit = document.getElementById('fm-cf-btn-submit');

    if (btnPrev) btnPrev.style.display = (stepNum > 1) ? 'inline-block' : 'none';
    if (btnNext) btnNext.style.display = (stepNum < 5) ? 'inline-block' : 'none';
    if (btnSubmit) btnSubmit.style.display = (stepNum === 5) ? 'inline-block' : 'none';

    if (stepNum === 5) {
        window.populateFmCfReview();
    }
};

window.fmCfGoNext = function() {
    if (fmCfCurrentStep < 5) {
        window.fmCfSetStep(fmCfCurrentStep + 1);
    }
};

window.fmCfGoPrev = function() {
    if (fmCfCurrentStep > 1) {
        window.fmCfSetStep(fmCfCurrentStep - 1);
    }
};

window.updateFmCfCharCount = function(textarea) {
    if (!textarea) return;
    const countEl = document.getElementById('fm-cf-char-count');
    if (countEl) countEl.textContent = `${textarea.value.length}/500`;
};

window.selectFmCfType = function(type) {
    const types = ['core', 'integration', 'experimental'];
    types.forEach(t => {
        const labelEl = document.getElementById(`fm-cf-type-card-${t}`);
        const radioEl = labelEl ? labelEl.querySelector('input[type="radio"]') : null;
        if (labelEl) {
            if (t === type) {
                labelEl.classList.add('active');
                if (radioEl) radioEl.checked = true;
            } else {
                labelEl.classList.remove('active');
                if (radioEl) radioEl.checked = false;
            }
        }
    });
};

window.populateFmCfReview = function() {
    const nameVal = document.getElementById('fm-cf-name')?.value.trim() || 'Cover Letter Builder';
    const codeVal = document.getElementById('fm-cf-code')?.value.trim() || 'COVER_LETTER_BUILDER';
    const descVal = document.getElementById('fm-cf-desc')?.value.trim() || 'Allow users to create, edit, and manage personalized cover letters using templates and AI assistance.';
    const catVal = document.getElementById('fm-cf-category')?.value || 'Core Platform';
    const modVal = document.getElementById('fm-cf-module')?.value || 'Career Tools';
    const envVal = document.getElementById('fm-cf-env')?.value || 'Production';
    const statusVal = document.getElementById('fm-cf-status')?.value || 'Enabled';

    let typeVal = 'Core Feature';
    const activeRadio = document.querySelector('input[name="fm_cf_type"]:checked');
    if (activeRadio) {
        if (activeRadio.value === 'integration') typeVal = 'Integration';
        else if (activeRadio.value === 'experimental') typeVal = 'Experimental';
    }

    const revName = document.getElementById('fm-cf-rev-name');
    const revCode = document.getElementById('fm-cf-rev-code');
    const revCat = document.getElementById('fm-cf-rev-category');
    const revMod = document.getElementById('fm-cf-rev-module');
    const revType = document.getElementById('fm-cf-rev-type');
    const revStatus = document.getElementById('fm-cf-rev-status');
    const revEnv = document.getElementById('fm-cf-rev-env');
    const revDesc = document.getElementById('fm-cf-rev-desc');

    if (revName) revName.textContent = nameVal;
    if (revCode) revCode.textContent = codeVal.toUpperCase();
    if (revCat) revCat.textContent = catVal;
    if (revMod) revMod.textContent = modVal;
    if (revType) revType.textContent = typeVal;
    if (revStatus) revStatus.textContent = statusVal;
    if (revEnv) revEnv.textContent = envVal;
    if (revDesc) revDesc.textContent = descVal;
};

window.submitFmCreateFeature = function(e) {
    if (e) e.preventDefault();

    const nameVal = document.getElementById('fm-cf-name')?.value.trim() || 'Cover Letter Builder';
    const codeVal = document.getElementById('fm-cf-code')?.value.trim() || 'COVER_LETTER_BUILDER';
    const descVal = document.getElementById('fm-cf-desc')?.value.trim() || 'Allow users to create, edit, and manage personalized cover letters...';
    const catVal = document.getElementById('fm-cf-category')?.value || 'Core Platform';
    const statusVal = document.getElementById('fm-cf-status')?.value || 'Enabled';
    const envVal = document.getElementById('fm-cf-env')?.value || 'Production';

    const newFeature = {
        id: `feat-${Date.now()}`,
        name: nameVal,
        category: catVal,
        description: descVal,
        status: statusVal,
        toggleState: statusVal === 'Enabled',
        env: envVal,
        iconClass: 'purple',
        iconSymbol: nameVal.substring(0, 2).toUpperCase(),
        createdOn: 'Just now',
        lastUpdated: 'Just now',
        createdBy: 'Admin User'
    };

    if (window.sampleFmFeatures) {
        window.sampleFmFeatures.unshift(newFeature);
        if (typeof window.filterFmTable === 'function') window.filterFmTable();
        if (typeof window.updateFmKpis === 'function') window.updateFmKpis();
    }

    const modal = document.getElementById('fm-modal-create-feature');
    if (modal) {
        modal.style.display = 'none';
        modal.classList.remove('active');
    }

    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) {
        toastFn(`Feature "${nameVal}" created successfully!`, 'success');
    } else {
        alert(`Feature "${nameVal}" created successfully!`);
    }
};

export function editFmFeature() {
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Editing feature ${selectedFmFeatureId}...`, "info");
}

export function openFmConfigModal(id) {
    const targetId = id || selectedFmFeatureId;
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Opening Feature Configuration modal for ${targetId}...`, "info");
}

export function viewFmUsage(id) {
    const targetId = id || selectedFmFeatureId;
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Viewing analytics for ${targetId}...`, "info");
}

export function viewFmAuditLog() {
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn("Viewing Feature Audit Log...", "info");
}

export function changeFmPageSize(size) {
    const toastFn = window.showToast || window.aeShowToast;
    if (toastFn) toastFn(`Rows per page set to ${size}`);
}

if (typeof document !== 'undefined') {
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.fm-action-dropdown-wrapper')) {
            closeFmActionMenus();
        }
    });
}

if (typeof window !== 'undefined') {
    window.sampleFmFeatures = sampleFmFeatures;
    window.loadFeaturesView = loadFeaturesView;
    window.renderFmTable = renderFmTable;
    window.selectFmRow = selectFmRow;
    window.openFmViewFeatureModal = openFmViewFeatureModal;
    window.toggleFmRowActionMenu = toggleFmRowActionMenu;
    window.closeFmActionMenus = closeFmActionMenus;
    window.toggleFmSelectionMode = toggleFmSelectionMode;
    window.toggleFmSelectAll = toggleFmSelectAll;
    window.onFmRowCheckboxChange = onFmRowCheckboxChange;
    window.updateFmBulkBar = updateFmBulkBar;
    window.bulkFmAction = bulkFmAction;
    window.deleteFmFeature = deleteFmFeature;
    window.updateFmKpis = updateFmKpis;
    window.toggleFmFeature = toggleFmFeature;
    window.switchFmTab = switchFmTab;
    window.switchFmSubTab = switchFmSubTab;
    window.filterFmTable = filterFmTable;
    window.resetFmFilters = resetFmFilters;
    window.openFmAuditLogModal = openFmAuditLogModal;
    window.openFmRequestsModal = openFmRequestsModal;
    window.openFmCreateFeatureModal = openFmCreateFeatureModal;
    window.editFmFeature = editFmFeature;
    window.openFmConfigModal = openFmConfigModal;
    window.viewFmUsage = viewFmUsage;
    window.viewFmAuditLog = viewFmAuditLog;
    window.changeFmPageSize = changeFmPageSize;

    window.switchFmPopSubTab = function(btn, tabId) {
        const tabs = document.querySelectorAll('#fm-modal-view-feature .fm-sub-tab');
        tabs.forEach(t => t.classList.remove('active'));
        if (btn) btn.classList.add('active');

        const contents = document.querySelectorAll('#fm-modal-view-feature .fm-pop-tab-content');
        contents.forEach(c => c.style.display = 'none');

        const target = document.getElementById(`fm-${tabId}`);
        if (target) target.style.display = 'block';
        else {
            const first = document.getElementById('fm-pop-tab-overview');
            if (first) first.style.display = 'block';
        }
    };
    window.ensureFeaturesViewLoaded = loadFeaturesView;
    window.loadFeaturesView = loadFeaturesView;
}

if (typeof window !== 'undefined') {
    window.ensureFeaturesViewLoaded = loadFeaturesView;
    window.loadFeaturesView = loadFeaturesView;

    if (typeof document !== 'undefined') {
        if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', () => {
                if (document.getElementById('view-features')) {
                    loadFeaturesView();
                }
            });
        } else {
            if (document.getElementById('view-features')) {
                loadFeaturesView();
            }
        }
    }
}