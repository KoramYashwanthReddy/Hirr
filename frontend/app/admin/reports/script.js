import { adminReportsApi } from './api.js';

if (typeof window !== 'undefined') window.__raModuleLoaded = true;

const EMBEDDED_REPORTS_HTML = `<!-- REPORTS & ANALYTICS VIEW TEMPLATE --><div class="ra-view-wrapper">
                    <!-- TOP HEADER ROW -->
                    <div class="ra-header-row">
                        <div>
                            <div class="ra-category-tag">REPORTS & ANALYTICS</div>
                            <h1 class="ra-title">Reports & Analytics</h1>
                            <p class="ra-subtitle">Monitor platform activity, recruitment performance, usage, and business metrics.</p>
                        </div>
                        <div class="ra-header-actions">
                            <!-- DATE RANGE PICKER DROPDOWN -->
                            <div class="ra-popover-wrapper">
                                <button type="button" class="ra-date-picker-btn" id="ra-date-range-btn" onclick="window.toggleRaDatePopover(event)">
                                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                    <span id="ra-date-range-label">Aug 21, 2026 - Sep 18, 2026</span>
                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                                </button>
                                <div class="ra-date-popover" id="ra-date-popover" style="display:none;">
                                    <div class="ra-date-option active" onclick="window.selectRaDateRange('30days', 'Aug 21, 2026 - Sep 18, 2026', this)">Last 30 Days</div>
                                    <div class="ra-date-option" onclick="window.selectRaDateRange('7days', 'Sep 12, 2026 - Sep 18, 2026', this)">Last 7 Days</div>
                                    <div class="ra-date-option" onclick="window.selectRaDateRange('90days', 'Jun 18, 2026 - Sep 18, 2026', this)">Last 90 Days</div>
                                    <div class="ra-date-option" onclick="window.selectRaDateRange('year', 'Jan 1, 2026 - Sep 18, 2026', this)">Year to Date</div>
                                </div>
                            </div>

                            <!-- EXPORT BUTTON -->
                            <button type="button" class="ra-btn-outline" onclick="window.openRaExportModal()">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                <span>Export</span>
                            </button>

                            <!-- SCHEDULE REPORT BUTTON -->
                            <button type="button" class="ra-btn-primary" onclick="window.openRaScheduleModal()">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/><line x1="12" y1="13" x2="12" y2="17"/><line x1="10" y1="15" x2="14" y2="15"/></svg>
                                <span>+ Schedule Report</span>
                            </button>
                        </div>
                    </div>

                    <!-- 6 KPI STAT CARDS ROW -->
                    <div class="ra-kpi-grid-6">
                        <!-- Stat 1: Total Users -->
                        <div class="ra-kpi-card">
                            <div class="ra-kpi-top">
                                <div class="ra-kpi-icon-box blue">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                                </div>
                                <div class="ra-kpi-content">
                                    <span class="ra-kpi-label">Total Users</span>
                                    <span class="ra-kpi-num" id="ra-stat-users">1,248</span>
                                </div>
                            </div>
                            <div class="ra-kpi-bottom">
                                <span class="ra-trend-up">↑ +12% <span class="ra-trend-sub">from last month</span></span>
                                <svg class="ra-sparkline" viewBox="0 0 100 25"><path d="M0,20 Q30,16 60,10 T100,3" fill="none" stroke="#2563EB" stroke-width="2"/></svg>
                            </div>
                        </div>

                        <!-- Stat 2: Total Companies -->
                        <div class="ra-kpi-card">
                            <div class="ra-kpi-top">
                                <div class="ra-kpi-icon-box cyan">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="4" y="2" width="16" height="20" rx="2"/><line x1="9" y1="6" x2="9.01" y2="6"/><line x1="15" y1="6" x2="15.01" y2="6"/><line x1="9" y1="10" x2="9.01" y2="10"/><line x1="15" y1="10" x2="15.01" y2="10"/><line x1="9" y1="14" x2="9.01" y2="14"/><line x1="15" y1="14" x2="15.01" y2="14"/></svg>
                                </div>
                                <div class="ra-kpi-content">
                                    <span class="ra-kpi-label">Total Companies</span>
                                    <span class="ra-kpi-num" id="ra-stat-companies">342</span>
                                </div>
                            </div>
                            <div class="ra-kpi-bottom">
                                <span class="ra-trend-up">↑ +8% <span class="ra-trend-sub">from last month</span></span>
                                <svg class="ra-sparkline" viewBox="0 0 100 25"><path d="M0,18 Q40,14 70,9 T100,4" fill="none" stroke="#0D9488" stroke-width="2"/></svg>
                            </div>
                        </div>

                        <!-- Stat 3: Applications -->
                        <div class="ra-kpi-card">
                            <div class="ra-kpi-top">
                                <div class="ra-kpi-icon-box purple">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                                </div>
                                <div class="ra-kpi-content">
                                    <span class="ra-kpi-label">Applications</span>
                                    <span class="ra-kpi-num" id="ra-stat-apps">2,856</span>
                                </div>
                            </div>
                            <div class="ra-kpi-bottom">
                                <span class="ra-trend-up">↑ +18% <span class="ra-trend-sub">from last month</span></span>
                                <svg class="ra-sparkline" viewBox="0 0 100 25"><path d="M0,22 Q30,15 60,8 T100,2" fill="none" stroke="#8B5CF6" stroke-width="2"/></svg>
                            </div>
                        </div>

                        <!-- Stat 4: Interviews -->
                        <div class="ra-kpi-card">
                            <div class="ra-kpi-top">
                                <div class="ra-kpi-icon-box orange">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                </div>
                                <div class="ra-kpi-content">
                                    <span class="ra-kpi-label">Interviews</span>
                                    <span class="ra-kpi-num" id="ra-stat-interviews">784</span>
                                </div>
                            </div>
                            <div class="ra-kpi-bottom">
                                <span class="ra-trend-up">↑ +14% <span class="ra-trend-sub">from last month</span></span>
                                <svg class="ra-sparkline" viewBox="0 0 100 25"><path d="M0,19 Q40,12 70,8 T100,4" fill="none" stroke="#F59E0B" stroke-width="2"/></svg>
                            </div>
                        </div>

                        <!-- Stat 5: Active Jobs -->
                        <div class="ra-kpi-card">
                            <div class="ra-kpi-top">
                                <div class="ra-kpi-icon-box green">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                                </div>
                                <div class="ra-kpi-content">
                                    <span class="ra-kpi-label">Active Jobs</span>
                                    <span class="ra-kpi-num" id="ra-stat-jobs">513</span>
                                </div>
                            </div>
                            <div class="ra-kpi-bottom">
                                <span class="ra-trend-up">↑ +10% <span class="ra-trend-sub">from last month</span></span>
                                <svg class="ra-sparkline" viewBox="0 0 100 25"><path d="M0,16 Q40,12 70,6 T100,2" fill="none" stroke="#10B981" stroke-width="2"/></svg>
                            </div>
                        </div>

                        <!-- Stat 6: Platform Activity -->
                        <div class="ra-kpi-card">
                            <div class="ra-kpi-top">
                                <div class="ra-kpi-icon-box red">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                                </div>
                                <div class="ra-kpi-content">
                                    <span class="ra-kpi-label">Platform Activity</span>
                                    <span class="ra-kpi-num" id="ra-stat-activity">12.4K</span>
                                </div>
                            </div>
                            <div class="ra-kpi-bottom">
                                <span class="ra-trend-up">↑ +16% <span class="ra-trend-sub">from last month</span></span>
                                <svg class="ra-sparkline" viewBox="0 0 100 25"><path d="M0,20 Q30,16 60,8 T100,3" fill="none" stroke="#EF4444" stroke-width="2"/></svg>
                            </div>
                        </div>
                    </div>

                    <!-- CATEGORY TABS BAR -->
                    <div class="ra-tabs-bar">
                        <button type="button" class="ra-tab-btn active" onclick="window.switchRaTab(this, 'overview')">Overview</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'users')">Users</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'companies')">Companies</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'applications')">Applications</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'interviews')">Interviews</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'automation')">Automation</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'revenue')">Revenue</button>
                        <button type="button" class="ra-tab-btn" onclick="window.switchRaTab(this, 'system')">System</button>
                    </div>

                    <!-- MAIN ANALYTICS OVERVIEW CONTENT -->
                    <div class="ra-tab-content" id="ra-content-overview">
                        <!-- ROW 1: 3 CHARTS GRID -->
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: User Growth -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">User Growth</h3>
                                        <p class="ra-chart-sub">New vs active users over time</p>
                                    </div>
                                    <select class="ra-select-sm" onchange="window.filterRaChartData('user-growth', this.value)">
                                        <option value="6m">Last 6 Months</option>
                                        <option value="3m">Last 3 Months</option>
                                        <option value="1y">Last Year</option>
                                    </select>
                                </div>
                                <div class="ra-chart-legend">
                                    <span class="ra-legend-item"><span class="ra-dot blue"></span> New Users</span>
                                    <span class="ra-legend-item"><span class="ra-dot green"></span> Active Users</span>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 220px; width: 100%;">
                                    <canvas id="ra-chart-user-growth"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: Application Trends -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Application Trends</h3>
                                        <p class="ra-chart-sub">Applications received over time</p>
                                    </div>
                                    <select class="ra-select-sm" onchange="window.filterRaChartData('app-trends', this.value)">
                                        <option value="6m">Last 6 Months</option>
                                        <option value="3m">Last 3 Months</option>
                                    </select>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 220px; width: 100%;">
                                    <canvas id="ra-chart-app-trends"></canvas>
                                </div>
                            </div>

                            <!-- Chart 3: Interview Trends -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Interview Trends</h3>
                                        <p class="ra-chart-sub">Interviews scheduled vs completed</p>
                                    </div>
                                    <select class="ra-select-sm" onchange="window.filterRaChartData('interview-trends', this.value)">
                                        <option value="6m">Last 6 Months</option>
                                        <option value="3m">Last 3 Months</option>
                                    </select>
                                </div>
                                <div class="ra-chart-legend">
                                    <span class="ra-legend-item"><span class="ra-rect blue"></span> Scheduled</span>
                                    <span class="ra-legend-item"><span class="ra-rect teal"></span> Completed</span>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 220px; width: 100%;">
                                    <canvas id="ra-chart-interview-trends"></canvas>
                                </div>
                            </div>
                        </div>

                        <!-- ROW 2: 3 CHARTS GRID -->
                        <div class="ra-charts-grid-3">
                            <!-- Chart 4: User Distribution by Role -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">User Distribution by Role</h3>
                                        <p class="ra-chart-sub">Total 1,248 users</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-role-dist" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">1,248</div>
                                            <div class="sub">Total Users</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#EF4444;"></span> <span class="lbl">ADMIN</span> <span class="val">12% (150)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">RECRUITER</span> <span class="val">28% (349)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">HIRING MANAGER</span> <span class="val">22% (275)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">INTERVIEWER</span> <span class="val">18% (224)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">USER</span> <span class="val">20% (250)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 5: Top Performing Companies -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Top Performing Companies</h3>
                                        <p class="ra-chart-sub">By number of applications</p>
                                    </div>
                                    <select class="ra-select-sm" onchange="window.filterRaChartData('top-companies', this.value)">
                                        <option value="30d">Last 30 Days</option>
                                    </select>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 220px; width: 100%;">
                                    <canvas id="ra-chart-top-companies"></canvas>
                                </div>
                            </div>

                            <!-- Chart 6: Application Sources -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Application Sources</h3>
                                        <p class="ra-chart-sub">Where candidates are coming from</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-app-sources" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">2,856</div>
                                            <div class="sub">Total Apps</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">Company Website</span> <span class="val">32% (914)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">LinkedIn</span> <span class="val">28% (800)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">Indeed</span> <span class="val">18% (514)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Naukri</span> <span class="val">12% (342)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#EC4899;"></span> <span class="lbl">Other</span> <span class="val">10% (286)</span></div>
                                    </div>
                                </div>
                            </div>
                        </div>

                        <!-- ROW 3: 2 DATA TABLES (RECENT REPORTS & SCHEDULED REPORTS) -->
                        <div class="ra-tables-grid-2">
                            <!-- Table 1: Recent Reports -->
                            <div class="ra-table-card">
                                <div class="ra-table-header">
                                    <div>
                                        <h3 class="ra-table-title">Recent Reports</h3>
                                        <p class="ra-table-sub">Latest generated reports</p>
                                    </div>
                                    <button type="button" class="ra-link-btn" onclick="window.openRaExportModal()">View All →</button>
                                </div>
                                <div class="ra-table-container">
                                    <table class="ra-table">
                                        <thead>
                                            <tr>
                                                <th>REPORT NAME</th>
                                                <th>TYPE</th>
                                                <th>GENERATED ON</th>
                                                <th style="text-align:center;">STATUS</th>
                                                <th style="text-align:right;">ACTIONS</th>
                                            </tr>
                                        </thead>
                                        <tbody id="ra-recent-reports-tbody">
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">User Growth Report</td>
                                                <td><span class="ra-type-pill">Users</span></td>
                                                <td>Sep 18, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill green">Completed</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.downloadRaReport('User Growth Report')" title="Download Report">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">Recruitment Performance</td>
                                                <td><span class="ra-type-pill">Applications</span></td>
                                                <td>Sep 17, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill green">Completed</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.downloadRaReport('Recruitment Performance')" title="Download Report">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">Revenue Summary</td>
                                                <td><span class="ra-type-pill">Revenue</span></td>
                                                <td>Sep 15, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill green">Completed</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.downloadRaReport('Revenue Summary')" title="Download Report">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">Platform Activity</td>
                                                <td><span class="ra-type-pill">System</span></td>
                                                <td>Sep 14, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill green">Completed</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.downloadRaReport('Platform Activity')" title="Download Report">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                        </tbody>
                                    </table>
                                </div>
                            </div>

                            <!-- Table 2: Scheduled Reports -->
                            <div class="ra-table-card">
                                <div class="ra-table-header">
                                    <div>
                                        <h3 class="ra-table-title">Scheduled Reports</h3>
                                        <p class="ra-table-sub">Upcoming automated reports</p>
                                    </div>
                                    <button type="button" class="ra-link-btn" onclick="window.openRaScheduleModal()">View All →</button>
                                </div>
                                <div class="ra-table-container">
                                    <table class="ra-table">
                                        <thead>
                                            <tr>
                                                <th>REPORT NAME</th>
                                                <th>FREQUENCY</th>
                                                <th>NEXT RUN</th>
                                                <th style="text-align:center;">STATUS</th>
                                                <th style="text-align:right;">ACTIONS</th>
                                            </tr>
                                        </thead>
                                        <tbody id="ra-scheduled-reports-tbody">
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">Weekly User Report</td>
                                                <td>Weekly</td>
                                                <td>Sep 23, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill blue">Scheduled</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.editRaSchedule('Weekly User Report')" title="Edit Schedule">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">Monthly Company Report</td>
                                                <td>Monthly</td>
                                                <td>Oct 1, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill blue">Scheduled</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.editRaSchedule('Monthly Company Report')" title="Edit Schedule">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">Application Trends</td>
                                                <td>Weekly</td>
                                                <td>Sep 25, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill blue">Scheduled</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.editRaSchedule('Application Trends')" title="Edit Schedule">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="font-weight:600; color:#1E293B;">System Health Report</td>
                                                <td>Daily</td>
                                                <td>Sep 19, 2026</td>
                                                <td style="text-align:center;"><span class="ae-status-pill blue">Scheduled</span></td>
                                                <td style="text-align:right;">
                                                    <button type="button" class="ra-btn-icon" onclick="window.editRaSchedule('System Health Report')" title="Edit Schedule">
                                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                                    </button>
                                                </td>
                                            </tr>
                                        </tbody>
                                    </table>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 2: USERS ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-users" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: User Signups Trend -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">User Signups Trend</h3>
                                        <p class="ra-chart-sub">Monthly candidate & recruiter registrations</p>
                                    </div>
                                    <select class="ra-select-sm" onchange="window.filterRaChartData('user-signups', this.value)">
                                        <option value="6m">Last 6 Months</option>
                                        <option value="1y">Last Year</option>
                                    </select>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-user-signups"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: Active vs Inactive Users -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">User Engagement Status</h3>
                                        <p class="ra-chart-sub">Active daily, weekly & dormant users</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-user-status" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">1,248</div>
                                            <div class="sub">Total Users</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Daily Active</span> <span class="val">55% (680)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">Weekly Active</span> <span class="val">19% (240)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">Monthly Active</span> <span class="val">16% (200)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#94A3B8;"></span> <span class="lbl">Dormant</span> <span class="val">10% (128)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 3: User Geographic Spread -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Geographic Distribution</h3>
                                        <p class="ra-chart-sub">User base by key international markets</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-user-geo"></canvas>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 3: COMPANIES ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-companies" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: Company Onboarding Rate -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Company Onboarding Rate</h3>
                                        <p class="ra-chart-sub">New verified organization signups</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-comp-onboarding"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: Industry Distribution -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Industry Breakdown</h3>
                                        <p class="ra-chart-sub">Registered organizations by domain</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-comp-industry" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">342</div>
                                            <div class="sub">Total Orgs</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">Tech & IT</span> <span class="val">42% (145)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">Finance</span> <span class="val">29% (98)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Healthcare</span> <span class="val">16% (54)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">E-Commerce</span> <span class="val">9% (30)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#EF4444;"></span> <span class="lbl">Consulting</span> <span class="val">4% (15)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 3: Job Postings per Company -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Requisitions Volume</h3>
                                        <p class="ra-chart-sub">Distribution of active job postings</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-comp-jobs"></canvas>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 4: APPLICATIONS ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-applications" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: Recruitment Pipeline Funnel -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Recruitment Pipeline Funnel</h3>
                                        <p class="ra-chart-sub">Candidate stage conversion rates</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-apps-funnel"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: Sourcing Channels -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Sourcing Channels</h3>
                                        <p class="ra-chart-sub">Applicant inflow by channel</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-apps-sources-detail" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">2,856</div>
                                            <div class="sub">Total Apps</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">Direct Portal</span> <span class="val">32% (914)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">LinkedIn</span> <span class="val">28% (800)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">Indeed</span> <span class="val">18% (514)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Naukri</span> <span class="val">12% (342)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#EC4899;"></span> <span class="lbl">Referrals</span> <span class="val">10% (286)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 3: Disqualification Reasons -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Rejection Analytics</h3>
                                        <p class="ra-chart-sub">Primary reasons for applicant rejection</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-apps-rejection"></canvas>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 5: INTERVIEWS ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-interviews" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: Interview Completion Rate -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Interview Outcomes</h3>
                                        <p class="ra-chart-sub">Scheduled vs completed vs cancelled</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-int-outcomes" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">784</div>
                                            <div class="sub">Total Int.</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Passed</span> <span class="val">52% (410)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#EF4444;"></span> <span class="lbl">Failed</span> <span class="val">31% (240)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">Pending Review</span> <span class="val">14% (110)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#94A3B8;"></span> <span class="lbl">Cancelled</span> <span class="val">3% (24)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 2: Interview Formats -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Interview Formats</h3>
                                        <p class="ra-chart-sub">Technical, HR, System Design & Behavioral</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-int-types"></canvas>
                                </div>
                            </div>

                            <!-- Chart 3: Feedback Scores -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Evaluation Ratings</h3>
                                        <p class="ra-chart-sub">Interviewer rating score distribution</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-int-scores"></canvas>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 6: AUTOMATION ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-automation" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: Trigger Volume -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Trigger Execution Volume</h3>
                                        <p class="ra-chart-sub">Rule executions over time</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-auto-volume"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: Action Types -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Action Types Distribution</h3>
                                        <p class="ra-chart-sub">Email notifications, status updates, webhooks</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-auto-types" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">142.8K</div>
                                            <div class="sub">Executions</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">Email Alerts</span> <span class="val">41% (58.2K)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Status Updates</span> <span class="val">29% (42.1K)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">AI Resume Score</span> <span class="val">20% (28.4K)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">Webhooks</span> <span class="val">10% (14.1K)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 3: Rule Health -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Rule Execution Health</h3>
                                        <p class="ra-chart-sub">Success vs Error execution rates</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-auto-health"></canvas>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 7: REVENUE ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-revenue" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: MRR Growth -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Monthly Recurring Revenue (MRR)</h3>
                                        <p class="ra-chart-sub">Subscription growth trajectory</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-rev-mrr"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: Subscription Tiers -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Subscription Tier Distribution</h3>
                                        <p class="ra-chart-sub">Enterprise, Pro & Starter plans</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-rev-tiers" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">$118.5K</div>
                                            <div class="sub">Total MRR</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">Enterprise ($999/m)</span> <span class="val">50% (54)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">Business ($499/m)</span> <span class="val">31% (36)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">Pro ($199/m)</span> <span class="val">13% (18)</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">Starter ($49/m)</span> <span class="val">6% (10)</span></div>
                                    </div>
                                </div>
                            </div>

                            <!-- Chart 3: Billing Cycle -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Billing Cycle Split</h3>
                                        <p class="ra-chart-sub">Annual prepaid vs Monthly subscriptions</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-rev-cycle"></canvas>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- TAB 8: SYSTEM ANALYTICS -->
                    <div class="ra-tab-content" id="ra-content-system" style="display: none;">
                        <div class="ra-charts-grid-3">
                            <!-- Chart 1: Latency -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">API Response Times</h3>
                                        <p class="ra-chart-sub">p50, p95 and p99 response latency (ms)</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-sys-latency"></canvas>
                                </div>
                            </div>

                            <!-- Chart 2: HTTP Status Codes -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">HTTP Request Status Codes</h3>
                                        <p class="ra-chart-sub">2xx, 3xx, 4xx, and 5xx traffic ratio</p>
                                    </div>
                                </div>
                                <div class="ra-chart-body" style="position: relative; height: 210px; width: 100%;">
                                    <canvas id="ra-chart-sys-status"></canvas>
                                </div>
                            </div>

                            <!-- Chart 3: System Resources -->
                            <div class="ra-chart-card">
                                <div class="ra-chart-header">
                                    <div>
                                        <h3 class="ra-chart-title">Cluster Resource Load</h3>
                                        <p class="ra-chart-sub">CPU, Memory, DB Connection Pool & Disk</p>
                                    </div>
                                </div>
                                <div class="ra-donut-flex">
                                    <div class="ra-donut-box">
                                        <canvas id="ra-chart-sys-resources" width="120" height="120"></canvas>
                                        <div class="ra-donut-center">
                                            <div class="num">99.98%</div>
                                            <div class="sub">Uptime SLA</div>
                                        </div>
                                    </div>
                                    <div class="ra-donut-legend">
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#2563EB;"></span> <span class="lbl">CPU Load</span> <span class="val">28%</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#8B5CF6;"></span> <span class="lbl">RAM Usage</span> <span class="val">54%</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#10B981;"></span> <span class="lbl">DB Pool</span> <span class="val">24%</span></div>
                                        <div class="ra-legend-row"><span class="ra-dot" style="background:#F59E0B;"></span> <span class="lbl">Disk Storage</span> <span class="val">21%</span></div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>`;

/* ==========================================================================
   REPORTS & ANALYTICS VIEW MODULE
   ========================================================================== */
window.raCharts = window.raCharts || {};

export async function loadReportsView() {
    const viewContainer = document.getElementById('view-reports');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'reports/index.html',
            './reports/index.html',
            'admin/reports/index.html',
            '/app/admin/reports/index.html',
            'reports/reports.html',
            './reports/reports.html',
            'admin/reports/reports.html',
            '/app/admin/reports/reports.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-reports');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    await initReportsViewContent();
}
window.loadReportsView = loadReportsView;

export async function initReportsViewContent() {
    try {
        const [superAdminRes, overviewRes, trendRes, statusRes, companyRes, interviewRes] = await Promise.all([
            (adminReportsApi && typeof adminReportsApi.getSuperAdminAnalytics === 'function')
                ? adminReportsApi.getSuperAdminAnalytics('overview', '30d').catch(e => { console.warn('Could not fetch superadmin analytics:', e); return null; })
                : Promise.resolve(null),
            (adminReportsApi && typeof adminReportsApi.getAnalyticsOverview === 'function')
                ? adminReportsApi.getAnalyticsOverview().catch(e => { console.warn('Could not fetch overview:', e); return null; })
                : Promise.resolve(null),
            (adminReportsApi && typeof adminReportsApi.getApplicationTrend === 'function')
                ? adminReportsApi.getApplicationTrend('30d').catch(e => { console.warn('Could not fetch trend:', e); return null; })
                : Promise.resolve(null),
            (adminReportsApi && typeof adminReportsApi.getStatusAnalytics === 'function')
                ? adminReportsApi.getStatusAnalytics().catch(e => { console.warn('Could not fetch status stats:', e); return null; })
                : Promise.resolve(null),
            (adminReportsApi && typeof adminReportsApi.getCompanyAnalytics === 'function')
                ? adminReportsApi.getCompanyAnalytics(10).catch(e => { console.warn('Could not fetch company stats:', e); return null; })
                : Promise.resolve(null),
            (adminReportsApi && typeof adminReportsApi.getInterviewAnalytics === 'function')
                ? adminReportsApi.getInterviewAnalytics().catch(e => { console.warn('Could not fetch interview stats:', e); return null; })
                : Promise.resolve(null)
        ]);

        const sa = superAdminRes?.data || superAdminRes || null;
        const ov = overviewRes?.data || overviewRes || null;

        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el && val != null) el.textContent = (typeof val === 'number') ? val.toLocaleString() : val;
        };

        if (sa) {
            setTxt('ra-stat-users', sa.totalUsers);
            setTxt('ra-stat-companies', sa.totalCompanies);
            setTxt('ra-stat-apps', sa.totalApplications);
            setTxt('ra-stat-interviews', sa.totalHires || (ov ? ov.interviews : 0));
            setTxt('ra-stat-jobs', sa.activeJobs);
            setTxt('ra-stat-activity', sa.totalApplications ? `${(sa.totalApplications + sa.totalUsers).toLocaleString()}` : '0');
        } else if (ov) {
            setTxt('ra-stat-users', ov.totalApplications ? Math.max(1, ov.totalApplications) : 0);
            setTxt('ra-stat-companies', 1);
            setTxt('ra-stat-apps', ov.totalApplications);
            setTxt('ra-stat-interviews', ov.interviews);
            setTxt('ra-stat-jobs', ov.activeApplications);
            setTxt('ra-stat-activity', ov.totalApplications ? ov.totalApplications.toLocaleString() : '0');
        }

        setTimeout(() => {
            if (typeof window.initReportsCharts === 'function') {
                window.initReportsCharts(
                    trendRes ? (trendRes.data || trendRes) : null,
                    statusRes ? (statusRes.data || statusRes) : null,
                    companyRes ? (companyRes.data || companyRes) : null,
                    sa,
                    interviewRes ? (interviewRes.data || interviewRes) : null
                );
            }
        }, 50);
    } catch(e) {
        console.warn('Error in initReportsViewContent:', e);
        setTimeout(() => { if (typeof window.initReportsCharts === 'function') window.initReportsCharts(null, null, null, null, null); }, 50);
    }
}
window.initReportsViewContent = initReportsViewContent;

/* ==========================================================================
   REPORTS & ANALYTICS MODULE HANDLERS (.ra-*)
   ========================================================================== */
window.raCharts = window.raCharts || {};

window.initReportsCharts = function(trendData, statusData, companyData, saData, interviewData) {
    if (typeof Chart === 'undefined') {
        console.warn('Chart.js library is not loaded');
        return;
    }

    const buildChart = (id, key, configFn) => {
        const el = document.getElementById(id);
        if (!el || typeof el.getContext !== 'function') return;
        try {
            const ctx = el.getContext('2d');
            if (window.raCharts[key]) {
                try { window.raCharts[key].destroy(); } catch(e) {}
            }
            window.raCharts[key] = configFn(ctx, el);
        } catch(e) {
            console.warn(`Chart creation failed for ${id} (${key}):`, e);
        }
    };

    // Chart 1: User Growth (Line Chart)
    buildChart('ra-chart-user-growth', 'user-growth', (ctxUG) => {
        const gradBlue = ctxUG.createLinearGradient(0, 0, 0, 200);
        gradBlue.addColorStop(0, 'rgba(37, 99, 235, 0.25)');
        gradBlue.addColorStop(1, 'rgba(37, 99, 235, 0.0)');

        const gradGreen = ctxUG.createLinearGradient(0, 0, 0, 200);
        gradGreen.addColorStop(0, 'rgba(16, 185, 129, 0.25)');
        gradGreen.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

        let labels = saData?.userGrowthLabels || ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
        let usersData = saData?.usersSeries || [0, 0, 0, 0, 0, saData?.totalUsers || 0];
        let activeUsersData = saData?.companiesSeries || [0, 0, 0, 0, 0, saData?.activeUsers || 0];

        return new Chart(ctxUG, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [
                    { label: 'New Users', data: usersData, borderColor: '#2563EB', backgroundColor: gradBlue, borderWidth: 2.5, fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 },
                    { label: 'Active Users', data: activeUsersData, borderColor: '#10B981', backgroundColor: gradGreen, borderWidth: 2.5, fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 }
                ]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { mode: 'index', intersect: false } }, scales: { x: { grid: { display: false } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 2: Application Trends (Area Chart)
    buildChart('ra-chart-app-trends', 'app-trends', (ctxAT) => {
        const gradPurp = ctxAT.createLinearGradient(0, 0, 0, 200);
        gradPurp.addColorStop(0, 'rgba(139, 92, 246, 0.3)');
        gradPurp.addColorStop(1, 'rgba(139, 92, 246, 0.0)');

        let labels = saData?.userGrowthLabels || ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
        let values = saData?.applicationsSeries || [0, 0, 0, 0, 0, saData?.totalApplications || 0];
        if (Array.isArray(trendData) && trendData.length > 0) {
            labels = trendData.map(t => t.date || t.label || 'Date');
            values = trendData.map(t => t.count != null ? t.count : (t.value != null ? t.value : 0));
        }

        return new Chart(ctxAT, {
            type: 'line',
            data: {
                labels: labels,
                datasets: [{ label: 'Applications', data: values, borderColor: '#8B5CF6', backgroundColor: gradPurp, borderWidth: 2.5, fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { mode: 'index', intersect: false } }, scales: { x: { grid: { display: false } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 3: Interview Trends (Grouped Bar Chart)
    buildChart('ra-chart-interview-trends', 'interview-trends', (ctxIT) => {
        let labels = saData?.userGrowthLabels || ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
        let scheduledData = saData?.hiresSeries || [0, 0, 0, 0, 0, saData?.totalHires || interviewData?.totalScheduled || 0];
        let completedData = saData?.hiresSeries ? saData.hiresSeries.map(v => Math.round(v * 0.8)) : [0, 0, 0, 0, 0, interviewData?.completedInterviews || 0];

        return new Chart(ctxIT, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [
                    { label: 'Scheduled', data: scheduledData, backgroundColor: '#2563EB', borderRadius: 4, barPercentage: 0.6, categoryPercentage: 0.7 },
                    { label: 'Completed', data: completedData, backgroundColor: '#0D9488', borderRadius: 4, barPercentage: 0.6, categoryPercentage: 0.7 }
                ]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { mode: 'index', intersect: false } }, scales: { x: { grid: { display: false } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 4: User Distribution by Role (Doughnut Chart)
    buildChart('ra-chart-role-dist', 'role-dist', (ctxRD) => {
        let roleLabels = ['ADMIN', 'RECRUITER', 'HIRING MANAGER', 'INTERVIEWER', 'USER'];
        let roleData = [150, 349, 275, 224, 250];
        if (saData?.jobStatusCounts) {
            roleLabels = Object.keys(saData.jobStatusCounts);
            roleData = Object.values(saData.jobStatusCounts);
        }

        const colors = ['#EF4444', '#2563EB', '#10B981', '#F59E0B', '#8B5CF6', '#EC4899', '#0D9488'];
        const total = roleData.reduce((a, b) => a + b, 0);

        const centerNumEl = document.getElementById('ra-role-dist-center-num');
        if (centerNumEl) centerNumEl.textContent = total.toLocaleString();

        const subEl = document.getElementById('ra-role-dist-sub');
        if (subEl) subEl.textContent = `Total ${total.toLocaleString()} items`;

        const legendEl = document.getElementById('ra-role-dist-legend');
        if (legendEl) {
            legendEl.innerHTML = roleLabels.map((lbl, idx) => {
                const val = roleData[idx] || 0;
                const pct = total > 0 ? Math.round((val / total) * 100) : 0;
                const col = colors[idx % colors.length];
                return `<div class="ra-legend-row"><span class="ra-dot" style="background:${col};"></span> <span class="lbl">${lbl}</span> <span class="val">${pct}% (${val.toLocaleString()})</span></div>`;
            }).join('');
        }

        return new Chart(ctxRD, {
            type: 'doughnut',
            data: {
                labels: roleLabels,
                datasets: [{ data: roleData, backgroundColor: colors.slice(0, roleLabels.length), borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false }, tooltip: { callbacks: { label: function(ctx) { const t = ctx.dataset.data.reduce((a, b) => a + b, 0); const val = ctx.raw; const pct = t > 0 ? Math.round((val / t) * 100) : 0; return ` ${ctx.label}: ${val} (${pct}%)`; } } } } }
        });
    });

    // Chart 5: Top Performing Companies (Horizontal Bar Chart)
    buildChart('ra-chart-top-companies', 'top-companies', (ctxTC) => {
        let labels = ['No Companies'];
        let values = [0];
        if (saData?.topCompanies && Array.isArray(saData.topCompanies) && saData.topCompanies.length > 0) {
            labels = saData.topCompanies.map(c => c.name || 'Company');
            values = saData.topCompanies.map(c => c.applications || c.jobs || 0);
        } else if (Array.isArray(companyData) && companyData.length > 0) {
            labels = companyData.map(c => c.companyName || c.name || 'Company');
            values = companyData.map(c => c.applicationCount != null ? c.applicationCount : (c.count != null ? c.count : 0));
        }

        return new Chart(ctxTC, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [{ label: 'Applications', data: values, backgroundColor: '#2563EB', borderRadius: 4, barThickness: 16 }]
            },
            options: { indexAxis: 'y', responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { color: '#F1F5F9' }, beginAtZero: true }, y: { grid: { display: false } } } }
        });
    });

    // Chart 6: Application Sources (Doughnut Chart)
    buildChart('ra-chart-app-sources', 'app-sources', (ctxAS) => {
        let labels = ['APPLIED', 'SCREENING', 'INTERVIEW', 'OFFER', 'REJECTED'];
        let values = [saData?.funnelApplied || 1420, saData?.funnelUnderReview || 780, saData?.funnelInterview || 450, saData?.funnelOffer || 210, saData?.funnelHired || 150];
        if (Array.isArray(statusData) && statusData.length > 0) {
            labels = statusData.map(s => s.status || s.name || 'Status');
            values = statusData.map(s => s.count != null ? s.count : 0);
        }

        const colors = ['#2563EB', '#8B5CF6', '#F59E0B', '#10B981', '#EC4899', '#0D9488'];
        const total = values.reduce((a, b) => a + b, 0);

        const centerNumEl = document.getElementById('ra-app-sources-center-num');
        if (centerNumEl) centerNumEl.textContent = total.toLocaleString();

        const legendEl = document.getElementById('ra-app-sources-legend');
        if (legendEl) {
            legendEl.innerHTML = labels.map((lbl, idx) => {
                const val = values[idx] || 0;
                const pct = total > 0 ? Math.round((val / total) * 100) : 0;
                const col = colors[idx % colors.length];
                return `<div class="ra-legend-row"><span class="ra-dot" style="background:${col};"></span> <span class="lbl">${lbl}</span> <span class="val">${pct}% (${val.toLocaleString()})</span></div>`;
            }).join('');
        }

        return new Chart(ctxAS, {
            type: 'doughnut',
            data: {
                labels: labels,
                datasets: [{ data: values, backgroundColor: colors.slice(0, labels.length), borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false }, tooltip: { callbacks: { label: function(ctx) { const t = ctx.dataset.data.reduce((a, b) => a + b, 0); const val = ctx.raw; const pct = t > 0 ? Math.round((val / t) * 100) : 0; return ` ${ctx.label}: ${val} (${pct}%)`; } } } } }
        });
    });

    // Chart 7: User Signups Trend (Line Chart in Users Tab)
    buildChart('ra-chart-user-signups', 'user-signups', (ctxUS) => {
        return new Chart(ctxUS, {
            type: 'line',
            data: {
                labels: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                datasets: [
                    { label: 'Candidate Signups', data: [120, 210, 340, 480, 620, 845], borderColor: '#2563EB', backgroundColor: 'rgba(37, 99, 235, 0.15)', fill: true, tension: 0.4 },
                    { label: 'Recruiter Signups', data: [45, 80, 140, 210, 310, 403], borderColor: '#0D9488', backgroundColor: 'rgba(13, 148, 136, 0.15)', fill: true, tension: 0.4 }
                ]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: true, position: 'top' } }, scales: { x: { grid: { display: false } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 8: User Engagement Status (Doughnut Chart in Users Tab)
    buildChart('ra-chart-user-status', 'user-status', (ctxUST) => {
        return new Chart(ctxUST, {
            type: 'doughnut',
            data: {
                labels: ['Daily Active', 'Weekly Active', 'Monthly Active', 'Dormant'],
                datasets: [{ data: [680, 240, 200, 128], backgroundColor: ['#10B981', '#2563EB', '#F59E0B', '#94A3B8'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });

    // Chart 9: User Geographic Spread (Horizontal Bar Chart in Users Tab)
    buildChart('ra-chart-user-geo', 'user-geo', (ctxUGEO) => {
        return new Chart(ctxUGEO, {
            type: 'bar',
            data: {
                labels: ['United States', 'India', 'United Kingdom', 'Canada', 'Germany'],
                datasets: [{ label: 'Active Users', data: [520, 390, 180, 95, 63], backgroundColor: '#8B5CF6', borderRadius: 4, barThickness: 16 }]
            },
            options: { indexAxis: 'y', responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { color: '#F1F5F9' }, beginAtZero: true }, y: { grid: { display: false } } } }
        });
    });

    // Chart 10: Company Onboarding Rate (Area Line Chart in Companies Tab)
    buildChart('ra-chart-comp-onboarding', 'comp-onboarding', (ctxCO) => {
        return new Chart(ctxCO, {
            type: 'line',
            data: {
                labels: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                datasets: [{ label: 'Onboarded Companies', data: [180, 210, 245, 280, 312, 342], borderColor: '#0D9488', backgroundColor: 'rgba(13, 148, 136, 0.2)', fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 11: Industry Breakdown (Doughnut Chart in Companies Tab)
    buildChart('ra-chart-comp-industry', 'comp-industry', (ctxCIND) => {
        return new Chart(ctxCIND, {
            type: 'doughnut',
            data: {
                labels: ['Tech & IT', 'Finance', 'Healthcare', 'E-Commerce', 'Consulting'],
                datasets: [{ data: [145, 98, 54, 30, 15], backgroundColor: ['#2563EB', '#8B5CF6', '#10B981', '#F59E0B', '#EF4444'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });

    // Chart 12: Job Postings Volume (Bar Chart in Companies Tab)
    buildChart('ra-chart-comp-jobs', 'comp-jobs', (ctxCJOB) => {
        return new Chart(ctxCJOB, {
            type: 'bar',
            data: {
                labels: ['1-5 Jobs', '6-15 Jobs', '16-50 Jobs', '50+ Jobs'],
                datasets: [{ label: 'Companies Count', data: [210, 85, 35, 12], backgroundColor: '#2563EB', borderRadius: 4, maxBarThickness: 32 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 13: Recruitment Pipeline Funnel (Bar Chart in Applications Tab)
    buildChart('ra-chart-apps-funnel', 'apps-funnel', (ctxAF) => {
        let labels = ['Applied', 'Screened', 'Shortlisted', 'Interview', 'Offered', 'Hired'];
        let values = [saData?.funnelApplied || 0, saData?.funnelUnderReview || 0, saData?.funnelShortlisted || 0, saData?.funnelInterview || 0, saData?.funnelOffer || 0, saData?.funnelHired || 0];

        return new Chart(ctxAF, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [{ label: 'Candidates', data: values, backgroundColor: ['#2563EB', '#8B5CF6', '#F59E0B', '#0D9488', '#10B981', '#059669'], borderRadius: 4, maxBarThickness: 32 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0, font: { size: 11 } } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 14: Sourcing Channels (Doughnut Chart in Applications Tab)
    buildChart('ra-chart-apps-sources-detail', 'apps-sources-detail', (ctxASD) => {
        return new Chart(ctxASD, {
            type: 'doughnut',
            data: {
                labels: ['Direct Portal', 'LinkedIn', 'Indeed', 'Naukri', 'Referrals'],
                datasets: [{ data: [914, 800, 514, 342, 286], backgroundColor: ['#2563EB', '#8B5CF6', '#F59E0B', '#10B981', '#EC4899'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });

    // Chart 15: Rejection Analytics (Horizontal Bar Chart in Applications Tab)
    buildChart('ra-chart-apps-rejection', 'apps-rejection', (ctxAREJ) => {
        return new Chart(ctxAREJ, {
            type: 'bar',
            data: {
                labels: ['Skill Mismatch', 'Salary Expectation', 'Location Req.', 'Experience Gap', 'Offer Declined'],
                datasets: [{ label: 'Count', data: [640, 410, 230, 185, 92], backgroundColor: '#EF4444', borderRadius: 4, barThickness: 16 }]
            },
            options: { indexAxis: 'y', responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { color: '#F1F5F9' }, beginAtZero: true }, y: { grid: { display: false }, ticks: { font: { size: 11 } } } } }
        });
    });

    // Chart 16: Interview Outcomes (Doughnut Chart in Interviews Tab)
    buildChart('ra-chart-int-outcomes', 'int-outcomes', (ctxIO) => {
        return new Chart(ctxIO, {
            type: 'doughnut',
            data: {
                labels: ['Passed', 'Failed', 'Pending Review', 'Cancelled'],
                datasets: [{ data: [410, 240, 110, 24], backgroundColor: ['#10B981', '#EF4444', '#F59E0B', '#94A3B8'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });

    // Chart 17: Interview Formats (Bar Chart in Interviews Tab)
    buildChart('ra-chart-int-types', 'int-types', (ctxITP) => {
        return new Chart(ctxITP, {
            type: 'bar',
            data: {
                labels: ['Technical Coding', 'System Design', 'HR Behavioral', 'Culture Fit'],
                datasets: [{ label: 'Sessions', data: [380, 210, 140, 54], backgroundColor: '#2563EB', borderRadius: 4, maxBarThickness: 32 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0, font: { size: 11 } } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 18: Evaluation Ratings (Line Chart in Interviews Tab)
    buildChart('ra-chart-int-scores', 'int-scores', (ctxISC) => {
        return new Chart(ctxISC, {
            type: 'line',
            data: {
                labels: ['1.0 - 2.0', '2.1 - 3.0', '3.1 - 4.0', '4.1 - 5.0'],
                datasets: [{ label: 'Candidates Rated', data: [32, 98, 412, 242], borderColor: '#F59E0B', backgroundColor: 'rgba(245, 158, 11, 0.2)', fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 19: Automation Trigger Volume (Area Line Chart in Automation Tab)
    buildChart('ra-chart-auto-volume', 'auto-volume', (ctxAV) => {
        return new Chart(ctxAV, {
            type: 'line',
            data: {
                labels: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                datasets: [{ label: 'Executions (k)', data: [14.2, 22.8, 31.5, 42.1, 58.4, 76.2], borderColor: '#8B5CF6', backgroundColor: 'rgba(139, 92, 246, 0.2)', fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 20: Action Types Distribution (Doughnut Chart in Automation Tab)
    buildChart('ra-chart-auto-types', 'auto-types', (ctxATY) => {
        return new Chart(ctxATY, {
            type: 'doughnut',
            data: {
                labels: ['Email Alerts', 'Status Updates', 'AI Resume Score', 'Webhooks'],
                datasets: [{ data: [58200, 42100, 28400, 14100], backgroundColor: ['#2563EB', '#10B981', '#F59E0B', '#8B5CF6'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });

    // Chart 21: Rule Execution Health (Bar Chart in Automation Tab)
    buildChart('ra-chart-auto-health', 'auto-health', (ctxAH) => {
        return new Chart(ctxAH, {
            type: 'bar',
            data: {
                labels: ['Succeeded', 'Retried & Passed', 'Failed'],
                datasets: [{ label: 'Success Rate (%)', data: [94.2, 4.8, 1.0], backgroundColor: ['#10B981', '#F59E0B', '#EF4444'], borderRadius: 4, maxBarThickness: 36 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { callbacks: { label: (ctx) => ` ${ctx.dataset.label}: ${ctx.raw}%` } } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true, ticks: { callback: (v) => v + '%' } } } }
        });
    });

    // Chart 22: MRR Trajectory (Area Line Chart in Revenue Tab)
    buildChart('ra-chart-rev-mrr', 'rev-mrr', (ctxRM) => {
        return new Chart(ctxRM, {
            type: 'line',
            data: {
                labels: ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'],
                datasets: [{ label: 'MRR', data: [42000, 58000, 74000, 89000, 104000, 118500], borderColor: '#10B981', backgroundColor: 'rgba(16, 185, 129, 0.2)', fill: true, tension: 0.4, pointRadius: 4, pointHoverRadius: 6 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { callbacks: { label: (ctx) => ` MRR: $${ctx.raw.toLocaleString()}` } } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true, ticks: { callback: (v) => '$' + (v / 1000) + 'k' } } } }
        });
    });

    // Chart 23: Subscription Tiers (Doughnut Chart in Revenue Tab)
    buildChart('ra-chart-rev-tiers', 'rev-tiers', (ctxRT) => {
        return new Chart(ctxRT, {
            type: 'doughnut',
            data: {
                labels: ['Enterprise ($999/m)', 'Business ($499/m)', 'Pro ($199/m)', 'Starter ($49/m)'],
                datasets: [{ data: [54, 36, 18, 10], backgroundColor: ['#2563EB', '#8B5CF6', '#10B981', '#F59E0B'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });

    // Chart 24: Billing Cycle Split (Bar Chart in Revenue Tab)
    buildChart('ra-chart-rev-cycle', 'rev-cycle', (ctxRC) => {
        return new Chart(ctxRC, {
            type: 'bar',
            data: {
                labels: ['Annual Prepaid', 'Monthly Billing'],
                datasets: [{ label: 'Revenue Share', data: [68, 32], backgroundColor: ['#2563EB', '#0D9488'], borderRadius: 4, maxBarThickness: 42 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { callbacks: { label: (ctx) => ` ${ctx.raw}%` } } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true, ticks: { callback: (v) => v + '%' } } } }
        });
    });

    // Chart 25: API Response Latency (Line Chart in System Tab)
    buildChart('ra-chart-sys-latency', 'sys-latency', (ctxSL) => {
        return new Chart(ctxSL, {
            type: 'line',
            data: {
                labels: ['00:00', '04:00', '08:00', '12:00', '16:00', '20:00'],
                datasets: [
                    { label: 'p50 Latency (ms)', data: [22, 24, 28, 32, 26, 23], borderColor: '#10B981', backgroundColor: 'transparent', tension: 0.4, pointRadius: 3 },
                    { label: 'p95 Latency (ms)', data: [42, 45, 52, 60, 48, 44], borderColor: '#F59E0B', backgroundColor: 'transparent', tension: 0.4, pointRadius: 3 },
                    { label: 'p99 Latency (ms)', data: [75, 80, 95, 110, 88, 78], borderColor: '#EF4444', backgroundColor: 'transparent', tension: 0.4, pointRadius: 3 }
                ]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: true, position: 'top', align: 'end', labels: { boxWidth: 10, usePointStyle: true, font: { size: 10 } } } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0 } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true } } }
        });
    });

    // Chart 26: HTTP Request Status Codes (Bar Chart in System Tab)
    buildChart('ra-chart-sys-status', 'sys-status', (ctxSS) => {
        return new Chart(ctxSS, {
            type: 'bar',
            data: {
                labels: ['2xx Success', '3xx Redirect', '4xx Client Err', '5xx Server Err'],
                datasets: [{ label: 'Traffic Share (%)', data: [92.5, 4.8, 2.1, 0.6], backgroundColor: ['#10B981', '#2563EB', '#F59E0B', '#EF4444'], borderRadius: 4, maxBarThickness: 36 }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false }, tooltip: { callbacks: { label: (ctx) => ` ${ctx.raw}%` } } }, scales: { x: { grid: { display: false }, ticks: { maxRotation: 0, font: { size: 10 } } }, y: { grid: { color: '#F1F5F9' }, beginAtZero: true, ticks: { callback: (v) => v + '%' } } } }
        });
    });

    // Chart 27: System Resource Load (Doughnut Chart in System Tab)
    buildChart('ra-chart-sys-resources', 'sys-resources', (ctxSR) => {
        return new Chart(ctxSR, {
            type: 'doughnut',
            data: {
                labels: ['CPU Load', 'RAM Usage', 'DB Pool', 'Disk Storage'],
                datasets: [{ data: [28, 54, 24, 21], backgroundColor: ['#2563EB', '#8B5CF6', '#10B981', '#F59E0B'], borderWidth: 2, borderColor: '#FFFFFF' }]
            },
            options: { responsive: true, maintainAspectRatio: false, cutout: '75%', plugins: { legend: { display: false } } }
        });
    });
};

window.filterRaChartData = function(chartKey, timeRange) {
    const chart = window.raCharts[chartKey];
    if (!chart) return;

    if (chartKey === 'user-growth') {
        if (timeRange === '3m') {
            chart.data.labels = ['Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [210, 260, 310];
            chart.data.datasets[1].data = [175, 220, 275];
        } else if (timeRange === '1y') {
            chart.data.labels = ['Oct', 'Nov', 'Dec', 'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [40, 55, 70, 75, 80, 82, 85, 120, 160, 210, 260, 310];
            chart.data.datasets[1].data = [30, 40, 50, 52, 55, 58, 60, 95, 130, 175, 220, 275];
        } else {
            chart.data.labels = ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [85, 120, 160, 210, 260, 310];
            chart.data.datasets[1].data = [60, 95, 130, 175, 220, 275];
        }
    } else if (chartKey === 'app-trends') {
        if (timeRange === '3m') {
            chart.data.labels = ['Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [890, 1150, 1420];
        } else {
            chart.data.labels = ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [320, 450, 620, 890, 1150, 1420];
        }
    } else if (chartKey === 'interview-trends') {
        if (timeRange === '3m') {
            chart.data.labels = ['Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [175, 190, 210];
            chart.data.datasets[1].data = [130, 150, 172];
        } else {
            chart.data.labels = ['Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep'];
            chart.data.datasets[0].data = [90, 115, 140, 175, 190, 210];
            chart.data.datasets[1].data = [55, 80, 105, 130, 150, 172];
        }
    }
    chart.update();
};


window.switchRaTab = function(btn, tabName) {
    if (btn) {
        const parent = btn.parentElement;
        if (parent) {
            parent.querySelectorAll('.ra-tab-btn').forEach(b => b.classList.remove('active'));
        }
        btn.classList.add('active');
    }

    const tabPanes = ['overview', 'users', 'companies', 'applications', 'interviews', 'automation', 'revenue', 'system'];
    tabPanes.forEach(t => {
        const el = document.getElementById(`ra-content-${t}`);
        if (el) {
            el.style.display = t === tabName ? 'block' : 'none';
        }
    });

    setTimeout(() => {
        if (typeof window.initReportsCharts === 'function') {
            window.initReportsCharts();
        }
    }, 50);

    if (window.showToast) window.showToast(`Showing ${tabName.toUpperCase()} analytics report`);
    else if (window.showAlToast) window.showAlToast(`Showing ${tabName.toUpperCase()} analytics report`);
};

window.toggleRaDatePopover = function(e) {
    if (e) e.stopPropagation();
    const pop = document.getElementById('ra-date-popover');
    if (pop) {
        pop.style.display = pop.style.display === 'none' ? 'block' : 'none';
    }
};

window.selectRaDateRange = function(range, label, el) {
    const lbl = document.getElementById('ra-date-range-label');
    if (lbl) lbl.textContent = label;

    if (el && el.parentElement) {
        el.parentElement.querySelectorAll('.ra-date-option').forEach(o => o.classList.remove('active'));
        el.classList.add('active');
    }

    const pop = document.getElementById('ra-date-popover');
    if (pop) pop.style.display = 'none';

    if (window.showToast) window.showToast(`Date range set to: ${label}`);
    else if (window.showAlToast) window.showAlToast(`Date range set to: ${label}`);
};

document.addEventListener('click', function(e) {
    if (!e.target.closest('.ra-popover-wrapper')) {
        const pop = document.getElementById('ra-date-popover');
        if (pop) pop.style.display = 'none';
    }
});

window.openRaExportModal = function() {
    window.openUmModal('ra-modal-export');
};

window.submitRaExport = function(e) {
    if (e) e.preventDefault();
    const fmt = document.getElementById('ra-export-format')?.value || 'PDF';
    const scope = document.getElementById('ra-export-scope')?.value || 'all';

    window.closeUmModal('ra-modal-export');
    if (window.showToast) window.showToast(`Exporting ${scope} report in ${fmt} format...`);
    else if (window.showAlToast) window.showAlToast(`Exporting ${scope} report in ${fmt} format...`);

    setTimeout(() => {
        const blob = new Blob([`Hyrr Platform Executive Analytics Report (${fmt})\nGenerated: ${new Date().toISOString()}\nScope: ${scope}`], { type: 'text/plain' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `hyrr-analytics-report-${scope}.${fmt.toLowerCase() === 'pdf' ? 'pdf' : (fmt.toLowerCase() === 'excel' ? 'xlsx' : 'csv')}`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);
    }, 500);
};

window.openRaScheduleModal = function() {
    window.openUmModal('ra-modal-schedule');
};

window.submitRaSchedule = function(e) {
    if (e) e.preventDefault();
    const name = document.getElementById('ra-sched-name')?.value || 'Automated Report';
    const freq = document.getElementById('ra-sched-freq')?.value || 'Weekly';

    window.closeUmModal('ra-modal-schedule');
    if (window.showToast) window.showToast(`Scheduled "${name}" (${freq}) successfully!`);
    else if (window.showAlToast) window.showAlToast(`Scheduled "${name}" (${freq}) successfully!`);
};

window.downloadRaReport = function(name) {
    if (window.showToast) window.showToast(`Downloading report: ${name}...`);
    else if (window.showAlToast) window.showAlToast(`Downloading report: ${name}...`);
};

window.editRaSchedule = function(name) {
    const input = document.getElementById('ra-sched-name');
    if (input) input.value = name;
    window.openUmModal('ra-modal-schedule');
};

// Attach all functions to window object
if (typeof window !== 'undefined') {
    window.loadReportsView = loadReportsView;
}

if (typeof window.loadReportsView === 'function') {
    window.ensureReportsViewLoaded = window.loadReportsView;
}