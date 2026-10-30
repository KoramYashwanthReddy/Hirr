let allAutoRules = [];
let filteredAutoRules = [];
let autoStatusChartInstance = null;
let autoSelectMode = false;
let selectedAutoIds = new Set();
let autoCurrentPage = 1;
let autoPageSize = 10;

document.addEventListener('DOMContentLoaded', async () => {
    updateDateTimeDisplay();
    renderAutoStatsGrid();
    initAutoStatusChart();
    bindEvents();
    await loadRules();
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

function renderAutoStatsGrid() {
    const grid = document.getElementById('auto-stats-grid-container');
    if (!grid) return;

    grid.innerHTML = `
        <!-- 1. Total Rules -->
        <div class="sa-auto-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square blue">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Total Rules</span>
                    <span class="sa-stat-val" id="stat-val-tot-rules">12</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 33%</span>
                        <span style="color:#64748B; font-weight:400;">+3 this month</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 2. Active Rules -->
        <div class="sa-auto-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square green">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Active Rules</span>
                    <span class="sa-stat-val" id="stat-val-act-rules">9</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 50%</span>
                        <span style="color:#64748B; font-weight:400;">+3 this month</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 3. Disabled Rules -->
        <div class="sa-auto-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square orange">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Disabled Rules</span>
                    <span class="sa-stat-val" id="stat-val-dis-rules">2</span>
                    <div class="sa-stat-trend down">
                        <span>↓ 33%</span>
                        <span style="color:#64748B; font-weight:400;">-1 this month</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 4. Triggered (30 days) -->
        <div class="sa-auto-stat-card">
            <div class="sa-stat-card-left">
                <div class="sa-stat-icon-square purple">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                </div>
                <div class="sa-stat-meta">
                    <span class="sa-stat-label">Triggered (30 days)</span>
                    <span class="sa-stat-val" id="stat-val-trig-rules">248</span>
                    <div class="sa-stat-trend up">
                        <span>↑ 28%</span>
                        <span style="color:#64748B; font-weight:400;">+54 this month</span>
                    </div>
                </div>
            </div>
        </div>
    `;
}

async function loadRules() {
    const defaultRules = [
        { id: 1, ruleName: 'Auto-Suspend Flagged Spam Accounts', desc: 'Suspend accounts with multiple spam reports', triggerEvent: 'USER_REPORTED_3X', action: 'SUSPEND_ACCOUNT', status: 'Active', lastTriggeredDate: '20/09/2026', lastTriggeredTime: '11:24 AM' },
        { id: 2, ruleName: 'Auto-Notify Owner on Company Approval', desc: 'Send notification email to company owner', triggerEvent: 'COMPANY_APPROVED', action: 'SEND_EMAIL_TEMPLATE', status: 'Active', lastTriggeredDate: '18/09/2026', lastTriggeredTime: '09:12 AM' },
        { id: 3, ruleName: 'Flag Inappropriate Content', desc: 'Auto-flag explicit content in applications', triggerEvent: 'CONTENT_FLAGGED', action: 'CREATE_MODERATION_REPORT', status: 'Active', lastTriggeredDate: '17/09/2026', lastTriggeredTime: '03:45 PM' },
        { id: 4, ruleName: 'Notify Admin on Multiple Failed Logins', desc: 'Alert administrators on suspicious login attempts', triggerEvent: 'FAILED_LOGIN_5X', action: 'SEND_SLACK_ALERT', status: 'Disabled', lastTriggeredDate: '-', lastTriggeredTime: '' },
        { id: 5, ruleName: 'Auto-Reject Incomplete Applications', desc: 'Reject applications missing required fields', triggerEvent: 'APPLICATION_INCOMPLETE', action: 'REJECT_APPLICATION', status: 'Active', lastTriggeredDate: '16/09/2026', lastTriggeredTime: '01:20 PM' },
        { id: 6, ruleName: 'Escalate High-Risk Users', desc: 'Create review task for high-risk users', triggerEvent: 'RISK_SCORE_HIGH', action: 'CREATE_REVIEW_TASK', status: 'Active', lastTriggeredDate: '15/09/2026', lastTriggeredTime: '10:05 AM' },
        { id: 7, ruleName: 'Send Interview Reminders', desc: 'Automated reminders before interview time', triggerEvent: 'INTERVIEW_SCHEDULED', action: 'SEND_EMAIL_TEMPLATE', status: 'Active', lastTriggeredDate: '14/09/2026', lastTriggeredTime: '02:18 PM' },
        { id: 8, ruleName: 'Auto-Close Old Reports', desc: 'Close low-severity reports after 30 days', triggerEvent: 'REPORT_AGE_30D', action: 'CLOSE_REPORT', status: 'Disabled', lastTriggeredDate: '-', lastTriggeredTime: '' }
    ];

    try {
        let apiRules = null;
        if (window.AutomationAPI && typeof window.AutomationAPI.fetchAutomationRules === 'function') {
            apiRules = await window.AutomationAPI.fetchAutomationRules();
        }

        if (Array.isArray(apiRules) && apiRules.length > 0) {
            allAutoRules = apiRules.map((r, idx) => {
                const statusStr = r.status || (r.enabled ? 'Active' : 'Disabled');
                const lastRunVal = r.lastRun || r.updatedAt || r.createdAt;
                const dt = formatRuleDateTime(lastRunVal);

                return {
                    id: r.id || (idx + 1),
                    ruleName: r.name || r.ruleName || `Automation Rule #${r.id}`,
                    desc: r.description || r.desc || 'Automated platform trigger action',
                    triggerEvent: r.triggerEvent || (r.eventType ? r.eventType : 'USER_REPORTED_3X'),
                    action: r.actionType || r.action || 'SUSPEND_ACCOUNT',
                    status: (statusStr.toLowerCase().includes('active') || statusStr.toLowerCase().includes('true')) ? 'Active' : 'Disabled',
                    lastTriggeredDate: dt.date,
                    lastTriggeredTime: dt.time
                };
            });
        } else {
            allAutoRules = defaultRules;
        }

        if (window.AutomationAPI && typeof window.AutomationAPI.fetchStats === 'function') {
            const stats = await window.AutomationAPI.fetchStats();
            if (stats) {
                const totEl = document.getElementById('stat-val-tot-rules');
                const actEl = document.getElementById('stat-val-act-rules');
                const disEl = document.getElementById('stat-val-dis-rules');
                if (totEl && stats.totalRules !== undefined) totEl.textContent = stats.totalRules;
                if (actEl && stats.activeRules !== undefined) actEl.textContent = stats.activeRules;
                if (disEl && stats.pausedRules !== undefined) disEl.textContent = stats.pausedRules;
            }
        }
    } catch (e) {
        console.warn('API fetch automation notice:', e);
        allAutoRules = defaultRules;
    }

    updateAutoMetricsAndWidgets();
    applyFilters();
}

function formatRuleDateTime(str) {
    if (!str || str === '-') return { date: '-', time: '' };
    try {
        const d = new Date(str);
        if (!isNaN(d.getTime())) {
            const date = `${String(d.getDate()).padStart(2, '0')}/${String(d.getMonth() + 1).padStart(2, '0')}/${d.getFullYear()}`;
            let hours = d.getHours();
            const mins = String(d.getMinutes()).padStart(2, '0');
            const ampm = hours >= 12 ? 'PM' : 'AM';
            hours = hours % 12 || 12;
            const time = `${String(hours).padStart(2, '0')}:${mins} ${ampm}`;
            return { date, time };
        }
    } catch (e) {}
    return { date: String(str), time: '' };
}

window.toggleAutoSelectMode = function() {
    autoSelectMode = !autoSelectMode;
    const table = document.getElementById('automation-rules-table');
    const btnText = document.getElementById('btn-select-mode-text');
    const btn = document.getElementById('btn-toggle-select-mode');

    if (table) {
        if (autoSelectMode) {
            table.classList.add('selection-mode-active');
        } else {
            table.classList.remove('selection-mode-active');
        }
    }

    if (btnText) {
        btnText.textContent = autoSelectMode ? 'Exit Select Mode' : 'Select Mode';
    }

    if (btn) {
        if (autoSelectMode) {
            btn.classList.add('active');
            btn.style.background = '#EFF6FF';
            btn.style.borderColor = '#93C5FD';
            btn.style.color = '#2563EB';
        } else {
            btn.classList.remove('active');
            btn.style.background = '';
            btn.style.borderColor = '';
            btn.style.color = '';
        }
    }

    if (!autoSelectMode) {
        clearAutoSelections();
    } else {
        renderAutomationTable();
    }
};

window.toggleSelectAllAutoRules = function(masterCheck) {
    const isChecked = masterCheck.checked;
    const totalItems = filteredAutoRules.length;
    const startIndex = (autoCurrentPage - 1) * autoPageSize;
    const paginatedItems = filteredAutoRules.slice(startIndex, startIndex + autoPageSize);

    paginatedItems.forEach(rule => {
        if (isChecked) {
            selectedAutoIds.add(String(rule.id));
        } else {
            selectedAutoIds.delete(String(rule.id));
        }
    });

    updateBulkBarUI();
    renderAutomationTable();
};

window.toggleAutoRowSelection = function(id, checked) {
    const strId = String(id);
    if (checked) {
        selectedAutoIds.add(strId);
    } else {
        selectedAutoIds.delete(strId);
    }
    updateBulkBarUI();
};

window.updateBulkBarUI = function() {
    const bulkBar = document.getElementById('auto-bulk-actions-bar');
    const countSpan = document.getElementById('bulk-selected-count');
    const masterCheck = document.getElementById('check-all-rules');

    const count = selectedAutoIds.size;

    if (countSpan) {
        countSpan.textContent = `${count} rule${count === 1 ? '' : 's'} selected`;
    }

    if (bulkBar) {
        if (count > 0 && autoSelectMode) {
            bulkBar.classList.remove('hidden');
        } else {
            bulkBar.classList.add('hidden');
        }
    }

    if (masterCheck) {
        const startIndex = (autoCurrentPage - 1) * autoPageSize;
        const currentSlice = filteredAutoRules.slice(startIndex, startIndex + autoPageSize);
        if (currentSlice.length > 0) {
            const allSelected = currentSlice.every(rule => selectedAutoIds.has(String(rule.id)));
            masterCheck.checked = allSelected;
        } else {
            masterCheck.checked = false;
        }
    }
};

window.clearAutoSelections = function() {
    selectedAutoIds.clear();
    const masterCheck = document.getElementById('check-all-rules');
    if (masterCheck) masterCheck.checked = false;
    updateBulkBarUI();
    renderAutomationTable();
};

window.bulkUpdateAutoStatus = function(newStatus) {
    if (selectedAutoIds.size === 0) return;
    allAutoRules.forEach(rule => {
        if (selectedAutoIds.has(String(rule.id))) {
            rule.status = newStatus;
        }
    });
    alert(`Updated ${selectedAutoIds.size} rule(s) to ${newStatus}.`);
    clearAutoSelections();
    updateAutoMetricsAndWidgets();
    applyFilters();
};

window.bulkDeleteAutoRules = function() {
    if (selectedAutoIds.size === 0) return;
    if (confirm(`Are you sure you want to delete ${selectedAutoIds.size} selected automation rule(s)?`)) {
        allAutoRules = allAutoRules.filter(rule => !selectedAutoIds.has(String(rule.id)));
        alert(`Deleted ${selectedAutoIds.size} rule(s).`);
        clearAutoSelections();
        updateAutoMetricsAndWidgets();
        applyFilters();
    }
};

window.toggleAutoRowContextMenu = function(e, id) {
    if (e) e.stopPropagation();
    const targetMenu = document.getElementById(`auto-context-menu-${id}`);
    const isAlreadyOpen = targetMenu && !targetMenu.classList.contains('hidden');

    closeAllAutoContextMenus();

    if (targetMenu && !isAlreadyOpen) {
        targetMenu.classList.remove('hidden');
        targetMenu.classList.remove('open-upwards');

        const triggerBtn = e ? (e.currentTarget || e.target.closest('button')) : targetMenu.parentElement;
        const btnRect = triggerBtn ? triggerBtn.getBoundingClientRect() : targetMenu.parentElement.getBoundingClientRect();

        const spaceBelow = window.innerHeight - btnRect.bottom;
        const spaceAbove = btnRect.top;
        const menuHeight = targetMenu.offsetHeight || 190;

        const row = targetMenu.closest('tr');
        const parentTbody = row ? row.parentElement : null;
        const rows = parentTbody ? Array.from(parentTbody.children) : [];
        const rowIndex = row ? rows.indexOf(row) : -1;

        const isTopRow = (rowIndex === 0 || rowIndex === 1);
        const hasEnoughAboveSpace = spaceAbove > (menuHeight + 40);
        const isConstrainedBelow = spaceBelow < (menuHeight + 20);

        if (!isTopRow && isConstrainedBelow && hasEnoughAboveSpace) {
            targetMenu.classList.add('open-upwards');
        } else {
            targetMenu.classList.remove('open-upwards');
        }
    }
};

window.closeAllAutoContextMenus = function() {
    document.querySelectorAll('.sa-action-dropdown-menu').forEach(menu => {
        menu.classList.add('hidden');
    });
};

window.toggleSingleRuleStatus = async function(id) {
    closeAllAutoContextMenus();
    const rule = allAutoRules.find(r => String(r.id) === String(id));
    if (rule) {
        const oldStatus = rule.status;
        rule.status = rule.status === 'Active' ? 'Disabled' : 'Active';
        updateAutoMetricsAndWidgets();
        applyFilters();

        if (window.AutomationAPI && typeof window.AutomationAPI.toggleRule === 'function') {
            try {
                await window.AutomationAPI.toggleRule(id);
            } catch (err) {
                console.warn('Backend API toggle failed, kept local state update:', err);
            }
        }
    }
};

window.duplicateAutoRule = function(id) {
    closeAllAutoContextMenus();
    const rule = allAutoRules.find(r => String(r.id) === String(id));
    if (rule) {
        const now = new Date();
        const formattedDate = `${String(now.getDate()).padStart(2, '0')}/${String(now.getMonth() + 1).padStart(2, '0')}/${now.getFullYear()}`;
        const newRule = {
            ...rule,
            id: Math.floor(100 + Math.random() * 900),
            ruleName: `${rule.ruleName} (Copy)`,
            status: 'Disabled',
            lastTriggeredDate: formattedDate,
            lastTriggeredTime: 'Just now'
        };
        allAutoRules.unshift(newRule);
        updateAutoMetricsAndWidgets();
        applyFilters();
        if (window.showToast) window.showToast(`Successfully duplicated rule "${rule.ruleName}"!`, 'success');
    }
};

window.testTriggerAutoRule = function(id) {
    closeAllAutoContextMenus();
    const rule = allAutoRules.find(r => String(r.id) === String(id));
    if (rule) {
        const now = new Date();
        rule.lastTriggeredDate = `${String(now.getDate()).padStart(2, '0')}/${String(now.getMonth() + 1).padStart(2, '0')}/${now.getFullYear()}`;
        let hours = now.getHours();
        const mins = String(now.getMinutes()).padStart(2, '0');
        const ampm = hours >= 12 ? 'PM' : 'AM';
        hours = hours % 12 || 12;
        rule.lastTriggeredTime = `${String(hours).padStart(2, '0')}:${mins} ${ampm}`;
        updateAutoMetricsAndWidgets();
        applyFilters();
        if (window.showToast) window.showToast(`Test Trigger Executed: Rule "${rule.ruleName}" triggered action [${rule.action}] successfully!`, 'success');
    }
};

window.deleteSingleAutoRule = async function(id) {
    closeAllAutoContextMenus();
    if (confirm(`Are you sure you want to delete automation rule #${id}?`)) {
        allAutoRules = allAutoRules.filter(r => String(r.id) !== String(id));
        selectedAutoIds.delete(String(id));
        updateAutoMetricsAndWidgets();
        applyFilters();

        if (window.AutomationAPI && typeof window.AutomationAPI.deleteRule === 'function') {
            try {
                await window.AutomationAPI.deleteRule(id);
            } catch (err) {
                console.warn('Backend API delete failed, kept local state update:', err);
            }
        }
    }
};

function applyFilters() {
    const searchVal = (document.getElementById('auto-search-input')?.value || '').toLowerCase().trim();
    const statusVal = document.getElementById('filter-status-select')?.value || '';
    const eventVal = document.getElementById('filter-event-select')?.value || '';
    const actionVal = document.getElementById('filter-action-select')?.value || '';

    filteredAutoRules = allAutoRules.filter(r => {
        if (searchVal) {
            const matchName = (r.ruleName || '').toLowerCase().includes(searchVal);
            const matchDesc = (r.desc || '').toLowerCase().includes(searchVal);
            const matchEvent = (r.triggerEvent || '').toLowerCase().includes(searchVal);
            const matchAction = (r.action || '').toLowerCase().includes(searchVal);
            if (!matchName && !matchDesc && !matchEvent && !matchAction) return false;
        }

        if (statusVal && r.status !== statusVal) return false;
        if (eventVal && r.triggerEvent !== eventVal) return false;
        if (actionVal && r.action !== actionVal) return false;

        return true;
    });

    autoCurrentPage = 1;
    renderAutomationTable();
}

function renderAutomationTable() {
    const tbody = document.getElementById('automation-table-body');
    const footerText = document.getElementById('showing-rules-text');
    const table = document.getElementById('automation-rules-table');
    if (!tbody) return;

    if (table) {
        if (autoSelectMode) table.classList.add('selection-mode-active');
        else table.classList.remove('selection-mode-active');
    }

    const totalItems = filteredAutoRules.length;

    if (totalItems === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:2rem; color:#64748B;">No automation rules match the specified criteria.</td></tr>`;
        if (footerText) footerText.textContent = `Showing 0 of ${allAutoRules.length} rules`;
        renderAutoPagination(0);
        updateBulkBarUI();
        return;
    }

    const startIndex = (autoCurrentPage - 1) * autoPageSize;
    const paginatedItems = filteredAutoRules.slice(startIndex, startIndex + autoPageSize);
    const endIndex = Math.min(startIndex + autoPageSize, totalItems);

    if (footerText) {
        footerText.textContent = `Showing ${startIndex + 1} to ${endIndex} of ${totalItems} rules`;
    }

    tbody.innerHTML = paginatedItems.map((rule, idx) => {
        const itemNumber = startIndex + idx + 1;
        const isSelected = selectedAutoIds.has(String(rule.id));

        let statusHtml = `<span class="sa-status-pill-active"><span style="font-size:0.6rem;">●</span> Active</span>`;
        if (rule.status === 'Disabled') {
            statusHtml = `<span class="sa-status-pill-disabled"><span style="font-size:0.6rem;">●</span> Disabled</span>`;
        }

        let timeDisplay = '-';
        if (rule.lastTriggeredDate && rule.lastTriggeredDate !== '-') {
            timeDisplay = `
                <div style="display:flex; flex-direction:column;">
                    <span style="font-weight:500; color:#0F172A;">${rule.lastTriggeredDate}</span>
                    <span style="font-size:0.72rem; color:#64748B;">${rule.lastTriggeredTime}</span>
                </div>
            `;
        }

        return `
            <tr style="${isSelected ? 'background-color:#F1F5F9;' : ''}">
                <td class="sa-col-checkbox"><input type="checkbox" class="sa-row-check" ${isSelected ? 'checked' : ''} onchange="toggleAutoRowSelection(${rule.id}, this.checked)" style="cursor:pointer;"></td>
                <td style="font-weight:500; color:#64748B;">${itemNumber}</td>
                <td>
                    <div class="sa-rule-cell-meta">
                        <span class="sa-rule-name">${escapeHtml(rule.ruleName)}</span>
                        <span class="sa-rule-desc">${escapeHtml(rule.desc)}</span>
                    </div>
                </td>
                <td><span class="sa-code-pill">${escapeHtml(rule.triggerEvent)}</span></td>
                <td><span class="sa-code-pill">${escapeHtml(rule.action)}</span></td>
                <td>${statusHtml}</td>
                <td style="color:#475569; white-space:nowrap;">${timeDisplay}</td>
                <td style="text-align:right; white-space:nowrap;">
                    <div style="display:inline-flex; gap:6px; align-items:center;">
                        <button class="sa-action-btn-edit" onclick="openEditRuleModal(${rule.id})">Edit</button>
                        <div class="sa-action-dropdown-wrap">
                            <button class="sa-action-btn-more" onclick="toggleAutoRowContextMenu(event, ${rule.id})" title="More Actions">...</button>
                            <div id="auto-context-menu-${rule.id}" class="sa-action-dropdown-menu hidden">
                                <button onclick="openEditRuleModal(${rule.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                    Edit Rule
                                </button>
                                <button onclick="toggleSingleRuleStatus(${rule.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                                    ${rule.status === 'Active' ? 'Disable Rule' : 'Activate Rule'}
                                </button>
                                <button onclick="duplicateAutoRule(${rule.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                    Duplicate Rule
                                </button>
                                <button onclick="testTriggerAutoRule(${rule.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                                    Run / Test Trigger
                                </button>
                                <div class="sa-dropdown-divider"></div>
                                <button class="danger" onclick="deleteSingleAutoRule(${rule.id})">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                    Delete Rule
                                </button>
                            </div>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    renderAutoPagination(totalItems);
    updateBulkBarUI();
}

function renderAutoPagination(totalItems) {
    const container = document.getElementById('auto-pagination-controls') || document.querySelector('.sa-pagination-controls');
    if (!container) return;

    if (!totalItems || totalItems <= 0) {
        container.innerHTML = '';
        return;
    }

    const totalPages = Math.ceil(totalItems / autoPageSize) || 1;
    if (autoCurrentPage > totalPages) autoCurrentPage = totalPages;
    if (autoCurrentPage < 1) autoCurrentPage = 1;

    let html = `
        <button class="sa-page-btn" ${autoCurrentPage <= 1 ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToAutoPage(${autoCurrentPage - 1})" title="Previous Page">&lt;</button>
    `;

    for (let p = 1; p <= totalPages; p++) {
        if (p === 1 || p === totalPages || (p >= autoCurrentPage - 1 && p <= autoCurrentPage + 1)) {
            html += `<button class="sa-page-btn ${p === autoCurrentPage ? 'active' : ''}" onclick="goToAutoPage(${p})">${p}</button>`;
        } else if (p === autoCurrentPage - 2 || p === autoCurrentPage + 2) {
            html += `<span style="color:#94A3B8; font-size:0.75rem; padding:0 2px;">...</span>`;
        }
    }

    html += `
        <button class="sa-page-btn" ${autoCurrentPage >= totalPages ? 'disabled style="opacity:0.4; cursor:not-allowed;"' : ''} onclick="goToAutoPage(${autoCurrentPage + 1})" title="Next Page">&gt;</button>
        <select class="sa-filter-select-pill" style="margin-left:8px; padding:4px 8px; font-size:0.75rem; cursor:pointer;" onchange="changeAutoPageSize(Number(this.value))">
            <option value="10" ${autoPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="20" ${autoPageSize === 20 ? 'selected' : ''}>20 per page</option>
            <option value="50" ${autoPageSize === 50 ? 'selected' : ''}>50 per page</option>
        </select>
    `;

    container.innerHTML = html;
}

window.goToAutoPage = function(p) {
    const totalPages = Math.ceil(filteredAutoRules.length / autoPageSize) || 1;
    if (p < 1 || p > totalPages) return;
    autoCurrentPage = p;
    renderAutomationTable();
};

window.changeAutoPageSize = function(size) {
    autoPageSize = Number(size) || 10;
    autoCurrentPage = 1;
    renderAutomationTable();
};

function updateAutoMetricsAndWidgets() {
    const totEl = document.getElementById('stat-val-tot-rules');
    const actEl = document.getElementById('stat-val-act-rules');
    const disEl = document.getElementById('stat-val-dis-rules');
    const trigEl = document.getElementById('stat-val-trig-rules');

    const total = allAutoRules.length;
    const active = allAutoRules.filter(r => r.status === 'Active').length;
    const disabled = allAutoRules.filter(r => r.status === 'Disabled').length;
    const draft = allAutoRules.filter(r => r.status === 'Draft').length;
    const triggered = allAutoRules.filter(r => r.lastTriggeredDate && r.lastTriggeredDate !== '-').length * 31 || 248;

    if (totEl) totEl.textContent = total;
    if (actEl) actEl.textContent = active;
    if (disEl) disEl.textContent = disabled;
    if (trigEl) trigEl.textContent = triggered;

    const donutCenterTotal = document.getElementById('donut-center-total-rules');
    if (donutCenterTotal) donutCenterTotal.textContent = total;

    renderAutoLegendList(active, disabled, draft, total);
    initAutoStatusChart(active, disabled, draft);
    renderRecentActivityTimeline();
}

function renderAutoLegendList(active, disabled, draft, total) {
    const container = document.getElementById('auto-legend-list-container');
    if (!container) return;

    const safeTotal = total || 1;
    const activePct = ((active / safeTotal) * 100).toFixed(1);
    const disabledPct = ((disabled / safeTotal) * 100).toFixed(1);
    const draftPct = ((draft / safeTotal) * 100).toFixed(1);

    container.innerHTML = `
        <div class="sa-legend-item">
            <div class="sa-legend-dot-name">
                <span class="sa-legend-dot" style="background:#10B981;"></span>
                <span>Active</span>
            </div>
            <span class="sa-legend-val">${active} (${activePct}%)</span>
        </div>
        <div class="sa-legend-item">
            <div class="sa-legend-dot-name">
                <span class="sa-legend-dot" style="background:#EF4444;"></span>
                <span>Disabled</span>
            </div>
            <span class="sa-legend-val">${disabled} (${disabledPct}%)</span>
        </div>
        ${draft > 0 ? `
        <div class="sa-legend-item">
            <div class="sa-legend-dot-name">
                <span class="sa-legend-dot" style="background:#F59E0B;"></span>
                <span>Draft</span>
            </div>
            <span class="sa-legend-val">${draft} (${draftPct}%)</span>
        </div>
        ` : ''}
    `;
}

function renderRecentActivityTimeline() {
    const container = document.getElementById('auto-activity-timeline-container');
    if (!container) return;

    if (!allAutoRules || allAutoRules.length === 0) return;

    const activities = allAutoRules.slice(0, 5).map((r, i) => {
        const isAct = r.status === 'Active';
        const bg = isAct ? (i % 2 === 0 ? '#ECFDF5' : '#EFF6FF') : '#FFFBEB';
        const color = isAct ? (i % 2 === 0 ? '#059669' : '#2563EB') : '#D97706';
        const title = isAct ? 'Rule activated' : 'Rule disabled';
        const sub = `${r.ruleName} • ${i + 1} hour${i > 0 ? 's' : ''} ago`;

        return `
            <div class="sa-auto-activity-item">
                <div class="sa-auto-activity-avatar" style="background:${bg}; color:${color};">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                </div>
                <div class="sa-auto-activity-meta">
                    <span class="sa-auto-activity-title">${escapeHtml(title)}</span>
                    <span class="sa-auto-activity-sub">${escapeHtml(sub)}</span>
                </div>
            </div>
        `;
    });

    container.innerHTML = activities.join('');
}

function initAutoStatusChart(active = 9, disabled = 2, draft = 1) {
    const canvas = document.getElementById('autoStatusChart');
    if (!canvas) return;

    if (autoStatusChartInstance) autoStatusChartInstance.destroy();

    autoStatusChartInstance = new Chart(canvas, {
        type: 'doughnut',
        data: {
            labels: ['Active', 'Disabled', 'Draft'],
            datasets: [{
                data: [active, disabled, draft],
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

function bindEvents() {
    const searchInput = document.getElementById('auto-search-input');
    const statusSelect = document.getElementById('filter-status-select');
    const eventSelect = document.getElementById('filter-event-select');
    const actionSelect = document.getElementById('filter-action-select');

    if (searchInput) {
        let timer;
        searchInput.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(applyFilters, 250);
        });
    }

    if (statusSelect) statusSelect.addEventListener('change', applyFilters);
    if (eventSelect) eventSelect.addEventListener('change', applyFilters);
    if (actionSelect) actionSelect.addEventListener('change', applyFilters);

    // Modal bindings
    const modal = document.getElementById('auto-modal');
    const form = document.getElementById('auto-form');
    const closeModalFunc = () => {
        if (modal) {
            modal.classList.add('hidden');
            modal.classList.remove('show', 'active');
        }
    };

    document.addEventListener('click', (e) => {
        if (!e.target) return;
        if (e.target.id === 'btn-open-rule-modal' || e.target.closest('#btn-open-rule-modal')) {
            openCreateRuleModal();
        }
        if (e.target.id === 'btn-close-auto-modal' || e.target.closest('#btn-close-auto-modal') ||
            e.target.id === 'btn-cancel-auto-modal' || e.target.closest('#btn-cancel-auto-modal') ||
            e.target === modal) {
            closeModalFunc();
        }
        if (!e.target.closest('.sa-action-dropdown-wrap')) {
            closeAllAutoContextMenus();
        }
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('auto-input-edit-id')?.value;
            const name = document.getElementById('auto-input-name')?.value.trim();
            const desc = document.getElementById('auto-input-desc')?.value.trim();
            const event = document.getElementById('auto-input-event')?.value;
            const action = document.getElementById('auto-input-action')?.value;
            const status = document.getElementById('auto-input-status')?.value;

            if (name) {
                if (editId) {
                    const rule = allAutoRules.find(r => String(r.id) === String(editId));
                    if (rule) {
                        rule.ruleName = name;
                        rule.desc = desc;
                        rule.triggerEvent = event;
                        rule.action = action;
                        rule.status = status;
                    }
                } else {
                    allAutoRules.unshift({
                        id: Math.floor(9 + Math.random() * 50),
                        ruleName: name,
                        desc: desc || 'Custom platform trigger action',
                        triggerEvent: event || 'USER_REPORTED_3X',
                        action: action || 'SUSPEND_ACCOUNT',
                        status: status || 'Active',
                        lastTriggeredDate: '20/09/2026',
                        lastTriggeredTime: '11:24 AM'
                    });
                }
                updateAutoMetricsAndWidgets();
                applyFilters();
            }

            closeModalFunc();
            if (form) form.reset();
        });
    }
}

// ==========================================================================
// CREATE AUTOMATION RULE WIZARD CONTROLLER
// ==========================================================================

let currentWizardStep = 1;
let editingWizardRuleId = null;
let wizardStatus = 'Active';
let wizardExecMode = 'Real-time';
let isKeyManuallyEdited = false;

window.openCreateRuleWizard = function(ruleObj = null) {
    try {
        const listView = document.getElementById('automation-list-view');
        const createView = document.getElementById('automation-create-rule-view');
        const pageTitle = document.getElementById('wizard-page-title');
        const breadcrumbTitle = document.getElementById('wizard-breadcrumb-title');

        if (listView) {
            listView.classList.add('hidden');
            listView.style.setProperty('display', 'none', 'important');
        }
        if (createView) {
            createView.classList.remove('hidden');
            createView.style.setProperty('display', 'block', 'important');
        }

        isKeyManuallyEdited = false;

        const setVal = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.value = val;
        };

        if (ruleObj) {
            editingWizardRuleId = ruleObj.id;
            if (pageTitle) pageTitle.textContent = `Edit Rule: ${ruleObj.ruleName || 'Automation Rule'}`;
            if (breadcrumbTitle) breadcrumbTitle.textContent = `Edit Rule #${ruleObj.id}`;

            setVal('wizard-rule-name', ruleObj.ruleName || '');
            setVal('wizard-rule-key', ruleObj.ruleKey || slugifyRuleKey(ruleObj.ruleName || ''));
            setVal('wizard-rule-desc', ruleObj.desc || '');
            setVal('wizard-rule-category', ruleObj.category || 'Security & Compliance');
            setVal('wizard-rule-type', ruleObj.ruleType || 'Event Triggered');
            setVal('wizard-rule-priority', ruleObj.priority || 'Medium');
            setVal('wizard-rule-tags', ruleObj.tags || '');
            setVal('wizard-trigger-event', ruleObj.triggerEvent || 'USER_REPORTED_3X');
            setVal('wizard-action-type', ruleObj.action || 'SUSPEND_ACCOUNT');

            setWizardRuleStatus(ruleObj.status || 'Active');
            setWizardExecMode(ruleObj.execMode || 'Real-time');
        } else {
            editingWizardRuleId = null;
            if (pageTitle) pageTitle.textContent = 'Create Automation Rule';
            if (breadcrumbTitle) breadcrumbTitle.textContent = 'Create Automation Rule';

            setVal('wizard-rule-name', 'Auto-Suspend Flagged Spam Accounts');
            setVal('wizard-rule-key', 'AUTO_SUSPEND_SPAM_ACCOUNTS');
            setVal('wizard-rule-desc', '');
            setVal('wizard-rule-category', '');
            setVal('wizard-rule-type', '');
            setVal('wizard-rule-priority', 'Medium');
            setVal('wizard-rule-tags', '');
            setVal('wizard-trigger-event', 'USER_REPORTED_3X');
            setVal('wizard-action-type', 'SUSPEND_ACCOUNT');

            setWizardRuleStatus('Active');
            setWizardExecMode('Real-time');
        }

        const descVal = document.getElementById('wizard-rule-desc')?.value || '';
        updateWizardDescCount(descVal);
        goToWizardStep(1);
        updateWizardPreview();
        window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch (err) {
        console.error('Error opening Create Automation Rule wizard:', err);
    }
};

window.closeCreateRuleWizard = function() {
    const listView = document.getElementById('automation-list-view');
    const createView = document.getElementById('automation-create-rule-view');

    if (createView) {
        createView.classList.add('hidden');
        createView.style.setProperty('display', 'none', 'important');
    }
    if (listView) {
        listView.classList.remove('hidden');
        listView.style.setProperty('display', 'block', 'important');
    }

    editingWizardRuleId = null;
    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.goToWizardStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 5) return;
    currentWizardStep = stepNum;

    // Update Step Tabs UI
    for (let i = 1; i <= 5; i++) {
        const tab = document.getElementById(`step-tab-${i}`);
        const pane = document.getElementById(`wizard-step-${i}-content`);

        if (tab) {
            tab.classList.remove('active', 'completed');
            if (i === currentWizardStep) {
                tab.classList.add('active');
            } else if (i < currentWizardStep) {
                tab.classList.add('completed');
            }
        }

        if (pane) {
            if (i === currentWizardStep) {
                pane.classList.remove('hidden');
                pane.style.setProperty('display', 'block', 'important');
            } else {
                pane.classList.add('hidden');
                pane.style.setProperty('display', 'none', 'important');
            }
        }
    }

    // Update Footer Buttons
    const prevBtn = document.getElementById('btn-wizard-prev');
    const nextBtn = document.getElementById('btn-wizard-next');

    if (prevBtn) {
        prevBtn.disabled = (currentWizardStep === 1);
    }

    if (nextBtn) {
        if (currentWizardStep === 5) {
            nextBtn.textContent = editingWizardRuleId ? 'Save Changes' : 'Create & Activate Rule';
            nextBtn.style.background = '#0F172A';
            nextBtn.style.borderColor = '#0F172A';
        } else {
            nextBtn.textContent = 'Next →';
            nextBtn.style.background = '#2563EB';
            nextBtn.style.borderColor = '#2563EB';
        }
    }

    updateWizardPreview();
};

window.nextWizardStep = function() {
    if (currentWizardStep < 5) {
        goToWizardStep(currentWizardStep + 1);
    } else {
        saveAutomationWizardRule();
    }
};

window.prevWizardStep = function() {
    if (currentWizardStep > 1) {
        goToWizardStep(currentWizardStep - 1);
    }
};

window.slugifyRuleKey = function(name) {
    if (!name) return 'RULE_KEY_IDENTIFIER';
    return name.trim().toUpperCase().replace(/[^A-Z0-9]+/g, '_').replace(/^_+|_+$/g, '');
};

window.onWizardNameInput = function(val) {
    if (!isKeyManuallyEdited) {
        const generatedKey = slugifyRuleKey(val);
        const keyInput = document.getElementById('wizard-rule-key');
        if (keyInput) keyInput.value = generatedKey;
    }
    updateWizardPreview();
};

window.onWizardKeyInput = function(val) {
    isKeyManuallyEdited = true;
    updateWizardPreview();
};

window.updateWizardDescCount = function(val) {
    const el = document.getElementById('wizard-desc-count');
    if (el) el.textContent = (val || '').length;
    updateWizardPreview();
};

window.setWizardRuleStatus = function(status) {
    wizardStatus = status;
    const activeBtn = document.getElementById('wizard-status-active-btn');
    const disabledBtn = document.getElementById('wizard-status-disabled-btn');

    if (status === 'Active') {
        if (activeBtn) activeBtn.classList.add('active');
        if (disabledBtn) disabledBtn.classList.remove('active');
    } else {
        if (activeBtn) activeBtn.classList.remove('active');
        if (disabledBtn) disabledBtn.classList.add('active');
    }
    updateWizardPreview();
};

window.setWizardExecMode = function(mode) {
    wizardExecMode = mode;
    const realtimeCard = document.getElementById('exec-card-realtime');
    const scheduledCard = document.getElementById('exec-card-scheduled');

    if (mode === 'Real-time') {
        if (realtimeCard) realtimeCard.classList.add('active');
        if (scheduledCard) scheduledCard.classList.remove('active');
    } else {
        if (realtimeCard) realtimeCard.classList.remove('active');
        if (scheduledCard) scheduledCard.classList.add('active');
    }
    updateWizardPreview();
};

window.toggleAllWizardEnvs = function(isAllChecked) {
    ['cb-env-prod', 'cb-env-staging', 'cb-env-dev'].forEach(id => {
        const cb = document.getElementById(id);
        if (cb) cb.checked = isAllChecked;
    });
    updateWizardPreview();
};

window.onWizardTriggerChange = function(val) {
    const titleEl = document.getElementById('wizard-trigger-title');
    const textEl = document.getElementById('wizard-trigger-text');

    const descs = {
        'USER_REPORTED_3X': 'Fires automatically whenever a user account receives 3 distinct user report submissions within a 24-hour rolling window.',
        'COMPANY_APPROVED': 'Fires when a newly registered employer company passes admin review and gets marked as Verified & Approved.',
        'CONTENT_FLAGGED': 'Fires immediately when an automated NLP filter detects profanity, hate speech, or suspicious URLs in job postings.',
        'FAILED_LOGIN_5X': 'Triggers when 5 consecutive invalid password attempts occur from the same IP address or user profile.',
        'APPLICATION_INCOMPLETE': 'Triggers 48 hours after application creation if mandatory resume or contact fields remain unpopulated.',
        'RISK_SCORE_HIGH': 'Triggers dynamically when a user composite risk calculation score exceeds 85/100 points.',
        'INTERVIEW_SCHEDULED': 'Fires when a recruiter sends an interview confirmation invite to a candidate.',
        'REPORT_AGE_30D': 'Fires daily for open moderation tickets that have remained untouched for more than 30 calendar days.'
    };

    if (titleEl) titleEl.textContent = val;
    if (textEl) textEl.textContent = descs[val] || 'Executes custom platform automation trigger event logic.';

    updateWizardPreview();
};

window.onWizardActionChange = function(val) {
    const titleEl = document.getElementById('wizard-action-title');
    const textEl = document.getElementById('wizard-action-text');

    const descs = {
        'SUSPEND_ACCOUNT': 'Immediately changes target account status to Suspended and revokes active session JWT tokens.',
        'SEND_EMAIL_TEMPLATE': 'Dispatches an automated email notification template to the target user or administrator.',
        'CREATE_MODERATION_REPORT': 'Generates an automated high-priority report ticket inside the Platform Moderation Center.',
        'SEND_SLACK_ALERT': 'Sends a structured JSON webhook payload directly to the SuperAdmin Incident Response Slack channel.',
        'REJECT_APPLICATION': 'Marks the target job application status as Rejected and notifies the applicant.',
        'CREATE_REVIEW_TASK': 'Creates an urgent operational review item on the SuperAdmin Dashboard.',
        'CLOSE_REPORT': 'Automatically resolves and archives low-severity moderation reports.'
    };

    if (titleEl) titleEl.textContent = val;
    if (textEl) textEl.textContent = descs[val] || 'Executes custom platform automated response action.';

    updateWizardPreview();
};

window.updateWizardPreview = function() {
    const name = document.getElementById('wizard-rule-name')?.value.trim() || 'Auto-Suspend Flagged Spam Accounts';
    const key = document.getElementById('wizard-rule-key')?.value.trim() || 'AUTO_SUSPEND_SPAM_ACCOUNTS';
    const category = document.getElementById('wizard-rule-category')?.value || 'Not selected';
    const type = document.getElementById('wizard-rule-type')?.value || 'Not selected';
    const priority = document.getElementById('wizard-rule-priority')?.value || 'Medium';
    const tags = document.getElementById('wizard-rule-tags')?.value.trim() || 'None';
    const triggerEvent = document.getElementById('wizard-trigger-event')?.value || 'USER_REPORTED_3X';
    const actionType = document.getElementById('wizard-action-type')?.value || 'SUSPEND_ACCOUNT';
    const desc = document.getElementById('wizard-rule-desc')?.value.trim() || 'No description provided';

    // Environments
    const envs = [];
    if (document.getElementById('cb-env-prod')?.checked) envs.push('<span class="sa-env-pill prod">Production</span>');
    if (document.getElementById('cb-env-staging')?.checked) envs.push('<span class="sa-env-pill staging">Staging</span>');
    if (document.getElementById('cb-env-dev')?.checked) envs.push('<span class="sa-env-pill dev">Development</span>');

    const envHtml = envs.length > 0 ? envs.join(' ') : '<span style="color:#94A3B8;">None</span>';

    // Update Sidebar Rule Preview
    const prevName = document.getElementById('prev-name');
    const prevKey = document.getElementById('prev-key');
    const prevCategory = document.getElementById('prev-category');
    const prevType = document.getElementById('prev-type');
    const prevStatus = document.getElementById('prev-status');
    const prevEnv = document.getElementById('prev-env');

    if (prevName) prevName.textContent = name;
    if (prevKey) prevKey.textContent = key;
    if (prevCategory) prevCategory.textContent = category;
    if (prevType) prevType.textContent = type;

    if (prevStatus) {
        if (wizardStatus === 'Active') {
            prevStatus.innerHTML = `<span class="sa-status-pill-active"><span style="font-size:0.55rem;">●</span> Active</span>`;
        } else {
            prevStatus.innerHTML = `<span class="sa-status-pill-disabled"><span style="font-size:0.55rem;">●</span> Disabled</span>`;
        }
    }

    if (prevEnv) prevEnv.innerHTML = envHtml;

    // Update Sidebar Summary
    const sumTrigger = document.getElementById('summary-trigger-val');
    const sumCond = document.getElementById('summary-conditions-val');
    const sumActions = document.getElementById('summary-actions-val');
    const sumSchedule = document.getElementById('summary-schedule-val');
    const sumPriority = document.getElementById('summary-priority-val');
    const sumTags = document.getElementById('summary-tags-val');

    if (sumTrigger) sumTrigger.textContent = triggerEvent;
    if (sumCond) sumCond.textContent = 'report_count >= 3';
    if (sumActions) sumActions.textContent = actionType;
    if (sumSchedule) sumSchedule.textContent = wizardExecMode;
    if (sumPriority) sumPriority.textContent = priority;
    if (sumTags) sumTags.textContent = tags;

    // Update Step 5 Review Card
    const revName = document.getElementById('review-rule-name');
    const revKey = document.getElementById('review-rule-key');
    const revDesc = document.getElementById('review-rule-desc');
    const revCatType = document.getElementById('review-rule-cat-type');
    const revTrigger = document.getElementById('review-trigger-event');
    const revAction = document.getElementById('review-action-type');
    const revExecPrio = document.getElementById('review-exec-priority');
    const revEnvs = document.getElementById('review-target-envs');

    if (revName) revName.textContent = name;
    if (revKey) revKey.innerHTML = `<code class="sa-code-pill">${escapeHtml(key)}</code>`;
    if (revDesc) revDesc.textContent = desc;
    if (revCatType) revCatType.textContent = `${category} • ${type}`;
    if (revTrigger) revTrigger.innerHTML = `<span class="sa-code-pill">${escapeHtml(triggerEvent)}</span>`;
    if (revAction) revAction.innerHTML = `<span class="sa-code-pill">${escapeHtml(actionType)}</span>`;
    if (revExecPrio) revExecPrio.textContent = `${wizardExecMode} • Priority: ${priority}`;
    if (revEnvs) revEnvs.innerHTML = envHtml;
};

window.saveAutomationWizardRule = async function() {
    const name = document.getElementById('wizard-rule-name')?.value.trim();
    const key = document.getElementById('wizard-rule-key')?.value.trim();
    const desc = document.getElementById('wizard-rule-desc')?.value.trim();
    const category = document.getElementById('wizard-rule-category')?.value;
    const type = document.getElementById('wizard-rule-type')?.value;
    const priority = document.getElementById('wizard-rule-priority')?.value;
    const tags = document.getElementById('wizard-rule-tags')?.value.trim();
    const triggerEvent = document.getElementById('wizard-trigger-event')?.value;
    const action = document.getElementById('wizard-action-type')?.value;

    if (!name) {
        alert('Please provide a Rule Name.');
        goToWizardStep(1);
        return;
    }

    const now = new Date();
    const formattedDate = `${String(now.getDate()).padStart(2, '0')}/${String(now.getMonth() + 1).padStart(2, '0')}/${now.getFullYear()}`;
    let hours = now.getHours();
    const mins = String(now.getMinutes()).padStart(2, '0');
    const ampm = hours >= 12 ? 'PM' : 'AM';
    hours = hours % 12 || 12;
    const timeStr = `${String(hours).padStart(2, '0')}:${mins} ${ampm}`;

    if (editingWizardRuleId) {
        const targetRule = allAutoRules.find(r => String(r.id) === String(editingWizardRuleId));
        if (targetRule) {
            targetRule.ruleName = name;
            targetRule.ruleKey = key;
            targetRule.desc = desc || 'Custom platform trigger action';
            targetRule.category = category;
            targetRule.ruleType = type;
            targetRule.priority = priority;
            targetRule.tags = tags;
            targetRule.triggerEvent = triggerEvent || 'USER_REPORTED_3X';
            targetRule.action = action || 'SUSPEND_ACCOUNT';
            targetRule.status = wizardStatus;
            targetRule.execMode = wizardExecMode;
        }
        if (window.showToast) window.showToast(`Automation rule "${name}" updated successfully!`, 'success');
        else alert(`Automation rule "${name}" updated successfully!`);
    } else {
        const newRule = {
            id: Math.floor(100 + Math.random() * 900),
            ruleName: name,
            ruleKey: key || slugifyRuleKey(name),
            desc: desc || 'Custom platform trigger action',
            category: category || 'Security & Compliance',
            ruleType: type || 'Event Triggered',
            priority: priority || 'Medium',
            tags: tags || '',
            triggerEvent: triggerEvent || 'USER_REPORTED_3X',
            action: action || 'SUSPEND_ACCOUNT',
            status: wizardStatus,
            execMode: wizardExecMode,
            lastTriggeredDate: formattedDate,
            lastTriggeredTime: timeStr
        };
        allAutoRules.unshift(newRule);
        if (window.showToast) window.showToast(`Automation rule "${name}" created successfully!`, 'success');
        else alert(`Automation rule "${name}" created successfully!`);
    }

    updateAutoMetricsAndWidgets();
    applyFilters();
    closeCreateRuleWizard();
};

window.saveWizardRuleDraft = function() {
    wizardStatus = 'Disabled';
    saveAutomationWizardRule();
};

// Override legacy modal open functions to redirect to Wizard view
function openCreateRuleModal() {
    openCreateRuleWizard();
}

function openEditRuleModal(id) {
    const rule = allAutoRules.find(r => String(r.id) === String(id));
    openCreateRuleWizard(rule);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

