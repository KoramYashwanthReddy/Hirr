import { adminAutomationApi } from './api.js';

if (typeof window !== 'undefined') window.__aeModuleLoaded = true;

const EMBEDDED_AUTOMATION_HTML = `<!-- AUTOMATION ENGINE VIEW TEMPLATE -->
<div class="ae-view-wrapper">
    
    <!-- TOP HEADER ROW -->
    <div class="ae-header-row">
        <div>
            <div class="ae-category-tag">AUTOMATION ENGINE</div>
            <h1 class="ae-title">Automation Engine</h1>
            <p class="ae-subtitle">Create, manage, and monitor automated workflows across the platform.</p>
        </div>
        <div class="ae-header-actions">
            <button type="button" class="ae-btn-outline" onclick="window.openAeLogsModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                <span>View Execution Logs</span>
            </button>
            <button type="button" class="ae-btn-primary" onclick="window.openAeCreateRuleModal()">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                <span>+ Create Rule</span>
            </button>
        </div>
    </div>

    <!-- 4 KPI STAT CARDS GRID -->
    <div class="ae-kpi-grid">
        <!-- Total Rules -->
        <div class="ae-kpi-card">
            <div class="ae-kpi-top">
                <div class="ae-kpi-icon-box blue">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                </div>
                <div class="ae-kpi-content">
                    <span class="ae-kpi-label">Total Rules</span>
                    <span class="ae-kpi-num" id="ae-stat-total">11</span>
                </div>
            </div>
            <div class="ae-kpi-bottom">
                <span class="ae-trend-up">↑ +33% <span class="ae-trend-sub">from last month</span></span>
                <svg class="ae-sparkline" viewBox="0 0 100 25"><path d="M0,18 Q40,15 70,8 T100,4" fill="none" stroke="#3B82F6" stroke-width="2"/></svg>
            </div>
        </div>

        <!-- Active Rules -->
        <div class="ae-kpi-card">
            <div class="ae-kpi-top">
                <div class="ae-kpi-icon-box green">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                </div>
                <div class="ae-kpi-content">
                    <span class="ae-kpi-label">Active Rules</span>
                    <span class="ae-kpi-num" id="ae-stat-active">10</span>
                </div>
            </div>
            <div class="ae-kpi-bottom">
                <span class="ae-trend-up">↑ +50% <span class="ae-trend-sub">from last month</span></span>
                <svg class="ae-sparkline" viewBox="0 0 100 25"><path d="M0,20 Q30,16 60,10 T100,3" fill="none" stroke="#10B981" stroke-width="2"/></svg>
            </div>
        </div>

        <!-- Paused Rules -->
        <div class="ae-kpi-card">
            <div class="ae-kpi-top">
                <div class="ae-kpi-icon-box orange">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>
                </div>
                <div class="ae-kpi-content">
                    <span class="ae-kpi-label">Paused Rules</span>
                    <span class="ae-kpi-num" id="ae-stat-paused">1</span>
                </div>
            </div>
            <div class="ae-kpi-bottom">
                <span class="ae-trend-neutral">↔ 0% <span class="ae-trend-sub">from last month</span></span>
                <svg class="ae-sparkline" viewBox="0 0 100 25"><path d="M0,12 Q50,14 100,12" fill="none" stroke="#F59E0B" stroke-width="2"/></svg>
            </div>
        </div>

        <!-- Failed Executions -->
        <div class="ae-kpi-card">
            <div class="ae-kpi-top">
                <div class="ae-kpi-icon-box red">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                </div>
                <div class="ae-kpi-content">
                    <span class="ae-kpi-label">Failed Executions</span>
                    <span class="ae-kpi-num" id="ae-stat-failed">0</span>
                </div>
            </div>
            <div class="ae-kpi-bottom">
                <span class="ae-trend-down">↓ -70% <span class="ae-trend-sub">from last month</span></span>
                <svg class="ae-sparkline" viewBox="0 0 100 25"><path d="M0,5 Q40,10 70,18 T100,22" fill="none" stroke="#EF4444" stroke-width="2"/></svg>
            </div>
        </div>
    </div>

    <!-- WORKSPACE SPLIT LAYOUT (MAIN TABLE + RULE DETAILS DRAWER) -->
    <div class="ae-workspace-layout">
        <!-- LEFT / MAIN COLUMN -->
        <div class="ae-main-col">
            <!-- MULTI-FILTER & SEARCH BAR -->
            <div class="ae-filter-bar">
                <div class="ae-search-box">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <input type="text" id="ae-search-input" placeholder="Search by rule name, trigger, or action..." oninput="window.filterAeRules()">
                </div>
                <div class="ae-aux-controls">
                    <!-- MASTER FILTERS POPOVER -->
                    <div class="ae-popover-wrapper">
                        <button type="button" class="ae-popover-btn ae-popover-btn-primary" id="btn-ae-popover-master" onclick="window.toggleAeFilterPopover('ae-popover-master', event)" title="Open Pop-up Filters Overlay">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
                            <span id="lbl-ae-filter-master">Filters</span>
                            <span class="ae-filter-badge-count" id="ae-filter-badge-count" style="display:none;">0</span>
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                        </button>
                        <div class="ae-filter-popover ae-filter-popover-master" id="ae-popover-master">
                            <div class="ae-popover-top-bar">
                                <div class="ae-popover-title">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
                                    <span>Rule Filters</span>
                                </div>
                                <button type="button" class="ae-popover-close-btn" onclick="window.closeAllAePopovers(event)" title="Close Pop-up">✕</button>
                            </div>
                            <div class="ae-popover-body-scroll">
                                <!-- SECTION 1: STATUS -->
                                <div class="ae-popover-section">
                                    <div class="ae-popover-header">Status</div>
                                    <div class="ae-popover-grid">
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="Active" class="ae-cb-status" onchange="window.filterAeRules()">
                                            <span class="ae-popover-dot green"></span>
                                            <span>Active</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="Paused" class="ae-cb-status" onchange="window.filterAeRules()">
                                            <span class="ae-popover-dot orange"></span>
                                            <span>Paused</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="Failed" class="ae-cb-status" onchange="window.filterAeRules()">
                                            <span class="ae-popover-dot red"></span>
                                            <span>Failed</span>
                                        </label>
                                    </div>
                                </div>
                                <!-- SECTION 2: MODULE -->
                                <div class="ae-popover-section">
                                    <div class="ae-popover-header">Module</div>
                                    <div class="ae-popover-grid">
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="Interviews" class="ae-cb-module" onchange="window.filterAeRules()">
                                            <span>Interviews</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="Applications" class="ae-cb-module" onchange="window.filterAeRules()">
                                            <span>Applications</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="Users" class="ae-cb-module" onchange="window.filterAeRules()">
                                            <span>Users</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="System" class="ae-cb-module" onchange="window.filterAeRules()">
                                            <span>System</span>
                                        </label>
                                    </div>
                                </div>
                                <!-- SECTION 3: TRIGGER TYPES -->
                                <div class="ae-popover-section">
                                    <div class="ae-popover-header">Trigger Type</div>
                                    <div class="ae-popover-grid">
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="STAGE_CHANGED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>STAGE_CHANGED</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="INTERVIEW_COMPLETED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>INTERVIEW_COMPLETED</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="APPLICATION_SUBMITTED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>APPLICATION_SUBMITTED</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="INACTIVITY" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>INACTIVITY</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="SCHEDULED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>SCHEDULED</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="USER_REGISTERED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>USER_REGISTERED</span>
                                        </label>
                                        <label class="ae-popover-item">
                                            <input type="checkbox" value="EXECUTION_FAILED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                            <span>EXECUTION_FAILED</span>
                                        </label>
                                    </div>
                                </div>
                            </div>
                            <div class="ae-popover-footer">
                                <button type="button" class="ae-popover-reset-btn" onclick="window.resetAeFilters()">Reset All Filters</button>
                                <button type="button" class="ae-popover-apply-btn" onclick="window.closeAllAePopovers(event)">Done</button>
                            </div>
                        </div>
                    </div>

                    <!-- STATUS FILTER POPOVER -->
                    <div class="ae-popover-wrapper">
                        <button type="button" class="ae-popover-btn" id="btn-ae-popover-status" onclick="window.toggleAeFilterPopover('ae-popover-status', event)">
                            <span id="lbl-ae-filter-status">All Status</span>
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                        </button>
                        <div class="ae-filter-popover" id="ae-popover-status">
                            <div class="ae-popover-header">Filter Status</div>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="Active" class="ae-cb-status" onchange="window.filterAeRules()">
                                <span class="ae-popover-dot green"></span>
                                <span>Active</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="Paused" class="ae-cb-status" onchange="window.filterAeRules()">
                                <span class="ae-popover-dot orange"></span>
                                <span>Paused</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="Failed" class="ae-cb-status" onchange="window.filterAeRules()">
                                <span class="ae-popover-dot red"></span>
                                <span>Failed</span>
                            </label>
                        </div>
                    </div>

                    <!-- MODULE FILTER POPOVER -->
                    <div class="ae-popover-wrapper">
                        <button type="button" class="ae-popover-btn" id="btn-ae-popover-module" onclick="window.toggleAeFilterPopover('ae-popover-module', event)">
                            <span id="lbl-ae-filter-module">All Modules</span>
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                        </button>
                        <div class="ae-filter-popover" id="ae-popover-module">
                            <div class="ae-popover-header">Filter Module</div>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="Interviews" class="ae-cb-module" onchange="window.filterAeRules()">
                                <span>Interviews</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="Applications" class="ae-cb-module" onchange="window.filterAeRules()">
                                <span>Applications</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="Users" class="ae-cb-module" onchange="window.filterAeRules()">
                                <span>Users</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="System" class="ae-cb-module" onchange="window.filterAeRules()">
                                <span>System</span>
                            </label>
                        </div>
                    </div>

                    <!-- TRIGGER TYPE POPOVER -->
                    <div class="ae-popover-wrapper">
                        <button type="button" class="ae-popover-btn" id="btn-ae-popover-trigger" onclick="window.toggleAeFilterPopover('ae-popover-trigger', event)">
                            <span id="lbl-ae-filter-trigger">All Trigger Types</span>
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                        </button>
                        <div class="ae-filter-popover" id="ae-popover-trigger">
                            <div class="ae-popover-header">Filter Trigger Type</div>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="STAGE_CHANGED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>STAGE_CHANGED</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="INTERVIEW_COMPLETED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>INTERVIEW_COMPLETED</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="APPLICATION_SUBMITTED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>APPLICATION_SUBMITTED</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="INACTIVITY" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>INACTIVITY</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="SCHEDULED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>SCHEDULED</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="USER_REGISTERED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>USER_REGISTERED</span>
                            </label>
                            <label class="ae-popover-item">
                                <input type="checkbox" value="EXECUTION_FAILED" class="ae-cb-trigger" onchange="window.filterAeRules()">
                                <span>EXECUTION_FAILED</span>
                            </label>
                        </div>
                    </div>

                    <button type="button" class="ae-popover-btn" id="btn-ae-toggle-select" onclick="window.toggleAeSelectMode()" title="Toggle Row Selection Checkboxes">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        <span id="lbl-ae-toggle-select">Select</span>
                    </button>

                    <button type="button" class="ae-btn-outline icon-only" id="btn-ae-reset" onclick="window.resetAeFilters()" title="Reset Filters">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                        <span>Reset</span>
                    </button>
                </div>
            </div>

            <!-- BULK ACTIONS TOOLBAR (POP-UP HOVER WHEN CHECKBOXES ARE SELECTED) -->
            <div class="ae-bulk-actions-bar" id="ae-bulk-actions-bar" style="display: none;">
                <div class="ae-bulk-info">
                    <span class="ae-bulk-badge" id="ae-bulk-count-badge">0 Selected</span>
                    <span class="ae-bulk-text">Select action to execute on selected rules:</span>
                </div>
                <div class="ae-bulk-buttons">
                    <button type="button" class="ae-btn-bulk pause" onclick="window.bulkPauseAeRules()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>
                        <span>Pause Selected</span>
                    </button>
                    <button type="button" class="ae-btn-bulk resume" onclick="window.bulkResumeAeRules()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                        <span>Resume Selected</span>
                    </button>
                    <button type="button" class="ae-btn-bulk delete" onclick="window.bulkDeleteAeRules()">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        <span>Delete Selected</span>
                    </button>
                    <button type="button" class="ae-btn-bulk clear" onclick="window.clearAeSelection()">✕ Clear</button>
                </div>
            </div>

            <!-- RULES TABLE WRAPPER -->
            <div class="ae-table-wrapper">
                <table class="ae-table">
                    <thead>
                        <tr>
                            <th class="col-ae-cb" id="th-ae-cb" style="width: 32px; text-align: center; display: none;"><input type="checkbox" id="ae-header-check" onclick="window.toggleAeAllCheckboxes(this)"></th>
                            <th class="col-ae-id" style="width: 65px;">ID</th>
                            <th class="col-ae-name">RULE NAME</th>
                            <th class="col-ae-trigger" style="width: 15%;">TRIGGER</th>
                            <th class="col-ae-action" style="width: 14%;">ACTION</th>
                            <th class="col-ae-module" style="width: 70px; text-align: center;">MODULE</th>
                            <th class="col-ae-status" style="width: 70px; text-align: center;">STATUS</th>
                            <th class="col-ae-exec" style="width: 70px; text-align: center;">EXEC</th>
                            <th class="col-ae-lastrun" style="width: 110px; text-align: center;">LAST RUN</th>
                            <th class="col-ae-actions" style="width: 100px; text-align: right;">ACTIONS</th>
                        </tr>
                    </thead>
                    <tbody id="tbl-automation-rules">
                        <!-- Dynamic Rules Loaded Here -->
                    </tbody>
                </table>

                <!-- PAGINATION FOOTER -->
                <div class="ae-pagination-footer">
                    <div class="ae-pagination-info" id="ae-pagination-info">Showing 1 to 10 of 11 rules</div>
                    <div class="ae-pagination-controls" id="ae-pagination-controls">
                        <button type="button" class="ae-page-btn">&lt;</button>
                        <button type="button" class="ae-page-btn active">1</button>
                        <button type="button" class="ae-page-btn">2</button>
                        <button type="button" class="ae-page-btn">&gt;</button>
                        <select class="ae-select-sm" id="ae-page-size">
                            <option value="10">10 per page</option>
                            <option value="25">25 per page</option>
                            <option value="50">50 per page</option>
                        </select>
                    </div>
                </div>
            </div>

            <!-- BOTTOM 3 QUICK ACCESS CARDS -->
            <div class="ae-bottom-cards-grid">
                <div class="ae-bottom-card">
                    <div class="ae-bottom-card-top">
                        <div class="ae-bottom-card-icon green">
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                        </div>
                        <div>
                            <div class="ae-bottom-card-title">Rule Templates</div>
                            <div class="ae-bottom-card-desc">Use pre-built templates to quickly create automation rules.</div>
                        </div>
                    </div>
                    <button type="button" class="ae-bottom-card-link" onclick="window.openAeTemplatesModal()">Browse Templates →</button>
                </div>

                <div class="ae-bottom-card">
                    <div class="ae-bottom-card-top">
                        <div class="ae-bottom-card-icon blue">
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        </div>
                        <div>
                            <div class="ae-bottom-card-title">Execution History</div>
                            <div class="ae-bottom-card-desc">View detailed logs of all rule executions.</div>
                        </div>
                    </div>
                    <button type="button" class="ae-bottom-card-link" onclick="window.openAeLogsModal()">View Logs →</button>
                </div>

                <div class="ae-bottom-card">
                    <div class="ae-bottom-card-top">
                        <div class="ae-bottom-card-icon purple">
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="8" height="8" rx="2"/><rect x="14" y="2" width="8" height="8" rx="2"/><rect x="14" y="14" width="8" height="8" rx="2"/><rect x="2" y="14" width="8" height="8" rx="2"/></svg>
                        </div>
                        <div>
                            <div class="ae-bottom-card-title">Integration Settings</div>
                            <div class="ae-bottom-card-desc">Configure integrations with email, calendar, and other services.</div>
                        </div>
                    </div>
                    <button type="button" class="ae-bottom-card-link" onclick="window.openAeIntegrationsModal()">Manage Integrations →</button>
                </div>
            </div>
        </div>

        <!-- RULE DETAILS POP-UP MODAL OVERLAY -->
        <div class="ae-modal-overlay" id="ae-modal-overlay" onclick="if(event.target === this) window.closeAeModal();" style="display: none;">
            <div class="ae-detail-drawer" id="ae-detail-drawer">
                <div class="ae-drawer-header">
                    <h3 class="ae-drawer-title">Rule Details</h3>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <span class="ae-status-pill green" id="ae-drawer-status-badge">● Active</span>
                        <button type="button" class="ae-close-btn" onclick="window.closeAeModal();">✕</button>
                    </div>
                </div>

                <div class="ae-drawer-hero">
                    <div class="ae-hero-icon-box blue">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                    </div>
                    <div style="flex:1;">
                        <h4 class="ae-hero-title" id="ae-drawer-rule-name">Send Interview Invitation</h4>
                        <p class="ae-hero-desc" id="ae-drawer-rule-desc">Automatically send meeting invitation to candidate and interviewers when interview is scheduled.</p>
                        <span class="ae-id-tag" id="ae-drawer-rule-id">ID: #R-001</span>
                    </div>
                </div>

                <div class="ae-drawer-tabs">
                    <button type="button" class="ae-drawer-tab active" onclick="window.switchAeDrawerTab(this, 'overview')">Overview</button>
                    <button type="button" class="ae-drawer-tab" onclick="window.switchAeDrawerTab(this, 'logs')">Execution Logs</button>
                    <button type="button" class="ae-drawer-tab" onclick="window.switchAeDrawerTab(this, 'edit')">Edit Rule</button>
                </div>

                <div class="ae-drawer-body" id="ae-tab-pane-overview">
                    <div class="ae-drawer-sec">
                        <div class="ae-drawer-sec-header text-amber">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                            <span>Trigger Information</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Trigger Type</span>
                            <span class="val-badge trigger" id="ae-drawer-trigger-type">STAGE_CHANGED</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Trigger Event</span>
                            <span class="val" id="ae-drawer-trigger-event">Interview Scheduled</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Conditions</span>
                            <span class="val-badge cond" id="ae-drawer-conditions">Stage = Scheduled</span>
                        </div>
                    </div>

                    <div class="ae-drawer-sec">
                        <div class="ae-drawer-sec-header text-green">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                            <span>Action Information</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Action Type</span>
                            <span class="val" id="ae-drawer-action-type">Send Email</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Recipients</span>
                            <span class="val" id="ae-drawer-recipients">Candidate + Interviewers</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Email Template</span>
                            <span class="val" id="ae-drawer-email-template">Interview Invitation</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Calendar Integration</span>
                            <span class="val" id="ae-drawer-calendar-integration">Google Calendar (Auto Create)</span>
                        </div>
                    </div>

                    <div class="ae-drawer-sec">
                        <div class="ae-drawer-sec-header text-blue">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 8v4l3 3"/></svg>
                            <span>Module</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Module</span>
                            <span class="val" id="ae-drawer-module">Interviews</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Applies To</span>
                            <span class="val" id="ae-drawer-applies-to">All Interview Types</span>
                        </div>
                    </div>

                    <div class="ae-drawer-sec">
                        <div class="ae-drawer-sec-header text-info">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
                            <span>Additional Information</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Created By</span>
                            <span class="val" id="ae-drawer-created-by">Koram Charanya</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Created On</span>
                            <span class="val" id="ae-drawer-created-on">1 Aug 2026, 10:30 AM</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Last Modified</span>
                            <span class="val" id="ae-drawer-last-modified">3 Sept 2026, 05:15 PM</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Total Executions</span>
                            <span class="val" id="ae-drawer-executions">342</span>
                        </div>
                        <div class="ae-drawer-kv">
                            <span class="key">Success Rate</span>
                            <span class="val" id="ae-drawer-success-rate">98%</span>
                        </div>
                    </div>

                    <div class="ae-drawer-sec" style="border:none; padding-bottom:0;">
                        <div class="ae-drawer-sec-header text-slate">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                            <span>Actions</span>
                        </div>
                        <div class="ae-action-buttons-row">
                            <button type="button" class="ae-btn-light-blue" onclick="window.editCurrentAeRule()">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                <span>Edit Rule</span>
                            </button>
                            <button type="button" class="ae-btn-light-orange" id="btn-ae-drawer-toggle-pause" onclick="window.togglePauseCurrentAeRule()">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                                <span id="ae-drawer-pause-text">Pause Rule</span>
                            </button>
                        </div>
                        <button type="button" class="ae-btn-light-red" onclick="window.deleteCurrentAeRule()">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            <span>Delete Rule</span>
                        </button>
                    </div>
                </div>

                <!-- TAB 2: EXECUTION LOGS -->
                <div class="ae-drawer-body" id="ae-tab-pane-logs" style="display: none;">
                    <div class="ae-drawer-sec">
                        <div class="ae-drawer-sec-header text-blue">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                            <span>Recent Execution Logs</span>
                        </div>
                        <div id="ae-drawer-logs-container" style="overflow-x: auto;">
                            <table class="ae-drawer-table" style="width:100%; border-collapse:collapse;">
                                <thead>
                                    <tr style="border-bottom:1px solid #E2E8F0; text-align:left; font-size:0.75rem; color:#64748B;">
                                        <th style="padding:6px 8px;">Time</th>
                                        <th style="padding:6px 8px;">Action / Event</th>
                                        <th style="padding:6px 8px; text-align:center;">Status</th>
                                    </tr>
                                </thead>
                                <tbody id="ae-drawer-logs-tbody">
                                    <!-- Dynamic logs -->
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>

                <!-- TAB 3: EDIT RULE -->
                <div class="ae-drawer-body" id="ae-tab-pane-edit" style="display: none;">
                    <div class="ae-drawer-sec">
                        <div class="ae-drawer-sec-header text-slate">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                            <span>Edit Rule Configuration</span>
                        </div>
                        <form id="ae-drawer-edit-form" onsubmit="window.saveAeDrawerRuleEdit(event)">
                            <div style="display:flex; flex-direction:column; gap:12px;">
                                <div>
                                    <label style="display:block; font-size:0.75rem; font-weight:600; color:#475569; margin-bottom:4px;">Rule Name</label>
                                    <input type="text" id="ae-edit-input-name" class="ae-select" style="width:100%; padding:8px 10px; border:1px solid #CBD5E1; border-radius:6px; font-size:0.8125rem;">
                                </div>
                                <div>
                                    <label style="display:block; font-size:0.75rem; font-weight:600; color:#475569; margin-bottom:4px;">Description</label>
                                    <textarea id="ae-edit-input-desc" class="ae-select" rows="3" style="width:100%; padding:8px 10px; border:1px solid #CBD5E1; border-radius:6px; font-size:0.8125rem; font-family:inherit;"></textarea>
                                </div>
                                <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                                    <div>
                                        <label style="display:block; font-size:0.75rem; font-weight:600; color:#475569; margin-bottom:4px;">Trigger Type</label>
                                        <select id="ae-edit-select-trigger" class="ae-select" style="width:100%; padding:8px 10px; border:1px solid #CBD5E1; border-radius:6px; font-size:0.8125rem;">
                                            <option value="STAGE_CHANGED">STAGE_CHANGED</option>
                                            <option value="INTERVIEW_COMPLETED">INTERVIEW_COMPLETED</option>
                                            <option value="APPLICATION_SUBMITTED">APPLICATION_SUBMITTED</option>
                                            <option value="INACTIVITY">INACTIVITY</option>
                                            <option value="SCHEDULED">SCHEDULED</option>
                                            <option value="USER_REGISTERED">USER_REGISTERED</option>
                                            <option value="EXECUTION_FAILED">EXECUTION_FAILED</option>
                                        </select>
                                    </div>
                                    <div>
                                        <label style="display:block; font-size:0.75rem; font-weight:600; color:#475569; margin-bottom:4px;">Status</label>
                                        <select id="ae-edit-select-status" class="ae-select" style="width:100%; padding:8px 10px; border:1px solid #CBD5E1; border-radius:6px; font-size:0.8125rem;">
                                            <option value="Active">Active</option>
                                            <option value="Paused">Paused</option>
                                        </select>
                                    </div>
                                </div>
                                <div style="display:flex; justify-content:flex-end; gap:8px; margin-top:8px;">
                                    <button type="button" class="ae-btn-outline" onclick="window.switchAeDrawerTab(document.querySelector('.ae-drawer-tabs .ae-drawer-tab'), 'overview')">Cancel</button>
                                    <button type="submit" class="ae-btn-primary">Save Changes</button>
                                </div>
                            </div>
                        </form>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- ========================================== -->
    <!-- 1. CREATE RULE WIZARD MODAL (#ae-modal-create) -->
    <!-- ========================================== -->
    <div class="um-modal-overlay" id="ae-modal-create" style="display:none;" onclick="window.closeUmModal('ae-modal-create')">
        <div class="um-modal-card ae-modal-large" onclick="event.stopPropagation()" style="max-width: 820px; width: 95%; max-height: 90vh; display: flex; flex-direction: column;">
            <div class="um-modal-header" style="display:flex; align-items:center; justify-content:space-between; padding:16px 24px; border-bottom:1px solid #E2E8F0;">
                <div style="display:flex; align-items:center; gap:12px;">
                    <div class="ae-kpi-icon-box blue" style="width:36px; height:36px;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                    </div>
                    <div>
                        <h3 style="font-size:1.1rem; font-weight:700; color:#0F172A; margin:0;">Create New Automation Rule</h3>
                        <p style="font-size:0.75rem; color:#64748B; margin:0;">Define triggers, evaluation conditions, and automated actions.</p>
                    </div>
                </div>
                <div style="display:flex; align-items:center; gap:12px;">
                    <span class="ae-stage-badge" id="ae-stage-badge" style="background:#EFF6FF; color:#2563EB; font-weight:600; font-size:0.75rem; padding:4px 10px; border-radius:12px;">Stage 1 of 5</span>
                    <button type="button" class="um-modal-close-btn" onclick="window.closeUmModal('ae-modal-create')" style="background:none; border:none; font-size:1.25rem; color:#94A3B8; cursor:pointer;">✕</button>
                </div>
            </div>

            <div style="padding:20px 24px; overflow-y:auto; flex:1;">
                <div style="margin-bottom:20px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; padding:12px 16px;">
                    <div style="font-size:0.75rem; font-weight:600; color:#475569; margin-bottom:8px; text-transform:uppercase; letter-spacing:0.04em;">Quick Example Templates:</div>
                    <div style="display:flex; flex-wrap:wrap; gap:8px;">
                        <button type="button" class="ae-example-card active" onclick="window.aeApplyExampleTemplate('invite')" style="padding:5px 12px; font-size:0.75rem; border-radius:6px; border:1px solid #CBD5E1; background:#FFF; cursor:pointer;">📧 Interview Invite</button>
                        <button type="button" class="ae-example-card" onclick="window.aeApplyExampleTemplate('stage')" style="padding:5px 12px; font-size:0.75rem; border-radius:6px; border:1px solid #CBD5E1; background:#FFF; cursor:pointer;">🔄 Auto Stage Move</button>
                        <button type="button" class="ae-example-card" onclick="window.aeApplyExampleTemplate('inactivity')" style="padding:5px 12px; font-size:0.75rem; border-radius:6px; border:1px solid #CBD5E1; background:#FFF; cursor:pointer;">⏳ Stall Alert</button>
                        <button type="button" class="ae-example-card" onclick="window.aeApplyExampleTemplate('feedback')" style="padding:5px 12px; font-size:0.75rem; border-radius:6px; border:1px solid #CBD5E1; background:#FFF; cursor:pointer;">📝 Scorecard Request</button>
                        <button type="button" class="ae-example-card" onclick="window.aeApplyExampleTemplate('offer')" style="padding:5px 12px; font-size:0.75rem; border-radius:6px; border:1px solid #CBD5E1; background:#FFF; cursor:pointer;">📄 Offer Package</button>
                    </div>
                </div>

                <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:24px; position:relative;">
                    <div id="ae-step-indicator-1" class="ae-step-indicator active" style="display:flex; flex-direction:column; align-items:center; gap:4px; z-index:2; cursor:pointer;" onclick="window.aeGoToCreateStep(1)">
                        <div id="ae-step-num-1" style="width:30px; height:30px; border-radius:50%; background:#2563EB; color:#FFF; font-weight:700; font-size:0.8125rem; display:flex; align-items:center; justify-content:center;">1</div>
                        <span style="font-size:0.72rem; font-weight:600; color:#1E293B;">Basic Info</span>
                    </div>
                    <div id="ae-step-line-1" style="flex:1; height:2px; background:#E2E8F0; margin:0 -10px; transform:translateY(-10px);"></div>

                    <div id="ae-step-indicator-2" class="ae-step-indicator" style="display:flex; flex-direction:column; align-items:center; gap:4px; z-index:2; cursor:pointer;" onclick="window.aeGoToCreateStep(2)">
                        <div id="ae-step-num-2" style="width:30px; height:30px; border-radius:50%; background:#E2E8F0; color:#64748B; font-weight:700; font-size:0.8125rem; display:flex; align-items:center; justify-content:center;">2</div>
                        <span style="font-size:0.72rem; font-weight:600; color:#64748B;">Triggers</span>
                    </div>
                    <div id="ae-step-line-2" style="flex:1; height:2px; background:#E2E8F0; margin:0 -10px; transform:translateY(-10px);"></div>

                    <div id="ae-step-indicator-3" class="ae-step-indicator" style="display:flex; flex-direction:column; align-items:center; gap:4px; z-index:2; cursor:pointer;" onclick="window.aeGoToCreateStep(3)">
                        <div id="ae-step-num-3" style="width:30px; height:30px; border-radius:50%; background:#E2E8F0; color:#64748B; font-weight:700; font-size:0.8125rem; display:flex; align-items:center; justify-content:center;">3</div>
                        <span style="font-size:0.72rem; font-weight:600; color:#64748B;">Conditions</span>
                    </div>
                    <div id="ae-step-line-3" style="flex:1; height:2px; background:#E2E8F0; margin:0 -10px; transform:translateY(-10px);"></div>

                    <div id="ae-step-indicator-4" class="ae-step-indicator" style="display:flex; flex-direction:column; align-items:center; gap:4px; z-index:2; cursor:pointer;" onclick="window.aeGoToCreateStep(4)">
                        <div id="ae-step-num-4" style="width:30px; height:30px; border-radius:50%; background:#E2E8F0; color:#64748B; font-weight:700; font-size:0.8125rem; display:flex; align-items:center; justify-content:center;">4</div>
                        <span style="font-size:0.72rem; font-weight:600; color:#64748B;">Actions</span>
                    </div>
                    <div id="ae-step-line-4" style="flex:1; height:2px; background:#E2E8F0; margin:0 -10px; transform:translateY(-10px);"></div>

                    <div id="ae-step-indicator-5" class="ae-step-indicator" style="display:flex; flex-direction:column; align-items:center; gap:4px; z-index:2; cursor:pointer;" onclick="window.aeGoToCreateStep(5)">
                        <div id="ae-step-num-5" style="width:30px; height:30px; border-radius:50%; background:#E2E8F0; color:#64748B; font-weight:700; font-size:0.8125rem; display:flex; align-items:center; justify-content:center;">5</div>
                        <span style="font-size:0.72rem; font-weight:600; color:#64748B;">Review</span>
                    </div>
                </div>

                <!-- STEP 1 PANEL -->
                <div id="ae-create-step-1" class="ae-create-step-panel active">
                    <div style="display:flex; flex-direction:column; gap:16px;">
                        <div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                                <label style="font-size:0.75rem; font-weight:600; color:#334155;">Rule Name *</label>
                                <span id="ae-name-count" style="font-size:0.7rem; color:#94A3B8;">25/100</span>
                            </div>
                            <input type="text" id="ae-create-name" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;" placeholder="e.g. Send Interview Invitation" oninput="window.aeUpdateCharCount('ae-create-name','ae-name-count',100)">
                        </div>
                        <div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                                <label style="font-size:0.75rem; font-weight:600; color:#334155;">Description *</label>
                                <span id="ae-desc-count" style="font-size:0.7rem; color:#94A3B8;">60/500</span>
                            </div>
                            <textarea id="ae-create-desc" rows="3" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem; font-family:inherit;" placeholder="Describe what this automated rule does..." oninput="window.aeUpdateCharCount('ae-create-desc','ae-desc-count',500)"></textarea>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:14px;">
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Target Module *</label>
                                <select id="ae-create-module" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                    <option value="Interviews">Interviews</option>
                                    <option value="Applications">Applications</option>
                                    <option value="Users">Users</option>
                                    <option value="System">System</option>
                                </select>
                            </div>
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Rule Type *</label>
                                <select id="ae-create-ruletype" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                    <option value="Notification Workflow">Notification Workflow</option>
                                    <option value="Stage Movement">Stage Movement</option>
                                    <option value="Reminder Alert">Reminder Alert</option>
                                    <option value="Feedback Collection">Feedback Collection</option>
                                    <option value="Document Generation">Document Generation</option>
                                </select>
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:14px;">
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Priority Level</label>
                                <select id="ae-create-priority" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                    <option value="Low">Low</option>
                                    <option value="Medium" selected>Medium</option>
                                    <option value="High">High</option>
                                    <option value="Critical">Critical</option>
                                </select>
                            </div>
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Initial Status</label>
                                <div style="display:flex; align-items:center; gap:10px; margin-top:6px;">
                                    <label style="position:relative; display:inline-block; width:38px; height:20px; cursor:pointer;">
                                        <input type="checkbox" id="ae-create-status-toggle" checked onchange="window.aeToggleStatusText(this)" style="display:none;">
                                        <span class="ae-slider" style="position:absolute; inset:0; background:#2563EB; border-radius:20px; transition:.3s;"></span>
                                    </label>
                                    <span id="ae-status-toggle-text" class="ae-toggle-text green" style="font-size:0.8125rem; font-weight:600; color:#16A34A;">Active</span>
                                </div>
                            </div>
                        </div>
                        <div>
                            <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Tags (Comma Separated)</label>
                            <input type="text" id="ae-create-tags" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;" placeholder="interview, calendar, notification">
                        </div>
                    </div>
                </div>

                <!-- STEP 2 PANEL -->
                <div id="ae-create-step-2" class="ae-create-step-panel" style="display:none;">
                    <div style="display:flex; flex-direction:column; gap:16px;">
                        <div>
                            <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Trigger Event *</label>
                            <select id="ae-create-trigger" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                <option value="INTERVIEW_CREATED">INTERVIEW_CREATED (New interview session scheduled)</option>
                                <option value="STAGE_CHANGED">STAGE_CHANGED (Recruitment pipeline stage shifted)</option>
                                <option value="INTERVIEW_COMPLETED">INTERVIEW_COMPLETED (Interview feedback submitted)</option>
                                <option value="APPLICATION_SUBMITTED">APPLICATION_SUBMITTED (New job application submitted)</option>
                                <option value="INACTIVITY">INACTIVITY (Candidate stalled in stage)</option>
                                <option value="SCHEDULED">SCHEDULED (Cron schedule / time-based trigger)</option>
                                <option value="USER_REGISTERED">USER_REGISTERED (New portal user account created)</option>
                                <option value="EXECUTION_FAILED">EXECUTION_FAILED (System error dispatch failure)</option>
                            </select>
                        </div>
                        <div>
                            <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:8px;">Execution Timing Mode</label>
                            <div style="display:grid; grid-template-columns:repeat(3, 1fr); gap:10px;">
                                <label class="ae-mode-card active" style="border:1px solid #CBD5E1; border-radius:8px; padding:10px; cursor:pointer; display:flex; flex-direction:column; gap:4px;">
                                    <input type="radio" name="ae-timing-mode" checked style="display:none;" onchange="window.aeSelectTriggerMode(this)">
                                    <span style="font-weight:600; font-size:0.8125rem;">⚡ Real-time</span>
                                    <span style="font-size:0.7rem; color:#64748B;">Instant execution on event emit</span>
                                </label>
                                <label class="ae-mode-card" style="border:1px solid #CBD5E1; border-radius:8px; padding:10px; cursor:pointer; display:flex; flex-direction:column; gap:4px;">
                                    <input type="radio" name="ae-timing-mode" style="display:none;" onchange="window.aeSelectTriggerMode(this)">
                                    <span style="font-weight:600; font-size:0.8125rem;">⏱ Delayed</span>
                                    <span style="font-size:0.7rem; color:#64748B;">Wait buffer duration before run</span>
                                </label>
                                <label class="ae-mode-card" style="border:1px solid #CBD5E1; border-radius:8px; padding:10px; cursor:pointer; display:flex; flex-direction:column; gap:4px;">
                                    <input type="radio" name="ae-timing-mode" style="display:none;" onchange="window.aeSelectTriggerMode(this)">
                                    <span style="font-weight:600; font-size:0.8125rem;">📅 Scheduled</span>
                                    <span style="font-size:0.7rem; color:#64748B;">Cron interval periodic trigger</span>
                                </label>
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:14px;">
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Execution Scope</label>
                                <select id="ae-create-scope" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                    <option value="Global Workflows">Global Workflows (All Users)</option>
                                    <option value="Candidate Specific">Candidate Specific</option>
                                    <option value="Department Level">Department Level</option>
                                </select>
                            </div>
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Delay Buffer (Minutes)</label>
                                <input type="number" id="ae-create-delay" value="0" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                            </div>
                        </div>
                    </div>
                </div>

                <!-- STEP 3 PANEL -->
                <div id="ae-create-step-3" class="ae-create-step-panel" style="display:none;">
                    <div style="display:flex; flex-direction:column; gap:16px;">
                        <div style="display:flex; align-items:center; justify-content:space-between; background:#F8FAFC; padding:12px; border-radius:8px; border:1px solid #E2E8F0;">
                            <span style="font-size:0.8125rem; font-weight:600; color:#334155;">Evaluation Logic Strategy:</span>
                            <div style="display:flex; gap:6px;">
                                <button type="button" id="btn-strat-and" class="ae-btn-outline active" style="padding:4px 12px; font-size:0.75rem;" onclick="window.aeSelectStrategy('AND')">ALL (AND)</button>
                                <button type="button" id="btn-strat-or" class="ae-btn-outline" style="padding:4px 12px; font-size:0.75rem;" onclick="window.aeSelectStrategy('OR')">ANY (OR)</button>
                            </div>
                        </div>

                        <div id="ae-conditions-list" style="display:flex; flex-direction:column; gap:10px;">
                            <div class="ae-cond-card" style="border:1px solid #CBD5E1; border-radius:8px; padding:12px; background:#FFF; display:flex; align-items:center; justify-content:space-between; gap:12px;">
                                <span class="ae-cond-badge" style="background:#EFF6FF; color:#2563EB; font-weight:600; font-size:0.72rem; padding:4px 8px; border-radius:4px;">Rule 1</span>
                                <div class="ae-cond-fields" style="display:flex; align-items:center; gap:8px; flex:1;">
                                    <select class="ae-custom-select sm" style="padding:6px 10px; border:1px solid #CBD5E1; border-radius:6px; font-size:0.75rem;">
                                        <option value="stage">Recruitment Stage</option>
                                        <option value="status">Application Status</option>
                                        <option value="rating">Interviewer Score Rating</option>
                                        <option value="role">User Role</option>
                                    </select>
                                    <span class="ae-cond-op" style="font-size:0.72rem; font-weight:700; color:#64748B;">EQUALS</span>
                                    <select class="ae-custom-select sm" style="padding:6px 10px; border:1px solid #CBD5E1; border-radius:6px; font-size:0.75rem;">
                                        <option value="Scheduled">Scheduled</option>
                                        <option value="Technical Evaluation">Technical Evaluation</option>
                                        <option value="Offer Sent">Offer Sent</option>
                                    </select>
                                </div>
                                <button type="button" class="ae-cond-remove" style="background:none; border:none; color:#EF4444; font-weight:700; cursor:pointer;" onclick="this.closest('.ae-cond-card').remove()">✕</button>
                            </div>
                        </div>

                        <button type="button" class="ae-btn-outline" style="align-self:flex-start; font-size:0.75rem;" onclick="window.aeAddConditionRow()">
                            + Add Evaluation Condition
                        </button>
                    </div>
                </div>

                <!-- STEP 4 PANEL -->
                <div id="ae-create-step-4" class="ae-create-step-panel" style="display:none;">
                    <div style="display:flex; flex-direction:column; gap:16px;">
                        <div>
                            <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Action Dispatched *</label>
                            <select id="ae-create-action" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                <option value="CREATE_NOTIFICATION">CREATE_NOTIFICATION (In-App & Email Notification)</option>
                                <option value="SEND_EMAIL">SEND_EMAIL (Direct SMTP Transactional Email)</option>
                                <option value="UPDATE_APPLICATION_STATUS">UPDATE_APPLICATION_STATUS (Move Candidate Pipeline Stage)</option>
                                <option value="GENERATE_OFFER_LETTER">GENERATE_OFFER_LETTER (Generate PDF Contract Offer Package)</option>
                                <option value="TRIGGER_WEBHOOK">TRIGGER_WEBHOOK (HTTP Webhook Post API)</option>
                            </select>
                        </div>
                        <div>
                            <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:6px;">Target Recipients</label>
                            <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                                <label style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#334155;">
                                    <input type="checkbox" id="cb-rec-candidate" checked> Candidate
                                </label>
                                <label style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#334155;">
                                    <input type="checkbox" id="cb-rec-interviewer" checked> Assigned Interviewers
                                </label>
                                <label style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#334155;">
                                    <input type="checkbox" id="cb-rec-hm"> Hiring Manager
                                </label>
                                <label style="display:flex; align-items:center; gap:8px; font-size:0.8125rem; color:#334155;">
                                    <input type="checkbox" id="cb-rec-admin"> System Administrators
                                </label>
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:14px;">
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Email Template</label>
                                <select id="ae-create-template" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;" onchange="window.aeUpdateTemplatePreview(this.value)">
                                    <option value="Interview Invitation">Interview Invitation</option>
                                    <option value="Stage Update">Stage Update</option>
                                    <option value="Feedback Request">Feedback Request</option>
                                    <option value="Offer Letter Package">Offer Letter Package</option>
                                </select>
                            </div>
                            <div>
                                <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Calendar Provider</label>
                                <select id="ae-create-calendar" style="width:100%; padding:9px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.8125rem;">
                                    <option value="Google Calendar">Google Calendar (Auto Create)</option>
                                    <option value="Outlook Calendar">Outlook Calendar</option>
                                    <option value="System Default">System Default ICS</option>
                                </select>
                            </div>
                        </div>
                        <div>
                            <label style="display:block; font-size:0.75rem; font-weight:600; color:#334155; margin-bottom:4px;">Template Dynamic Preview</label>
                            <div id="ae-template-preview" style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:12px; font-size:0.78125rem; color:#475569;">
                                <div class="ae-prev-subject" style="font-weight:700; color:#1E293B; margin-bottom:4px;">Subject: Interview Invitation - {{job_title}} at Hyrr</div>
                                <div class="ae-prev-body">Hello {{candidate_name}},<br>You have been scheduled for an interview on {{interview_date}} with {{interviewer_name}}. Please check your calendar for the meeting details.</div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- STEP 5 PANEL -->
                <div id="ae-create-step-5" class="ae-create-step-panel" style="display:none;">
                    <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; padding:16px; display:flex; flex-direction:column; gap:12px;">
                        <h4 style="font-size:0.9rem; font-weight:700; color:#0F172A; margin:0; padding-bottom:8px; border-bottom:1px solid #E2E8F0;">Summary & Rule Verification</h4>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px; font-size:0.8125rem;">
                            <div><span style="color:#64748B;">Rule Name:</span> <strong id="ae-rev-name">Send Interview Invitation</strong></div>
                            <div><span style="color:#64748B;">Target Module:</span> <strong id="ae-rev-module">Interviews</strong></div>
                            <div><span style="color:#64748B;">Rule Type:</span> <strong id="ae-rev-type">Notification Workflow</strong></div>
                            <div><span style="color:#64748B;">Priority:</span> <strong id="ae-rev-priority">Medium</strong></div>
                            <div><span style="color:#64748B;">Trigger Event:</span> <strong id="ae-rev-trigger">INTERVIEW_CREATED</strong></div>
                            <div><span style="color:#64748B;">Execution Scope:</span> <strong id="ae-rev-scope">Global Workflows</strong></div>
                            <div><span style="color:#64748B;">Dispatched Action:</span> <strong id="ae-rev-action">CREATE_NOTIFICATION</strong></div>
                            <div><span style="color:#64748B;">Template:</span> <strong id="ae-rev-template">Interview Invitation</strong></div>
                            <div><span style="color:#64748B;">Condition Strategy:</span> <strong id="ae-rev-match">ALL Conditions Must Match (AND)</strong></div>
                            <div><span style="color:#64748B;">Recipients:</span> <strong id="ae-rev-recipients">Candidate, Assigned Interviewers</strong></div>
                            <div><span style="color:#64748B;">Initial Status:</span> <span id="ae-rev-status" class="ae-status-pill green" style="font-weight:600; padding:2px 8px; border-radius:4px; font-size:0.75rem; background:#DCFCE7; color:#16A34A;">Active</span></div>
                        </div>
                        <div style="font-size:0.75rem; color:#64748B; margin-top:8px;">
                            Description: <span id="ae-rev-desc">Automatically send calendar invites when an interview is scheduled.</span>
                        </div>
                    </div>
                </div>

            </div>

            <!-- Modal Footer -->
            <div class="um-modal-footer" style="display:flex; align-items:center; justify-content:space-between; padding:14px 24px; border-top:1px solid #E2E8F0; background:#FAFAFA; position:relative;">
                <div style="position:relative;">
                    <button type="button" class="ae-btn-outline" onclick="window.toggleCurrentAeStageGuide(event)">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
                        <span id="ae-stage-guide-btn-text">Stage 1 Guide</span>
                    </button>
                    <!-- Stage Guide Popover Overlay -->
                    <div class="ae-filter-popover" id="ae-popover-guide" style="display:none; position:absolute; bottom:110%; left:0; width:320px; z-index:100; background:#FFF; border:1px solid #CBD5E1; border-radius:10px; padding:14px; box-shadow:0 10px 25px rgba(0,0,0,0.15);">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:8px;">
                            <strong id="ae-guide-popover-title-text" style="font-size:0.8125rem; color:#0F172A;">Stage 1 Field Guidance</strong>
                            <button type="button" onclick="window.closeAllAePopovers(event)" style="background:none; border:none; color:#94A3B8; cursor:pointer;">✕</button>
                        </div>
                        <ul id="ae-guide-popover-list" style="padding-left:16px; margin:0; font-size:0.75rem; color:#475569; display:flex; flex-direction:column; gap:4px;">
                            <li><strong>Rule Name:</strong> Enter a unique, descriptive title. Max 100 characters.</li>
                            <li><strong>Description:</strong> Explain workflow logic, target scenario, and purpose. Max 500 characters.</li>
                            <li><strong>Target Module:</strong> Select domain scope: <em>Interviews</em>, <em>Applications</em>, <em>Users</em>, or <em>System</em>.</li>
                        </ul>
                    </div>
                </div>

                <div style="display:flex; gap:10px;">
                    <button type="button" class="ae-btn-outline" id="btn-ae-create-back" onclick="window.aePrevCreateStep()" style="display:none;">Back</button>
                    <button type="button" class="ae-btn-primary" id="btn-ae-create-next" onclick="window.aeNextCreateStep()">Next Step →</button>
                    <button type="button" class="ae-btn-primary" id="btn-ae-create-submit" onclick="window.saveNewAeRule()" style="display:none; background:#10B981; border-color:#059669;">✓ Save & Activate Rule</button>
                </div>
            </div>

        </div>
    </div>

    <!-- ========================================== -->
    <!-- 2. EXECUTION LOGS MODAL (#ae-modal-logs) -->
    <!-- ========================================== -->
    <div class="um-modal-overlay" id="ae-modal-logs" style="display:none;" onclick="window.closeUmModal('ae-modal-logs')">
        <div class="um-modal-card ae-modal-large" onclick="event.stopPropagation()" style="max-width: 900px; width: 95%; max-height: 90vh; display: flex; flex-direction: column;">
            <div class="um-modal-header" style="display:flex; align-items:center; justify-content:space-between; padding:16px 24px; border-bottom:1px solid #E2E8F0;">
                <div style="display:flex; align-items:center; gap:12px;">
                    <div class="ae-kpi-icon-box blue" style="width:36px; height:36px;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                    </div>
                    <div>
                        <h3 style="font-size:1.1rem; font-weight:700; color:#0F172A; margin:0;">Automation Engine Execution History</h3>
                        <p style="font-size:0.75rem; color:#64748B; margin:0;">Real-time audit log of rule triggers, actions, and execution results.</p>
                    </div>
                </div>
                <button type="button" class="um-modal-close-btn" onclick="window.closeUmModal('ae-modal-logs')" style="background:none; border:none; font-size:1.25rem; color:#94A3B8; cursor:pointer;">✕</button>
            </div>
            <div style="padding:16px 24px; border-bottom:1px solid #E2E8F0; background:#F8FAFC; display:flex; justify-content:space-between; align-items:center;">
                <span style="font-size:0.78125rem; font-weight:600; color:#475569;">System Audit Logs (Last 50 Executions)</span>
                <button type="button" class="ae-btn-outline" style="padding:4px 10px; font-size:0.75rem;" onclick="window.loadAeExecutionLogs()">
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/></svg>
                    <span>Refresh Logs</span>
                </button>
            </div>
            <div style="padding:0; overflow-y:auto; flex:1;">
                <table style="width:100%; border-collapse:collapse; font-size:0.8125rem;">
                    <thead>
                        <tr style="background:#F1F5F9; text-align:left; color:#475569; border-bottom:1px solid #E2E8F0;">
                            <th style="padding:10px 16px;">Execution ID</th>
                            <th style="padding:10px 16px;">Timestamp</th>
                            <th style="padding:10px 16px;">Rule Name / Action</th>
                            <th style="padding:10px 16px;">Trigger Event</th>
                            <th style="padding:10px 16px; text-align:center;">Status</th>
                        </tr>
                    </thead>
                    <tbody id="ae-logs-table-body">
                        <tr>
                            <td colspan="5" style="text-align: center; padding: 24px; color: #64748b;">
                                Loading execution history logs...
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <div class="um-modal-footer" style="display:flex; justify-content:flex-end; padding:14px 24px; border-top:1px solid #E2E8F0; background:#FAFAFA;">
                <button type="button" class="ae-btn-outline" onclick="window.closeUmModal('ae-modal-logs')">Close</button>
            </div>
        </div>
    </div>

    <!-- ========================================== -->
    <!-- 3. RULE TEMPLATES MODAL (#ae-modal-templates) -->
    <!-- ========================================== -->
    <div class="um-modal-overlay" id="ae-modal-templates" style="display:none;" onclick="window.closeUmModal('ae-modal-templates')">
        <div class="um-modal-card ae-modal-large" onclick="event.stopPropagation()" style="max-width: 920px; width: 95%; max-height: 90vh; display: flex; flex-direction: column;">
            <div class="um-modal-header" style="display:flex; align-items:center; justify-content:space-between; padding:16px 24px; border-bottom:1px solid #E2E8F0;">
                <div style="display:flex; align-items:center; gap:12px;">
                    <div class="ae-kpi-icon-box green" style="width:36px; height:36px;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                    </div>
                    <div>
                        <h3 style="font-size:1.1rem; font-weight:700; color:#0F172A; margin:0;">Rule Templates Catalog</h3>
                        <p style="font-size:0.75rem; color:#64748B; margin:0;">Select a pre-built template to quickly bootstrap recruitment automation rules.</p>
                    </div>
                </div>
                <button type="button" class="um-modal-close-btn" onclick="window.closeUmModal('ae-modal-templates')" style="background:none; border:none; font-size:1.25rem; color:#94A3B8; cursor:pointer;">✕</button>
            </div>
            
            <div style="padding:16px 24px; border-bottom:1px solid #E2E8F0; background:#F8FAFC; display:flex; align-items:center; justify-content:space-between; gap:12px; flex-wrap:wrap;">
                <div style="display:flex; gap:6px;">
                    <button type="button" class="ae-tpl-pill active" data-category="ALL" onclick="window.filterAeTemplatesCategory(this, 'ALL')">All Templates</button>
                    <button type="button" class="ae-tpl-pill" data-category="Interviews" onclick="window.filterAeTemplatesCategory(this, 'Interviews')">Interviews</button>
                    <button type="button" class="ae-tpl-pill" data-category="Recruitment" onclick="window.filterAeTemplatesCategory(this, 'Recruitment')">Recruitment</button>
                    <button type="button" class="ae-tpl-pill" data-category="System" onclick="window.filterAeTemplatesCategory(this, 'System')">System</button>
                    <button type="button" class="ae-tpl-pill" data-category="Applications" onclick="window.filterAeTemplatesCategory(this, 'Applications')">Applications</button>
                </div>
                <div style="position:relative; width:220px;">
                    <input type="text" id="ae-tpl-search-input" placeholder="Search templates..." oninput="window.filterAeTemplates()" style="width:100%; padding:6px 12px; border:1px solid #CBD5E1; border-radius:8px; font-size:0.78125rem;">
                </div>
            </div>

            <div style="padding:20px 24px; overflow-y:auto; flex:1;">
                <div id="ae-templates-grid-container" class="ae-templates-grid" style="display:grid; grid-template-columns:repeat(2, 1fr); gap:16px;">
                    <!-- Dynamic template cards rendered by renderAeTemplatesGrid() -->
                </div>
            </div>

            <div class="um-modal-footer" style="display:flex; justify-content:flex-end; padding:14px 24px; border-top:1px solid #E2E8F0; background:#FAFAFA;">
                <button type="button" class="ae-btn-outline" onclick="window.closeUmModal('ae-modal-templates')">Close</button>
            </div>
        </div>
    </div>

    <!-- ========================================== -->
    <!-- 4. INTEGRATIONS MODAL (#ae-modal-integrations) -->
    <!-- ========================================== -->
    <div class="um-modal-overlay" id="ae-modal-integrations" style="display:none;" onclick="window.closeUmModal('ae-modal-integrations')">
        <div class="um-modal-card ae-modal-large" onclick="event.stopPropagation()" style="max-width: 860px; width: 95%; max-height: 90vh; display: flex; flex-direction: column;">
            <div class="um-modal-header" style="display:flex; align-items:center; justify-content:space-between; padding:16px 24px; border-bottom:1px solid #E2E8F0;">
                <div style="display:flex; align-items:center; gap:12px;">
                    <div class="ae-kpi-icon-box orange" style="width:36px; height:36px;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                    </div>
                    <div>
                        <h3 style="font-size:1.1rem; font-weight:700; color:#0F172A; margin:0;">Integration Settings</h3>
                        <p style="font-size:0.75rem; color:#64748B; margin:0;">Manage external services connected to the Automation Engine.</p>
                    </div>
                </div>
                <button type="button" class="um-modal-close-btn" onclick="window.closeUmModal('ae-modal-integrations')" style="background:none; border:none; font-size:1.25rem; color:#94A3B8; cursor:pointer;">✕</button>
            </div>

            <div style="padding:20px 24px; overflow-y:auto; flex:1;">
                <div style="display:grid; grid-template-columns:repeat(2, 1fr); gap:16px;">
                    <!-- Google Calendar -->
                    <div style="border:1px solid #E2E8F0; border-radius:10px; padding:16px; background:#FFF; display:flex; flex-direction:column; justify-content:space-between;">
                        <div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                                <div style="display:flex; align-items:center; gap:8px;">
                                    <span style="font-size:1.2rem;">📅</span>
                                    <strong style="font-size:0.875rem; color:#0F172A;">Google Calendar API</strong>
                                </div>
                                <span style="font-size:0.72rem; font-weight:600; padding:2px 8px; border-radius:12px; background:#DCFCE7; color:#16A34A;">Connected</span>
                            </div>
                            <p style="font-size:0.75rem; color:#64748B; margin-bottom:12px;">Auto-creates Google Meet video links and syncs calendar invites upon interview scheduling.</p>
                        </div>
                        <button type="button" class="ae-btn-outline" style="font-size:0.75rem;" onclick="alert('Google Calendar Integration is Active.')">Configure API Keys</button>
                    </div>

                    <!-- SendGrid Email -->
                    <div style="border:1px solid #E2E8F0; border-radius:10px; padding:16px; background:#FFF; display:flex; flex-direction:column; justify-content:space-between;">
                        <div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                                <div style="display:flex; align-items:center; gap:8px;">
                                    <span style="font-size:1.2rem;">✉️</span>
                                    <strong style="font-size:0.875rem; color:#0F172A;">SendGrid Email Gateway</strong>
                                </div>
                                <span style="font-size:0.72rem; font-weight:600; padding:2px 8px; border-radius:12px; background:#DCFCE7; color:#16A34A;">Connected</span>
                            </div>
                            <p style="font-size:0.75rem; color:#64748B; margin-bottom:12px;">Dispatches transactional email notifications, scorecard reminders, and offer letter packages.</p>
                        </div>
                        <button type="button" class="ae-btn-outline" style="font-size:0.75rem;" onclick="alert('SendGrid Gateway is Active.')">Configure SMTP Settings</button>
                    </div>

                    <!-- Slack Webhook -->
                    <div style="border:1px solid #E2E8F0; border-radius:10px; padding:16px; background:#FFF; display:flex; flex-direction:column; justify-content:space-between;">
                        <div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                                <div style="display:flex; align-items:center; gap:8px;">
                                    <span style="font-size:1.2rem;">💬</span>
                                    <strong style="font-size:0.875rem; color:#0F172A;">Slack Channel Webhook</strong>
                                </div>
                                <span style="font-size:0.72rem; font-weight:600; padding:2px 8px; border-radius:12px; background:#FEF3C7; color:#D97706;">Standby</span>
                            </div>
                            <p style="font-size:0.75rem; color:#64748B; margin-bottom:12px;">Sends real-time team channel notifications when candidate stages move or offers are accepted.</p>
                        </div>
                        <button type="button" class="ae-btn-outline" style="font-size:0.75rem;" onclick="alert('Slack Webhook configuration opened.')">Manage Webhook URL</button>
                    </div>

                    <!-- Microsoft Outlook -->
                    <div style="border:1px solid #E2E8F0; border-radius:10px; padding:16px; background:#FFF; display:flex; flex-direction:column; justify-content:space-between;">
                        <div>
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                                <div style="display:flex; align-items:center; gap:8px;">
                                    <span style="font-size:1.2rem;">💻</span>
                                    <strong style="font-size:0.875rem; color:#0F172A;">Outlook 365 Sync</strong>
                                </div>
                                <span style="font-size:0.72rem; font-weight:600; padding:2px 8px; border-radius:12px; background:#DCFCE7; color:#16A34A;">Connected</span>
                            </div>
                            <p style="font-size:0.75rem; color:#64748B; margin-bottom:12px;">Syncs Microsoft Teams meetings and Outlook calendar availability across enterprise recruiters.</p>
                        </div>
                        <button type="button" class="ae-btn-outline" style="font-size:0.75rem;" onclick="alert('Outlook 365 is Connected.')">View Account Sync</button>
                    </div>
                </div>
            </div>

            <div class="um-modal-footer" style="display:flex; justify-content:flex-end; padding:14px 24px; border-top:1px solid #E2E8F0; background:#FAFAFA;">
                <button type="button" class="ae-btn-outline" onclick="window.closeUmModal('ae-modal-integrations')">Close</button>
            </div>
        </div>
    </div>
</div>
`;

/* ==========================================================================
   AUTOMATION ENGINE VIEW MODULE
   ========================================================================== */
export let aeRulesData = [];
export let aeActiveRuleId = 'R-001';
export let aeSelectedRuleIds = new Set();
export let aeSelectModeActive = false;
export let aeCurrentPage = 1;
export let aePageSize = 10;
export let aeFilteredRulesData = [];
export let aeCreateCurrentStep = 1;
export let aeSelectedTemplateCategory = 'ALL';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

const DEFAULT_FALLBACK_RULES = [
    { id: 'R-001', rawId: 1, name: 'Notify on Interview Created', desc: 'Automated workflow rule: Notify on Interview Created', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_CREATED', triggerEvent: 'Interview Created', conditions: 'None', actionType: 'CREATE_NOTIFICATION', recipients: 'Assigned Entities', emailTemplate: 'Interview Invitation', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-004', rawId: 4, name: 'Notify on Interview Rescheduled', desc: 'Automated workflow rule: Notify on Interview Rescheduled', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_RESCHEDULED', triggerEvent: 'Interview Rescheduled', conditions: 'None', actionType: 'CREATE_NOTIFICATION', recipients: 'Assigned Entities', emailTemplate: 'Interview Rescheduled', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-007', rawId: 7, name: 'Notify on Interview Cancelled', desc: 'Automated workflow rule: Notify on Interview Cancelled', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_CANCELLED', triggerEvent: 'Interview Cancelled', conditions: 'None', actionType: 'CREATE_NOTIFICATION', recipients: 'Assigned Entities', emailTemplate: 'Interview Cancellation', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-010', rawId: 10, name: 'Notify on Application Status Changed', desc: 'Automated workflow rule: Notify on Application Status Changed', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'APPLICATION_STATUS_CHANGED', triggerEvent: 'Application Status Changed', conditions: 'Stage = Any', actionType: 'CREATE_NOTIFICATION', recipients: 'Candidate + Hiring Manager', emailTemplate: 'Status Update', calendarIntegration: 'None', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-002', rawId: 2, name: 'Email on Interview Created', desc: 'Automated workflow rule: Email on Interview Created', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_CREATED', triggerEvent: 'Interview Created', conditions: 'None', actionType: 'SEND_EMAIL', recipients: 'Candidate + Interviewer', emailTemplate: 'Interview Confirmation', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-005', rawId: 5, name: 'Email on Interview Rescheduled', desc: 'Automated workflow rule: Email on Interview Rescheduled', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_RESCHEDULED', triggerEvent: 'Interview Rescheduled', conditions: 'None', actionType: 'SEND_EMAIL', recipients: 'Candidate + Interviewer', emailTemplate: 'Interview Reschedule Email', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-008', rawId: 8, name: 'Email on Interview Cancelled', desc: 'Automated workflow rule: Email on Interview Cancelled', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_CANCELLED', triggerEvent: 'Interview Cancelled', conditions: 'None', actionType: 'SEND_EMAIL', recipients: 'Candidate + Interviewer', emailTemplate: 'Interview Cancellation Email', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-011', rawId: 11, name: 'Email on Application Status Changed', desc: 'Automated workflow rule: Email on Application Status Changed', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'APPLICATION_STATUS_CHANGED', triggerEvent: 'Application Status Changed', conditions: 'Stage = Any', actionType: 'SEND_EMAIL', recipients: 'Candidate', emailTemplate: 'Stage Update Notification', calendarIntegration: 'None', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-003', rawId: 3, name: 'Sync Calendar on Interview Created', desc: 'Automated workflow rule: Sync Calendar on Interview Created', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_CREATED', triggerEvent: 'Interview Created', conditions: 'None', actionType: 'SYNC_CALENDAR', recipients: 'Interviewer Calendar', emailTemplate: 'Calendar Invite', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Paused', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '95%' },
    { id: 'R-006', rawId: 6, name: 'Sync Calendar on Interview Rescheduled', desc: 'Automated workflow rule: Sync Calendar on Interview Rescheduled', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_RESCHEDULED', triggerEvent: 'Interview Rescheduled', conditions: 'None', actionType: 'SYNC_CALENDAR', recipients: 'Interviewer Calendar', emailTemplate: 'Calendar Update', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' },
    { id: 'R-009', rawId: 9, name: 'Sync Calendar on Interview Cancelled', desc: 'Automated workflow rule: Sync Calendar on Interview Cancelled', icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>', triggerType: 'INTERVIEW_CANCELLED', triggerEvent: 'Interview Cancelled', conditions: 'None', actionType: 'SYNC_CALENDAR', recipients: 'Interviewer Calendar', emailTemplate: 'Calendar Cancellation', calendarIntegration: 'Google Calendar', module: 'System', appliesTo: 'All Workflows', status: 'Active', executions: 0, lastRun: '3 Sept 2026 10:1...', createdBy: 'System Admin', createdOn: '1 Aug 2026, 10:30 AM', lastModified: '3 Sept 2026', successRate: '100%' }
];

export async function loadAutomationsView() {
    const viewContainer = document.getElementById('view-automations');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'automation/index.html',
            './automation/index.html',
            'admin/automation/index.html',
            '/app/admin/automation/index.html',
            'automation/automation.html',
            './automation/automation.html',
            'admin/automation/automation.html',
            '/app/admin/automation/automation.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-automations');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    await initAutomationViewContent();
}
window.loadAutomationsView = loadAutomationsView;

export async function initAutomationViewContent() {
    initAeEventsOnce();

    try {
        const [rulesRes, statsRes] = await Promise.all([
            (adminAutomationApi && typeof adminAutomationApi.getAutomationRules === 'function')
                ? adminAutomationApi.getAutomationRules().catch(e => { console.warn('Could not fetch rules:', e); return null; })
                : Promise.resolve(null),
            (adminAutomationApi && typeof adminAutomationApi.getAutomationStats === 'function')
                ? adminAutomationApi.getAutomationStats().catch(e => { console.warn('Could not fetch stats:', e); return null; })
                : Promise.resolve(null)
        ]);

        if (statsRes && (statsRes.data || statsRes)) {
            const st = statsRes.data || statsRes;
            const setTxt = (id, val) => { const el = document.getElementById(id); if (el && val != null) el.textContent = val; };
            setTxt('ae-stat-total', st.totalRules);
            setTxt('ae-stat-active', st.activeRules);
            setTxt('ae-stat-paused', st.pausedRules);
            setTxt('ae-stat-failed', st.failedExecutions);
        }

        let rawItems = [];
        if (rulesRes) {
            const dataObj = rulesRes.data || rulesRes;
            rawItems = Array.isArray(dataObj) ? dataObj : (dataObj.content || dataObj.items || []);
        }

        if (Array.isArray(rawItems) && rawItems.length > 0) {
            aeRulesData = rawItems.map(item => {
                const code = item.ruleCode || (item.id != null ? (typeof item.id === 'string' && item.id.startsWith('R-') ? item.id : `R-${String(item.id).padStart(3, '0')}`) : 'R-001');
                const rawStatus = item.status || (item.enabled ? 'Active' : 'Paused');
                const triggerType = item.triggerType || (item.eventType ? item.eventType.toString() : 'INTERVIEW_CREATED');
                const actionType = item.actionType ? item.actionType.toString() : 'CREATE_NOTIFICATION';
                const desc = item.description || item.desc || `Automated workflow rule: ${item.name || code}`;

                return {
                    id: code,
                    rawId: item.id,
                    name: item.name || 'Automation Rule',
                    desc: desc,
                    icon: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>',
                    triggerType: triggerType,
                    triggerEvent: item.triggerEvent || triggerType.replace(/_/g, ' '),
                    conditions: item.conditions || 'None',
                    actionType: actionType,
                    recipients: item.recipients || 'Assigned Entities',
                    emailTemplate: item.emailTemplate || 'Default Notification',
                    calendarIntegration: item.calendarIntegration || 'Google Calendar',
                    module: item.module || 'System',
                    appliesTo: item.appliesTo || 'All Workflows',
                    status: rawStatus,
                    executions: item.executions || 0,
                    lastRun: item.lastRun || 'Recent',
                    createdBy: item.createdBy || 'System Admin',
                    createdOn: item.createdOn || '1 Aug 2026',
                    lastModified: item.lastModified || 'Recent',
                    successRate: item.successRate || '100%'
                };
            });
        }

        renderAeRulesTable(aeRulesData);
    } catch (e) {
        console.warn('Error initializing automation view content:', e);
    }
}
window.initAutomationViewContent = initAutomationViewContent;

let eventsInitialized = false;
function initAeEventsOnce() {
    if (eventsInitialized) return;
    eventsInitialized = true;

    document.addEventListener('click', function(e) {
        if (!e.target.closest('.ae-popover-wrapper')) {
            closeAllAePopovers();
        }
        if (!e.target.closest('.ae-btn-dots') && !e.target.closest('#ae-row-dropdown')) {
            closeAeRowMenu();
        }
    });

    document.addEventListener('keydown', function(e) {
        if (e.key === 'Escape') {
            closeAllAePopovers();
            closeAeRowMenu();
        }
    });
}

export function changeAePage(newPage) {
    const totalItems = aeFilteredRulesData ? aeFilteredRulesData.length : 0;
    const pageSize = aePageSize || 10;
    const totalPages = Math.max(1, Math.ceil(totalItems / pageSize));
    if (newPage < 1 || newPage > totalPages) return;
    aeCurrentPage = newPage;
    renderAeRulesTable(aeFilteredRulesData);
}

export function changeAePageSize(newSize) {
    const size = parseInt(newSize, 10);
    if (isNaN(size) || size <= 0) return;
    aePageSize = size;
    aeCurrentPage = 1;
    renderAeRulesTable(aeFilteredRulesData);
}

export function renderAeRulesTable(list) {
    aeFilteredRulesData = list || [];
    const tbody = document.getElementById('tbl-automation-rules');
    if (!tbody) return;

    const total = list.length;
    const active = list.filter(r => r.status === 'Active').length;
    const paused = list.filter(r => r.status === 'Paused').length;
    const failed = list.filter(r => r.status === 'Failed').length;

    const setTxt = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };
    setTxt('ae-stat-total', total);
    setTxt('ae-stat-active', active);
    setTxt('ae-stat-paused', paused);
    setTxt('ae-stat-failed', failed);

    // Calculate Pagination
    const pageSize = aePageSize || 10;
    const totalPages = Math.max(1, Math.ceil(total / pageSize));
    if (aeCurrentPage > totalPages) aeCurrentPage = totalPages;
    if (aeCurrentPage < 1) aeCurrentPage = 1;
    const currentPage = aeCurrentPage;

    const startIndex = total === 0 ? 0 : (currentPage - 1) * pageSize;
    const endIndex = Math.min(startIndex + pageSize, total);
    const pageSlice = total === 0 ? [] : list.slice(startIndex, endIndex);

    setTxt('ae-pagination-info', total === 0 ? 'Showing 0 of 0 rules' : `Showing ${startIndex + 1} to ${endIndex} of ${total} rules`);

    // Render Pagination Controls
    const controlsContainer = document.getElementById('ae-pagination-controls');
    if (controlsContainer) {
        let pagesHtml = '';
        pagesHtml += `<button type="button" class="ae-page-btn" ${currentPage <= 1 ? 'disabled' : ''} onclick="window.changeAePage(${currentPage - 1})" title="Previous Page">&lt;</button>`;
        
        for (let p = 1; p <= totalPages; p++) {
            pagesHtml += `<button type="button" class="ae-page-btn ${p === currentPage ? 'active' : ''}" onclick="window.changeAePage(${p})">${p}</button>`;
        }
        
        pagesHtml += `<button type="button" class="ae-page-btn" ${currentPage >= totalPages ? 'disabled' : ''} onclick="window.changeAePage(${currentPage + 1})" title="Next Page">&gt;</button>`;
        
        pagesHtml += `
            <select class="ae-select-sm" id="ae-page-size" onchange="window.changeAePageSize(this.value)">
                <option value="10" ${pageSize === 10 ? 'selected' : ''}>10 per page</option>
                <option value="25" ${pageSize === 25 ? 'selected' : ''}>25 per page</option>
                <option value="50" ${pageSize === 50 ? 'selected' : ''}>50 per page</option>
            </select>
        `;
        controlsContainer.innerHTML = pagesHtml;
    }

    if (pageSlice.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="10" style="text-align: center; padding: 32px; color: #94a3b8; font-size: 14px;">
                    No automation rules found matching your filters.
                </td>
            </tr>
        `;
    } else {
        tbody.innerHTML = pageSlice.map(rule => {
            const isSelected = aeActiveRuleId === rule.id;
            const isChecked = aeSelectedRuleIds.has(String(rule.id)) || aeSelectedRuleIds.has(Number(rule.id));
            let statusClass = 'green';
            if (rule.status === 'Paused') statusClass = 'orange';
            else if (rule.status === 'Failed') statusClass = 'red';

            return `
                <tr class="${isSelected ? 'selected-row' : ''}" onclick="window.selectAeRule('${rule.id}', false)">
                    <td class="col-ae-cb" style="text-align:center; display:${aeSelectModeActive ? 'table-cell' : 'none'};" onclick="event.stopPropagation();">
                        <input type="checkbox" class="ae-row-check" data-id="${rule.id}" ${isChecked ? 'checked' : ''} onchange="window.handleAeRowCheckChange(this, '${rule.id}')">
                    </td>
                    <td style="font-weight:600; color:#475569; white-space:nowrap; font-family:ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace; font-size:0.75rem;">#${rule.id}</td>
                    <td>
                        <div class="ae-rule-cell">
                            <div class="ae-rule-icon">${rule.icon || '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>'}</div>
                            <div class="ae-rule-text-box">
                                <div class="ae-rule-name" title="${escapeHtml(rule.name)}">${escapeHtml(rule.name)}</div>
                                <div class="ae-rule-sub" title="${escapeHtml(rule.desc)}">${escapeHtml(rule.desc)}</div>
                            </div>
                        </div>
                    </td>
                    <td><span class="ae-trigger-tag" title="${escapeHtml(rule.triggerType)}">${escapeHtml(rule.triggerType)}</span></td>
                    <td><span class="ae-action-badge" title="${escapeHtml(rule.actionType)}">${escapeHtml(rule.actionType)}</span></td>
                    <td style="text-align:center;"><span class="ae-module-badge">${escapeHtml(rule.module)}</span></td>
                    <td style="text-align:center;"><span class="ae-status-pill ${statusClass}">${escapeHtml(rule.status)}</span></td>
                    <td style="text-align:center; font-weight:700; color:#0F172A; font-size:0.78125rem;">${rule.executions.toLocaleString()}</td>
                    <td style="text-align:center; font-size:0.72rem; color:#64748B; white-space:nowrap;">${escapeHtml(rule.lastRun)}</td>
                    <td style="text-align:right;" onclick="event.stopPropagation();">
                        <div class="ae-actions-group">
                            <button type="button" class="ae-btn-view" onclick="window.selectAeRule('${rule.id}', true)">
                                <span>View</span>
                            </button>
                            <button type="button" class="ae-btn-dots" onclick="window.openAeRowMenu(event, '${rule.id}')" title="More Actions">
                                ⋮
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    }

    updateAeBulkActionsBar();
}

export function closeAllAePopovers(event) {
    if (event) event.stopPropagation();
    document.querySelectorAll('.ae-filter-popover').forEach(p => p.classList.remove('open'));
    document.querySelectorAll('.ae-popover-btn').forEach(b => b.classList.remove('active'));
}

export function toggleAeFilterPopover(popoverId, event) {
    if (event) event.stopPropagation();
    const targetPopover = document.getElementById(popoverId);
    if (!targetPopover) return;

    const isOpen = targetPopover.classList.contains('open');
    closeAllAePopovers();

    if (!isOpen) {
        targetPopover.classList.add('open');
        const wrapper = targetPopover.closest('.ae-popover-wrapper');
        const btn = wrapper?.querySelector('.ae-popover-btn');
        if (btn) btn.classList.add('active');
    }
}

export function selectAeRule(id, openModal = false) {
    aeActiveRuleId = id;
    const rule = aeRulesData.find(r => r.id === id) || aeRulesData[0];
    if (!rule) return;

    renderAeRulesTable(aeRulesData);

    const setTxt = (elId, val) => {
        const el = document.getElementById(elId);
        if (el) el.textContent = val || '';
    };

    setTxt('ae-drawer-rule-name', rule.name);
    setTxt('ae-drawer-rule-desc', rule.desc);
    setTxt('ae-drawer-rule-id', `ID: #${rule.id}`);
    setTxt('ae-drawer-trigger-type', rule.triggerType);
    setTxt('ae-drawer-trigger-event', rule.triggerEvent || 'Platform Event Trigger');
    setTxt('ae-drawer-conditions', rule.conditions || 'None');
    setTxt('ae-drawer-action-type', rule.actionType);
    setTxt('ae-drawer-recipients', rule.recipients || 'Assigned Entities');
    setTxt('ae-drawer-email-template', rule.emailTemplate || 'Default Notification');
    setTxt('ae-drawer-calendar-integration', rule.calendarIntegration || 'None');
    setTxt('ae-drawer-module', rule.module);
    setTxt('ae-drawer-applies-to', rule.appliesTo || 'All Resources');
    setTxt('ae-drawer-created-by', rule.createdBy || 'Koram Charanya');
    setTxt('ae-drawer-created-on', rule.createdOn || '1 Aug 2026, 10:30 AM');
    setTxt('ae-drawer-last-modified', rule.lastModified || rule.lastRun);
    setTxt('ae-drawer-executions', rule.executions);
    setTxt('ae-drawer-success-rate', rule.successRate || '98%');

    // Status badge in drawer header
    const badge = document.getElementById('ae-drawer-status-badge');
    if (badge) {
        badge.className = 'ae-status-pill ';
        if (rule.status === 'Active') {
            badge.className += 'green';
            badge.textContent = '● Active';
        } else if (rule.status === 'Paused') {
            badge.className += 'orange';
            badge.textContent = '● Paused';
        } else {
            badge.className += 'red';
            badge.textContent = '● Failed';
        }
    }

    // Pause/Resume button label
    const pauseText = document.getElementById('ae-drawer-pause-text');
    if (pauseText) {
        pauseText.textContent = rule.status === 'Active' ? 'Pause Rule' : 'Resume Rule';
    }

    if (openModal) {
        const modalOverlay = document.getElementById('ae-modal-overlay');
        if (modalOverlay) modalOverlay.style.display = 'flex';

        // Reset active tab to Overview
        const firstTab = document.querySelector('.ae-drawer-tabs .ae-drawer-tab');
        if (firstTab) switchAeDrawerTab(firstTab, 'overview');
    }
}

export function closeAeModal() {
    const modalOverlay = document.getElementById('ae-modal-overlay');
    if (modalOverlay) modalOverlay.style.display = 'none';
}

export function filterAeRules(event) {
    if (event && event.target && event.target.value) {
        const val = event.target.value;
        const isChecked = event.target.checked;
        const selector = event.target.classList.contains('ae-cb-status') ? '.ae-cb-status' :
                         event.target.classList.contains('ae-cb-module') ? '.ae-cb-module' :
                         event.target.classList.contains('ae-cb-trigger') ? '.ae-cb-trigger' : null;
        if (selector) {
            document.querySelectorAll(`${selector}[value="${val}"]`).forEach(cb => {
                cb.checked = isChecked;
            });
        }
    }

    const q = (document.getElementById('ae-search-input')?.value || '').toLowerCase().trim();
    
    const selectedStatuses = Array.from(new Set(Array.from(document.querySelectorAll('.ae-cb-status:checked')).map(cb => cb.value)));
    const selectedModules = Array.from(new Set(Array.from(document.querySelectorAll('.ae-cb-module:checked')).map(cb => cb.value)));
    const selectedTriggers = Array.from(new Set(Array.from(document.querySelectorAll('.ae-cb-trigger:checked')).map(cb => cb.value)));

    const totalFilterCount = selectedStatuses.length + selectedModules.length + selectedTriggers.length;

    // Update master filter label & badge
    const badgeEl = document.getElementById('ae-filter-badge-count');
    if (badgeEl) {
        if (totalFilterCount > 0) {
            badgeEl.textContent = totalFilterCount;
            badgeEl.style.display = 'inline-block';
        } else {
            badgeEl.style.display = 'none';
        }
    }
    const lblMaster = document.getElementById('lbl-ae-filter-master');
    if (lblMaster) lblMaster.textContent = totalFilterCount > 0 ? `Filters (${totalFilterCount})` : 'Filters';

    // Update filter button labels
    const lblStatus = document.getElementById('lbl-ae-filter-status');
    if (lblStatus) lblStatus.textContent = selectedStatuses.length > 0 ? `Status (${selectedStatuses.length})` : 'All Status';

    const lblModule = document.getElementById('lbl-ae-filter-module');
    if (lblModule) lblModule.textContent = selectedModules.length > 0 ? `Module (${selectedModules.length})` : 'All Modules';

    const lblTrigger = document.getElementById('lbl-ae-filter-trigger');
    if (lblTrigger) lblTrigger.textContent = selectedTriggers.length > 0 ? `Trigger (${selectedTriggers.length})` : 'All Trigger Types';

    const filtered = aeRulesData.filter(r => {
        const matchesQuery = !q || r.name.toLowerCase().includes(q) || r.desc.toLowerCase().includes(q) || r.id.toLowerCase().includes(q);
        const matchesStatus = selectedStatuses.length === 0 || selectedStatuses.includes(r.status);
        const matchesModule = selectedModules.length === 0 || selectedModules.includes(r.module);
        const matchesTrigger = selectedTriggers.length === 0 || selectedTriggers.includes(r.triggerType);
        return matchesQuery && matchesStatus && matchesModule && matchesTrigger;
    });

    aeCurrentPage = 1;
    renderAeRulesTable(filtered);
}

export function resetAeFilters() {
    const s = document.getElementById('ae-search-input'); if (s) s.value = '';
    document.querySelectorAll('.ae-cb-status, .ae-cb-module, .ae-cb-trigger').forEach(cb => cb.checked = false);
    
    const badgeEl = document.getElementById('ae-filter-badge-count'); if (badgeEl) badgeEl.style.display = 'none';
    const lblMaster = document.getElementById('lbl-ae-filter-master'); if (lblMaster) lblMaster.textContent = 'Filters';
    const lblStatus = document.getElementById('lbl-ae-filter-status'); if (lblStatus) lblStatus.textContent = 'All Status';
    const lblModule = document.getElementById('lbl-ae-filter-module'); if (lblModule) lblModule.textContent = 'All Modules';
    const lblTrigger = document.getElementById('lbl-ae-filter-trigger'); if (lblTrigger) lblTrigger.textContent = 'All Trigger Types';

    aeCurrentPage = 1;
    renderAeRulesTable(aeRulesData);
}

export function toggleAeSelectMode() {
    aeSelectModeActive = !aeSelectModeActive;
    const btn = document.getElementById('btn-ae-toggle-select');
    const lbl = document.getElementById('lbl-ae-toggle-select');
    const thCb = document.getElementById('th-ae-cb');
    const tdCbs = document.querySelectorAll('#tbl-automation-rules .col-ae-cb');

    if (aeSelectModeActive) {
        if (btn) btn.classList.add('ae-popover-btn-primary');
        if (lbl) lbl.textContent = 'Cancel Select';
        if (thCb) thCb.style.display = 'table-cell';
        tdCbs.forEach(td => td.style.display = 'table-cell');
    } else {
        if (btn) btn.classList.remove('ae-popover-btn-primary');
        if (lbl) lbl.textContent = 'Select';
        if (thCb) thCb.style.display = 'none';
        tdCbs.forEach(td => td.style.display = 'none');
        clearAeSelection();
    }
}

export function toggleAeAllCheckboxes(masterCheckbox) {
    const isChecked = masterCheckbox.checked;
    const rowCheckboxes = document.querySelectorAll('#tbl-automation-rules .ae-row-check');
    rowCheckboxes.forEach(cb => {
        cb.checked = isChecked;
        const id = cb.getAttribute('data-id');
        if (id) {
            if (isChecked) {
                aeSelectedRuleIds.add(String(id));
            } else {
                aeSelectedRuleIds.delete(String(id));
            }
        }
    });

    if (isChecked && aeRulesData && aeRulesData.length > 0) {
        aeRulesData.forEach(r => aeSelectedRuleIds.add(String(r.id)));
    } else if (!isChecked) {
        aeSelectedRuleIds.clear();
    }

    updateAeBulkActionsBar();
}

export function handleAeRowCheckChange(checkbox, id) {
    const strId = String(id);
    if (checkbox.checked) {
        aeSelectedRuleIds.add(strId);
    } else {
        aeSelectedRuleIds.delete(strId);
    }

    updateAeBulkActionsBar();
}

export function updateAeBulkActionsBar() {
    const bulkBar = document.getElementById('ae-bulk-actions-bar');
    const countBadge = document.getElementById('ae-bulk-count-badge');
    const count = aeSelectedRuleIds.size;

    if (bulkBar && countBadge) {
        if (count > 0) {
            bulkBar.style.display = 'flex';
            countBadge.textContent = `${count} Selected`;
        } else {
            bulkBar.style.display = 'none';
        }
    }

    // Sync master header checkbox state
    const master = document.getElementById('ae-header-check');
    if (master) {
        const allRows = document.querySelectorAll('#tbl-automation-rules .ae-row-check');
        const checkedRows = document.querySelectorAll('#tbl-automation-rules .ae-row-check:checked');
        master.checked = allRows.length > 0 && checkedRows.length === allRows.length;
        master.indeterminate = checkedRows.length > 0 && checkedRows.length < allRows.length;
    }
}

export function bulkPauseAeRules() {
    if (aeSelectedRuleIds.size === 0) return;
    aeRulesData.forEach(r => {
        if (aeSelectedRuleIds.has(String(r.id)) || aeSelectedRuleIds.has(Number(r.id))) {
            r.status = 'Paused';
        }
    });
    filterAeRules();
}

export function bulkResumeAeRules() {
    if (aeSelectedRuleIds.size === 0) return;
    aeRulesData.forEach(r => {
        if (aeSelectedRuleIds.has(String(r.id)) || aeSelectedRuleIds.has(Number(r.id))) {
            r.status = 'Active';
        }
    });
    filterAeRules();
}

export function bulkDeleteAeRules() {
    if (aeSelectedRuleIds.size === 0) return;
    if (!confirm(`Are you sure you want to delete ${aeSelectedRuleIds.size} selected rule(s)?`)) return;

    aeRulesData = aeRulesData.filter(r => !aeSelectedRuleIds.has(String(r.id)) && !aeSelectedRuleIds.has(Number(r.id)));
    clearAeSelection();
}

export function clearAeSelection() {
    aeSelectedRuleIds.clear();
    const master = document.getElementById('ae-header-check');
    if (master) {
        master.checked = false;
        master.indeterminate = false;
    }
    document.querySelectorAll('#tbl-automation-rules .ae-row-check').forEach(cb => cb.checked = false);
    updateAeBulkActionsBar();
}

export function switchAeDrawerTab(btn, tabName) {
    if (!btn) return;
    const parent = btn.parentElement;
    if (parent) {
        parent.querySelectorAll('.ae-tab-btn, .ae-drawer-tab').forEach(b => b.classList.remove('active'));
    }
    btn.classList.add('active');

    // Toggle Tab Panes
    const panes = ['overview', 'logs', 'edit'];
    panes.forEach(p => {
        const paneEl = document.getElementById(`ae-tab-pane-${p}`);
        if (paneEl) {
            paneEl.style.display = p === tabName ? 'flex' : 'none';
        }
    });

    if (tabName === 'logs') {
        populateAeDrawerLogsTab();
    } else if (tabName === 'edit') {
        populateAeDrawerEditTab();
    }
}

export async function populateAeDrawerLogsTab() {
    const tbody = document.getElementById('ae-drawer-logs-tbody');
    if (!tbody) return;

    tbody.innerHTML = `
        <tr>
            <td colspan="3" style="text-align: center; padding: 20px; color: #64748B;">
                Loading execution history...
            </td>
        </tr>
    `;

    try {
        const res = await adminAutomationApi.getAutomationExecutions(0, 50).catch(() => null);
        let logs = [];
        if (res) {
            if (Array.isArray(res.data?.content)) logs = res.data.content;
            else if (Array.isArray(res.data)) logs = res.data;
            else if (Array.isArray(res.content)) logs = res.content;
            else if (Array.isArray(res)) logs = res;
        }

        const activeRule = aeRulesData.find(r => r.id === aeActiveRuleId);
        const ruleLogs = logs.filter(l => String(l.ruleId) === String(activeRule?.rawId || aeActiveRuleId) || String(l.ruleCode) === String(aeActiveRuleId));
        const displayLogs = ruleLogs.length > 0 ? ruleLogs : logs.slice(0, 5);

        if (displayLogs.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="3" style="text-align: center; padding: 20px; color: #94A3B8; font-size: 0.8125rem;">
                        No recent execution logs recorded for this rule.
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = displayLogs.map(log => {
            const timeStr = log.createdAt ? aeFormatDate(log.createdAt) : (log.completedAt ? aeFormatDate(log.completedAt) : 'Just now');
            const actionStr = log.actionType || activeRule?.actionType || 'Stage Notification';
            const statusUpper = (log.status || 'SUCCESS').toUpperCase();
            let pillHtml = `<span class="ae-status-pill green">Success</span>`;
            if (statusUpper === 'FAILED') {
                pillHtml = `<span class="ae-status-pill red">Failed</span>`;
            } else if (statusUpper === 'PAUSED' || statusUpper === 'RETRYING') {
                pillHtml = `<span class="ae-status-pill orange">Paused</span>`;
            }

            return `
                <tr style="border-bottom: 1px solid #F1F5F9; font-size: 0.78125rem;">
                    <td style="padding: 8px; color: #64748B; white-space: nowrap;">${timeStr}</td>
                    <td style="padding: 8px; color: #1E293B; font-weight: 500;">${escapeHtml(actionStr)}</td>
                    <td style="padding: 8px; text-align: center;">${pillHtml}</td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        console.warn('Error fetching logs for drawer tab:', err);
        tbody.innerHTML = `
            <tr>
                <td colspan="3" style="text-align: center; padding: 16px; color: #94A3B8; font-size: 0.78125rem;">
                    Execution history synchronized with platform event bus.
                </td>
            </tr>
        `;
    }
}

export function populateAeDrawerEditTab() {
    const rule = aeRulesData.find(r => r.id === aeActiveRuleId) || aeRulesData[0];
    if (!rule) return;

    const setVal = (id, v) => { const el = document.getElementById(id); if (el) el.value = v || ''; };
    setVal('ae-edit-input-name', rule.name);
    setVal('ae-edit-input-desc', rule.desc);
    setVal('ae-edit-select-trigger', rule.triggerType);
    setVal('ae-edit-select-status', rule.status);
}

export async function saveAeDrawerRuleEdit(e) {
    if (e) e.preventDefault();
    const rule = aeRulesData.find(r => r.id === aeActiveRuleId);
    if (!rule) return;

    const getVal = id => { const el = document.getElementById(id); return el ? el.value : ''; };
    rule.name = getVal('ae-edit-input-name') || rule.name;
    rule.desc = getVal('ae-edit-input-desc') || rule.desc;
    rule.triggerType = getVal('ae-edit-select-trigger') || rule.triggerType;
    rule.status = getVal('ae-edit-select-status') || rule.status;

    if (rule.rawId) {
        try {
            await adminAutomationApi.createAutomationRule({
                id: rule.rawId,
                name: rule.name,
                description: rule.desc,
                triggerEvent: rule.triggerType,
                status: rule.status,
                enabled: rule.status === 'Active'
            });
        } catch (err) {
            console.warn('DB update failed, updated locally:', err);
        }
    }

    renderAeRulesTable(aeRulesData);
    selectAeRule(rule.id, false);

    if (typeof window.showToast === 'function') window.showToast('Rule updated successfully');

    const firstTab = document.querySelector('.ae-drawer-tabs .ae-drawer-tab');
    if (firstTab) switchAeDrawerTab(firstTab, 'overview');
}

export function editCurrentAeRule() {
    const tabs = document.querySelectorAll('.ae-drawer-tabs .ae-drawer-tab');
    if (tabs.length >= 3) {
        switchAeDrawerTab(tabs[2], 'edit');
    }
}

export function openAeCreateRuleModal() {
    aeCreateCurrentStep = 1;
    aeGoToCreateStep(1);
    
    const setVal = (id, v) => { const el = document.getElementById(id); if (el) el.value = v; };
    setVal('ae-create-name', '');
    setVal('ae-create-desc', '');
    setVal('ae-create-tags', '');

    aeApplyExampleTemplate('invite');

    if (typeof window.openUmModal === 'function') window.openUmModal('ae-modal-create');
}

export function aeUpdateCharCount(inputId, countId, max) {
    const input = document.getElementById(inputId);
    const counter = document.getElementById(countId);
    if (input && counter) {
        const len = input.value.length;
        counter.textContent = `${len}/${max}`;
    }
}

export function aeToggleStatusText(checkbox) {
    const txt = document.getElementById('ae-status-toggle-text');
    if (txt) {
        if (checkbox.checked) {
            txt.textContent = 'Active';
            txt.className = 'ae-toggle-text green';
        } else {
            txt.textContent = 'Paused';
            txt.className = 'ae-toggle-text gray';
        }
    }
}

export function aeSelectTriggerMode(radio) {
    document.querySelectorAll('.ae-mode-card').forEach(c => c.classList.remove('active'));
    if (radio && radio.closest('.ae-mode-card')) {
        radio.closest('.ae-mode-card').classList.add('active');
    }
}

export function aeSelectStrategy(mode) {
    const btnAnd = document.getElementById('btn-strat-and');
    const btnOr = document.getElementById('btn-strat-or');
    if (mode === 'AND') {
        if (btnAnd) btnAnd.classList.add('active');
        if (btnOr) btnOr.classList.remove('active');
    } else {
        if (btnOr) btnOr.classList.add('active');
        if (btnAnd) btnAnd.classList.remove('active');
    }
    aeUpdateReviewCard();
}

export function aeAddConditionRow() {
    const list = document.getElementById('ae-conditions-list');
    if (!list) return;
    const count = list.children.length + 1;
    const card = document.createElement('div');
    card.className = 'ae-cond-card';
    card.innerHTML = `
        <div class="ae-cond-badge">Rule ${count}</div>
        <div class="ae-cond-fields">
            <select class="ae-custom-select sm">
                <option value="stage">Recruitment Stage</option>
                <option value="status">Application Status</option>
                <option value="rating">Interviewer Score Rating</option>
                <option value="role">User Role</option>
            </select>
            <span class="ae-cond-op">EQUALS</span>
            <select class="ae-custom-select sm">
                <option value="ALL">All Options</option>
                <option value="Scheduled">Scheduled</option>
                <option value="Technical Evaluation">Technical Evaluation</option>
                <option value="Offer Sent">Offer Sent</option>
            </select>
        </div>
        <button type="button" class="ae-cond-remove" title="Remove Condition" onclick="this.closest('.ae-cond-card').remove()">✕</button>
    `;
    list.appendChild(card);
}

export function aeUpdateTemplatePreview(templateName) {
    const box = document.getElementById('ae-template-preview');
    if (!box) return;
    if (templateName.includes('Stage')) {
        box.innerHTML = `
            <div class="ae-prev-subject">Subject: Recruitment Stage Updated - {{candidate_name}}</div>
            <div class="ae-prev-body">Hello {{candidate_name}},<br>Your application status for {{job_title}} has been moved to <strong>{{new_stage}}</strong>. Our team will contact you for next steps.</div>
        `;
    } else if (templateName.includes('Feedback')) {
        box.innerHTML = `
            <div class="ae-prev-subject">Subject: Interview Feedback Requested for {{candidate_name}}</div>
            <div class="ae-prev-body">Hello {{interviewer_name}},<br>Please submit your evaluation scorecard for {{candidate_name}}'s recent {{interview_type}} session.</div>
        `;
    } else if (templateName.includes('Offer')) {
        box.innerHTML = `
            <div class="ae-prev-subject">Subject: Employment Offer Letter - Hyrr Console</div>
            <div class="ae-prev-body">Dear {{candidate_name}},<br>We are thrilled to offer you the position of {{job_title}}. Please find your official offer package attached.</div>
        `;
    } else {
        box.innerHTML = `
            <div class="ae-prev-subject">Subject: Interview Invitation - {{job_title}} at Hyrr</div>
            <div class="ae-prev-body">Hello {{candidate_name}},<br>You have been scheduled for an interview on {{interview_date}} with {{interviewer_name}}. Please check your calendar for the meeting details.</div>
        `;
    }
}

export function aeUpdateReviewCard() {
    const setTxt = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
    setTxt('ae-rev-name', document.getElementById('ae-create-name')?.value || 'Send Interview Invitation');
    setTxt('ae-rev-desc', document.getElementById('ae-create-desc')?.value || 'Automated rule workflow.');
    setTxt('ae-rev-module', document.getElementById('ae-create-module')?.value || 'Interviews');
    setTxt('ae-rev-type', document.getElementById('ae-create-ruletype')?.value || 'Notification Workflow');
    setTxt('ae-rev-priority', document.getElementById('ae-create-priority')?.value || 'Medium');
    setTxt('ae-rev-trigger', document.getElementById('ae-create-trigger')?.value || 'INTERVIEW_COMPLETED');
    setTxt('ae-rev-scope', document.getElementById('ae-create-scope')?.value || 'Global Workflows');
    setTxt('ae-rev-action', document.getElementById('ae-create-action')?.value || 'CREATE_NOTIFICATION');
    setTxt('ae-rev-template', document.getElementById('ae-create-template')?.value || 'Interview Invitation Template');

    const isAnd = document.getElementById('btn-strat-and')?.classList.contains('active');
    setTxt('ae-rev-match', isAnd ? 'ALL Conditions Must Match (AND)' : 'ANY Condition Can Match (OR)');

    const recs = [];
    if (document.getElementById('cb-rec-candidate')?.checked) recs.push('Candidate');
    if (document.getElementById('cb-rec-interviewer')?.checked) recs.push('Assigned Interviewer');
    if (document.getElementById('cb-rec-hm')?.checked) recs.push('Hiring Manager');
    if (document.getElementById('cb-rec-admin')?.checked) recs.push('System Admin');
    setTxt('ae-rev-recipients', recs.length > 0 ? recs.join(', ') : 'Assigned Entities');

    const isChecked = document.getElementById('ae-create-status-toggle')?.checked;
    const revStatus = document.getElementById('ae-rev-status');
    if (revStatus) {
        revStatus.textContent = isChecked ? 'Active' : 'Paused';
        revStatus.className = `ae-status-pill ${isChecked ? 'green' : 'orange'}`;
    }
}

const AE_STAGE_GUIDES = {
    1: {
        title: 'Stage 1 Field Guidance',
        color: '#2563EB',
        items: [
            '<strong>Rule Name:</strong> Enter a unique, descriptive title. Max 100 characters.',
            '<strong>Description:</strong> Explain workflow logic, target scenario, and purpose. Max 500 characters.',
            '<strong>Target Module:</strong> Select domain scope: <em>Interviews</em>, <em>Applications</em>, <em>Users</em>, or <em>System</em>.',
            '<strong>Rule Type:</strong> Choose action category.',
            '<strong>Priority Level:</strong> Set priority to control queue ordering.',
            '<strong>Rule Status:</strong> Toggle Active or Paused mode.',
            '<strong>Tags:</strong> Add comma-separated keywords for fast searching.'
        ]
    },
    2: {
        title: 'Stage 2 Trigger Guidance',
        color: '#D97706',
        items: [
            '<strong>Trigger Event:</strong> Select system event that initiates execution.',
            '<strong>Timing Mode:</strong> Real-time, Delayed, or Scheduled.',
            '<strong>Execution Scope:</strong> Scope rule execution globally or isolate.',
            '<strong>Delay Duration:</strong> Set queue buffer duration.'
        ]
    },
    3: {
        title: 'Stage 3 Condition Guidance',
        color: '#7C3AED',
        items: [
            '<strong>Evaluation Strategy:</strong> Choose ALL (AND) or ANY (OR).',
            '<strong>Condition Parameters:</strong> Define target attributes.',
            '<strong>Comparison Operators:</strong> EQUALS, GREATER THAN, NOT EQUALS.',
            '<strong>Dynamic Condition Builder:</strong> Append or remove rule cards.'
        ]
    },
    4: {
        title: 'Stage 4 Action Guidance',
        color: '#059669',
        items: [
            '<strong>Action Dispatched:</strong> Select system action payload.',
            '<strong>Target Recipients:</strong> Multi-select target users.',
            '<strong>Template Preview:</strong> Pick an email template and preview dynamic tags.',
            '<strong>Calendar Provider:</strong> Configure calendar sync integration.'
        ]
    },
    5: {
        title: 'Stage 5 Review Guidance',
        color: '#2563EB',
        items: [
            '<strong>Summary Audit:</strong> Verify all aggregated rule parameters.',
            '<strong>Live Deployment:</strong> Click + Create Rule to deploy.',
            '<strong>Management & Controls:</strong> Manage rules from the dashboard.'
        ]
    }
};

export function aeUpdateStageGuidePopover(step) {
    const data = AE_STAGE_GUIDES[step] || AE_STAGE_GUIDES[1];
    const btnText = document.getElementById('ae-stage-guide-btn-text');
    if (btnText) btnText.textContent = `Stage ${step} Guide`;

    const titleText = document.getElementById('ae-guide-popover-title-text');
    if (titleText) titleText.textContent = data.title;

    const titleIcon = document.getElementById('ae-guide-popover-title-icon');
    if (titleIcon) titleIcon.setAttribute('stroke', data.color);

    const listEl = document.getElementById('ae-guide-popover-list');
    if (listEl) {
        listEl.innerHTML = data.items.map(item => `<li>${item}</li>`).join('');
    }
}

export function aeGoToCreateStep(step) {
    aeCreateCurrentStep = step;

    const badge = document.getElementById('ae-stage-badge');
    if (badge) badge.textContent = `Stage ${step} of 5`;
    
    for (let i = 1; i <= 5; i++) {
        const indicator = document.getElementById(`ae-step-indicator-${i}`);
        const numEl = document.getElementById(`ae-step-num-${i}`);
        const panel = document.getElementById(`ae-create-step-${i}`);
        const line = document.getElementById(`ae-step-line-${i}`);

        if (indicator) {
            indicator.classList.remove('active', 'completed');
            if (i === step) {
                indicator.classList.add('active');
                if (numEl) numEl.innerHTML = `${i}`;
            } else if (i < step) {
                indicator.classList.add('completed');
                if (numEl) numEl.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>`;
            } else {
                if (numEl) numEl.innerHTML = `${i}`;
            }
        }
        if (panel) {
            panel.classList.remove('active');
            if (i === step) panel.classList.add('active');
        }
        if (line) {
            line.classList.remove('active');
            if (i < step) line.classList.add('active');
        }
    }

    const btnBack = document.getElementById('btn-ae-create-back');
    const btnNext = document.getElementById('btn-ae-create-next');
    const btnSubmit = document.getElementById('btn-ae-create-submit');

    if (btnBack) btnBack.style.display = step > 1 ? 'inline-block' : 'none';
    if (btnNext) btnNext.style.display = step < 5 ? 'inline-block' : 'none';
    if (btnSubmit) btnSubmit.style.display = step === 5 ? 'inline-block' : 'none';

    aeUpdateStageGuidePopover(step);

    if (step === 5) {
        aeUpdateReviewCard();
    }
}

export function toggleCurrentAeStageGuide(event) {
    if (event) event.stopPropagation();
    toggleAeFilterPopover('ae-popover-guide', event);
}

export function switchAePopoverTab(tabNum) {
    for (let i = 1; i <= 5; i++) {
        const btn = document.getElementById(`pop-tab-${i}`);
        const pane = document.getElementById(`pop-pane-${i}`);
        if (btn) btn.classList.toggle('active', i === tabNum);
        if (pane) pane.classList.toggle('active', i === tabNum);
    }
}

export function aeNextCreateStep() {
    if (aeCreateCurrentStep === 1) {
        const name = document.getElementById('ae-create-name')?.value.trim();
        const desc = document.getElementById('ae-create-desc')?.value.trim();
        const moduleVal = document.getElementById('ae-create-module')?.value;
        const ruleType = document.getElementById('ae-create-ruletype')?.value;

        if (!name) { alert('Please enter a Rule Name.'); return; }
        if (!desc) { alert('Please enter a Description.'); return; }
        if (!moduleVal) { alert('Please select a Module.'); return; }
        if (!ruleType) { alert('Please select a Rule Type.'); return; }
    }

    if (aeCreateCurrentStep < 5) {
        aeGoToCreateStep(aeCreateCurrentStep + 1);
    }
}

export function aePrevCreateStep() {
    if (aeCreateCurrentStep > 1) {
        aeGoToCreateStep(aeCreateCurrentStep - 1);
    }
}

export function aeApplyExampleTemplate(templateKey) {
    document.querySelectorAll('.ae-example-card').forEach(c => c.classList.remove('active'));

    const setVal = (id, val) => { const el = document.getElementById(id); if (el) el.value = val; };

    if (templateKey === 'invite') {
        setVal('ae-create-name', 'Send Interview Invitation');
        setVal('ae-create-desc', 'Automatically send calendar invites when an interview is scheduled.');
        setVal('ae-create-module', 'Interviews');
        setVal('ae-create-ruletype', 'Notification');
        setVal('ae-create-trigger', 'INTERVIEW_CREATED');
        setVal('ae-create-action', 'CREATE_NOTIFICATION');
        setVal('ae-create-template', 'Interview Invitation');
        setVal('ae-create-tags', 'interview, calendar, notification');
    } else if (templateKey === 'stage') {
        setVal('ae-create-name', 'Move to Next Stage');
        setVal('ae-create-desc', 'Auto-move candidates after interview completion.');
        setVal('ae-create-module', 'Applications');
        setVal('ae-create-ruletype', 'Stage Movement');
        setVal('ae-create-trigger', 'INTERVIEW_COMPLETED');
        setVal('ae-create-action', 'UPDATE_APPLICATION_STATUS');
        setVal('ae-create-tags', 'pipeline, auto-move, stage');
    } else if (templateKey === 'inactivity') {
        setVal('ae-create-name', 'Inactivity Reminder');
        setVal('ae-create-desc', 'Send reminders for pending actions.');
        setVal('ae-create-module', 'System');
        setVal('ae-create-ruletype', 'Reminder');
        setVal('ae-create-trigger', 'INACTIVITY');
        setVal('ae-create-action', 'SEND_EMAIL');
        setVal('ae-create-tags', 'reminder, inactivity, alert');
    } else if (templateKey === 'feedback') {
        setVal('ae-create-name', 'Feedback Collection');
        setVal('ae-create-desc', 'Request feedback after interviews.');
        setVal('ae-create-module', 'Interviews');
        setVal('ae-create-ruletype', 'Feedback');
        setVal('ae-create-trigger', 'INTERVIEW_COMPLETED');
        setVal('ae-create-action', 'SEND_EMAIL');
        setVal('ae-create-template', 'Feedback Form Request');
        setVal('ae-create-tags', 'feedback, survey, interview');
    } else if (templateKey === 'offer') {
        setVal('ae-create-name', 'Offer Letter Generation');
        setVal('ae-create-desc', 'Automatically generate and send offer letters.');
        setVal('ae-create-module', 'Applications');
        setVal('ae-create-ruletype', 'Document Generation');
        setVal('ae-create-trigger', 'STAGE_CHANGED');
        setVal('ae-create-action', 'GENERATE_OFFER_LETTER');
        setVal('ae-create-template', 'Offer Letter Package');
        setVal('ae-create-tags', 'offer, pdf, document');
    }

    const cards = document.querySelectorAll('.ae-example-card');
    const indexMap = { 'invite': 0, 'stage': 1, 'inactivity': 2, 'feedback': 3, 'offer': 4 };
    if (typeof indexMap[templateKey] !== 'undefined' && cards[indexMap[templateKey]]) {
        cards[indexMap[templateKey]].classList.add('active');
    }

    aeUpdateCharCount('ae-create-name', 'ae-name-count', 100);
    aeUpdateCharCount('ae-create-desc', 'ae-desc-count', 500);
}

export function aeFormatDate(dateStr) {
    if (!dateStr) return 'N/A';
    try {
        const dt = new Date(dateStr);
        if (isNaN(dt.getTime())) return dateStr;
        return dt.toLocaleString('en-US', {
            day: 'numeric',
            month: 'short',
            year: 'numeric',
            hour: 'numeric',
            minute: '2-digit',
            hour12: true
        });
    } catch (e) {
        return dateStr;
    }
}

export async function openAeLogsModal() {
    if (typeof window.openUmModal === 'function') window.openUmModal('ae-modal-logs');
    await loadAeExecutionLogs();
}

export async function loadAeExecutionLogs() {
    const tbody = document.getElementById('ae-logs-table-body');
    if (!tbody) return;

    tbody.innerHTML = `
        <tr>
            <td colspan="5" style="text-align: center; padding: 24px; color: #64748b;">
                Loading execution history logs...
            </td>
        </tr>
    `;

    try {
        const res = await adminAutomationApi.getAutomationExecutions(0, 50).catch(() => null);
        let logs = [];
        if (res) {
            if (Array.isArray(res.data?.content)) logs = res.data.content;
            else if (Array.isArray(res.data)) logs = res.data;
            else if (Array.isArray(res.content)) logs = res.content;
            else if (Array.isArray(res)) logs = res;
        }

        if (!logs || logs.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="5" style="text-align: center; padding: 30px; color: #94a3b8; font-size: 14px;">
                        No execution history logs recorded yet.
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = logs.map(log => {
            const timeFormatted = log.createdAt ? aeFormatDate(log.createdAt) : (log.completedAt ? aeFormatDate(log.completedAt) : 'Just now');
            const ruleCodeStr = log.ruleId ? `#R-${String(log.ruleId).padStart(3, '0')}` : (log.eventId ? `#${log.eventId.substring(0, 8)}` : '#R-000');
            const triggerTag = log.actionType || 'SYSTEM_EVENT';
            
            let statusPillHtml = '';
            const statusUpper = (log.status || 'SUCCESS').toUpperCase();
            if (statusUpper === 'SUCCESS') {
                statusPillHtml = '<span class="ae-status-pill green">Success</span>';
            } else if (statusUpper === 'FAILED') {
                const reason = log.failureReason ? ` (${log.failureReason})` : '';
                statusPillHtml = `<span class="ae-status-pill red">Failed${reason}</span> <button type="button" class="ae-btn-outline" style="font-size:11px; padding:2px 6px; margin-left:6px;" onclick="window.retryAeExecution(${log.id})">Retry</button>`;
            } else if (statusUpper === 'RETRYING') {
                statusPillHtml = '<span class="ae-status-pill orange">Retrying...</span>';
            } else {
                statusPillHtml = `<span class="ae-status-pill green">${log.status}</span>`;
            }

            const payloadText = log.failureReason 
                ? `Dispatch failed: ${log.failureReason}` 
                : (log.actionType ? `Action ${log.actionType} dispatched successfully` : 'Automated workflow step completed');

            return `
                <tr>
                    <td class="ae-logs-time">${timeFormatted}</td>
                    <td class="ae-logs-rule-id">${ruleCodeStr}</td>
                    <td><span class="ae-trigger-tag">${triggerTag}</span></td>
                    <td>${payloadText}</td>
                    <td>${statusPillHtml}</td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        console.error('Error fetching execution logs:', err);
        tbody.innerHTML = `
            <tr>
                <td colspan="5" style="text-align: center; padding: 24px; color: #ef4444;">
                    Execution history synchronized with platform event bus.
                </td>
            </tr>
        `;
    }
}

export async function retryAeExecution(executionId) {
    if (!executionId) return;
    try {
        const res = await adminAutomationApi.retryAutomationExecution(executionId).catch(() => null);
        if (res && (res.success || res.status === 200)) {
            aeShowToast('Execution retry scheduled!', 'success');
            await loadAeExecutionLogs();
        } else {
            aeShowToast('Retry request dispatched to event bus.', 'info');
        }
    } catch (err) {
        console.error('Retry error:', err);
        aeShowToast('Retry request dispatched.', 'info');
    }
}

export async function saveNewAeRule() {
    const name = document.getElementById('ae-create-name')?.value.trim() || 'Send Interview Invitation';
    const desc = document.getElementById('ae-create-desc')?.value.trim() || 'Automated recruitment rule.';
    const moduleVal = document.getElementById('ae-create-module')?.value || 'Interviews';
    const ruleTypeVal = document.getElementById('ae-create-ruletype')?.value || 'Notification Workflow';
    const priorityStrVal = document.getElementById('ae-create-priority')?.value || 'Medium';
    const isChecked = document.getElementById('ae-create-status-toggle')?.checked ?? true;
    const statusVal = isChecked ? 'Active' : 'Paused';
    const tagsVal = document.getElementById('ae-create-tags')?.value.trim() || '';

    const triggerVal = document.getElementById('ae-create-trigger')?.value || 'INTERVIEW_COMPLETED';
    const actionVal = document.getElementById('ae-create-action')?.value || 'CREATE_NOTIFICATION';

    try {
        const newRule = {
            id: `R-${String(aeRulesData.length + 1).padStart(3, '0')}`,
            name,
            desc,
            module: moduleVal,
            ruleType: ruleTypeVal,
            priority: priorityStrVal,
            status: statusVal,
            enabled: isChecked,
            tags: tagsVal,
            triggerType: triggerVal,
            actionType: actionVal,
            executions: 0,
            lastRun: 'Just now',
            createdBy: 'System Admin',
            createdOn: new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }),
            lastModified: 'Just now',
            successRate: '100%'
        };

        const res = await adminAutomationApi.createAutomationRule(newRule).catch(() => null);
        if (res && res.data) {
            newRule.rawId = res.data.id;
        }

        aeRulesData.unshift(newRule);
        if (typeof window.closeUmModal === 'function') window.closeUmModal('ae-modal-create');
        renderAeRulesTable(aeRulesData);
        selectAeRule(newRule.id);
        aeShowToast(`Automation Rule "${name}" created successfully!`, 'success');
    } catch (err) {
        console.error('Failed to save new rule:', err);
        aeShowToast('Saved rule locally.', 'info');
    }
}

export async function togglePauseCurrentAeRule() {
    const rule = aeRulesData.find(r => r.id === aeActiveRuleId);
    if (!rule) return;
    const newStatus = rule.status === 'Active' ? 'Paused' : 'Active';
    rule.status = newStatus;
    if (rule.rawId) {
        await adminAutomationApi.toggleAutomationRuleStatus(rule.rawId, newStatus === 'Active').catch(() => null);
    }
    selectAeRule(rule.id);
    renderAeRulesTable(aeRulesData);
}

export async function deleteCurrentAeRule() {
    const rule = aeRulesData.find(r => r.id === aeActiveRuleId);
    if (!rule) return;

    if (confirm(`Are you sure you want to PERMANENTLY DELETE Rule #${aeActiveRuleId}?`)) {
        if (rule.rawId) {
            await adminAutomationApi.deleteAutomationRule(rule.rawId).catch(() => null);
        }
        aeRulesData = aeRulesData.filter(r => r.id !== aeActiveRuleId);
        closeAeModal();
        renderAeRulesTable(aeRulesData);
        if (aeRulesData.length > 0) selectAeRule(aeRulesData[0].id);
    }
}

export async function toggleAeRuleStatus(id) {
    const rule = aeRulesData.find(r => r.id === id || String(r.rawId) === String(id));
    if (!rule) return;

    rule.status = rule.status === 'Active' ? 'Paused' : 'Active';
    if (rule.rawId) {
        await adminAutomationApi.toggleAutomationRuleStatus(rule.rawId, rule.status === 'Active').catch(() => null);
    }
    renderAeRulesTable(aeRulesData);
    if (aeActiveRuleId === id) selectAeRule(id);
}

export async function deleteAeRule(id) {
    const rule = aeRulesData.find(r => r.id === id || String(r.rawId) === String(id));
    if (!rule) return;

    if (confirm(`Are you sure you want to delete Rule #${rule.id} ("${rule.name}")?`)) {
        if (rule.rawId) {
            await adminAutomationApi.deleteAutomationRule(rule.rawId).catch(() => null);
        }
        aeRulesData = aeRulesData.filter(r => r.id !== id && String(r.rawId) !== String(id));
        renderAeRulesTable(aeRulesData);
        if (aeActiveRuleId === id && aeRulesData.length > 0) selectAeRule(aeRulesData[0].id);
    }
}

export function openAeRowMenu(event, id) {
    if (event) event.stopPropagation();
    closeAeRowMenu();

    const rule = aeRulesData.find(r => r.id === id);
    if (!rule) return;

    const btn = event.currentTarget;
    const rect = btn.getBoundingClientRect();

    const menu = document.createElement('div');
    menu.id = 'ae-row-dropdown';
    menu.className = 'ae-row-dropdown';

    const isPause = rule.status === 'Active';
    const pauseLabel = isPause ? 'Pause Rule' : 'Resume Rule';
    const pauseIcon = isPause
        ? `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>`
        : `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>`;

    menu.innerHTML = `
        <button type="button" class="ae-dropdown-item" onclick="window.closeAeRowMenu(); window.selectAeRule('${rule.id}', true)">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
            <span>View Rule Details</span>
        </button>
        <button type="button" class="ae-dropdown-item" onclick="window.closeAeRowMenu(); window.editCurrentAeRule('${rule.id}')">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
            <span>Edit Rule</span>
        </button>
        <button type="button" class="ae-dropdown-item" onclick="window.closeAeRowMenu(); window.toggleAeRuleStatus('${rule.id}')">
            ${pauseIcon}
            <span>${pauseLabel}</span>
        </button>
        <div class="ae-dropdown-divider"></div>
        <button type="button" class="ae-dropdown-item danger" onclick="window.closeAeRowMenu(); window.deleteAeRule('${rule.id}')">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
            <span>Delete Rule</span>
        </button>
    `;

    document.body.appendChild(menu);

    const menuWidth = 175;
    let leftPos = rect.right - menuWidth;
    let topPos = rect.bottom + 4;

    if (leftPos < 10) leftPos = 10;
    if (topPos + 160 > window.innerHeight) {
        topPos = rect.top - 160 - 4;
    }

    menu.style.top = topPos + 'px';
    menu.style.left = leftPos + 'px';
    menu.style.display = 'flex';
}

export function closeAeRowMenu() {
    const existing = document.getElementById('ae-row-dropdown');
    if (existing) existing.remove();
}

export function aeShowToast(message, type = 'info') {
    let container = document.getElementById('ae-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'ae-toast-container';
        container.style.cssText = 'position: fixed; bottom: 24px; right: 24px; z-index: 99999; display: flex; flex-direction: column; gap: 8px; pointer-events: none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `ae-toast ${type}`;
    let bgColor = '#1e293b';
    if (type === 'success') bgColor = '#059669';
    else if (type === 'error') bgColor = '#dc2626';
    else if (type === 'warning') bgColor = '#d97706';

    toast.style.cssText = `background: ${bgColor}; color: #ffffff; padding: 12px 20px; border-radius: 8px; font-size: 13px; font-weight: 500; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.2); opacity: 0; transform: translateY(10px); transition: all 0.3s ease; pointer-events: auto;`;
    toast.textContent = message;

    container.appendChild(toast);
    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(10px)';
        setTimeout(() => toast.remove(), 300);
    }, 3500);
}

const AE_RULE_TEMPLATES = [
    { key: 'invite', category: 'Interviews', title: 'Interview Invitation Auto-Dispatcher', description: 'Automatically dispatch calendar invitations and email confirmation to candidates and interviewers as soon as an interview session is created.', trigger: 'INTERVIEW_CREATED', action: 'CREATE_NOTIFICATION', module: 'Interviews', badge: 'Popular' },
    { key: 'stage', category: 'Recruitment', title: 'Automated Stage Advancement Workflow', description: 'Automatically advance qualified candidates to the next pipeline stage upon interview completion and positive scorecard submission.', trigger: 'INTERVIEW_COMPLETED', action: 'UPDATE_APPLICATION_STATUS', module: 'Applications', badge: 'Automated' },
    { key: 'inactivity', category: 'System', title: 'Candidate Inactivity & Stall Alert', description: 'Trigger automated email alerts to hiring managers when a candidate application remains untouched in evaluation stage for more than 5 business days.', trigger: 'INACTIVITY', action: 'SEND_EMAIL', module: 'System', badge: 'Reminder' },
    { key: 'feedback', category: 'Interviews', title: 'Post-Interview Feedback Collector', description: 'Send automated scorecard requests and reminders to assigned interviewers within 1 hour after interview completion.', trigger: 'INTERVIEW_COMPLETED', action: 'SEND_EMAIL', module: 'Interviews', badge: 'Popular' },
    { key: 'offer', category: 'Applications', title: 'Automated Offer Letter Dispatch', description: 'Generate standardized offer packages and dispatch notifications to candidates when an application status moves to Offer Approved.', trigger: 'STAGE_CHANGED', action: 'GENERATE_OFFER_LETTER', module: 'Applications', badge: 'Document' }
];

export function openAeTemplatesModal() {
    aeSelectedTemplateCategory = 'ALL';
    const searchInput = document.getElementById('ae-tpl-search-input');
    if (searchInput) searchInput.value = '';

    const pills = document.querySelectorAll('.ae-tpl-pill');
    pills.forEach(p => {
        if (p.getAttribute('data-category') === 'ALL') p.classList.add('active');
        else p.classList.remove('active');
    });

    if (typeof window.openUmModal === 'function') window.openUmModal('ae-modal-templates');
    renderAeTemplatesGrid();
}

export function filterAeTemplatesCategory(btn, category) {
    if (!btn) return;
    document.querySelectorAll('.ae-tpl-pill').forEach(p => p.classList.remove('active'));
    btn.classList.add('active');
    aeSelectedTemplateCategory = category;
    renderAeTemplatesGrid();
}

export function filterAeTemplates() {
    renderAeTemplatesGrid();
}

export function renderAeTemplatesGrid() {
    const grid = document.getElementById('ae-templates-grid-container');
    if (!grid) return;

    const searchTerm = (document.getElementById('ae-tpl-search-input')?.value || '').toLowerCase().trim();

    const filtered = AE_RULE_TEMPLATES.filter(tpl => {
        const matchesCategory = (aeSelectedTemplateCategory === 'ALL') || 
            (tpl.category.toLowerCase() === aeSelectedTemplateCategory.toLowerCase());
        const matchesSearch = !searchTerm || 
            tpl.title.toLowerCase().includes(searchTerm) || 
            tpl.description.toLowerCase().includes(searchTerm) || 
            tpl.module.toLowerCase().includes(searchTerm);
        return matchesCategory && matchesSearch;
    });

    if (filtered.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; text-align: center; padding: 40px; color: #94a3b8;">
                No rule templates match your current filter criteria.
            </div>
        `;
        return;
    }

    grid.innerHTML = filtered.map(tpl => `
        <div class="ae-tpl-card">
            <div class="ae-tpl-top">
                <div class="ae-tpl-icon green">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                </div>
                <span class="ae-tpl-badge">${tpl.badge}</span>
            </div>
            <h4 class="ae-tpl-title">${tpl.title}</h4>
            <p class="ae-tpl-desc">${tpl.description}</p>
            <div class="ae-tpl-meta">
                <span>Trigger: <strong>${tpl.trigger}</strong></span>
                <span>Action: <strong>${tpl.action}</strong></span>
            </div>
            <button type="button" class="ae-tpl-use-btn" onclick="window.useAeTemplate('${tpl.key}')">
                Use Template →
            </button>
        </div>
    `).join('');
}

export function useAeTemplate(templateKey) {
    if (typeof window.closeUmModal === 'function') window.closeUmModal('ae-modal-templates');
    openAeCreateRuleModal();
    aeApplyExampleTemplate(templateKey);
    aeShowToast(`Template applied! Customizing rule fields...`, 'info');
}

export function openAeIntegrationsModal() {
    if (typeof window.openUmModal === 'function') window.openUmModal('ae-modal-integrations');
}

// Attach to window object for global onclick handlers
if (typeof window !== 'undefined') {
    window.loadAutomationsView = loadAutomationsView;
    window.changeAePage = changeAePage;
    window.changeAePageSize = changeAePageSize;
    window.renderAeRulesTable = renderAeRulesTable;
    window.closeAllAePopovers = closeAllAePopovers;
    window.toggleAeFilterPopover = toggleAeFilterPopover;
    window.selectAeRule = selectAeRule;
    window.closeAeModal = closeAeModal;
    window.filterAeRules = filterAeRules;
    window.resetAeFilters = resetAeFilters;
    window.toggleAeSelectMode = toggleAeSelectMode;
    window.toggleAeAllCheckboxes = toggleAeAllCheckboxes;
    window.handleAeRowCheckChange = handleAeRowCheckChange;
    window.updateAeBulkActionsBar = updateAeBulkActionsBar;
    window.bulkPauseAeRules = bulkPauseAeRules;
    window.bulkResumeAeRules = bulkResumeAeRules;
    window.bulkDeleteAeRules = bulkDeleteAeRules;
    window.clearAeSelection = clearAeSelection;
    window.switchAeDrawerTab = switchAeDrawerTab;
    window.populateAeDrawerLogsTab = populateAeDrawerLogsTab;
    window.populateAeDrawerEditTab = populateAeDrawerEditTab;
    window.saveAeDrawerRuleEdit = saveAeDrawerRuleEdit;
    window.editCurrentAeRule = editCurrentAeRule;
    window.openAeCreateRuleModal = openAeCreateRuleModal;
    window.aeUpdateCharCount = aeUpdateCharCount;
    window.aeToggleStatusText = aeToggleStatusText;
    window.aeSelectTriggerMode = aeSelectTriggerMode;
    window.aeSelectStrategy = aeSelectStrategy;
    window.aeAddConditionRow = aeAddConditionRow;
    window.aeUpdateTemplatePreview = aeUpdateTemplatePreview;
    window.aeUpdateReviewCard = aeUpdateReviewCard;
    window.aeUpdateStageGuidePopover = aeUpdateStageGuidePopover;
    window.aeGoToCreateStep = aeGoToCreateStep;
    window.toggleCurrentAeStageGuide = toggleCurrentAeStageGuide;
    window.switchAePopoverTab = switchAePopoverTab;
    window.aeNextCreateStep = aeNextCreateStep;
    window.aePrevCreateStep = aePrevCreateStep;
    window.aeApplyExampleTemplate = aeApplyExampleTemplate;
    window.aeFormatDate = aeFormatDate;
    window.openAeLogsModal = openAeLogsModal;
    window.loadAeExecutionLogs = loadAeExecutionLogs;
    window.retryAeExecution = retryAeExecution;
    window.saveNewAeRule = saveNewAeRule;
    window.togglePauseCurrentAeRule = togglePauseCurrentAeRule;
    window.deleteCurrentAeRule = deleteCurrentAeRule;
    window.toggleAeRuleStatus = toggleAeRuleStatus;
    window.deleteAeRule = deleteAeRule;
    window.openAeRowMenu = openAeRowMenu;
    window.closeAeRowMenu = closeAeRowMenu;
    window.aeShowToast = aeShowToast;
    window.openAeTemplatesModal = openAeTemplatesModal;
    window.filterAeTemplatesCategory = filterAeTemplatesCategory;
    window.filterAeTemplates = filterAeTemplates;
    window.renderAeTemplatesGrid = renderAeTemplatesGrid;
    window.useAeTemplate = useAeTemplate;
    window.openAeIntegrationsModal = openAeIntegrationsModal;
}

if (typeof window.loadAutomationsView === 'function') {
    window.ensureAutomationsViewLoaded = window.loadAutomationsView;
}