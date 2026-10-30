/**
 * HirrApp Interview Preparation & Practice Tracker Controller
 * Module 52: Interview Preparation, Resource Library & Practice Tracker
 */

import { initTopbar } from '../layout/topbar/topbar.js';
import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initFooter } from '../layout/footer/footer.js';
import { interviewsPrepApi } from './interviews.api.js';

class InterviewPrepController {
    constructor() {
        this.currentTab = 'dashboard';
        this.dashboardData = null;
        this.entitlements = null;
        this.applications = [];
        this.upcomingInterviews = [];
        this.activePlanDetail = null;

        this.init();
    }

    async init() {
        initTopbar();
        initSidebar();
        initFooter();

        this.bindEvents();
        await this.loadInitialContext();
        await this.loadDashboard();
        this.handleUrlParams();
    }

    bindEvents() {
        // Tab switching
        document.querySelectorAll('.prep-tab-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const tab = btn.getAttribute('data-tab');
                this.switchTab(tab);
            });
        });

        // Top Actions
        document.getElementById('btnCreatePlan')?.addEventListener('click', () => this.openPlanModal());
        document.getElementById('btnOpenNewPlanModal')?.addEventListener('click', () => this.openPlanModal());
        document.getElementById('btnLogPractice')?.addEventListener('click', () => this.openPracticeModal());
        document.getElementById('btnOpenPracticeModal')?.addEventListener('click', () => this.openPracticeModal());
        document.getElementById('btnApplyTemplate')?.addEventListener('click', () => this.openTemplateModal());
        document.getElementById('btnOpenNoteModal')?.addEventListener('click', () => this.openNoteModal());

        // Quick Dashboard Nav buttons
        document.getElementById('btnDashViewAllPlans')?.addEventListener('click', () => this.switchTab('plans'));
        document.getElementById('btnDashBrowseLibrary')?.addEventListener('click', () => this.switchTab('resources'));

        // Modal Closers
        document.getElementById('btnClosePlanModal')?.addEventListener('click', () => this.closeModal('modalPlan'));
        document.getElementById('btnCancelPlanModal')?.addEventListener('click', () => this.closeModal('modalPlan'));
        document.getElementById('btnClosePlanDetailModal')?.addEventListener('click', () => this.closeModal('modalPlanDetail'));
        document.getElementById('btnClosePlanDetail')?.addEventListener('click', () => this.closeModal('modalPlanDetail'));
        document.getElementById('btnClosePracticeModal')?.addEventListener('click', () => this.closeModal('modalPractice'));
        document.getElementById('btnCancelPracticeModal')?.addEventListener('click', () => this.closeModal('modalPractice'));
        document.getElementById('btnCloseNoteModal')?.addEventListener('click', () => this.closeModal('modalNote'));
        document.getElementById('btnCancelNoteModal')?.addEventListener('click', () => this.closeModal('modalNote'));
        document.getElementById('btnCloseTemplateModal')?.addEventListener('click', () => this.closeModal('modalTemplate'));
        document.getElementById('btnBackToTemplates')?.addEventListener('click', () => {
            document.getElementById('formApplyTemplate').style.display = 'none';
            document.getElementById('templatesListContainer').style.display = 'block';
        });

        // Form submissions
        document.getElementById('formPlan')?.addEventListener('submit', (e) => this.handleSavePlan(e));
        document.getElementById('formAddChecklistItem')?.addEventListener('submit', (e) => this.handleAddChecklistItem(e));
        document.getElementById('formPractice')?.addEventListener('submit', (e) => this.handleSavePractice(e));
        document.getElementById('formNote')?.addEventListener('submit', (e) => this.handleSaveNote(e));
        document.getElementById('formApplyTemplate')?.addEventListener('submit', (e) => this.handleApplyTemplate(e));

        // Filters
        document.getElementById('filterPlanStatus')?.addEventListener('change', () => this.loadPlans());
        document.getElementById('searchResourceQuery')?.addEventListener('input', () => this.debounce(() => this.loadResources(), 350));
        document.getElementById('filterResourceCategory')?.addEventListener('change', () => this.loadResources());
        document.getElementById('filterResourceType')?.addEventListener('change', () => this.loadResources());

        // Plan Detail action buttons
        document.getElementById('btnTogglePlanComplete')?.addEventListener('click', () => this.handleTogglePlanComplete());
        document.getElementById('btnDuplicatePlan')?.addEventListener('click', () => this.handleDuplicatePlan());
    }

    switchTab(tabName) {
        this.currentTab = tabName;
        document.querySelectorAll('.prep-tab-btn').forEach(b => {
            b.classList.toggle('active', b.getAttribute('data-tab') === tabName);
        });
        document.querySelectorAll('.prep-tab-panel').forEach(p => {
            p.classList.toggle('active', p.id === `tab-${tabName}`);
        });

        if (tabName === 'plans') this.loadPlans();
        else if (tabName === 'practice') this.loadPracticeSessions();
        else if (tabName === 'resources') this.loadResources();
        else if (tabName === 'notes') this.loadNotes();
    }

    handleUrlParams() {
        const params = new URLSearchParams(window.location.search);
        const tab = params.get('tab');
        const planId = params.get('planId');
        const interviewId = params.get('interviewId');

        if (tab) this.switchTab(tab);
        if (planId) this.openPlanDetailModal(Number(planId));
        if (interviewId && !planId) {
            this.openPlanModal(null, { interviewId: Number(interviewId) });
        }
    }

    // =========================================================================
    // Initial Context & Dashboard
    // =========================================================================

    async loadInitialContext() {
        try {
            const [entitlements, apps, interviews] = await Promise.all([
                interviewsPrepApi.getEntitlements(),
                interviewsPrepApi.getApplications(),
                interviewsPrepApi.getUpcomingInterviews()
            ]);

            this.entitlements = entitlements;
            this.applications = apps;
            this.upcomingInterviews = interviews;

            this.renderEntitlements(entitlements);
            this.populateDropdowns();
        } catch (err) {
            console.error('[InterviewPrep] Context load error:', err);
        }
    }

    renderEntitlements(ent) {
        if (!ent) return;
        const badge = document.getElementById('badgeTier');
        const txt = document.getElementById('txtEntitlement');
        const wrapUpgrade = document.getElementById('wrapUpgrade');
        const lblActive = document.getElementById('lblActivePlans');
        const lblAdvanced = document.getElementById('lblAdvancedStatus');

        if (badge) {
            badge.textContent = `${ent.tier} PLAN`;
            badge.className = ent.isAdvancedPrepEnabled ? 'prep-badge badge-urgent' : 'prep-badge badge-normal';
        }
        if (lblActive) lblActive.textContent = ent.activePlansCount;
        if (lblAdvanced) lblAdvanced.textContent = ent.isAdvancedPrepEnabled ? 'Unlocked (Unlimited & Custom)' : 'Standard (10 Max)';
        if (wrapUpgrade) wrapUpgrade.style.display = ent.isAdvancedPrepEnabled ? 'none' : 'block';
    }

    populateDropdowns() {
        const appSelects = ['planApplicationSelect', 'templateAppSelect'];
        appSelects.forEach(id => {
            const el = document.getElementById(id);
            if (el) {
                el.innerHTML = '<option value="">None (General Preparation)</option>';
                this.applications.forEach(a => {
                    const opt = document.createElement('option');
                    opt.value = a.applicationId;
                    opt.textContent = `${a.jobTitle} at ${a.companyName}`;
                    el.appendChild(opt);
                });
            }
        });

        const intSelects = ['planInterviewSelect', 'templateInterviewSelect'];
        intSelects.forEach(id => {
            const el = document.getElementById(id);
            if (el) {
                el.innerHTML = '<option value="">None</option>';
                this.upcomingInterviews.forEach(inv => {
                    const opt = document.createElement('option');
                    opt.value = inv.interviewId;
                    const dateStr = inv.scheduledAt ? new Date(inv.scheduledAt).toLocaleDateString() : '';
                    opt.textContent = `${inv.round} - ${inv.companyName} (${dateStr})`;
                    el.appendChild(opt);
                });
            }
        });
    }

    async loadDashboard() {
        try {
            const data = await interviewsPrepApi.getDashboard();
            this.dashboardData = data;

            // Metrics
            document.getElementById('valActivePlans').textContent = data.totalActivePlans || 0;
            document.getElementById('valCompletedPlans').textContent = data.completedPlansCount || 0;
            document.getElementById('valChecklistPct').textContent = `${data.overallCompletionPercentage || 0}%`;
            document.getElementById('valChecklistCount').textContent = `${data.completedChecklistItems || 0} / ${data.totalChecklistItems || 0}`;
            document.getElementById('valPracticeHours').textContent = `${data.totalPracticeHours || 0}h`;
            document.getElementById('valPracticeSessions').textContent = data.totalPracticeSessionsCount || 0;
            document.getElementById('valUpcomingInterviews').textContent = data.upcomingInterviewsRequiringPrepCount || 0;

            const nextInv = data.upcomingInterviews && data.upcomingInterviews.length > 0 ? data.upcomingInterviews[0] : null;
            document.getElementById('lblNextInterview').textContent = nextInv
                ? `Next: ${nextInv.round} on ${new Date(nextInv.scheduledAt).toLocaleDateString()}`
                : 'No upcoming rounds';

            this.renderDashboardInterviews(data.upcomingInterviews || []);
            this.renderDashboardPlans(data.activePlans || []);
            this.renderDashboardResources(data.featuredResources || []);
        } catch (err) {
            console.error('[InterviewPrep] Dashboard load error:', err);
            this.showToast('Failed to load dashboard data: ' + err.message, 'error');
        }
    }

    renderDashboardInterviews(interviews) {
        const container = document.getElementById('dashInterviewsContainer');
        if (!container) return;

        if (interviews.length === 0) {
            container.innerHTML = `
                <div class="prep-empty-state">
                    <div class="prep-empty-icon">📅</div>
                    <div class="prep-empty-title">No Upcoming Interviews Scheduled</div>
                    <p>When an employer schedules an interview with you, it will appear here with instant preparation shortcuts.</p>
                </div>
            `;
            return;
        }

        container.innerHTML = `
            <div style="display:flex; flex-direction:column; gap:12px;">
                ${interviews.map(i => `
                    <div style="display:flex; justify-content:space-between; align-items:center; padding:16px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; flex-wrap:wrap; gap:12px;">
                        <div>
                            <div style="display:flex; align-items:center; gap:8px; margin-bottom:4px;">
                                <span class="prep-badge badge-urgent">${escapeHtml(i.round)}</span>
                                <strong style="font-size:1.05rem; color:#0F172A;">${escapeHtml(i.companyName)}</strong>
                            </div>
                            <div style="font-size:0.85rem; color:#64748B;">
                                Role: <strong style="color:#334155;">${escapeHtml(i.jobTitle)}</strong> &bull; 
                                Date: <strong style="color:#334155;">${new Date(i.scheduledAt).toLocaleString()}</strong>
                            </div>
                        </div>
                        <div style="display:flex; gap:10px; align-items:center;">
                            <button class="btn-prep btn-prep-outline btn-prep-sm" onclick="window.candidatePrepApp.openPlanModal(null, { interviewId: ${i.interviewId}, applicationId: ${i.applicationId || 'null'}, title: 'Prep: ${escapeHtml(i.round)} at ${escapeHtml(i.companyName)}' })">
                                + Create Prep Plan
                            </button>
                            <button class="btn-prep btn-prep-primary btn-prep-sm" onclick="window.candidatePrepApp.openPracticeModal({ interviewId: ${i.interviewId}, title: 'Rehearsal: ${escapeHtml(i.round)} at ${escapeHtml(i.companyName)}' })">
                                Log Practice
                            </button>
                        </div>
                    </div>
                `).join('')}
            </div>
        `;
    }

    renderDashboardPlans(plans) {
        const grid = document.getElementById('dashPlansGrid');
        if (!grid) return;

        if (plans.length === 0) {
            grid.innerHTML = `
                <div class="prep-empty-state" style="grid-column: 1 / -1;">
                    <div class="prep-empty-icon">📋</div>
                    <div class="prep-empty-title">No Active Preparation Plans</div>
                    <p>Create a customized preparation checklist or apply a proven template to get started.</p>
                    <button class="btn-prep btn-prep-primary btn-prep-sm" style="margin-top:12px;" onclick="window.candidatePrepApp.openTemplateModal()">Apply Template</button>
                </div>
            `;
            return;
        }

        grid.innerHTML = plans.map(p => this.renderPlanCardHtml(p)).join('');
    }

    renderDashboardResources(resources) {
        const grid = document.getElementById('dashResourcesGrid');
        if (!grid) return;

        if (resources.length === 0) {
            grid.innerHTML = '<p style="color:#64748B; font-size:0.9rem;">No featured guides available.</p>';
            return;
        }

        grid.innerHTML = resources.map(r => this.renderResourceCardHtml(r)).join('');
    }

    renderPlanCardHtml(p) {
        const priorityBadge = `<span class="prep-badge badge-${p.priority.toLowerCase()}">${p.priority}</span>`;
        const targetDate = p.targetCompletionDate ? new Date(p.targetCompletionDate).toLocaleDateString() : 'Self-Paced';
        const associated = p.companyName ? `${p.jobTitle || 'Role'} at ${p.companyName}` : 'General Preparation';

        return `
            <div class="prep-plan-card" onclick="window.candidatePrepApp.openPlanDetailModal(${p.id})">
                <div>
                    <div class="prep-plan-header">
                        <h3 class="prep-plan-name">${escapeHtml(p.title)}</h3>
                        ${priorityBadge}
                    </div>
                    <div class="prep-plan-meta">
                        <span>🏢 ${escapeHtml(associated)}</span>
                        <span>&bull;</span>
                        <span>🎯 Target: ${targetDate}</span>
                    </div>
                    <p class="prep-plan-desc">${escapeHtml(p.description || 'No description provided.')}</p>
                </div>
                <div>
                    <div class="prep-progress-wrap">
                        <div class="prep-progress-label">
                            <span>Checklist (${p.completedChecklistItems} / ${p.totalChecklistItems})</span>
                            <span>${p.completionPercentage}%</span>
                        </div>
                        <div class="prep-progress-bar-bg">
                            <div class="prep-progress-bar-fill" style="width: ${p.completionPercentage}%;"></div>
                        </div>
                    </div>
                    <div class="prep-plan-footer">
                        <span class="prep-badge ${p.status === 'COMPLETED' ? 'badge-completed' : 'badge-progress'}">${p.status}</span>
                        <span style="font-size:0.8rem; color:#2563EB; font-weight:600;">View Checklist &rarr;</span>
                    </div>
                </div>
            </div>
        `;
    }

    renderResourceCardHtml(r) {
        const bookmarked = r.isBookmarked ? 'bookmarked' : '';
        const star = r.isBookmarked ? '★' : '☆';
        return `
            <div class="prep-resource-card">
                <div>
                    <div class="prep-resource-badge-row">
                        <span class="prep-badge badge-normal">${r.category.replace(/_/g, ' ')}</span>
                        <button class="btn-bookmark ${bookmarked}" title="Bookmark Guide" onclick="event.stopPropagation(); window.candidatePrepApp.toggleBookmark(${r.id}, ${!r.isBookmarked})">${star}</button>
                    </div>
                    <h3 class="prep-resource-title">${escapeHtml(r.title)}</h3>
                    <p class="prep-resource-desc">${escapeHtml(r.description || '')}</p>
                </div>
                <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid #E2E8F0; padding-top:12px;">
                    <span style="font-size:0.78rem; color:#64748B;">⏱ ~${r.estimatedReadTimeMinutes || 10} min read</span>
                    <a href="${escapeHtml(r.contentOrUrl)}" target="_blank" class="btn-prep btn-prep-outline btn-prep-sm" style="text-decoration:none;">Read Guide &rarr;</a>
                </div>
            </div>
        `;
    }

    // =========================================================================
    // Tab 2: Plans & Checklists
    // =========================================================================

    async loadPlans() {
        const container = document.getElementById('plansContainer');
        if (!container) return;
        const status = document.getElementById('filterPlanStatus')?.value || '';

        try {
            const page = await interviewsPrepApi.listPlans(status);
            const plans = page?.content || [];

            if (plans.length === 0) {
                container.innerHTML = `
                    <div class="prep-empty-state" style="grid-column: 1 / -1;">
                        <div class="prep-empty-icon">📋</div>
                        <div class="prep-empty-title">No Preparation Plans Found</div>
                        <p>No plans match the selected filter. Create a new plan or apply a template.</p>
                    </div>
                `;
                return;
            }

            container.innerHTML = plans.map(p => this.renderPlanCardHtml(p)).join('');
        } catch (err) {
            console.error('[InterviewPrep] Load plans failed:', err);
            this.showToast('Failed to load plans: ' + err.message, 'error');
        }
    }

    async openPlanDetailModal(planId) {
        try {
            const plan = await interviewsPrepApi.getPlan(planId);
            this.activePlanDetail = plan;

            document.getElementById('detailPlanTitle').textContent = plan.title;
            const metaStr = plan.companyName
                ? `${plan.jobTitle || 'Role'} at ${plan.companyName} (${plan.status})`
                : `General Preparation (${plan.status})`;
            document.getElementById('detailPlanMeta').textContent = metaStr;
            document.getElementById('detailPlanDesc').textContent = plan.description || 'No description provided.';
            document.getElementById('detailPlanProgressText').textContent = `${plan.completedChecklistItems} / ${plan.totalChecklistItems} (${plan.completionPercentage}%)`;
            document.getElementById('detailPlanProgressBar').style.width = `${plan.completionPercentage}%`;

            const btnComplete = document.getElementById('btnTogglePlanComplete');
            if (btnComplete) {
                btnComplete.textContent = plan.status === 'COMPLETED' ? 'Reopen Plan' : 'Mark Completed';
            }

            this.renderChecklistItems(plan.checklistItems || []);
            this.openModal('modalPlanDetail');
        } catch (err) {
            console.error('[InterviewPrep] Open plan detail error:', err);
            this.showToast('Could not load plan details: ' + err.message, 'error');
        }
    }

    renderChecklistItems(items) {
        const container = document.getElementById('detailChecklistContainer');
        if (!container) return;

        if (items.length === 0) {
            container.innerHTML = `
                <div style="text-align:center; padding:24px; color:#64748B; font-size:0.88rem;">
                    No checklist items yet. Add your first preparation milestone above.
                </div>
            `;
            return;
        }

        container.innerHTML = items.map(item => `
            <div class="checklist-item-row ${item.completed ? 'completed' : ''}" id="checkRow-${item.id}">
                <input type="checkbox" class="checklist-checkbox" ${item.completed ? 'checked' : ''} onchange="window.candidatePrepApp.toggleChecklistItem(${item.id}, this.checked)">
                <div class="checklist-details">
                    <p class="checklist-title">${escapeHtml(item.title)}</p>
                    <p class="checklist-sub">
                        <span class="prep-badge badge-normal" style="font-size:0.65rem;">${item.category}</span>
                        ${item.description ? `&bull; ${escapeHtml(item.description)}` : ''}
                        ${item.dueDate ? `&bull; Due: ${new Date(item.dueDate).toLocaleDateString()}` : ''}
                    </p>
                </div>
                <div class="checklist-actions">
                    <button class="btn-prep btn-prep-outline btn-prep-sm" style="padding:2px 8px;" onclick="window.candidatePrepApp.deleteChecklistItem(${item.id})">✕</button>
                </div>
            </div>
        `).join('');
    }

    async toggleChecklistItem(itemId, completed) {
        try {
            await interviewsPrepApi.updateChecklistItem(itemId, { completed });
            if (this.activePlanDetail) {
                await this.openPlanDetailModal(this.activePlanDetail.id);
                await this.loadDashboard();
            }
        } catch (err) {
            console.error('[InterviewPrep] Toggle item error:', err);
            this.showToast('Failed to update checklist item: ' + err.message, 'error');
        }
    }

    async handleAddChecklistItem(e) {
        e.preventDefault();
        if (!this.activePlanDetail) return;

        const title = document.getElementById('inputNewItemTitle').value;
        const category = document.getElementById('selectNewItemCategory').value;

        try {
            await interviewsPrepApi.addChecklistItem(this.activePlanDetail.id, { title, category });
            document.getElementById('inputNewItemTitle').value = '';
            await this.openPlanDetailModal(this.activePlanDetail.id);
            await this.loadDashboard();
            this.showToast('Checklist item added', 'success');
        } catch (err) {
            this.showToast('Failed to add checklist item: ' + err.message, 'error');
        }
    }

    async deleteChecklistItem(itemId) {
        if (!confirm('Remove this checklist item?')) return;
        try {
            await interviewsPrepApi.deleteChecklistItem(itemId);
            if (this.activePlanDetail) {
                await this.openPlanDetailModal(this.activePlanDetail.id);
                await this.loadDashboard();
            }
        } catch (err) {
            this.showToast('Failed to delete item: ' + err.message, 'error');
        }
    }

    async handleTogglePlanComplete() {
        if (!this.activePlanDetail) return;
        const isCompleted = this.activePlanDetail.status === 'COMPLETED';
        try {
            await interviewsPrepApi.completePlan(this.activePlanDetail.id, !isCompleted);
            this.closeModal('modalPlanDetail');
            await this.loadDashboard();
            if (this.currentTab === 'plans') await this.loadPlans();
            this.showToast(isCompleted ? 'Plan reopened' : 'Plan marked as completed!', 'success');
        } catch (err) {
            this.showToast('Failed to update plan status: ' + err.message, 'error');
        }
    }

    async handleDuplicatePlan() {
        if (!this.activePlanDetail) return;
        try {
            await interviewsPrepApi.duplicatePlan(this.activePlanDetail.id);
            this.closeModal('modalPlanDetail');
            await this.loadDashboard();
            if (this.currentTab === 'plans') await this.loadPlans();
            this.showToast('Plan duplicated successfully', 'success');
        } catch (err) {
            this.showToast('Failed to duplicate plan: ' + err.message, 'error');
        }
    }

    openPlanModal(plan = null, defaults = {}) {
        document.getElementById('formPlan').reset();
        document.getElementById('editPlanId').value = plan ? plan.id : '';
        document.getElementById('modalPlanTitle').textContent = plan ? 'Edit Preparation Plan' : 'New Preparation Plan';

        if (plan) {
            document.getElementById('planTitleInput').value = plan.title || '';
            document.getElementById('planDescriptionInput').value = plan.description || '';
            document.getElementById('planPrioritySelect').value = plan.priority || 'NORMAL';
            if (plan.targetCompletionDate) {
                document.getElementById('planTargetDateInput').value = plan.targetCompletionDate.slice(0, 16);
            }
            if (plan.applicationId) document.getElementById('planApplicationSelect').value = plan.applicationId;
            if (plan.interviewId) document.getElementById('planInterviewSelect').value = plan.interviewId;
        } else if (defaults) {
            if (defaults.title) document.getElementById('planTitleInput').value = defaults.title;
            if (defaults.applicationId) document.getElementById('planApplicationSelect').value = defaults.applicationId;
            if (defaults.interviewId) document.getElementById('planInterviewSelect').value = defaults.interviewId;
        }

        this.openModal('modalPlan');
    }

    async handleSavePlan(e) {
        e.preventDefault();
        const planId = document.getElementById('editPlanId').value;
        const title = document.getElementById('planTitleInput').value;
        const description = document.getElementById('planDescriptionInput').value;
        const priority = document.getElementById('planPrioritySelect').value;
        const targetDateVal = document.getElementById('planTargetDateInput').value;
        const targetCompletionDate = targetDateVal ? new Date(targetDateVal).toISOString() : null;
        const appIdVal = document.getElementById('planApplicationSelect').value;
        const applicationId = appIdVal ? Number(appIdVal) : null;
        const interviewIdVal = document.getElementById('planInterviewSelect').value;
        const interviewId = interviewIdVal ? Number(interviewIdVal) : null;

        try {
            if (planId) {
                await interviewsPrepApi.updatePlan(Number(planId), { title, description, priority, targetCompletionDate });
                this.showToast('Plan updated successfully', 'success');
            } else {
                await interviewsPrepApi.createPlan({ title, description, priority, targetCompletionDate, applicationId, interviewId });
                this.showToast('Preparation plan created', 'success');
            }

            this.closeModal('modalPlan');
            await this.loadDashboard();
            if (this.currentTab === 'plans') await this.loadPlans();
        } catch (err) {
            this.showToast('Failed to save plan: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // Tab 3: Practice Sessions
    // =========================================================================

    async loadPracticeSessions() {
        try {
            const [summary, page] = await Promise.all([
                interviewsPrepApi.getPracticeSummary(),
                interviewsPrepApi.listPracticeSessions()
            ]);

            this.renderPracticeSummary(summary);
            this.renderPracticeTable(page?.content || []);
        } catch (err) {
            console.error('[InterviewPrep] Load practice error:', err);
            this.showToast('Failed to load practice history: ' + err.message, 'error');
        }
    }

    renderPracticeSummary(summary) {
        const row = document.getElementById('practiceSummaryRow');
        if (!row || !summary) return;

        const countMap = summary.categoryCountMap || {};
        const cats = Object.keys(countMap);

        if (cats.length === 0) {
            row.innerHTML = '<span style="font-size:0.85rem; color:#64748B;">No practice categories recorded yet.</span>';
            return;
        }

        row.innerHTML = cats.map(c => `
            <div style="background:#FFFFFF; border:1px solid #E2E8F0; border-radius:8px; padding:10px 14px;">
                <div style="font-size:0.75rem; font-weight:700; color:#64748B; text-transform:uppercase;">${c.replace(/_/g, ' ')}</div>
                <div style="font-size:1.1rem; font-weight:800; color:#0F172A;">${countMap[c]} sessions</div>
            </div>
        `).join('');
    }

    renderPracticeTable(sessions) {
        const tbody = document.getElementById('practiceTableBody');
        if (!tbody) return;

        if (sessions.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align:center; padding:32px; color:#64748B;">
                        No practice sessions recorded yet. Click "+ Log Practice Session" to start tracking your drills.
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = sessions.map(s => `
            <tr>
                <td>${new Date(s.sessionDate).toLocaleDateString()}</td>
                <td><span class="prep-badge badge-normal">${s.practiceCategory.replace(/_/g, ' ')}</span></td>
                <td>
                    <strong>${escapeHtml(s.title)}</strong>
                    ${s.topicsPracticed ? `<div style="font-size:0.8rem; color:#64748B;">Topics: ${escapeHtml(s.topicsPracticed)}</div>` : ''}
                    ${s.personalReflection ? `<div style="font-size:0.8rem; color:#475569; font-style:italic;">Reflection: ${escapeHtml(s.personalReflection)}</div>` : ''}
                </td>
                <td><strong>${s.durationMinutes} min</strong></td>
                <td><span class="prep-badge badge-${s.selfReportedConfidence.toLowerCase()}">${s.selfReportedConfidence}</span></td>
                <td>
                    <button class="btn-prep btn-prep-outline btn-prep-sm" style="color:#EF4444; border-color:#FCA5A5;" onclick="window.candidatePrepApp.deletePracticeSession(${s.id})">Delete</button>
                </td>
            </tr>
        `).join('');
    }

    openPracticeModal(defaults = {}) {
        document.getElementById('formPractice').reset();
        if (defaults.interviewId) {
            // Can prefill context if needed
        }
        if (defaults.title) {
            document.getElementById('practiceTitleInput').value = defaults.title;
        }
        this.openModal('modalPractice');
    }

    async handleSavePractice(e) {
        e.preventDefault();
        const title = document.getElementById('practiceTitleInput').value;
        const practiceCategory = document.getElementById('practiceCategorySelect').value;
        const durationMinutes = Number(document.getElementById('practiceDurationInput').value);
        const topicsPracticed = document.getElementById('practiceTopicsInput').value;
        const personalReflection = document.getElementById('practiceReflectionInput').value;
        const selfReportedConfidence = document.getElementById('practiceConfidenceSelect').value;

        try {
            await interviewsPrepApi.logPracticeSession({
                title,
                practiceCategory,
                durationMinutes,
                topicsPracticed,
                personalReflection,
                selfReportedConfidence
            });
            this.closeModal('modalPractice');
            await this.loadDashboard();
            if (this.currentTab === 'practice') await this.loadPracticeSessions();
            this.showToast('Practice session logged!', 'success');
        } catch (err) {
            this.showToast('Failed to log practice session: ' + err.message, 'error');
        }
    }

    async deletePracticeSession(sessionId) {
        if (!confirm('Delete this practice log entry?')) return;
        try {
            await interviewsPrepApi.deletePracticeSession(sessionId);
            await this.loadDashboard();
            await this.loadPracticeSessions();
            this.showToast('Practice session deleted', 'success');
        } catch (err) {
            this.showToast('Failed to delete practice session: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // Tab 4: Resource Library
    // =========================================================================

    async loadResources() {
        const container = document.getElementById('resourcesContainer');
        if (!container) return;

        const category = document.getElementById('filterResourceCategory')?.value || '';
        const resourceType = document.getElementById('filterResourceType')?.value || '';
        const search = document.getElementById('searchResourceQuery')?.value || '';

        try {
            const page = await interviewsPrepApi.listResources(category, resourceType, search);
            const resources = page?.content || [];

            if (resources.length === 0) {
                container.innerHTML = `
                    <div class="prep-empty-state" style="grid-column: 1 / -1;">
                        <div class="prep-empty-icon">📚</div>
                        <div class="prep-empty-title">No Resources Found</div>
                        <p>Try refining your search terms or category filter.</p>
                    </div>
                `;
                return;
            }

            container.innerHTML = resources.map(r => this.renderResourceCardHtml(r)).join('');
        } catch (err) {
            console.error('[InterviewPrep] Load resources error:', err);
            this.showToast('Failed to load resources: ' + err.message, 'error');
        }
    }

    async toggleBookmark(resourceId, bookmark) {
        try {
            await interviewsPrepApi.bookmarkResource(resourceId, bookmark);
            if (this.currentTab === 'resources') await this.loadResources();
            else await this.loadDashboard();
            this.showToast(bookmark ? 'Guide bookmarked ★' : 'Bookmark removed', 'success');
        } catch (err) {
            this.showToast('Bookmarking requires a Pro subscription: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // Tab 5: Confidential Notes
    // =========================================================================

    async loadNotes() {
        const container = document.getElementById('notesContainer');
        if (!container) return;

        try {
            const notes = await interviewsPrepApi.listNotes();
            if (notes.length === 0) {
                container.innerHTML = `
                    <div class="prep-empty-state">
                        <div class="prep-empty-icon">📝</div>
                        <div class="prep-empty-title">No Confidential Notes Yet</div>
                        <p>Keep track of salary questions, recruiter observations, system architecture ideas, and personal talking points.</p>
                        <button class="btn-prep btn-prep-primary btn-prep-sm" style="margin-top:12px;" onclick="window.candidatePrepApp.openNoteModal()">+ New Note</button>
                    </div>
                `;
                return;
            }

            container.innerHTML = `
                <div style="display:grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap:16px;">
                    ${notes.map(n => `
                        <div style="background:#FFFFFF; border:1px solid #E2E8F0; border-radius:10px; padding:18px; display:flex; flex-direction:column; justify-content:space-between;">
                            <div>
                                <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:8px;">
                                    <h4 style="margin:0; font-size:1rem; font-weight:700; color:#0F172A;">${escapeHtml(n.title)}</h4>
                                    <span style="font-size:0.75rem; color:#94A3B8;">${new Date(n.updatedAt).toLocaleDateString()}</span>
                                </div>
                                <p style="font-size:0.86rem; color:#334155; line-height:1.5; white-space:pre-wrap; margin-bottom:14px;">${escapeHtml(n.content)}</p>
                            </div>
                            <div style="display:flex; justify-content:flex-end; gap:8px; border-top:1px solid #F1F5F9; padding-top:10px;">
                                <button class="btn-prep btn-prep-outline btn-prep-sm" onclick="window.candidatePrepApp.openNoteModal(${JSON.stringify(n).replace(/"/g, '&quot;')})">Edit</button>
                                <button class="btn-prep btn-prep-outline btn-prep-sm" style="color:#EF4444; border-color:#FCA5A5;" onclick="window.candidatePrepApp.deleteNote(${n.id})">Delete</button>
                            </div>
                        </div>
                    `).join('')}
                </div>
            `;
        } catch (err) {
            console.error('[InterviewPrep] Load notes error:', err);
            this.showToast('Failed to load notes: ' + err.message, 'error');
        }
    }

    openNoteModal(note = null) {
        document.getElementById('formNote').reset();
        document.getElementById('editNoteId').value = note ? note.id : '';
        document.getElementById('modalNoteTitle').textContent = note ? 'Edit Private Note' : 'Create Private Note';

        if (note) {
            document.getElementById('noteTitleInput').value = note.title || '';
            document.getElementById('noteContentInput').value = note.content || '';
        }

        this.openModal('modalNote');
    }

    async handleSaveNote(e) {
        e.preventDefault();
        const noteId = document.getElementById('editNoteId').value;
        const title = document.getElementById('noteTitleInput').value;
        const content = document.getElementById('noteContentInput').value;

        try {
            if (noteId) {
                await interviewsPrepApi.updateNote(Number(noteId), { title, content });
                this.showToast('Note updated', 'success');
            } else {
                await interviewsPrepApi.createNote({ title, content });
                this.showToast('Private note saved', 'success');
            }
            this.closeModal('modalNote');
            if (this.currentTab === 'notes') await this.loadNotes();
        } catch (err) {
            this.showToast('Failed to save note: ' + err.message, 'error');
        }
    }

    async deleteNote(noteId) {
        if (!confirm('Permanently delete this private note?')) return;
        try {
            await interviewsPrepApi.deleteNote(noteId);
            await this.loadNotes();
            this.showToast('Note deleted', 'success');
        } catch (err) {
            this.showToast('Failed to delete note: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // Templates
    // =========================================================================

    async openTemplateModal() {
        try {
            const templates = await interviewsPrepApi.listTemplates();
            const container = document.getElementById('templatesListContainer');
            document.getElementById('formApplyTemplate').style.display = 'none';
            container.style.display = 'block';

            container.innerHTML = templates.map(t => `
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:10px; padding:16px; margin-bottom:12px; display:flex; justify-content:space-between; align-items:center;">
                    <div>
                        <div style="display:flex; align-items:center; gap:8px; margin-bottom:4px;">
                            <span class="prep-badge badge-normal">${t.category}</span>
                            <strong style="color:#0F172A; font-size:1rem;">${escapeHtml(t.title)}</strong>
                        </div>
                        <p style="font-size:0.85rem; color:#64748B; margin:0;">${escapeHtml(t.description || '')}</p>
                    </div>
                    <button class="btn-prep btn-prep-primary btn-prep-sm" onclick="window.candidatePrepApp.selectTemplate(${t.id}, '${escapeHtml(t.title)}')">Use Template</button>
                </div>
            `).join('');

            this.openModal('modalTemplate');
        } catch (err) {
            this.showToast('Failed to load templates: ' + err.message, 'error');
        }
    }

    selectTemplate(templateId, title) {
        document.getElementById('templatesListContainer').style.display = 'none';
        const form = document.getElementById('formApplyTemplate');
        form.style.display = 'block';

        document.getElementById('selectedTemplateId').value = templateId;
        document.getElementById('customTemplatePlanTitle').value = `Plan: ${title}`;
    }

    async handleApplyTemplate(e) {
        e.preventDefault();
        const templateId = Number(document.getElementById('selectedTemplateId').value);
        const customTitle = document.getElementById('customTemplatePlanTitle').value;
        const appVal = document.getElementById('templateAppSelect').value;
        const applicationId = appVal ? Number(appVal) : null;
        const intVal = document.getElementById('templateInterviewSelect').value;
        const interviewId = intVal ? Number(intVal) : null;

        try {
            const plan = await interviewsPrepApi.applyTemplate({
                templateId,
                customTitle,
                applicationId,
                interviewId
            });

            this.closeModal('modalTemplate');
            await this.loadDashboard();
            this.showToast('Template applied! New preparation plan created.', 'success');
            await this.openPlanDetailModal(plan.id);
        } catch (err) {
            this.showToast('Failed to apply template: ' + err.message, 'error');
        }
    }

    // =========================================================================
    // Utilities & Toast
    // =========================================================================

    openModal(modalId) {
        document.getElementById(modalId)?.classList.add('open');
    }

    closeModal(modalId) {
        document.getElementById(modalId)?.classList.remove('open');
    }

    debounce(fn, ms) {
        clearTimeout(this.searchTimer);
        this.searchTimer = setTimeout(fn, ms);
    }

    showToast(message, type = 'info') {
        let toast = document.getElementById('prepToast');
        if (!toast) {
            toast = document.createElement('div');
            toast.id = 'prepToast';
            toast.style.position = 'fixed';
            toast.style.bottom = '24px';
            toast.style.right = '24px';
            toast.style.padding = '12px 20px';
            toast.style.borderRadius = '8px';
            toast.style.color = '#FFFFFF';
            toast.style.fontSize = '0.9rem';
            toast.style.fontWeight = '600';
            toast.style.zIndex = '9999';
            toast.style.boxShadow = '0 10px 15px -3px rgba(0,0,0,0.1)';
            toast.style.transition = 'all 0.3s ease';
            document.body.appendChild(toast);
        }

        toast.style.backgroundColor = type === 'success' ? '#10B981' : (type === 'error' ? '#EF4444' : '#2563EB');
        toast.textContent = message;
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0)';

        clearTimeout(this.toastTimer);
        this.toastTimer = setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transform = 'translateY(10px)';
        }, 3200);
    }
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

document.addEventListener('DOMContentLoaded', () => {
    window.candidatePrepApp = new InterviewPrepController();
});
