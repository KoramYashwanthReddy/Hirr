/**
 * HirrApp Candidate Application Planner Controller
 * Module 51 — Candidate Application Priority, Follow-Up & Deadline Planner
 */

import { plannerApi } from './planner.api.js';

class CandidatePlannerController {
    constructor() {
        this.currentTab = 'all';
        this.selectedCategory = '';
        this.selectedPriority = '';
        this.currentPage = 0;
        this.pageSize = 20;

        this.dashboardData = null;
        this.applications = [];
        this.interviews = [];
        this.entitlements = null;

        this.init();
    }

    async init() {
        this.bindEvents();
        await this.loadInitialData();
        this.handleUrlParams();
    }

    handleUrlParams() {
        const params = new URLSearchParams(window.location.search);
        const appId = params.get('applicationId');
        const interviewId = params.get('interviewId');
        const action = params.get('action');

        if (action === 'new-task' || appId || interviewId) {
            this.openTaskModal(null, {
                applicationId: appId ? Number(appId) : null,
                interviewId: interviewId ? Number(interviewId) : null
            });
        }
    }

    bindEvents() {
        // Top actions
        document.getElementById('btnNewTask')?.addEventListener('click', () => this.openTaskModal());
        document.getElementById('btnQuickAddFollowUp')?.addEventListener('click', () => this.openTaskModal(null, { category: 'FOLLOW_UP' }));
        document.getElementById('btnRefreshPlanner')?.addEventListener('click', () => this.refreshAll());
        document.getElementById('btnManagePriorities')?.addEventListener('click', () => this.openAllPrioritiesModal());

        // Filter tabs
        document.querySelectorAll('.filter-tab').forEach(tab => {
            tab.addEventListener('click', (e) => {
                document.querySelectorAll('.filter-tab').forEach(t => t.classList.remove('active'));
                tab.classList.add('active');
                this.currentTab = tab.getAttribute('data-tab');
                this.currentPage = 0;
                this.loadTasks();
            });
        });

        // Filter dropdowns
        document.getElementById('filterCategory')?.addEventListener('change', (e) => {
            this.selectedCategory = e.target.value;
            this.currentPage = 0;
            this.loadTasks();
        });

        document.getElementById('filterPriority')?.addEventListener('change', (e) => {
            this.selectedPriority = e.target.value;
            this.currentPage = 0;
            this.loadTasks();
        });

        // Task reminder type toggle in modal
        document.getElementById('taskReminder')?.addEventListener('change', (e) => {
            const customGroup = document.getElementById('customReminderGroup');
            if (customGroup) {
                customGroup.style.display = e.target.value === 'CUSTOM' ? 'block' : 'none';
            }
        });

        document.getElementById('reminderTypeSelect')?.addEventListener('change', (e) => {
            const customGroup = document.getElementById('reminderCustomGroup');
            if (customGroup) {
                customGroup.style.display = e.target.value === 'CUSTOM' ? 'block' : 'none';
            }
        });

        // Modal close buttons
        document.querySelectorAll('[data-close]').forEach(btn => {
            btn.addEventListener('click', () => {
                const modalId = btn.getAttribute('data-close');
                this.closeModal(modalId);
            });
        });

        // Forms
        document.getElementById('taskForm')?.addEventListener('submit', (e) => this.handleSaveTask(e));
        document.getElementById('priorityForm')?.addEventListener('submit', (e) => this.handleSavePriority(e));
        document.getElementById('btnResetPriority')?.addEventListener('click', () => this.handleResetPriority());
        document.getElementById('reminderForm')?.addEventListener('submit', (e) => this.handleSaveReminder(e));
    }

    async loadInitialData() {
        try {
            await Promise.all([
                this.loadDashboard(),
                this.loadApplicationDropdowns(),
                this.loadInterviewDropdowns(),
                this.loadEntitlements(),
                this.loadTasks()
            ]);
        } catch (err) {
            console.error('[CandidatePlanner] Initial data load failed:', err);
            this.showToast('Failed to load planner data: ' + (err.message || 'Unknown error'), 'error');
        }
    }

    async refreshAll() {
        this.showToast('Refreshing planner data...', 'info');
        await this.loadInitialData();
        this.showToast('Planner refreshed', 'success');
    }

    async loadDashboard() {
        try {
            const data = await plannerApi.getDashboard();
            this.dashboardData = data;

            document.getElementById('valTotalApps').textContent = data.totalApplications || 0;
            document.getElementById('valFollowUps').textContent = data.applicationsRequiringFollowUp || 0;
            document.getElementById('valInterviews').textContent = data.upcomingInterviewsCount || 0;
            document.getElementById('valDeadlines').textContent = data.upcomingDeadlinesCount || 0;
            document.getElementById('valOverdue').textContent = data.overdueTasksCount || 0;
            document.getElementById('valCompleted').textContent = data.completedTasksCount || 0;
            document.getElementById('valHighPriority').textContent = data.highPriorityApplicationsCount || 0;
            document.getElementById('valReminders').textContent = data.upcomingRemindersCount || 0;

            this.renderUpcomingInterviews(data.upcomingInterviews || []);
            this.renderHighPriorityApps(data.highPriorityApplications || []);
        } catch (err) {
            console.error('[CandidatePlanner] Dashboard metrics failed:', err);
        }
    }

    async loadApplicationDropdowns() {
        try {
            this.applications = await plannerApi.getApplications();
            const select = document.getElementById('taskApplication');
            if (select) {
                select.innerHTML = '<option value="">None (Personal Task)</option>';
                this.applications.forEach(app => {
                    const opt = document.createElement('option');
                    opt.value = app.applicationId;
                    opt.textContent = `${app.jobTitle} at ${app.companyName} (${app.status})`;
                    select.appendChild(opt);
                });
            }
        } catch (err) {
            console.error('[CandidatePlanner] Load applications failed:', err);
        }
    }

    async loadInterviewDropdowns() {
        try {
            this.interviews = await plannerApi.getUpcomingInterviews();
            const select = document.getElementById('taskInterview');
            if (select) {
                select.innerHTML = '<option value="">None</option>';
                this.interviews.forEach(inv => {
                    const opt = document.createElement('option');
                    opt.value = inv.interviewId;
                    const dateStr = inv.scheduledAt ? new Date(inv.scheduledAt).toLocaleDateString() : '';
                    opt.textContent = `${inv.round} - ${inv.companyName} (${dateStr})`;
                    select.appendChild(opt);
                });
            }
        } catch (err) {
            console.error('[CandidatePlanner] Load interviews failed:', err);
        }
    }

    async loadEntitlements() {
        try {
            const data = await plannerApi.getEntitlements();
            this.entitlements = data;

            const badge = document.getElementById('entitlementTierBadge');
            const text = document.getElementById('entitlementDetailsText');
            const upgradeWrap = document.getElementById('upgradePromptWrap');

            if (badge) {
                badge.textContent = `${data.tier} PLAN`;
                badge.className = data.isAdvancedPlannerEnabled ? 'badge badge-urgent' : 'badge badge-normal';
            }

            if (text) {
                text.textContent = data.isAdvancedPlannerEnabled
                    ? 'Pro entitlement active: Unlimited reminders, custom scheduling, and multi-deadline synchronization enabled.'
                    : `Your current plan includes personal tasks, application priorities, and up to ${data.maxActiveReminders} active reminders.`;
            }

            if (upgradeWrap) {
                upgradeWrap.style.display = data.isAdvancedPlannerEnabled ? 'none' : 'block';
            }
        } catch (err) {
            console.error('[CandidatePlanner] Load entitlements failed:', err);
        }
    }

    async loadTasks() {
        const container = document.getElementById('taskListContainer');
        if (!container) return;

        container.innerHTML = `
            <div class="state-box">
                <div class="state-box-icon">⏳</div>
                <div class="state-box-title">Loading Tasks...</div>
            </div>
        `;

        try {
            const filters = {
                category: this.selectedCategory,
                priority: this.selectedPriority,
                page: this.currentPage,
                size: this.pageSize
            };

            if (this.currentTab === 'overdue') {
                filters.isCompleted = false;
                filters.isOverdue = true;
            } else if (this.currentTab === 'upcoming') {
                filters.isCompleted = false;
                filters.isOverdue = false;
            } else if (this.currentTab === 'followup') {
                filters.isCompleted = false;
                filters.category = 'FOLLOW_UP';
            } else if (this.currentTab === 'completed') {
                filters.isCompleted = true;
            }

            const pageData = await plannerApi.getTasks(filters);
            this.renderTaskList(pageData.content || []);
            this.renderPagination(pageData);
        } catch (err) {
            container.innerHTML = `
                <div class="state-box">
                    <div class="state-box-icon">⚠️</div>
                    <div class="state-box-title">Failed to load tasks</div>
                    <div class="state-box-desc">${err.message || 'Error communicating with backend.'}</div>
                </div>
            `;
        }
    }

    renderTaskList(tasks) {
        const container = document.getElementById('taskListContainer');
        if (!container) return;

        if (tasks.length === 0) {
            container.innerHTML = `
                <div class="state-box">
                    <div class="state-box-icon">📋</div>
                    <div class="state-box-title">No tasks found</div>
                    <div class="state-box-desc">You have no tasks matching the selected filters. Add a follow-up task or deadline to stay organized.</div>
                    <button class="btn btn-primary btn-sm" id="btnEmptyAddTask">➕ Add New Task</button>
                </div>
            `;
            document.getElementById('btnEmptyAddTask')?.addEventListener('click', () => this.openTaskModal());
            return;
        }

        container.innerHTML = '';
        tasks.forEach(task => {
            const item = document.createElement('div');
            item.className = `task-item ${task.completed ? 'completed' : ''}`;
            item.setAttribute('data-id', task.id);

            const priorityBadgeClass = {
                LOW: 'badge-low',
                NORMAL: 'badge-normal',
                HIGH: 'badge-high',
                URGENT: 'badge-urgent'
            }[task.priority] || 'badge-normal';

            const dueText = task.dueDate ? this.formatDateTime(task.dueDate) : 'No deadline';
            const dueClass = task.overdue ? 'badge-due overdue' : 'badge-due';

            item.innerHTML = `
                <div class="task-checkbox-wrap">
                    <input type="checkbox" class="task-checkbox" ${task.completed ? 'checked' : ''} aria-label="Toggle task completion">
                </div>
                <div class="task-content">
                    <div class="task-top-row">
                        <h4 class="task-title">${this.escapeHtml(task.title)}</h4>
                        <div class="task-actions">
                            <button class="task-btn edit" title="Edit Task" aria-label="Edit Task">✏️</button>
                            <button class="task-btn reminder" title="Add Reminder" aria-label="Add Reminder">🔔</button>
                            <button class="task-btn delete" title="Delete Task" aria-label="Delete Task">🗑️</button>
                        </div>
                    </div>
                    ${task.description ? `<p class="task-desc">${this.escapeHtml(task.description)}</p>` : ''}
                    <div class="task-meta-row">
                        <span class="badge ${priorityBadgeClass}">${task.priority}</span>
                        <span class="badge badge-category">${task.category}</span>
                        ${task.dueDate ? `<span class="badge ${dueClass}">⏰ ${dueText}</span>` : ''}
                        ${task.companyName ? `<span class="badge badge-app">📂 ${this.escapeHtml(task.companyName)} (${task.applicationStatus || 'Active'})</span>` : ''}
                        ${task.interviewRound ? `<span class="badge badge-app">🎯 Round: ${task.interviewRound}</span>` : ''}
                        ${task.reminders && task.reminders.length > 0 ? `<span class="badge" style="background: var(--planner-purple-light); color: var(--planner-purple);">🔔 ${task.reminders.length} reminder(s)</span>` : ''}
                    </div>
                </div>
            `;

            // Bind checkbox
            item.querySelector('.task-checkbox')?.addEventListener('change', async (e) => {
                try {
                    await plannerApi.toggleTaskComplete(task.id, e.target.checked);
                    this.showToast(e.target.checked ? 'Task marked complete' : 'Task reopened', 'success');
                    await this.loadTasks();
                    this.loadDashboard();
                } catch (err) {
                    e.target.checked = !e.target.checked;
                    this.showToast('Failed to update task: ' + err.message, 'error');
                }
            });

            // Bind actions
            item.querySelector('.task-btn.edit')?.addEventListener('click', () => this.openTaskModal(task));
            item.querySelector('.task-btn.reminder')?.addEventListener('click', () => this.openReminderModal(task));
            item.querySelector('.task-btn.delete')?.addEventListener('click', () => this.confirmDeleteTask(task.id));

            container.appendChild(item);
        });
    }

    renderPagination(pageData) {
        const container = document.getElementById('taskPaginationContainer');
        if (!container) return;

        if (pageData.totalPages <= 1) {
            container.innerHTML = '';
            return;
        }

        container.innerHTML = `
            <button class="btn btn-secondary btn-sm" id="btnPrevPage" ${pageData.first ? 'disabled' : ''}>Previous</button>
            <span style="font-size: 0.85rem; align-self: center; color: var(--planner-text-secondary);">
                Page ${pageData.number + 1} of ${pageData.totalPages}
            </span>
            <button class="btn btn-secondary btn-sm" id="btnNextPage" ${pageData.last ? 'disabled' : ''}>Next</button>
        `;

        document.getElementById('btnPrevPage')?.addEventListener('click', () => {
            if (!pageData.first) {
                this.currentPage--;
                this.loadTasks();
            }
        });

        document.getElementById('btnNextPage')?.addEventListener('click', () => {
            if (!pageData.last) {
                this.currentPage++;
                this.loadTasks();
            }
        });
    }

    renderUpcomingInterviews(interviews) {
        const container = document.getElementById('upcomingInterviewsList');
        if (!container) return;

        if (interviews.length === 0) {
            container.innerHTML = `
                <div class="state-box" style="padding: 20px;">
                    <div class="state-box-icon">🎯</div>
                    <div class="state-box-title" style="font-size: 0.95rem;">No Upcoming Interviews</div>
                    <div class="state-box-desc" style="font-size: 0.8rem;">Scheduled interview rounds from your applications will appear here.</div>
                </div>
            `;
            return;
        }

        container.innerHTML = '';
        interviews.forEach(inv => {
            const item = document.createElement('div');
            item.className = 'context-item';
            const scheduledStr = inv.scheduledAt ? this.formatDateTime(inv.scheduledAt) : 'Pending schedule';

            item.innerHTML = `
                <div class="context-item-header">
                    <div>
                        <div class="context-company">${this.escapeHtml(inv.companyName)}</div>
                        <div class="context-title">${this.escapeHtml(inv.jobTitle)}</div>
                    </div>
                    <span class="badge badge-urgent">${inv.round}</span>
                </div>
                <div class="context-meta">
                    <span>📅 ${scheduledStr}</span>
                    ${inv.durationMinutes ? `<span>⏱️ ${inv.durationMinutes}m</span>` : ''}
                    <span>📍 ${inv.interviewType}</span>
                </div>
                <div class="context-action-row">
                    <span style="font-size: 0.75rem; color: var(--planner-text-muted);">
                        ${inv.preparationTasksCount} prep task(s)
                    </span>
                    <button class="btn btn-secondary btn-sm btnAddPrep" style="font-size: 0.75rem; padding: 4px 8px;">
                        ➕ Add Prep Task
                    </button>
                </div>
            `;

            item.querySelector('.btnAddPrep')?.addEventListener('click', () => {
                this.openTaskModal(null, {
                    title: `Prepare for ${inv.round} interview with ${inv.companyName}`,
                    category: 'PREPARATION',
                    applicationId: inv.applicationId,
                    interviewId: inv.interviewId,
                    dueDate: inv.scheduledAt
                });
            });

            container.appendChild(item);
        });
    }

    renderHighPriorityApps(apps) {
        const container = document.getElementById('highPriorityAppsList');
        if (!container) return;

        if (apps.length === 0) {
            container.innerHTML = `
                <div class="state-box" style="padding: 20px;">
                    <div class="state-box-icon">📌</div>
                    <div class="state-box-title" style="font-size: 0.95rem;">No High Priority Apps</div>
                    <div class="state-box-desc" style="font-size: 0.8rem;">Flag your top applications to stay focused on high-value opportunities.</div>
                </div>
            `;
            return;
        }

        container.innerHTML = '';
        apps.forEach(app => {
            const item = document.createElement('div');
            item.className = 'context-item';

            item.innerHTML = `
                <div class="context-item-header">
                    <div>
                        <div class="context-company">${this.escapeHtml(app.companyName)}</div>
                        <div class="context-title">${this.escapeHtml(app.jobTitle)}</div>
                    </div>
                    <span class="badge ${app.priority === 'URGENT' ? 'badge-urgent' : 'badge-high'}">${app.priority}</span>
                </div>
                ${app.notes ? `<div class="context-notes">"${this.escapeHtml(app.notes)}"</div>` : ''}
                <div class="context-action-row">
                    <span style="font-size: 0.75rem; color: var(--planner-text-muted);">
                        ${app.openTasksCount} open task(s)
                    </span>
                    <button class="btn btn-secondary btn-sm btnEditAppPriority" style="font-size: 0.75rem; padding: 4px 8px;">
                        ⚡ Edit Priority
                    </button>
                </div>
            `;

            item.querySelector('.btnEditAppPriority')?.addEventListener('click', () => {
                this.openPriorityModal(app);
            });

            container.appendChild(item);
        });
    }

    // --- Modals Handling ---

    openTaskModal(task = null, prefill = {}) {
        document.getElementById('taskEditId').value = task ? task.id : '';
        document.getElementById('taskModalTitle').textContent = task ? 'Edit Personal Task' : 'Create Follow-Up Task';

        document.getElementById('taskTitle').value = task ? task.title : (prefill.title || '');
        document.getElementById('taskDescription').value = task ? (task.description || '') : (prefill.description || '');
        document.getElementById('taskCategory').value = task ? task.category : (prefill.category || 'FOLLOW_UP');
        document.getElementById('taskPriority').value = task ? task.priority : (prefill.priority || 'NORMAL');

        if (task && task.dueDate) {
            document.getElementById('taskDueDate').value = this.toLocalDatetimeInputValue(task.dueDate);
        } else if (prefill.dueDate) {
            document.getElementById('taskDueDate').value = this.toLocalDatetimeInputValue(prefill.dueDate);
        } else {
            document.getElementById('taskDueDate').value = '';
        }

        document.getElementById('taskApplication').value = task ? (task.applicationId || '') : (prefill.applicationId || '');
        document.getElementById('taskInterview').value = task ? (task.interviewId || '') : (prefill.interviewId || '');

        // Hide custom reminder group on open
        document.getElementById('taskReminder').value = '';
        document.getElementById('customReminderGroup').style.display = 'none';
        document.getElementById('taskCustomReminder').value = '';

        this.openModal('taskModal');
    }

    openPriorityModal(app) {
        document.getElementById('priorityAppId').value = app.applicationId;
        document.getElementById('priorityAppLabel').textContent = `${app.jobTitle} at ${app.companyName}`;
        document.getElementById('appPrioritySelect').value = app.priority || 'NORMAL';
        document.getElementById('appPriorityNotes').value = app.notes || '';
        this.openModal('priorityModal');
    }

    openAllPrioritiesModal() {
        const list = document.getElementById('allPrioritiesList');
        if (!list) return;

        if (this.applications.length === 0) {
            list.innerHTML = '<div class="state-box">No applications available in workspace.</div>';
        } else {
            list.innerHTML = '';
            this.applications.forEach(app => {
                const item = document.createElement('div');
                item.className = 'context-item';
                item.innerHTML = `
                    <div class="context-item-header">
                        <div>
                            <div class="context-company">${this.escapeHtml(app.companyName)}</div>
                            <div class="context-title">${this.escapeHtml(app.jobTitle)}</div>
                        </div>
                        <span class="badge ${app.priority === 'URGENT' ? 'badge-urgent' : app.priority === 'HIGH' ? 'badge-high' : 'badge-normal'}">${app.priority}</span>
                    </div>
                    ${app.notes ? `<div class="context-notes">"${this.escapeHtml(app.notes)}"</div>` : ''}
                    <div style="display: flex; justify-content: flex-end; margin-top: 8px;">
                        <button class="btn btn-secondary btn-sm btnSetPriority">Set Priority & Notes</button>
                    </div>
                `;

                item.querySelector('.btnSetPriority')?.addEventListener('click', () => {
                    this.closeModal('allPrioritiesModal');
                    this.openPriorityModal(app);
                });

                list.appendChild(item);
            });
        }

        this.openModal('allPrioritiesModal');
    }

    openReminderModal(task) {
        document.getElementById('reminderTaskId').value = task.id;
        document.getElementById('reminderTaskTitle').textContent = task.title;
        document.getElementById('reminderTypeSelect').value = 'AT_DUE_TIME';
        document.getElementById('reminderCustomGroup').style.display = 'none';
        document.getElementById('reminderCustomTime').value = '';

        this.openModal('reminderModal');
    }

    async handleSaveTask(e) {
        e.preventDefault();
        const editId = document.getElementById('taskEditId').value;
        const title = document.getElementById('taskTitle').value.trim();
        const description = document.getElementById('taskDescription').value.trim();
        const category = document.getElementById('taskCategory').value;
        const priority = document.getElementById('taskPriority').value;
        const appVal = document.getElementById('taskApplication').value;
        const applicationId = appVal ? parseInt(appVal, 10) : null;
        const invVal = document.getElementById('taskInterview').value;
        const interviewId = invVal ? parseInt(invVal, 10) : null;
        const dueDate = document.getElementById('taskDueDate').value || null;

        const reminderType = document.getElementById('taskReminder').value || null;
        const customRemindAt = document.getElementById('taskCustomReminder').value || null;

        const saveBtn = document.getElementById('btnSaveTask');
        saveBtn.disabled = true;

        try {
            if (editId) {
                await plannerApi.updateTask(editId, {
                    title,
                    description,
                    category,
                    priority,
                    applicationId,
                    interviewId,
                    dueDate
                });
                this.showToast('Task updated successfully', 'success');
            } else {
                await plannerApi.createTask({
                    title,
                    description,
                    category,
                    priority,
                    applicationId,
                    interviewId,
                    dueDate,
                    reminderType,
                    customRemindAt
                });
                this.showToast('Task created successfully', 'success');
            }

            this.closeModal('taskModal');
            await this.loadTasks();
            this.loadDashboard();
        } catch (err) {
            this.showToast('Failed to save task: ' + err.message, 'error');
        } finally {
            saveBtn.disabled = false;
        }
    }

    async handleSavePriority(e) {
        e.preventDefault();
        const appId = document.getElementById('priorityAppId').value;
        const priority = document.getElementById('appPrioritySelect').value;
        const notes = document.getElementById('appPriorityNotes').value.trim();

        const btn = document.getElementById('btnSavePriority');
        btn.disabled = true;

        try {
            await plannerApi.setApplicationPriority(appId, { priority, notes });
            this.showToast('Application priority updated', 'success');
            this.closeModal('priorityModal');
            await this.loadApplicationDropdowns();
            this.loadDashboard();
        } catch (err) {
            this.showToast('Failed to update priority: ' + err.message, 'error');
        } finally {
            btn.disabled = false;
        }
    }

    async handleResetPriority() {
        const appId = document.getElementById('priorityAppId').value;
        if (!confirm('Reset personal priority and notes for this application to default?')) return;

        try {
            await plannerApi.removeApplicationPriority(appId);
            this.showToast('Application priority reset', 'success');
            this.closeModal('priorityModal');
            await this.loadApplicationDropdowns();
            this.loadDashboard();
        } catch (err) {
            this.showToast('Failed to reset priority: ' + err.message, 'error');
        }
    }

    async handleSaveReminder(e) {
        e.preventDefault();
        const taskId = document.getElementById('reminderTaskId').value;
        const reminderType = document.getElementById('reminderTypeSelect').value;
        const customRemindAt = document.getElementById('reminderCustomTime').value || null;

        const btn = document.getElementById('btnSaveReminder');
        btn.disabled = true;

        try {
            await plannerApi.addReminder(taskId, { reminderType, customRemindAt });
            this.showToast('Reminder scheduled', 'success');
            this.closeModal('reminderModal');
            await this.loadTasks();
            this.loadDashboard();
        } catch (err) {
            this.showToast('Failed to set reminder: ' + err.message, 'error');
        } finally {
            btn.disabled = false;
        }
    }

    async confirmDeleteTask(taskId) {
        if (!confirm('Are you sure you want to delete this personal task?')) return;

        try {
            await plannerApi.deleteTask(taskId);
            this.showToast('Task deleted', 'success');
            await this.loadTasks();
            this.loadDashboard();
        } catch (err) {
            this.showToast('Failed to delete task: ' + err.message, 'error');
        }
    }

    // --- Modal & Utility Helpers ---

    openModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.classList.add('active');
    }

    closeModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) modal.classList.remove('active');
    }

    showToast(message, type = 'success') {
        const container = document.getElementById('toastContainer');
        if (!container) return;

        const toast = document.createElement('div');
        toast.className = `planner-toast toast-${type}`;
        toast.textContent = message;

        container.appendChild(toast);
        setTimeout(() => {
            toast.style.opacity = '0';
            setTimeout(() => toast.remove(), 200);
        }, 3500);
    }

    formatDateTime(isoStr) {
        if (!isoStr) return '';
        try {
            const date = new Date(isoStr);
            return date.toLocaleDateString(undefined, {
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch {
            return isoStr;
        }
    }

    toLocalDatetimeInputValue(isoStr) {
        if (!isoStr) return '';
        try {
            const d = new Date(isoStr);
            const pad = (n) => String(n).padStart(2, '0');
            return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
        } catch {
            return '';
        }
    }

    escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}

document.addEventListener('DOMContentLoaded', () => {
    new CandidatePlannerController();
});
