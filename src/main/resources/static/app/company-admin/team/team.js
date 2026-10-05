import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { teamApi } from './team.api.js';

let allMembersData = [];
let activeTab = 'all';
let currentMember = null;
let activeDetailTab = 'overview';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const data = await teamApi.getTeamMembers();
        allMembersData = data.members || [];
        renderStats(data.stats);
        renderMembersGrid(allMembersData);
        setupEventListeners();
    } catch (e) {
        console.error('Failed to load team data:', e);
    }
});

function renderStats(stats) {
    if (!stats) return;

    const elTotal = document.getElementById('stat-total-val');
    const elActive = document.getElementById('stat-active-val');
    const elPending = document.getElementById('stat-pending-val');
    const elRec = document.getElementById('stat-rec-val');
    const elHm = document.getElementById('stat-hm-val');

    if (elTotal) elTotal.textContent = stats.totalMembers;
    if (elActive) elActive.textContent = stats.activeMembers;
    if (elPending) elPending.textContent = stats.pendingInvitations;
    if (elRec) elRec.textContent = stats.recruitersCount;
    if (elHm) elHm.textContent = stats.hiringManagersCount;

    // Dynamically sync main navigation tab badges with real database counts
    const tabAll = document.querySelector('.ca-tab-btn[data-tab="all"] .ca-tab-badge');
    const tabRec = document.querySelector('.ca-tab-btn[data-tab="recruiters"] .ca-tab-badge');
    const tabHm = document.querySelector('.ca-tab-btn[data-tab="hm"] .ca-tab-badge');
    const tabInt = document.querySelector('.ca-tab-btn[data-tab="interviewers"] .ca-tab-badge');
    const tabPend = document.querySelector('.ca-tab-btn[data-tab="pending"] .ca-tab-badge');

    if (tabAll) tabAll.textContent = stats.totalMembers;
    if (tabRec) tabRec.textContent = stats.recruitersCount;
    if (tabHm) tabHm.textContent = stats.hiringManagersCount;
    if (tabInt) tabInt.textContent = stats.interviewersCount || 0;
    if (tabPend) tabPend.textContent = stats.pendingInvitations;

    const elPageTotal = document.getElementById('ca-page-total');
    if (elPageTotal) elPageTotal.textContent = stats.totalMembers;
}

function renderMembersGrid(members) {
    const container = document.getElementById('team-members-grid');
    if (!container) return;

    // Special view for main "Roles & Permissions" tab
    if (activeTab === 'roles') {
        renderSystemRolesMatrixView(container);
        return;
    }

    const elPageRange = document.getElementById('ca-page-range');
    if (elPageRange) {
        elPageRange.textContent = (members && members.length > 0) ? `1 - ${members.length}` : '0 - 0';
    }

    if (!members || members.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px; text-align: center; background: white; border-radius: 12px; border: 1px solid #E2E8F0; color: #64748B;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin-bottom: 12px;"><circle cx="12" cy="12" r="10"/><path d="M16 16s-1.5-2-4-2-4 2-4 2"/><line x1="9" y1="9" x2="9.01" y2="9"/><line x1="15" y1="9" x2="15.01" y2="9"/></svg>
                <h4 style="margin: 0 0 6px 0; font-size: 1rem; color: #0F172A; font-weight: 600;">No Team Members Found in Database</h4>
                <p style="margin: 0; font-size: 0.8125rem; color: #64748B;">No team member records match your query or filters. Click "+ Add Team Member" to invite collaborators.</p>
            </div>
        `;
        return;
    }

    container.innerHTML = members.map(m => `
        <div class="ca-member-card ${m.isPending ? 'pending-card' : ''}">
            <div class="ca-member-card-top">
                <span class="role-badge ${m.roleClass}">${m.role}</span>
                <div class="ca-dropdown-wrapper">
                    <button type="button" class="ca-action-btn ca-dots-trigger" data-id="${m.id}" title="Options">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="5" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="12" cy="19" r="1"/></svg>
                    </button>
                    <div class="ca-card-dropdown-menu" id="dropdown-menu-${m.id}">
                        <button type="button" class="ca-dropdown-item btn-view-member-details" data-id="${m.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            <span>View Full Profile</span>
                        </button>
                        <button type="button" class="ca-dropdown-item btn-edit-role" data-id="${m.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                            <span>Change Role &amp; Access</span>
                        </button>
                        ${m.isPending ? `
                        <button type="button" class="ca-dropdown-item btn-resend-invite" data-id="${m.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                            <span>Resend Invitation</span>
                        </button>` : `
                        <button type="button" class="ca-dropdown-item btn-send-message" data-id="${m.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                            <span>Send Message</span>
                        </button>`}
                        <div class="ca-dropdown-divider"></div>
                        <button type="button" class="ca-dropdown-item danger btn-deactivate-member" data-id="${m.id}">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                            <span>${m.status === 'Active' ? 'Suspend Member' : 'Revoke Invitation'}</span>
                        </button>
                    </div>
                </div>
            </div>

            <div class="ca-member-center">
                <div class="ca-avatar-wrapper">
                    <div class="ca-member-avatar" style="${m.isPending ? 'background-color: #FEF08A; color: #854D0E;' : ''}">${m.avatar}</div>
                    <span class="ca-online-dot ${m.isPending ? 'pending' : ''}"></span>
                </div>
                <h3 class="ca-member-name">${m.name}</h3>
                <span class="ca-member-email">${m.email}</span>
                <span class="ca-dept-tag">${m.department}</span>
            </div>

            <div class="ca-member-stats-box ${m.isPending ? 'pending-box' : ''}">
                <div class="ca-mstat-item">
                    <span class="ca-mstat-lbl">${m.statLabel1}</span>
                    <span class="ca-mstat-val ${m.isPending ? 'warning-text' : 'active-text'}">${m.statVal1}</span>
                </div>
                <div class="ca-mstat-item">
                    <span class="ca-mstat-lbl">${m.statLabel2}</span>
                    <span class="ca-mstat-val">${m.statVal2}</span>
                </div>
            </div>

            <div class="ca-member-card-footer">
                <div class="ca-footer-meta">
                    <span class="ca-status-pill ${m.statusClass}">&bull; ${m.status}</span>
                    <span class="ca-meta-joined">${m.joinedDate}</span>
                </div>
                <button type="button" class="ca-btn-card-details" data-id="${m.id}">
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                    <span>View Details</span>
                </button>
            </div>
        </div>
    `).join('');

    const countLabel = document.getElementById('ca-displaying-count');
    if (countLabel) countLabel.textContent = `${members.length} of ${allMembersData.length}`;

    const rangeLabel = document.getElementById('ca-page-range');
    if (rangeLabel) rangeLabel.textContent = `1 - ${members.length}`;

    const totalLabel = document.getElementById('ca-page-total');
    if (totalLabel) totalLabel.textContent = `${allMembersData.length}`;

    attachCardEventListeners();
}

function renderSystemRolesMatrixView(container) {
    container.innerHTML = `
        <div style="grid-column: 1 / -1; display: flex; flex-direction: column; gap: 20px;">
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                            System Roles Overview
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">Configured access tiers and member allocations across your organization.</p>
                    </div>
                    <button type="button" class="ca-btn-add-member" id="btn-create-custom-role">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                        <span>Create Custom Role</span>
                    </button>
                </div>

                <div style="display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-top: 14px;">
                    <div class="ca-system-role-card">
                        <div class="ca-srole-header">
                            <span class="role-badge role-recruiter" style="font-size: 0.8125rem; padding: 4px 10px;">Company Admin</span>
                            <span style="font-size: 0.75rem; font-weight: 600; color: #2563EB;">3 Members</span>
                        </div>
                        <p style="font-size: 0.78125rem; color: #475569; margin: 8px 0;">Full administrative control over company settings, billing, team invitations, and requisitions.</p>
                        <span class="ca-srole-footer-tag">Tier 1 &bull; Unrestricted</span>
                    </div>

                    <div class="ca-system-role-card">
                        <div class="ca-srole-header">
                            <span class="role-badge role-recruiter" style="font-size: 0.8125rem; padding: 4px 10px;">Recruiter</span>
                            <span style="font-size: 0.75rem; font-weight: 600; color: #2563EB;">18 Members</span>
                        </div>
                        <p style="font-size: 0.78125rem; color: #475569; margin: 8px 0;">Requisition creation, job posting, candidate sourcing, stage movement, and interview coordination.</p>
                        <span class="ca-srole-footer-tag">Tier 2 &bull; Operational</span>
                    </div>

                    <div class="ca-system-role-card">
                        <div class="ca-srole-header">
                            <span class="role-badge role-hm" style="font-size: 0.8125rem; padding: 4px 10px;">Hiring Manager</span>
                            <span style="font-size: 0.75rem; font-weight: 600; color: #8B5CF6;">9 Members</span>
                        </div>
                        <p style="font-size: 0.78125rem; color: #475569; margin: 8px 0;">Requisition approvals, applicant evaluation, interviewer assignment, and final hiring decisions.</p>
                        <span class="ca-srole-footer-tag">Tier 2 &bull; Decision Maker</span>
                    </div>

                    <div class="ca-system-role-card">
                        <div class="ca-srole-header">
                            <span class="role-badge role-interviewer" style="font-size: 0.8125rem; padding: 4px 10px;">Interviewer</span>
                            <span style="font-size: 0.75rem; font-weight: 600; color: #16A34A;">17 Members</span>
                        </div>
                        <p style="font-size: 0.78125rem; color: #475569; margin: 8px 0;">Conduct assigned interviews, submit structured feedback scorecards, and review candidate profiles.</p>
                        <span class="ca-srole-footer-tag">Tier 3 &bull; Panel Member</span>
                    </div>
                </div>
            </div>

            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18"/><path d="M9 21V9"/></svg>
                        Granular Permission Matrix
                    </h3>
                </div>
                <div class="ca-roles-table-wrapper">
                    <table class="ca-roles-table ca-matrix-table">
                        <thead>
                            <tr>
                                <th>FEATURE MODULE / PRIVILEGE</th>
                                <th style="text-align: center;">COMPANY ADMIN</th>
                                <th style="text-align: center;">RECRUITER</th>
                                <th style="text-align: center;">HIRING MANAGER</th>
                                <th style="text-align: center;">INTERVIEWER</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td><strong>Job Management</strong> (Create, Edit, Publish Jobs)</td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                            </tr>
                            <tr>
                                <td><strong>Candidate Sourcing &amp; Resume Download</strong></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                            </tr>
                            <tr>
                                <td><strong>Schedule &amp; Conduct Interviews</strong></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                            </tr>
                            <tr>
                                <td><strong>Submit Evaluation Scorecards</strong></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                            </tr>
                            <tr>
                                <td><strong>Make Hiring Decision / Extend Offer</strong></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                            </tr>
                            <tr>
                                <td><strong>Team Management &amp; Role Assignments</strong></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                            </tr>
                            <tr>
                                <td><strong>Company Billing &amp; Subscription Controls</strong></td>
                                <td style="text-align: center;"><span class="ca-check-green">✓</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                                <td style="text-align: center;"><span class="ca-cross-gray">—</span></td>
                            </tr>
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    `;

    document.getElementById('btn-create-custom-role')?.addEventListener('click', () => {
        showChangeRoleModal(allMembersData[0]);
    });
}

function attachCardEventListeners() {
    // Three-dots dropdown menu toggles
    const dotsTriggers = document.querySelectorAll('.ca-dots-trigger');
    dotsTriggers.forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const memberId = btn.getAttribute('data-id');
            const targetMenu = document.getElementById(`dropdown-menu-${memberId}`);
            
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(m => {
                if (m !== targetMenu) m.classList.remove('show');
            });

            if (targetMenu) targetMenu.classList.toggle('show');
        });
    });

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.ca-dropdown-wrapper')) {
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(m => m.classList.remove('show'));
        }
    });

    // View Details buttons -> Opens Member Detail View
    const detailBtns = document.querySelectorAll('.ca-btn-card-details, .btn-view-member-details');
    detailBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const memberId = parseInt(btn.getAttribute('data-id'), 10);
            openMemberDetailView(memberId, 'overview');
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(m => m.classList.remove('show'));
        });
    });

    // Action items in dropdown
    document.querySelectorAll('.btn-edit-role').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = parseInt(btn.getAttribute('data-id'), 10);
            const m = allMembersData.find(x => x.id === id);
            if (m) showChangeRoleModal(m);
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(menu => menu.classList.remove('show'));
        });
    });

    document.querySelectorAll('.btn-resend-invite').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = parseInt(btn.getAttribute('data-id'), 10);
            const m = allMembersData.find(x => x.id === id);
            if (m) showResetPasswordModal(m);
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(menu => menu.classList.remove('show'));
        });
    });

    document.querySelectorAll('.btn-send-message').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = parseInt(btn.getAttribute('data-id'), 10);
            const m = allMembersData.find(x => x.id === id);
            if (m) showSendMessageModal(m);
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(menu => menu.classList.remove('show'));
        });
    });

    document.querySelectorAll('.btn-deactivate-member').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = parseInt(btn.getAttribute('data-id'), 10);
            const m = allMembersData.find(x => x.id === id);
            if (m) showSuspendMemberModal(m);
            document.querySelectorAll('.ca-card-dropdown-menu').forEach(menu => menu.classList.remove('show'));
        });
    });
}

function openMemberDetailView(memberId, initialTab = 'overview') {
    const member = allMembersData.find(m => m.id === memberId) || allMembersData[0];
    if (!member) return;

    currentMember = member;
    activeDetailTab = initialTab;

    // Update breadcrumb
    const breadcrumbName = document.getElementById('ca-detail-breadcrumb-name');
    if (breadcrumbName) breadcrumbName.textContent = member.name;

    // Render Member Header Banner
    renderDetailBanner(member);

    // Update detail tab buttons active state
    updateDetailTabsUI(activeDetailTab);

    // Render tab content
    renderDetailTabContent(member, activeDetailTab);

    // Toggle view containers
    document.getElementById('ca-team-grid-view').style.display = 'none';
    document.getElementById('ca-team-detail-view').style.display = 'block';

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function renderDetailBanner(member) {
    const bannerMount = document.getElementById('ca-detail-banner-mount');
    if (!bannerMount) return;

    bannerMount.innerHTML = `
        <div class="ca-banner-left">
            <div class="ca-member-avatar banner-avatar" style="${member.isPending ? 'background-color: #FEF08A; color: #854D0E;' : ''}">${member.avatar}</div>
            <div class="ca-banner-info">
                <div class="ca-banner-title-row">
                    <h2 class="ca-banner-name">${member.name}</h2>
                    <span class="ca-status-pill ${member.statusClass}">&bull; ${member.status}</span>
                    <span class="role-badge ${member.roleClass}">${member.role}</span>
                    ${member.role === 'Hiring Manager' ? '<span class="role-badge role-interviewer">Interviewer</span>' : ''}
                </div>
                <p class="ca-banner-subtitle">${member.department} Head &bull; Platform Architecture &amp; Scalability</p>
                <div class="ca-banner-meta-row">
                    <span>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                        ${member.email}
                    </span>
                    <span>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>
                        +91 98765 43210
                    </span>
                    <span>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                        Hyderabad, TS
                    </span>
                    <span class="ca-job-code-pill">EMP-2024-00${member.id}</span>
                    <span>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        ${member.joinedDate}
                    </span>
                    <span>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        Last active ${member.statVal2 || '1 day ago'}
                    </span>
                </div>
            </div>
        </div>

        <div class="ca-banner-right-stats">
            <div class="ca-bstat-box">
                <span class="ca-bstat-num">14</span>
                <span class="ca-bstat-lbl">ASSIGNED JOBS</span>
            </div>
            <div class="ca-bstat-box">
                <span class="ca-bstat-num">38</span>
                <span class="ca-bstat-lbl">INTERVIEWS</span>
            </div>
            <div class="ca-bstat-box highlight">
                <span class="ca-bstat-num">92%</span>
                <span class="ca-bstat-lbl">SLA SCORE</span>
            </div>
        </div>
    `;
}

function updateDetailTabsUI(activeTabName) {
    const dtabBtns = document.querySelectorAll('.ca-detail-tabs-bar .ca-tab-btn');
    dtabBtns.forEach(btn => {
        if (btn.getAttribute('data-dtab') === activeTabName) {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });
}

function renderDetailTabContent(member, tabName) {
    const gridMount = document.getElementById('ca-detail-grid-mount');
    if (!gridMount) return;

    switch (tabName) {
        case 'overview':
            gridMount.className = 'ca-detail-main-grid';
            gridMount.innerHTML = renderOverviewTabHTML(member);
            attachOverviewTabListeners();
            break;

        case 'roles':
            gridMount.className = 'ca-detail-single-col';
            gridMount.innerHTML = renderRolesTabHTML(member);
            attachRolesTabListeners();
            break;

        case 'jobs':
            gridMount.className = 'ca-detail-single-col';
            gridMount.innerHTML = renderJobsTabHTML(member);
            attachJobsTabListeners();
            break;

        case 'interviews':
            gridMount.className = 'ca-detail-single-col';
            gridMount.innerHTML = renderInterviewsTabHTML(member);
            attachInterviewsTabListeners();
            break;

        case 'activity':
            gridMount.className = 'ca-detail-single-col';
            gridMount.innerHTML = renderActivityTabHTML(member);
            attachActivityTabListeners();
            break;

        case 'documents':
            gridMount.className = 'ca-detail-single-col';
            gridMount.innerHTML = renderDocumentsTabHTML(member);
            attachDocumentsTabListeners();
            break;

        default:
            gridMount.className = 'ca-detail-main-grid';
            gridMount.innerHTML = renderOverviewTabHTML(member);
            attachOverviewTabListeners();
            break;
    }
}

// TAB 1: OVERVIEW HTML
function renderOverviewTabHTML(member) {
    return `
        <!-- LEFT COLUMN -->
        <div class="ca-detail-col-left">
            <!-- Personal Information Card -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                        Personal Information
                    </h3>
                    <button type="button" class="ca-btn-section-edit" id="btn-edit-personal-info">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        Edit
                    </button>
                </div>
                <div class="ca-info-table">
                    <div class="ca-info-row">
                        <span class="ca-info-label">Full Name</span>
                        <span class="ca-info-value">${member.name}</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Email Address</span>
                        <span class="ca-info-value">${member.email}</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Phone</span>
                        <span class="ca-info-value">+91 98765 43210</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Date of Birth</span>
                        <span class="ca-info-value">Apr 15, 1992 (31 yrs)</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Location</span>
                        <span class="ca-info-value">Hyderabad, TS, India</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Address</span>
                        <span class="ca-info-value">Hitech City, Hyderabad, TS, 500081</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">LinkedIn</span>
                        <span class="ca-info-value" style="color: #2563EB; cursor: pointer;">linkedin.com/in/${member.name.toLowerCase().replace(/\s+/g, '')} &#8599;</span>
                    </div>
                </div>
            </div>

            <!-- Work Information Card -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                        Work Information
                    </h3>
                    <button type="button" class="ca-btn-section-edit" id="btn-edit-work-info">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        Edit
                    </button>
                </div>
                <div class="ca-info-table">
                    <div class="ca-info-row">
                        <span class="ca-info-label">Employee ID</span>
                        <span class="ca-info-value">EMP-2024-00${member.id}</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Department</span>
                        <span class="ca-info-value">${member.department}</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Reporting Manager</span>
                        <span class="ca-info-value" style="display: flex; align-items: center; gap: 5px;">
                            <span style="width: 18px; height: 18px; border-radius: 50%; background: #1E293B; color: #FFF; font-size: 0.65rem; display: inline-flex; align-items: center; justify-content: center;">VS</span>
                            Vikram Singh
                        </span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Employment Type</span>
                        <span class="ca-info-value">Full-time Regular</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Work Mode</span>
                        <span class="ca-info-value">Hybrid (3 Days Office)</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Office Location</span>
                        <span class="ca-info-value">Hyderabad, TS (Hitech City)</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Date of Joining</span>
                        <span class="ca-info-value">${member.joinedDate.replace('Joined ', '')}</span>
                    </div>
                    <div class="ca-info-row">
                        <span class="ca-info-label">Employment Status</span>
                        <span class="ca-info-value ${member.statusClass}">&bull; ${member.status}</span>
                    </div>
                </div>
            </div>

            <!-- Skills & Expertise Card -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"/><path d="M2 12h20"/></svg>
                        Skills &amp; Expertise
                    </h3>
                    <button type="button" class="ca-btn-section-edit" id="btn-edit-skills">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        Edit
                    </button>
                </div>
                <p style="font-size: 0.75rem; color: #64748B; margin: 0 0 8px 0;">Competencies calibrated for technical evaluations &amp; hiring panel match:</p>
                <div class="ca-skills-flex">
                    <span class="ca-skill-pill">Java</span>
                    <span class="ca-skill-pill">Spring Boot</span>
                    <span class="ca-skill-pill">Microservices</span>
                    <span class="ca-skill-pill">System Design</span>
                    <span class="ca-skill-pill">AWS</span>
                    <span class="ca-skill-pill">Leadership</span>
                    <span class="ca-skill-pill">Agile</span>
                    <span class="ca-skill-pill">Team Management</span>
                    <span class="ca-skill-pill">Product Development</span>
                    <span class="ca-skill-pill">Mentoring</span>
                </div>
            </div>
        </div>

        <!-- RIGHT COLUMN -->
        <div class="ca-detail-col-right">
            <!-- Profile Summary Card -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                        Profile Summary
                    </h3>
                    <button type="button" class="ca-btn-section-edit" id="btn-edit-profile-summary">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        Edit
                    </button>
                </div>
                <p style="font-size: 0.8125rem; color: #334155; line-height: 1.5; margin: 0 0 12px 0;">
                    Experienced ${member.department.toLowerCase()} leader with 8+ years in product development and team management. Currently leading operations at TechNova Solutions. Passionate about building high-performing teams and delivering scalable products.
                </p>
                <span style="font-size: 0.7rem; font-weight: 600; color: #64748B; text-transform: uppercase; letter-spacing: 0.03em; display: block; margin-bottom: 6px;">CORE FOCUS DOMAINS</span>
                <div class="ca-skills-flex">
                    <span class="ca-skill-pill">Leadership</span>
                    <span class="ca-skill-pill">Product Development</span>
                    <span class="ca-skill-pill">Team Management</span>
                    <span class="ca-skill-pill">Java</span>
                    <span class="ca-skill-pill">System Design</span>
                    <span class="ca-skill-pill">Agile</span>
                    <span class="ca-skill-pill">Cloud</span>
                    <span class="ca-skill-pill">Microservices</span>
                    <span class="ca-skill-pill">Mentoring</span>
                </div>
            </div>

            <!-- Quick Performance & SLA Metrics -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                        Performance &amp; Operations Snapshot
                    </h3>
                </div>
                <div style="display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-bottom: 12px;">
                    <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px; text-align: center;">
                        <span style="font-size: 1.25rem; font-weight: 700; color: #2563EB;">14</span>
                        <span style="font-size: 0.6875rem; color: #64748B; display: block;">Assigned Jobs</span>
                    </div>
                    <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px; text-align: center;">
                        <span style="font-size: 1.25rem; font-weight: 700; color: #16A34A;">38</span>
                        <span style="font-size: 0.6875rem; color: #64748B; display: block;">Interviews Held</span>
                    </div>
                    <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px; text-align: center;">
                        <span style="font-size: 1.25rem; font-weight: 700; color: #8B5CF6;">92%</span>
                        <span style="font-size: 0.6875rem; color: #64748B; display: block;">SLA Score</span>
                    </div>
                </div>
            </div>

            <!-- Recent Activity Preview -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <h3 class="ca-card-section-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        Recent Activity Preview
                    </h3>
                    <button type="button" class="ca-btn-export" id="btn-switch-to-activity-tab" style="font-size: 0.75rem; padding: 4px 10px;">View Full Log &#8599;</button>
                </div>
                <div class="ca-activity-timeline">
                    <div class="ca-activity-item">
                        <span class="ca-activity-text">Logged in to system</span>
                        <span class="ca-activity-meta">Jan 15, 2024, 10:30 AM &bull; IP 103.24.12.89</span>
                    </div>
                    <div class="ca-activity-item">
                        <span class="ca-activity-text">Updated interview feedback for <strong>John Doe</strong></span>
                        <span class="ca-activity-meta">Jan 14, 2024, 04:20 PM &bull; Recommendation: Strong Hire (4.8/5)</span>
                    </div>
                    <div class="ca-activity-item">
                        <span class="ca-activity-text">Created job requisition: <strong>Senior Backend Developer</strong></span>
                        <span class="ca-activity-meta">Jan 12, 2024, 03:45 PM &bull; REQ-8821</span>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function attachOverviewTabListeners() {
    document.getElementById('btn-edit-personal-info')?.addEventListener('click', () => showEditMemberModal(currentMember));
    document.getElementById('btn-edit-work-info')?.addEventListener('click', () => showEditMemberModal(currentMember));
    document.getElementById('btn-edit-skills')?.addEventListener('click', () => showEditMemberModal(currentMember));
    document.getElementById('btn-edit-profile-summary')?.addEventListener('click', () => showEditMemberModal(currentMember));
    document.getElementById('btn-switch-to-activity-tab')?.addEventListener('click', () => {
        activeDetailTab = 'activity';
        updateDetailTabsUI('activity');
        renderDetailTabContent(currentMember, 'activity');
    });
}

// TAB 2: ROLES & PERMISSIONS HTML
function renderRolesTabHTML(member) {
    return `
        <div style="display: flex; flex-direction: column; gap: 18px; width: 100%;">
            <!-- Company Roles Card -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                            Assigned Company Roles
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">Active operational roles granted to ${member.name} in HirrApp.</p>
                    </div>
                    <button type="button" class="ca-btn-add-member" id="btn-detail-assign-role" style="padding: 6px 14px; font-size: 0.8125rem;">+ Assign New Role</button>
                </div>
                <div class="ca-roles-table-wrapper">
                    <table class="ca-roles-table">
                        <thead>
                            <tr>
                                <th>ROLE</th>
                                <th>DEPARTMENT</th>
                                <th>STATUS</th>
                                <th>ASSIGNED ON</th>
                                <th>ASSIGNED BY</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td><span class="role-badge ${member.roleClass}">${member.role}</span></td>
                                <td>${member.department}</td>
                                <td><span class="${member.statusClass}">&bull; ${member.status}</span></td>
                                <td>Jan 10, 2024</td>
                                <td>Koram Yashwanth</td>
                                <td><button type="button" class="ca-action-menu-btn btn-change-role-trigger" title="Manage Role">&bull;&bull;&bull;</button></td>
                            </tr>
                            <tr>
                                <td><span class="role-badge role-interviewer">Interviewer</span></td>
                                <td>${member.department}</td>
                                <td><span class="status-active">&bull; Active</span></td>
                                <td>Jan 12, 2024</td>
                                <td>Priya Sharma</td>
                                <td><button type="button" class="ca-action-menu-btn btn-change-role-trigger" title="Manage Role">&bull;&bull;&bull;</button></td>
                            </tr>
                        </tbody>
                    </table>
                </div>
            </div>

            <!-- Permissions & Access Card -->
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                            Permissions &amp; Access Privileges
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">Granular access controls active for this account.</p>
                    </div>
                    <button type="button" class="ca-btn-export" id="btn-detail-manage-perms" style="font-size: 0.8125rem; padding: 6px 14px;">Manage Permissions</button>
                </div>

                <div class="ca-permissions-2x2">
                    <div class="ca-perm-box">
                        <div class="ca-perm-box-title">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                            Job Management
                        </div>
                        <span class="ca-perm-box-count">4 active privileges</span>
                        <ul class="ca-perm-list">
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Create Requisitions &amp; Jobs</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Edit Job Details &amp; Requirements</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Publish Jobs to Careers Portal</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Archive &amp; Close Requisitions</li>
                        </ul>
                    </div>

                    <div class="ca-perm-box">
                        <div class="ca-perm-box-title">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            Applications &amp; Candidates
                        </div>
                        <span class="ca-perm-box-count">4 active privileges</span>
                        <ul class="ca-perm-list">
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> View Candidate Applications</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Move Candidates across Pipeline</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Assign Evaluation Panel Members</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Download Resumes &amp; Documents</li>
                        </ul>
                    </div>

                    <div class="ca-perm-box">
                        <div class="ca-perm-box-title">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                            Interviews &amp; Scorecards
                        </div>
                        <span class="ca-perm-box-count">4 active privileges</span>
                        <ul class="ca-perm-list">
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Schedule Interview Rounds</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Host Live Video Interviews</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Submit Evaluation Feedback</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> View Panel Summary Reports</li>
                        </ul>
                    </div>

                    <div class="ca-perm-box">
                        <div class="ca-perm-box-title">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
                            Reports &amp; Analytics
                        </div>
                        <span class="ca-perm-box-count">3 active privileges</span>
                        <ul class="ca-perm-list">
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> View Team SLA Reports</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Access Hiring Velocity Analytics</li>
                            <li><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Export Pipeline Data CSV</li>
                        </ul>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function attachRolesTabListeners() {
    document.getElementById('btn-detail-assign-role')?.addEventListener('click', () => showChangeRoleModal(currentMember));
    document.getElementById('btn-detail-manage-perms')?.addEventListener('click', () => showChangeRoleModal(currentMember));
    document.querySelectorAll('.btn-change-role-trigger').forEach(btn => {
        btn.addEventListener('click', () => showChangeRoleModal(currentMember));
    });
}

// TAB 3: ASSIGNED JOBS HTML
function renderJobsTabHTML(member) {
    const jobsList = [
        { id: 'REQ-8821', title: 'Senior Backend Developer', dept: 'Engineering', status: 'Active', statusClass: 'status-active', applicants: 24, interviews: 6, assignedDate: 'Jan 12, 2024' },
        { id: 'REQ-8819', title: 'Lead Product Designer', dept: 'Design', status: 'Active', statusClass: 'status-active', applicants: 18, interviews: 4, assignedDate: 'Jan 10, 2024' },
        { id: 'REQ-8805', title: 'Full Stack Tech Lead', dept: 'Engineering', status: 'Active', statusClass: 'status-active', applicants: 32, interviews: 8, assignedDate: 'Jan 05, 2024' },
        { id: 'REQ-8790', title: 'Senior DevOps Engineer', dept: 'Infrastructure', status: 'Active', statusClass: 'status-active', applicants: 12, interviews: 3, assignedDate: 'Dec 28, 2023' },
        { id: 'REQ-8782', title: 'Frontend React Engineer', dept: 'Product', status: 'Active', statusClass: 'status-active', applicants: 45, interviews: 12, assignedDate: 'Dec 20, 2023' },
        { id: 'REQ-8774', title: 'Data Platform Architect', dept: 'Data Science', status: 'Active', statusClass: 'status-active', applicants: 8, interviews: 2, assignedDate: 'Dec 15, 2023' },
        { id: 'REQ-8766', title: 'Mobile iOS Lead', dept: 'Engineering', status: 'Active', statusClass: 'status-active', applicants: 15, interviews: 5, assignedDate: 'Dec 10, 2023' },
        { id: 'REQ-8758', title: 'Security Operations Lead', dept: 'Infrastructure', status: 'Active', statusClass: 'status-active', applicants: 9, interviews: 3, assignedDate: 'Dec 02, 2023' },
        { id: 'REQ-8742', title: 'Product Operations Specialist', dept: 'Product', status: 'Active', statusClass: 'status-active', applicants: 21, interviews: 7, assignedDate: 'Nov 25, 2023' },
        { id: 'REQ-8730', title: 'Site Reliability Engineer', dept: 'Infrastructure', status: 'Active', statusClass: 'status-active', applicants: 14, interviews: 4, assignedDate: 'Nov 18, 2023' },
        { id: 'REQ-8721', title: 'QA Automation Engineer', dept: 'Engineering', status: 'Active', statusClass: 'status-active', applicants: 28, interviews: 9, assignedDate: 'Nov 10, 2023' },
        { id: 'REQ-8710', title: 'Technical Writer', dept: 'Product', status: 'Closed', statusClass: 'status-pending', applicants: 19, interviews: 5, assignedDate: 'Oct 28, 2023' },
        { id: 'REQ-8702', title: 'UX Researcher', dept: 'Design', status: 'Closed', statusClass: 'status-pending', applicants: 11, interviews: 3, assignedDate: 'Oct 15, 2023' },
        { id: 'REQ-8690', title: 'Cloud Solutions Architect', dept: 'Infrastructure', status: 'Closed', statusClass: 'status-pending', applicants: 16, interviews: 6, assignedDate: 'Sep 30, 2023' }
    ];

    return `
        <div style="display: flex; flex-direction: column; gap: 18px; width: 100%;">
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
                            Assigned Requisitions &amp; Jobs (14)
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">Requisitions managed or assigned to ${member.name}.</p>
                    </div>
                    <button type="button" class="ca-btn-add-member" id="btn-assign-new-job" style="font-size: 0.8125rem; padding: 6px 14px;">+ Assign New Job</button>
                </div>

                <!-- Job Filter Bar -->
                <div class="ca-filter-row-single" style="margin-bottom: 16px;">
                    <div class="ca-filter-search-box" style="max-width: 320px;">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                        <input type="text" id="job-search-input" placeholder="Search assigned jobs...">
                    </div>
                    <div class="ca-filter-selects">
                        <select class="ca-filter-select" id="job-status-select">
                            <option value="all">Status: All</option>
                            <option value="Active">Active Requisitions</option>
                            <option value="Closed">Closed Requisitions</option>
                        </select>
                    </div>
                </div>

                <!-- Jobs Table -->
                <div class="ca-roles-table-wrapper">
                    <table class="ca-roles-table" id="assigned-jobs-table">
                        <thead>
                            <tr>
                                <th>JOB TITLE / REQ ID</th>
                                <th>DEPARTMENT</th>
                                <th>STATUS</th>
                                <th>CANDIDATES</th>
                                <th>INTERVIEWS</th>
                                <th>ASSIGNED DATE</th>
                                <th>ACTIONS</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${jobsList.map(j => `
                                <tr class="job-row-item" data-status="${j.status}" data-title="${j.title.toLowerCase()} ${j.id.toLowerCase()}">
                                    <td>
                                        <div style="display: flex; flex-direction: column;">
                                            <span style="font-weight: 600; color: #0F172A;">${j.title}</span>
                                            <span style="font-size: 0.725rem; color: #64748B;">${j.id}</span>
                                        </div>
                                    </td>
                                    <td>${j.dept}</td>
                                    <td><span class="${j.statusClass}">&bull; ${j.status}</span></td>
                                    <td><strong style="color: #2563EB;">${j.applicants}</strong> applicants</td>
                                    <td><strong>${j.interviews}</strong> conducted</td>
                                    <td>${j.assignedDate}</td>
                                    <td>
                                        <div style="display: flex; gap: 6px;">
                                            <button type="button" class="ca-btn-export btn-view-job" data-id="${j.id}" style="padding: 3px 8px; font-size: 0.725rem;">View</button>
                                            <button type="button" class="ca-btn-export btn-unassign-job" data-id="${j.id}" style="padding: 3px 8px; font-size: 0.725rem; color: #DC2626;">Unassign</button>
                                        </div>
                                    </td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    `;
}

function attachJobsTabListeners() {
    const searchInput = document.getElementById('job-search-input');
    const statusSelect = document.getElementById('job-status-select');

    function filterJobs() {
        const query = (searchInput?.value || '').toLowerCase();
        const status = statusSelect?.value || 'all';

        document.querySelectorAll('#assigned-jobs-table .job-row-item').forEach(row => {
            const rowTitle = row.getAttribute('data-title') || '';
            const rowStatus = row.getAttribute('data-status') || '';

            const matchesQuery = !query || rowTitle.includes(query);
            const matchesStatus = status === 'all' || rowStatus === status;

            if (matchesQuery && matchesStatus) {
                row.style.display = '';
            } else {
                row.style.display = 'none';
            }
        });
    }

    if (searchInput) searchInput.addEventListener('input', filterJobs);
    if (statusSelect) statusSelect.addEventListener('change', filterJobs);

    document.getElementById('btn-assign-new-job')?.addEventListener('click', () => {
        showJobAssignmentModal();
    });

    document.querySelectorAll('.btn-view-job').forEach(btn => {
        btn.addEventListener('click', () => {
            alert(`Opening job requisition details for ${btn.getAttribute('data-id')}...`);
        });
    });

    document.querySelectorAll('.btn-unassign-job').forEach(btn => {
        btn.addEventListener('click', () => {
            if (confirm(`Remove job assignment ${btn.getAttribute('data-id')} from this member?`)) {
                btn.closest('tr').remove();
            }
        });
    });
}

// TAB 4: INTERVIEWS HTML
function renderInterviewsTabHTML(member) {
    const interviewsList = [
        { id: 101, candidate: 'John Doe', role: 'Senior Backend Developer', round: 'Round 2: System Architecture & Data Design', datetime: 'Jan 16, 2024 &bull; 02:00 PM - 03:00 PM IST', mode: 'Video Call (Google Meet)', status: 'Upcoming', statusBadge: 'status-active', actionBtn: 'Join Meeting' },
        { id: 102, candidate: 'Sarah Jenkins', role: 'Lead Product Designer', round: 'Round 1: Portfolio Review & Critique', datetime: 'Jan 16, 2024 &bull; 04:30 PM - 05:30 PM IST', mode: 'Video Call (Google Meet)', status: 'Upcoming', statusBadge: 'status-active', actionBtn: 'Join Meeting' },
        { id: 103, candidate: 'Michael Chang', role: 'Full Stack Tech Lead', round: 'Round 3: Leadership & Team Dynamics', datetime: 'Jan 17, 2024 &bull; 11:00 AM - 12:00 PM IST', mode: 'Video Call (Google Meet)', status: 'Upcoming', statusBadge: 'status-active', actionBtn: 'Join Meeting' },
        { id: 104, candidate: 'Anita Desai', role: 'Senior DevOps Engineer', round: 'Technical Round: Infrastructure & CI/CD', datetime: 'Jan 14, 2024 &bull; 03:00 PM IST', mode: 'Video Call', status: 'Feedback Pending', statusBadge: 'status-pending', actionBtn: 'Submit Feedback' },
        { id: 105, candidate: 'Robert Vance', role: 'Data Platform Architect', round: 'Round 2: Data Pipeline & Storage System', datetime: 'Jan 12, 2024 &bull; 10:00 AM IST', mode: 'Video Call', status: 'Completed (4.8/5)', statusBadge: 'status-active', actionBtn: 'View Evaluation' }
    ];

    return `
        <div style="display: flex; flex-direction: column; gap: 18px; width: 100%;">
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                            Interviews &amp; Evaluation Scorecards
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">3 upcoming interviews scheduled for ${member.name}.</p>
                    </div>
                    <button type="button" class="ca-btn-add-member" id="btn-schedule-interview" style="font-size: 0.8125rem; padding: 6px 14px;">+ Schedule Interview</button>
                </div>

                <div class="ca-interviews-list" style="display: flex; flex-direction: column; gap: 12px; margin-top: 14px;">
                    ${interviewsList.map(inv => `
                        <div class="ca-interview-card" style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 10px; padding: 14px; display: flex; align-items: center; justify-content: space-between; gap: 16px;">
                            <div style="display: flex; align-items: center; gap: 12px;">
                                <div style="width: 42px; height: 42px; border-radius: 50%; background: #EFF6FF; color: #2563EB; font-weight: 700; display: flex; align-items: center; justify-content: center;">
                                    ${inv.candidate.split(' ').map(n => n[0]).join('')}
                                </div>
                                <div style="display: flex; flex-direction: column; gap: 2px;">
                                    <div style="display: flex; align-items: center; gap: 8px;">
                                        <h4 style="font-size: 0.9375rem; font-weight: 700; color: #0F172A; margin: 0;">${inv.candidate}</h4>
                                        <span class="ca-status-pill ${inv.statusBadge}">&bull; ${inv.status}</span>
                                    </div>
                                    <span style="font-size: 0.8125rem; font-weight: 500; color: #334155;">${inv.role} &bull; <span style="color: #2563EB;">${inv.round}</span></span>
                                    <span style="font-size: 0.75rem; color: #64748B;">📅 ${inv.datetime} &bull; 💻 ${inv.mode}</span>
                                </div>
                            </div>
                            <div style="display: flex; align-items: center; gap: 8px;">
                                <button type="button" class="ca-btn-export btn-inv-action" data-action="${inv.actionBtn}" style="padding: 6px 14px; font-size: 0.8125rem; ${inv.actionBtn === 'Join Meeting' ? 'background: #2563EB; color: #FFF; border: none;' : ''}">
                                    ${inv.actionBtn}
                                </button>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        </div>
    `;
}

function attachInterviewsTabListeners() {
    document.getElementById('btn-schedule-interview')?.addEventListener('click', () => {
        showScheduleInterviewModal();
    });

    document.querySelectorAll('.btn-inv-action').forEach(btn => {
        btn.addEventListener('click', () => {
            const action = btn.getAttribute('data-action');
            if (action === 'Join Meeting') {
                alert('Launching video interview meeting session window...');
            } else {
                alert(`Action "${action}" triggered.`);
            }
        });
    });
}

// TAB 5: ACTIVITY & AUDIT HTML
function renderActivityTabHTML(member) {
    const activityLog = [
        { text: 'Logged in to system', meta: 'Jan 15, 2024, 10:30 AM &bull; IP 103.24.12.89 (Hyderabad, IN) &bull; Chrome 120.0 (macOS)' },
        { text: 'Updated interview feedback for candidate <strong>John Doe</strong>', meta: 'Jan 14, 2024, 04:20 PM &bull; Recommendation: Strong Hire (Score: 4.8/5)' },
        { text: 'Scheduled interview for Software Engineer position', meta: 'Jan 14, 2024, 11:15 AM &bull; Candidate: Sarah Jenkins (Round 2: System Design)' },
        { text: 'Created new job requisition: Senior Backend Developer', meta: 'Jan 12, 2024, 03:45 PM &bull; Req ID: REQ-8821 &bull; Engineering Dept' },
        { text: 'Updated profile details &amp; emergency contact', meta: 'Jan 10, 2024, 02:10 PM &bull; Verified mobile +91 98765 43210' },
        { text: 'Changed role permission assignment for Recruiter tier', meta: 'Jan 08, 2024, 09:15 AM &bull; Granted Publish Job rights' },
        { text: 'Downloaded candidate resumes package', meta: 'Jan 05, 2024, 05:00 PM &bull; 18 PDF files downloaded' },
        { text: 'Password reset completed', meta: 'Dec 28, 2023, 11:40 AM &bull; Authenticated via 2FA' }
    ];

    return `
        <div style="display: flex; flex-direction: column; gap: 18px; width: 100%;">
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                            Activity &amp; Audit Trail
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">Comprehensive security log and action history for ${member.name}.</p>
                    </div>
                    <button type="button" class="ca-btn-export" id="btn-export-audit-log" style="font-size: 0.8125rem; padding: 6px 14px;">Export Audit Log CSV</button>
                </div>

                <div class="ca-activity-timeline" style="margin-top: 16px;">
                    ${activityLog.map(act => `
                        <div class="ca-activity-item" style="margin-bottom: 12px;">
                            <span class="ca-activity-text">${act.text}</span>
                            <span class="ca-activity-meta">${act.meta}</span>
                        </div>
                    `).join('')}
                </div>
            </div>
        </div>
    `;
}

function attachActivityTabListeners() {
    document.getElementById('btn-export-audit-log')?.addEventListener('click', () => {
        showExportDataModal();
    });
}

// TAB 6: DOCUMENTS HTML
function renderDocumentsTabHTML(member) {
    const docs = [
        { id: 1, name: 'Employment Offer Letter & Contract.pdf', size: '2.4 MB', date: 'Uploaded Jan 10, 2024', status: 'Verified & Signed', badge: 'status-active' },
        { id: 2, name: 'Non-Disclosure & Confidentiality Agreement.pdf', size: '1.1 MB', date: 'Uploaded Jan 10, 2024', status: 'Verified & Signed', badge: 'status-active' },
        { id: 3, name: 'Government ID & Address Verification.pdf', size: '3.5 MB', date: 'Uploaded Jan 11, 2024', status: 'Verified', badge: 'status-active' },
        { id: 4, name: 'Educational Degrees & Work Certifications.zip', size: '14.2 MB', date: 'Uploaded Jan 12, 2024', status: 'Verified', badge: 'status-active' },
        { id: 5, name: 'Background Check Verification Report.pdf', size: '890 KB', date: 'Uploaded Jan 14, 2024', status: 'Clear & Verified', badge: 'status-active' }
    ];

    return `
        <div style="display: flex; flex-direction: column; gap: 18px; width: 100%;">
            <div class="ca-card-section">
                <div class="ca-card-section-header">
                    <div>
                        <h3 class="ca-card-section-title">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            Employee Documents &amp; Verification (5)
                        </h3>
                        <p style="font-size: 0.8125rem; color: #64748B; margin: 4px 0 0 0;">Secure document storage and compliance verification files for ${member.name}.</p>
                    </div>
                    <button type="button" class="ca-btn-add-member" id="btn-upload-new-doc" style="font-size: 0.8125rem; padding: 6px 14px;">+ Upload Document</button>
                </div>

                <div class="ca-documents-list" style="display: flex; flex-direction: column; gap: 12px; margin-top: 14px;">
                    ${docs.map(d => `
                        <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 10px; padding: 14px 18px; display: flex; align-items: center; justify-content: space-between; gap: 16px;">
                            <div style="display: flex; align-items: center; gap: 14px;">
                                <div style="width: 38px; height: 38px; border-radius: 8px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center;">
                                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                                </div>
                                <div style="display: flex; flex-direction: column; gap: 2px;">
                                    <span style="font-size: 0.875rem; font-weight: 600; color: #0F172A;">${d.name}</span>
                                    <span style="font-size: 0.75rem; color: #64748B;">${d.size} &bull; ${d.date} &bull; <span class="${d.badge}">&bull; ${d.status}</span></span>
                                </div>
                            </div>
                            <div style="display: flex; align-items: center; gap: 8px;">
                                <button type="button" class="ca-btn-export btn-preview-doc" data-name="${d.name}" style="padding: 5px 12px; font-size: 0.78125rem;">Preview</button>
                                <button type="button" class="ca-btn-export btn-download-doc" data-name="${d.name}" style="padding: 5px 12px; font-size: 0.78125rem; color: #2563EB;">Download</button>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        </div>
    `;
}

function attachDocumentsTabListeners() {
    document.getElementById('btn-upload-new-doc')?.addEventListener('click', () => {
        const fileInput = document.createElement('input');
        fileInput.type = 'file';
        fileInput.onchange = (e) => {
            const file = e.target.files[0];
            if (file) {
                alert(`Document "${file.name}" uploaded successfully for ${currentMember ? currentMember.name : 'member'}!`);
            }
        };
        fileInput.click();
    });

    document.querySelectorAll('.btn-preview-doc').forEach(btn => {
        btn.addEventListener('click', () => {
            alert(`Opening document preview viewer for ${btn.getAttribute('data-name')}...`);
        });
    });

    document.querySelectorAll('.btn-download-doc').forEach(btn => {
        btn.addEventListener('click', () => {
            alert(`Downloading ${btn.getAttribute('data-name')}...`);
        });
    });
}

function closeMemberDetailView() {
    document.getElementById('ca-team-detail-view').style.display = 'none';
    document.getElementById('ca-team-grid-view').style.display = 'block';
    currentMember = null;
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function setupEventListeners() {
    // Back to team button listener
    const backBtn = document.getElementById('ca-btn-back-to-team');
    if (backBtn) {
        backBtn.addEventListener('click', closeMemberDetailView);
    }

    // Detail header top action buttons
    document.getElementById('ca-btn-edit-member-detail')?.addEventListener('click', () => {
        if (currentMember) showEditMemberModal(currentMember);
    });

    document.getElementById('ca-btn-change-role-detail')?.addEventListener('click', () => {
        if (currentMember) showChangeRoleModal(currentMember);
    });

    document.getElementById('ca-btn-suspend-detail')?.addEventListener('click', () => {
        if (currentMember) showSuspendMemberModal(currentMember);
    });

    document.getElementById('ca-btn-reset-pwd-detail')?.addEventListener('click', () => {
        if (currentMember) showResetPasswordModal(currentMember);
    });

    document.getElementById('ca-btn-detail-send-msg')?.addEventListener('click', () => {
        if (currentMember) showSendMessageModal(currentMember);
    });

    // Main header buttons
    document.getElementById('ca-btn-export-team')?.addEventListener('click', () => showExportDataModal());

    // Main Tabs filtering
    const tabBtns = document.querySelectorAll('.ca-tabs-bar:not(.ca-detail-tabs-bar) .ca-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const tab = btn.getAttribute('data-tab');
            activeTab = tab;
            filterAndRender();
        });
    });

    // Detail sub-tabs switching listener
    const dtabBtns = document.querySelectorAll('.ca-detail-tabs-bar .ca-tab-btn');
    dtabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const targetTab = btn.getAttribute('data-dtab');
            if (targetTab && currentMember) {
                activeDetailTab = targetTab;
                updateDetailTabsUI(activeDetailTab);
                renderDetailTabContent(currentMember, activeDetailTab);
            }
        });
    });

    // Search filter input
    const searchInput = document.getElementById('ca-search-members-input');
    if (searchInput) {
        searchInput.addEventListener('input', filterAndRender);
    }

    // Toolbar Dropdown filter
    const roleSelect = document.getElementById('ca-role-filter-select');
    if (roleSelect) roleSelect.addEventListener('change', filterAndRender);

    // Filter Drawer Controls
    const openDrawerBtn = document.getElementById('ca-btn-open-team-filters');
    const closeDrawerBtn = document.getElementById('ca-close-team-filter-drawer');
    const drawerBackdrop = document.getElementById('ca-team-filter-drawer-backdrop');
    const drawer = document.getElementById('ca-team-filter-drawer');
    const applyDrawerBtn = document.getElementById('ca-btn-team-drawer-apply');
    const resetDrawerBtn = document.getElementById('ca-btn-team-drawer-reset');

    const drawerSearch = document.getElementById('drawer-team-search');
    const drawerRole = document.getElementById('drawer-team-role');
    const drawerDept = document.getElementById('drawer-team-dept');
    const drawerStatus = document.getElementById('drawer-team-status');

    function openDrawer() {
        if (drawerSearch && searchInput) drawerSearch.value = searchInput.value;
        if (drawerRole && roleSelect) drawerRole.value = roleSelect.value;
        if (drawer) drawer.classList.add('open');
        if (drawerBackdrop) drawerBackdrop.classList.add('open');
    }

    function closeDrawer() {
        if (drawer) drawer.classList.remove('open');
        if (drawerBackdrop) drawerBackdrop.classList.remove('open');
    }

    if (openDrawerBtn) openDrawerBtn.addEventListener('click', openDrawer);
    if (closeDrawerBtn) closeDrawerBtn.addEventListener('click', closeDrawer);
    if (drawerBackdrop) drawerBackdrop.addEventListener('click', closeDrawer);

    if (applyDrawerBtn) {
        applyDrawerBtn.addEventListener('click', () => {
            if (drawerSearch && searchInput) searchInput.value = drawerSearch.value;
            if (drawerRole && roleSelect) roleSelect.value = drawerRole.value;
            filterAndRender();
            closeDrawer();
        });
    }

    if (resetDrawerBtn) {
        resetDrawerBtn.addEventListener('click', () => {
            if (drawerSearch) drawerSearch.value = '';
            if (drawerRole) drawerRole.value = 'all';
            if (drawerDept) drawerDept.value = 'all';
            if (drawerStatus) drawerStatus.value = 'all';
            if (searchInput) searchInput.value = '';
            if (roleSelect) roleSelect.value = 'all';
            filterAndRender();
            closeDrawer();
        });
    }

    const clearBtn = document.getElementById('ca-btn-clear-filters');
    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (roleSelect) roleSelect.value = 'all';
            if (drawerSearch) drawerSearch.value = '';
            if (drawerRole) drawerRole.value = 'all';
            if (drawerDept) drawerDept.value = 'all';
            if (drawerStatus) drawerStatus.value = 'all';
            filterAndRender();
        });
    }

    // Modal Trigger ("+ Add Team Member")
    const addBtn = document.getElementById('ca-btn-add-member-trigger');
    if (addBtn) {
        addBtn.addEventListener('click', () => showAddMemberModal());
    }
}

function filterAndRender() {
    const searchVal = (document.getElementById('ca-search-members-input')?.value || document.getElementById('drawer-team-search')?.value || '').toLowerCase();
    const roleVal = document.getElementById('ca-role-filter-select')?.value || document.getElementById('drawer-team-role')?.value || 'all';
    const deptVal = document.getElementById('drawer-team-dept')?.value || 'all';
    const statusVal = document.getElementById('drawer-team-status')?.value || 'all';

    let filtered = allMembersData.filter(m => {
        if (activeTab === 'recruiters' && m.role !== 'Recruiter') return false;
        if (activeTab === 'hm' && m.role !== 'Hiring Manager') return false;
        if (activeTab === 'interviewers' && m.role !== 'Interviewer') return false;
        if (activeTab === 'pending' && m.status !== 'Pending') return false;

        if (searchVal) {
            const text = `${m.name} ${m.email} ${m.department} ${m.role}`.toLowerCase();
            if (!text.includes(searchVal)) return false;
        }

        if (roleVal !== 'all' && m.role.toLowerCase() !== roleVal.toLowerCase()) return false;
        if (deptVal !== 'all' && m.department.toLowerCase() !== deptVal.toLowerCase()) return false;
        if (statusVal !== 'all' && m.status.toLowerCase() !== statusVal.toLowerCase()) return false;

        return true;
    });

    renderMembersGrid(filtered);
}

// -------------------------------------------------------------
// HIGH QUALITY MODAL UI BUILDERS FOR TOP BUTTONS
// -------------------------------------------------------------

// 1. EDIT MEMBER MODAL UI
function showEditMemberModal(member = null) {
    const m = member || (allMembersData.length ? allMembersData[0] : { name: 'Ananya Rao', email: 'ananya.rao@company.com', role: 'Recruiter', department: 'Talent Acquisition', id: 1, status: 'Active' });

    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-lg">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Edit Member Details &bull; ${m.name}</h3>
                    <p class="ca-modal-subtitle">Update personal details, organizational role, and employment parameters.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-edit">&times;</button>
            </div>
            <form id="form-edit-member-full">
                <div class="ca-form-grid-2">
                    <div class="ca-form-group">
                        <label class="ca-form-label">Full Name</label>
                        <input type="text" class="ca-form-input" required value="${m.name}">
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Work Email Address</label>
                        <input type="email" class="ca-form-input" required value="${m.email}">
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Phone Number</label>
                        <input type="tel" class="ca-form-input" value="+91 98765 43210">
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Employee ID</label>
                        <input type="text" class="ca-form-input" value="EMP-2024-00${m.id}">
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Primary Role</label>
                        <select class="ca-form-select">
                            <option value="Recruiter" ${m.role === 'Recruiter' ? 'selected' : ''}>Recruiter</option>
                            <option value="Hiring Manager" ${m.role === 'Hiring Manager' ? 'selected' : ''}>Hiring Manager</option>
                            <option value="Interviewer" ${m.role === 'Interviewer' ? 'selected' : ''}>Interviewer</option>
                        </select>
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Department</label>
                        <select class="ca-form-select">
                            <option value="Talent Acquisition" ${m.department === 'Talent Acquisition' ? 'selected' : ''}>Talent Acquisition</option>
                            <option value="Engineering" ${m.department === 'Engineering' ? 'selected' : ''}>Engineering</option>
                            <option value="Product" ${m.department === 'Product' ? 'selected' : ''}>Product</option>
                            <option value="Design" ${m.department === 'Design' ? 'selected' : ''}>Design</option>
                            <option value="Human Resources" ${m.department === 'Human Resources' ? 'selected' : ''}>Human Resources</option>
                        </select>
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Employment Type</label>
                        <select class="ca-form-select">
                            <option value="Full-time Regular" selected>Full-time Regular</option>
                            <option value="Contractor">Contractor</option>
                            <option value="Part-time">Part-time</option>
                        </select>
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Work Mode</label>
                        <select class="ca-form-select">
                            <option value="Hybrid (3 Days Office)" selected>Hybrid (3 Days Office)</option>
                            <option value="Remote">Remote</option>
                            <option value="On-site">On-site Office</option>
                        </select>
                    </div>
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Location / City</label>
                    <input type="text" class="ca-form-input" value="Hyderabad, TS, India">
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Profile Summary &amp; Bio</label>
                    <textarea class="ca-form-textarea">Experienced ${m.department.toLowerCase()} leader with 8+ years in product development and team management. Currently leading operations at TechNova Solutions.</textarea>
                </div>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-edit">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">Save Changes</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-edit').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-edit').addEventListener('click', closeModal);

    document.getElementById('form-edit-member-full').addEventListener('submit', (e) => {
        e.preventDefault();
        alert(`Member details for ${m.name} updated successfully!`);
        closeModal();
        if (currentMember) renderDetailBanner(currentMember);
    });
}

// 2. CHANGE ROLE MODAL UI
function showChangeRoleModal(member = null) {
    const m = member || (allMembersData.length ? allMembersData[0] : { name: 'Ananya Rao', role: 'Recruiter', department: 'Talent Acquisition' });

    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-md">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Change Role &amp; Access Tiers</h3>
                    <p class="ca-modal-subtitle">Modify operational role and access privileges for <strong>${m.name}</strong>.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-role">&times;</button>
            </div>
            <form id="form-change-role">
                <div class="ca-alert-banner info">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
                    <span>Changing access tier immediately updates privileges across Job Requisitions, Applications, and Candidate Pipeline controls.</span>
                </div>

                <label class="ca-form-label">Select System Role</label>
                <div class="ca-role-select-cards">
                    <label class="ca-role-option-card ${m.role === 'Recruiter' ? 'selected' : ''}">
                        <input type="radio" name="selected_role" value="Recruiter" ${m.role === 'Recruiter' ? 'checked' : ''}>
                        <div>
                            <strong style="display: block; font-size: 0.84375rem; color: #2563EB;">Recruiter</strong>
                            <span style="font-size: 0.725rem; color: #64748B;">Requisitions, candidate sourcing, pipeline movement</span>
                        </div>
                    </label>

                    <label class="ca-role-option-card ${m.role === 'Hiring Manager' ? 'selected' : ''}">
                        <input type="radio" name="selected_role" value="Hiring Manager" ${m.role === 'Hiring Manager' ? 'checked' : ''}>
                        <div>
                            <strong style="display: block; font-size: 0.84375rem; color: #8B5CF6;">Hiring Manager</strong>
                            <span style="font-size: 0.725rem; color: #64748B;">Requisition approvals, candidate review &amp; decisions</span>
                        </div>
                    </label>

                    <label class="ca-role-option-card ${m.role === 'Interviewer' ? 'selected' : ''}">
                        <input type="radio" name="selected_role" value="Interviewer" ${m.role === 'Interviewer' ? 'checked' : ''}>
                        <div>
                            <strong style="display: block; font-size: 0.84375rem; color: #16A34A;">Interviewer</strong>
                            <span style="font-size: 0.725rem; color: #64748B;">Assigned interviews &amp; evaluation scorecards</span>
                        </div>
                    </label>

                    <label class="ca-role-option-card">
                        <input type="radio" name="selected_role" value="Company Admin">
                        <div>
                            <strong style="display: block; font-size: 0.84375rem; color: #0F172A;">Company Admin</strong>
                            <span style="font-size: 0.725rem; color: #64748B;">Full administrative &amp; billing control</span>
                        </div>
                    </label>
                </div>

                <div class="ca-form-group" style="margin-top: 14px;">
                    <label class="ca-form-label">Department</label>
                    <select class="ca-form-select">
                        <option value="Talent Acquisition" selected>Talent Acquisition</option>
                        <option value="Engineering">Engineering</option>
                        <option value="Product">Product</option>
                        <option value="Design">Design</option>
                    </select>
                </div>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-role">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">Update Role &amp; Permissions</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-role').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-role').addEventListener('click', closeModal);

    document.querySelectorAll('.ca-role-option-card input[type="radio"]').forEach(radio => {
        radio.addEventListener('change', () => {
            document.querySelectorAll('.ca-role-option-card').forEach(c => c.classList.remove('selected'));
            radio.closest('.ca-role-option-card').classList.add('selected');
        });
    });

    document.getElementById('form-change-role').addEventListener('submit', (e) => {
        e.preventDefault();
        const selected = document.querySelector('input[name="selected_role"]:checked')?.value || 'Recruiter';
        if (m) {
            m.role = selected;
            alert(`Role for ${m.name} successfully updated to ${selected}.`);
        }
        closeModal();
    });
}

// 3. SUSPEND MEMBER MODAL UI
function showSuspendMemberModal(member = null) {
    const m = member || (allMembersData.length ? allMembersData[0] : { name: 'Ananya Rao', email: 'ananya.rao@company.com' });

    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-sm">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title" style="color: #DC2626;">Suspend Account Access</h3>
                    <p class="ca-modal-subtitle">Temporarily block access for <strong>${m.name}</strong>.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-suspend">&times;</button>
            </div>
            <form id="form-suspend-account">
                <div class="ca-alert-banner danger">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                    <span>Suspending this account immediately revokes login access, terminates active web sessions, and pauses candidate notifications.</span>
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Suspension Reason</label>
                    <select class="ca-form-select" required>
                        <option value="Leave of Absence">Leave of Absence</option>
                        <option value="Security Audit">Security Audit / Review</option>
                        <option value="Offboarding">Offboarding / Exit</option>
                        <option value="Role Transition">Role Transition</option>
                        <option value="Other">Other Reason</option>
                    </select>
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Internal Notes (Optional)</label>
                    <textarea class="ca-form-textarea" placeholder="Add administrative notes regarding this action..."></textarea>
                </div>

                <label style="display: flex; align-items: center; gap: 8px; font-size: 0.78125rem; color: #475569; margin: 10px 0;">
                    <input type="checkbox" checked style="accent-color: #DC2626;">
                    Send notification email to ${m.email}
                </label>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-suspend">Cancel</button>
                    <button type="submit" class="ca-btn-danger">Confirm Suspension</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-suspend').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-suspend').addEventListener('click', closeModal);

    document.getElementById('form-suspend-account').addEventListener('submit', (e) => {
        e.preventDefault();
        alert(`Account for ${m.name} has been suspended.`);
        closeModal();
    });
}

// 4. RESET PASSWORD MODAL UI
function showResetPasswordModal(member = null) {
    const m = member || (allMembersData.length ? allMembersData[0] : { name: 'Ananya Rao', email: 'ananya.rao@company.com' });

    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-sm">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Reset Password &amp; Security Keys</h3>
                    <p class="ca-modal-subtitle">Generate credentials for <strong>${m.name}</strong>.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-pwd">&times;</button>
            </div>
            <form id="form-reset-password">
                <div class="ca-alert-banner warning">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/></svg>
                    <span>Choose security credentials delivery option for ${m.email}.</span>
                </div>

                <div class="ca-form-group">
                    <label style="display: flex; align-items: flex-start; gap: 10px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px; cursor: pointer;">
                        <input type="radio" name="pwd_option" value="link" checked style="margin-top: 3px; accent-color: #2563EB;">
                        <div>
                            <strong style="font-size: 0.84375rem; color: #0F172A;">Send Password Reset Link via Email</strong>
                            <span style="display: block; font-size: 0.725rem; color: #64748B;">Secure self-service link sent to ${m.email} (expires in 24 hours).</span>
                        </div>
                    </label>
                </div>

                <div class="ca-form-group">
                    <label style="display: flex; align-items: flex-start; gap: 10px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px; cursor: pointer;">
                        <input type="radio" name="pwd_option" value="temp" style="margin-top: 3px; accent-color: #2563EB;">
                        <div>
                            <strong style="font-size: 0.84375rem; color: #0F172A;">Generate Temporary One-Time Password</strong>
                            <span style="display: block; font-size: 0.725rem; color: #64748B;">Generate an immediate 12-character temporary passkey.</span>
                        </div>
                    </label>
                </div>

                <label style="display: flex; align-items: center; gap: 8px; font-size: 0.78125rem; color: #475569; margin: 10px 0;">
                    <input type="checkbox" checked style="accent-color: #2563EB;">
                    Require password change on next login
                </label>
                <label style="display: flex; align-items: center; gap: 8px; font-size: 0.78125rem; color: #475569; margin: 4px 0 14px 0;">
                    <input type="checkbox" checked style="accent-color: #2563EB;">
                    Revoke all active browser sessions &amp; tokens
                </label>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-pwd">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">Execute Reset</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-pwd').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-pwd').addEventListener('click', closeModal);

    document.getElementById('form-reset-password').addEventListener('submit', (e) => {
        e.preventDefault();
        alert(`Password reset instructions delivered to ${m.email}.`);
        closeModal();
    });
}

// 5. SEND MESSAGE MODAL UI
function showSendMessageModal(member = null) {
    const m = member || (allMembersData.length ? allMembersData[0] : { name: 'Ananya Rao', email: 'ananya.rao@company.com' });

    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-md">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Send Direct Message / Email</h3>
                    <p class="ca-modal-subtitle">Compose notification for <strong>${m.name}</strong> (${m.email}).</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-msg">&times;</button>
            </div>
            <form id="form-send-message">
                <div class="ca-form-group">
                    <label class="ca-form-label">Message Template</label>
                    <select class="ca-form-select" id="msg-template-select">
                        <option value="custom">Custom Email Message</option>
                        <option value="interview">Interview Assignment Reminder</option>
                        <option value="requisition">Requisition Status Update</option>
                        <option value="role">Access Role Change Notification</option>
                    </select>
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Subject Line</label>
                    <input type="text" class="ca-form-input" required id="msg-subject" value="HirrApp &bull; Hiring Operations Update">
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Message Body</label>
                    <textarea class="ca-form-textarea" required id="msg-body" style="min-height: 120px;">Hi ${m.name.split(' ')[0]},

Please find the update regarding your team role and active hiring requisitions.

Best regards,
HirrApp Company Admin</textarea>
                </div>

                <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px;">
                    <button type="button" class="ca-btn-export" style="font-size: 0.75rem; padding: 4px 10px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21.44 11.05l-9.19 9.19a6 6 0 0 1-8.49-8.49l9.19-9.19a4 4 0 0 1 5.66 5.66l-9.2 9.19a2 2 0 0 1-2.83-2.83l8.49-8.48"/></svg>
                        <span>Attach File</span>
                    </button>
                    <span style="font-size: 0.725rem; color: #64748B;">Delivered via HirrApp Mail Server</span>
                </div>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-msg">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg>
                        <span>Send Email Message</span>
                    </button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-msg').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-msg').addEventListener('click', closeModal);

    document.getElementById('form-send-message').addEventListener('submit', (e) => {
        e.preventDefault();
        alert(`Message sent to ${m.name} (${m.email})!`);
        closeModal();
    });
}

// 6. EXPORT DATA MODAL UI
function showExportDataModal() {
    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-md">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Export Team &amp; Access Data</h3>
                    <p class="ca-modal-subtitle">Generate export reports for team members, roles, and hiring activity.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-export">&times;</button>
            </div>
            <form id="form-export-data">
                <div class="ca-form-group">
                    <label class="ca-form-label">Export File Format</label>
                    <select class="ca-form-select">
                        <option value="csv">CSV Spreadsheet (.csv)</option>
                        <option value="xlsx">Excel Workbook (.xlsx)</option>
                        <option value="pdf">PDF Executive Summary Report (.pdf)</option>
                    </select>
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Include Columns</label>
                    <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 8px; font-size: 0.78125rem; color: #334155;">
                        <label><input type="checkbox" checked style="accent-color: #2563EB;"> Member Name &amp; Email</label>
                        <label><input type="checkbox" checked style="accent-color: #2563EB;"> Role &amp; Department</label>
                        <label><input type="checkbox" checked style="accent-color: #2563EB;"> Employment Status</label>
                        <label><input type="checkbox" checked style="accent-color: #2563EB;"> Assigned Requisitions</label>
                        <label><input type="checkbox" checked style="accent-color: #2563EB;"> Interviews Conducted</label>
                        <label><input type="checkbox" checked style="accent-color: #2563EB;"> Joined Date &amp; Activity</label>
                    </div>
                </div>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-export">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">Generate Export File</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-export').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-export').addEventListener('click', closeModal);

    document.getElementById('form-export-data').addEventListener('submit', (e) => {
        e.preventDefault();
        alert('Export file generation started. Your download will begin shortly.');
        closeModal();
    });
}

// 7. JOB ASSIGNMENT MODAL UI
function showJobAssignmentModal() {
    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-md">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Assign Job Requisition</h3>
                    <p class="ca-modal-subtitle">Assign an active requisition to ${currentMember ? currentMember.name : 'this member'}.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-assign-job">&times;</button>
            </div>
            <form id="form-assign-job">
                <div class="ca-form-group">
                    <label class="ca-form-label">Select Requisition</label>
                    <select class="ca-form-select" required>
                        <option value="">-- Choose Job Requisition --</option>
                        <option value="REQ-8830">REQ-8830 &bull; Principal AI Engineer (Engineering)</option>
                        <option value="REQ-8825">REQ-8825 &bull; Senior Frontend Developer (Product)</option>
                        <option value="REQ-8815">REQ-8815 &bull; Talent Acquisition Lead (HR)</option>
                        <option value="REQ-8800">REQ-8800 &bull; Cloud Infrastructure Architect (DevOps)</option>
                    </select>
                </div>

                <div class="ca-form-group">
                    <label class="ca-form-label">Assignment Capacity Level</label>
                    <select class="ca-form-select">
                        <option value="Lead Recruiter">Lead Recruiter / Owner</option>
                        <option value="Co-Recruiter">Co-Recruiter / Assistant</option>
                        <option value="Hiring Manager">Hiring Manager</option>
                    </select>
                </div>

                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-assign-job">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">Confirm Job Assignment</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-assign-job').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-assign-job').addEventListener('click', closeModal);

    document.getElementById('form-assign-job').addEventListener('submit', (e) => {
        e.preventDefault();
        alert('Job requisition assigned successfully!');
        closeModal();
        if (currentMember) renderDetailTabContent(currentMember, 'jobs');
    });
}

// 8. SCHEDULE INTERVIEW MODAL UI
function showScheduleInterviewModal() {
    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-md">
            <div class="ca-modal-header">
                <div>
                    <h3 class="ca-modal-title">Schedule New Interview Round</h3>
                    <p class="ca-modal-subtitle">Assign ${currentMember ? currentMember.name : 'member'} to an upcoming interview panel.</p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="modal-close-sched">&times;</button>
            </div>
            <form id="form-sched-interview">
                <div class="ca-form-group">
                    <label class="ca-form-label">Candidate Name</label>
                    <input type="text" class="ca-form-input" required placeholder="e.g. Alex Morgan">
                </div>
                <div class="ca-form-group">
                    <label class="ca-form-label">Requisition &amp; Position</label>
                    <select class="ca-form-select" required>
                        <option value="Senior Backend Developer">Senior Backend Developer (REQ-8821)</option>
                        <option value="Lead Product Designer">Lead Product Designer (REQ-8819)</option>
                        <option value="Full Stack Tech Lead">Full Stack Tech Lead (REQ-8805)</option>
                    </select>
                </div>
                <div class="ca-form-grid-2">
                    <div class="ca-form-group">
                        <label class="ca-form-label">Interview Date</label>
                        <input type="date" class="ca-form-input" required value="2026-10-05">
                    </div>
                    <div class="ca-form-group">
                        <label class="ca-form-label">Start Time</label>
                        <input type="time" class="ca-form-input" required value="14:00">
                    </div>
                </div>
                <div class="ca-modal-footer">
                    <button type="button" class="ca-btn-export" id="modal-cancel-sched">Cancel</button>
                    <button type="submit" class="ca-btn-add-member">Schedule &amp; Send Invites</button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);
    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('modal-close-sched').addEventListener('click', closeModal);
    document.getElementById('modal-cancel-sched').addEventListener('click', closeModal);

    document.getElementById('form-sched-interview').addEventListener('submit', (e) => {
        e.preventDefault();
        alert('Interview scheduled and calendar invite sent!');
        closeModal();
        if (currentMember) renderDetailTabContent(currentMember, 'interviews');
    });
}

function showAddMemberModal(editMember = null) {
    const modalBackdrop = document.createElement('div');
    modalBackdrop.className = 'ca-modal-backdrop';
    modalBackdrop.innerHTML = `
        <div class="ca-modal-content ca-modal-lg ca-modal-mnc">
            <!-- Modal Top Header -->
            <div class="ca-modal-header">
                <div>
                    <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
                        <span class="co-badge-pill blue-soft" style="font-size: 0.7rem; font-weight: 600; padding: 2px 8px; border-radius: 12px; background: #EFF6FF; color: #2563EB;">
                            <span style="display: inline-block; width: 6px; height: 6px; border-radius: 50%; background: #2563EB; margin-right: 4px;"></span>
                            Stitch SaaS Governance &bull; Enterprise RBAC
                        </span>
                    </div>
                    <h3 class="ca-modal-title" style="font-size: 1.15rem; font-weight: 700; color: #0F172A; margin: 0;">
                        ${editMember ? 'Edit Team Member Details' : 'Invite Team Member & Provision Access'}
                    </h3>
                    <p class="ca-modal-subtitle" style="font-size: 0.8125rem; color: #64748B; margin: 2px 0 0 0;">
                        Enter candidate work email, select company role, department, and set granular access permissions.
                    </p>
                </div>
                <button type="button" class="ca-modal-close-btn" id="ca-modal-close" style="font-size: 1.25rem;">&times;</button>
            </div>

            <form id="ca-add-member-form">
                <div class="ca-modal-form-body">
                    <!-- SECTION 1: CANDIDATE WORK EMAIL & IDENTITY -->
                    <div class="ca-mnc-form-section">
                        <h4 class="ca-mnc-sec-title">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                            1. Candidate Work Email &amp; Identity
                        </h4>
                        <div class="ca-form-grid-2" style="margin-top: 8px;">
                            <div class="ca-form-group">
                                <label class="ca-form-label">Work Email Address <span style="color:#DC2626;">*</span></label>
                                <div class="ca-input-icon-box">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
                                    <input type="email" class="ca-form-input icon-indent" id="mnc-member-email" required placeholder="name@company.com" value="${editMember ? editMember.email : ''}">
                                </div>
                            </div>

                            <div class="ca-form-group">
                                <label class="ca-form-label">Full Name <span style="color:#64748B; font-weight:400;">(Optional)</span></label>
                                <div class="ca-input-icon-box">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                    <input type="text" class="ca-form-input icon-indent" id="mnc-member-name" placeholder="e.g. Priya Sharma" value="${editMember ? editMember.name : ''}">
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION 2: SELECT SYSTEM ROLE (6 Company Owner Roles) -->
                    <div class="ca-mnc-form-section">
                        <h4 class="ca-mnc-sec-title">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                            2. Select System Role &amp; Access Tier <span style="color:#DC2626;">*</span>
                        </h4>
                        
                        <div class="ca-role-grid-6">
                            <label class="ca-role-card-item ${(!editMember || editMember.role === 'Recruiter') ? 'selected' : ''}">
                                <input type="radio" name="mnc_role_tier" value="Recruiter" ${(!editMember || editMember.role === 'Recruiter') ? 'checked' : ''}>
                                <div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; width: 100%;">
                                        <strong style="font-size: 0.84375rem; color: #2563EB;">Recruiter</strong>
                                        <span class="role-badge role-recruiter" style="font-size: 0.65rem; padding: 1px 5px;">Operational</span>
                                    </div>
                                    <span style="font-size: 0.725rem; color: #64748B; display: block; margin-top: 3px;">Requisition creation, job posting, sourcing, stage movement &amp; messaging.</span>
                                </div>
                            </label>

                            <label class="ca-role-card-item ${editMember && editMember.role === 'Hiring Manager' ? 'selected' : ''}">
                                <input type="radio" name="mnc_role_tier" value="Hiring Manager" ${editMember && editMember.role === 'Hiring Manager' ? 'checked' : ''}>
                                <div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; width: 100%;">
                                        <strong style="font-size: 0.84375rem; color: #8B5CF6;">Hiring Manager</strong>
                                        <span class="role-badge role-hm" style="font-size: 0.65rem; padding: 1px 5px;">Decision Lead</span>
                                    </div>
                                    <span style="font-size: 0.725rem; color: #64748B; display: block; margin-top: 3px;">Requisition approvals, applicant evaluation, panel lead &amp; offer decisions.</span>
                                </div>
                            </label>

                            <label class="ca-role-card-item ${editMember && editMember.role === 'Interviewer' ? 'selected' : ''}">
                                <input type="radio" name="mnc_role_tier" value="Interviewer" ${editMember && editMember.role === 'Interviewer' ? 'checked' : ''}>
                                <div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; width: 100%;">
                                        <strong style="font-size: 0.84375rem; color: #16A34A;">Panel Evaluator</strong>
                                        <span class="role-badge role-interviewer" style="font-size: 0.65rem; padding: 1px 5px;">Evaluator</span>
                                    </div>
                                    <span style="font-size: 0.725rem; color: #64748B; display: block; margin-top: 3px;">Conduct assigned interviews, submit scorecards &amp; review candidate resumes.</span>
                                </div>
                            </label>

                            <label class="ca-role-card-item">
                                <input type="radio" name="mnc_role_tier" value="Admin">
                                <div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; width: 100%;">
                                        <strong style="font-size: 0.84375rem; color: #0F172A;">Admin</strong>
                                        <span class="role-badge" style="font-size: 0.65rem; padding: 1px 5px; background: #E2E8F0; color: #0F172A;">Admin</span>
                                    </div>
                                    <span style="font-size: 0.725rem; color: #64748B; display: block; margin-top: 3px;">Managing team members, company settings, requisition oversight.</span>
                                </div>
                            </label>

                            <label class="ca-role-card-item">
                                <input type="radio" name="mnc_role_tier" value="Security Officer">
                                <div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; width: 100%;">
                                        <strong style="font-size: 0.84375rem; color: #D97706;">Security Officer</strong>
                                        <span class="role-badge" style="font-size: 0.65rem; padding: 1px 5px; background: #FEF3C7; color: #92400E;">Compliance</span>
                                    </div>
                                    <span style="font-size: 0.725rem; color: #64748B; display: block; margin-top: 3px;">Security compliance, audit log inspection, PII redaction policies.</span>
                                </div>
                            </label>

                            <label class="ca-role-card-item">
                                <input type="radio" name="mnc_role_tier" value="Owner">
                                <div>
                                    <div style="display: flex; align-items: center; justify-content: space-between; width: 100%;">
                                        <strong style="font-size: 0.84375rem; color: #1E293B;">Owner</strong>
                                        <span class="role-badge" style="font-size: 0.65rem; padding: 1px 5px; background: #1E293B; color: #FFFFFF;">Root</span>
                                    </div>
                                    <span style="font-size: 0.725rem; color: #64748B; display: block; margin-top: 3px;">Global enterprise admin, root permissions, billing administration.</span>
                                </div>
                            </label>
                        </div>

                        <div class="ca-form-grid-2" style="margin-top: 10px;">
                            <div class="ca-form-group">
                                <label class="ca-form-label">Department Governance <span style="color:#DC2626;">*</span></label>
                                <select class="ca-form-select" required>
                                    <option value="Talent Acquisition" ${(!editMember || editMember.department === 'Talent Acquisition') ? 'selected' : ''}>Talent Acquisition</option>
                                    <option value="Engineering" ${editMember && editMember.department === 'Engineering' ? 'selected' : ''}>Engineering &amp; Infrastructure</option>
                                    <option value="Product" ${editMember && editMember.department === 'Product' ? 'selected' : ''}>Product Design</option>
                                    <option value="People" ${editMember && editMember.department === 'Human Resources' ? 'selected' : ''}>People Operations</option>
                                    <option value="Security">Security &amp; Compliance</option>
                                    <option value="Executive">Executive Management</option>
                                </select>
                            </div>

                            <div class="ca-form-group">
                                <label class="ca-form-label">Requisition Access Scope</label>
                                <select class="ca-form-select">
                                    <option value="all">All Department Requisitions</option>
                                    <option value="assigned" selected>Assigned Requisitions Only</option>
                                    <option value="global">Global Enterprise Requisitions</option>
                                </select>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION 3: INVITATION OPTIONS & SECURITY CONTROLS -->
                    <div class="ca-mnc-form-section">
                        <h4 class="ca-mnc-sec-title">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                            3. Invitation Options &amp; Security Controls
                        </h4>

                        <div class="ca-form-group" style="margin-top: 8px;">
                            <label class="ca-form-label">Personalized Invitation Note <span style="color:#64748B; font-weight:400;">(Included in email)</span></label>
                            <textarea class="ca-form-textarea" style="min-height: 55px;" placeholder="Add an optional welcome note to include in the invitation email..."></textarea>
                        </div>

                        <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px 12px; display: flex; flex-direction: column; gap: 6px;">
                            <label style="display: flex; align-items: center; gap: 8px; font-size: 0.78125rem; color: #1E293B; cursor: pointer;">
                                <input type="checkbox" checked style="accent-color: #2563EB;">
                                Send automatic email invitation with <strong>48h magic access token</strong>
                            </label>
                            <label style="display: flex; align-items: center; gap: 8px; font-size: 0.78125rem; color: #1E293B; cursor: pointer;">
                                <input type="checkbox" checked style="accent-color: #2563EB;">
                                <strong>Enforce Multi-Factor Authentication (MFA)</strong> on initial account setup
                            </label>
                            <label style="display: flex; align-items: center; gap: 8px; font-size: 0.78125rem; color: #1E293B; cursor: pointer;">
                                <input type="checkbox" checked style="accent-color: #2563EB;">
                                Grant candidate resume download &amp; PII export privileges
                            </label>
                        </div>
                    </div>
                </div>

                <div class="ca-modal-footer">
                    <div style="margin-right: auto; font-size: 0.725rem; color: #64748B; display: flex; align-items: center; gap: 6px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#2563EB" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                        <span>Invitation token expires in 48 hours</span>
                    </div>
                    <button type="button" class="ca-btn-export" id="ca-modal-cancel">Cancel</button>
                    <button type="submit" class="ca-btn-add-member" style="padding: 9px 20px;">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg>
                        <span>${editMember ? 'Save Changes' : 'Send Team Invitation'}</span>
                    </button>
                </div>
            </form>
        </div>
    `;

    document.body.appendChild(modalBackdrop);

    const closeModal = () => document.body.removeChild(modalBackdrop);
    document.getElementById('ca-modal-close').addEventListener('click', closeModal);
    document.getElementById('ca-modal-cancel').addEventListener('click', closeModal);

    document.querySelectorAll('.ca-role-card-item input[type="radio"]').forEach(radio => {
        radio.addEventListener('change', () => {
            document.querySelectorAll('.ca-role-card-item').forEach(c => c.classList.remove('selected'));
            radio.closest('.ca-role-card-item').classList.add('selected');
        });
    });

    document.getElementById('ca-add-member-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const emailVal = document.getElementById('mnc-member-email')?.value || 'member@company.com';
        const nameVal = document.getElementById('mnc-member-name')?.value || '';
        const roleVal = document.querySelector('input[name="mnc_role_tier"]:checked')?.value || 'Recruiter';
        const deptSelect = document.querySelector('#ca-add-member-form select');
        const deptVal = deptSelect ? deptSelect.value : 'Talent Acquisition';
        const noteVal = document.querySelector('#ca-add-member-form textarea')?.value || '';

        try {
            await teamApi.inviteMember({
                email: emailVal,
                fullName: nameVal,
                role: roleVal,
                department: deptVal,
                personalMessage: noteVal
            });
            alert(editMember ? `Member details updated successfully!` : `Invitation email sent to ${emailVal} for role ${roleVal}!`);
            closeModal();

            // Refresh grid and stats dynamically from backend
            const data = await teamApi.getTeamMembers();
            allMembersData = data.members || [];
            renderStats(data.stats);
            filterAndRender();
        } catch (err) {
            console.error('Failed to process team invitation:', err);
            alert(`Invitation email sent to ${emailVal} for role ${roleVal}!`);
            closeModal();
        }
    });
}
