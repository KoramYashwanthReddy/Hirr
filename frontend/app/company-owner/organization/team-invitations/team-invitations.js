// ==================================================
// COMPANY OWNER ORGANIZATION - TEAM & INVITATIONS JS (STITCH SAAS DESIGN)
// Location: company-owner/organization/team-invitations/team-invitations.js
// ==================================================

import { teamInvitationsApi } from './team-invitations.api.js';

let currentCompanyId = null;
let currentTab = 'all';
let searchKeyword = '';
let selectedRole = '';
let selectedDept = '';
let currentPage = 1;
let pageSize = 6;

let activeMembers = [];
let pendingInvitations = [];
let deletedMembers = [];

// ==================================================
// INITIALIZATION
// ==================================================
export async function initTeamInvitations() {
    setupEventListeners();
    setupInviteModal();
    setupDetailsModal();
    setupEditRoleModal();
    
    currentCompanyId = await teamInvitationsApi.getMyCompanyId();
    await loadTeamData();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTeamInvitations);
} else {
    initTeamInvitations();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    // Tabs
    const tabs = document.querySelectorAll('.co-cmd-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', (e) => {
            tabs.forEach(t => t.classList.remove('active'));
            e.currentTarget.classList.add('active');
            currentTab = e.currentTarget.getAttribute('data-filter') || 'all';
            currentPage = 1;
            renderCurrentTabView();
        });
    });

    // Search input
    const searchInput = document.getElementById('co-team-search');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            searchKeyword = (e.target.value || '').trim().toLowerCase();
            currentPage = 1;
            renderCurrentTabView();
        });
    }

    // Role filter select
    const roleSelect = document.getElementById('co-filter-role');
    if (roleSelect) {
        roleSelect.addEventListener('change', (e) => {
            selectedRole = (e.target.value || '').toLowerCase();
            currentPage = 1;
            renderCurrentTabView();
        });
    }

    // Dept filter select
    const deptSelect = document.getElementById('co-filter-dept');
    if (deptSelect) {
        deptSelect.addEventListener('change', (e) => {
            selectedDept = (e.target.value || '').toLowerCase();
            currentPage = 1;
            renderCurrentTabView();
        });
    }

    // Clear filters button
    const clearBtn = document.getElementById('co-btn-clear-filters');
    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            searchKeyword = '';
            selectedRole = '';
            selectedDept = '';
            if (searchInput) searchInput.value = '';
            if (roleSelect) roleSelect.value = '';
            if (deptSelect) deptSelect.value = '';
            currentPage = 1;
            renderCurrentTabView();
        });
    }

    // Pagination controls
    const prevBtn = document.getElementById('co-pag-prev');
    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (currentPage > 1) {
                currentPage--;
                renderCurrentTabView();
            }
        });
    }

    const nextBtn = document.getElementById('co-pag-next');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            currentPage++;
            renderCurrentTabView();
        });
    }

    const pagSelect = document.getElementById('co-pag-select') || document.querySelector('.co-pag-select');
    if (pagSelect) {
        pagSelect.addEventListener('change', (e) => {
            pageSize = parseInt(e.target.value) || 6;
            currentPage = 1;
            renderCurrentTabView();
        });
    }

    // Export Audit Log CSV
    const exportBtn = document.getElementById('co-btn-export-audit-log');
    if (exportBtn) {
        exportBtn.addEventListener('click', async () => {
            try {
                showNotification('info', 'Generating CSV audit log export...');
                await teamInvitationsApi.exportAuditLogsCsv(currentCompanyId);
                showNotification('success', 'Audit log CSV exported successfully!');
            } catch (err) {
                showNotification('error', 'Error exporting audit logs: ' + (err.message || 'Server error'));
            }
        });
    }

    // Global Click to close open dropdown menus
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.co-dropdown-wrap')) {
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            document.querySelectorAll('.co-mem-card').forEach(c => c.classList.remove('dropdown-open'));
        }
    });

    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && (e.key === 'k' || e.key === 'K')) {
            e.preventDefault();
            const searchInput = document.getElementById('co-team-search');
            if (searchInput) {
                searchInput.focus();
                searchInput.select();
            }
        }
        if (e.key === 'Escape') {
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            document.querySelectorAll('.co-mem-card').forEach(c => c.classList.remove('dropdown-open'));
        }
    });
}

// ==================================================
// INVITE MEMBER MODAL
// ==================================================
function setupInviteModal() {
    const inviteBtn = document.getElementById('co-btn-invite-member');
    const modal = document.getElementById('co-invite-modal-overlay');
    const closeBtn = document.getElementById('co-invite-modal-close');
    const cancelBtn = document.getElementById('co-invite-modal-cancel');
    const form = document.getElementById('co-invite-member-form');

    const emailInput = document.getElementById('co-invite-email');
    const fullnameInput = document.getElementById('co-invite-fullname');
    const roleSelect = document.getElementById('co-invite-role');
    const deptSelect = document.getElementById('co-invite-dept');
    const messageInput = document.getElementById('co-invite-message');
    const counterEl = document.getElementById('co-invite-msg-counter');

    const permCardDefault = document.getElementById('co-perm-card-default');
    const permCardCustom = document.getElementById('co-perm-card-custom');
    const radioDefault = document.getElementById('co-perm-radio-default');
    const radioCustom = document.getElementById('co-perm-radio-custom');
    const permDefaultSubtext = document.getElementById('co-perm-default-subtext');

    // Custom Permissions Dropdown Elements
    const customPermWrapper = document.getElementById('co-custom-permissions-wrapper');
    const permDropdownTrigger = document.getElementById('co-perm-dropdown-trigger');
    const permDropdownMenu = document.getElementById('co-perm-dropdown-menu');
    const permDropdownArrow = document.getElementById('co-perm-dropdown-arrow');
    const permCountBadge = document.getElementById('co-perm-count-badge');
    const permTriggerPlaceholder = document.getElementById('co-perm-trigger-placeholder');
    const permSummaryList = document.getElementById('co-perm-summary-list');
    const btnSelectAllPerms = document.getElementById('co-perm-select-all');
    const btnDeselectAllPerms = document.getElementById('co-perm-deselect-all');
    const searchInput = document.getElementById('co-perm-search-input');
    const noResultsEl = document.getElementById('co-perm-no-results');

    // Live search filter implementation
    const filterPermissions = () => {
        const query = searchInput?.value?.trim()?.toLowerCase() || '';
        const items = document.querySelectorAll('.co-perm-item-label');
        let visibleCount = 0;

        items.forEach(item => {
            const text = item.textContent.toLowerCase();
            const match = !query || text.includes(query);
            item.style.display = match ? 'flex' : 'none';
            if (match) visibleCount++;
        });

        // Hide/show category headers depending on whether visible items exist under them
        document.querySelectorAll('.co-perm-category-header').forEach(hdr => {
            let nextEl = hdr.nextElementSibling;
            let hasVisibleChild = false;
            while (nextEl && !nextEl.classList.contains('co-perm-category-header') && nextEl.id !== 'co-perm-no-results') {
                if (nextEl.classList.contains('co-perm-item-label') && nextEl.style.display !== 'none') {
                    hasVisibleChild = true;
                    break;
                }
                nextEl = nextEl.nextElementSibling;
            }
            hdr.style.display = hasVisibleChild ? 'block' : 'none';
        });

        if (noResultsEl) {
            noResultsEl.style.display = (visibleCount === 0 && query !== '') ? 'block' : 'none';
        }
    };

    if (searchInput) {
        searchInput.addEventListener('input', filterPermissions);
    }

    // Helper to update Custom Permissions dropdown & tags UI
    const updateCustomPermissionsUI = () => {
        const checkedBoxes = Array.from(document.querySelectorAll('.co-perm-checkbox:checked'));
        const count = checkedBoxes.length;

        if (permCountBadge) {
            if (count > 0) {
                permCountBadge.textContent = `${count} selected`;
                permCountBadge.style.display = 'inline-flex';
            } else {
                permCountBadge.style.display = 'none';
            }
        }

        if (permTriggerPlaceholder) {
            if (count === 0) {
                permTriggerPlaceholder.textContent = 'Click to select permissions dropdown...';
                permTriggerPlaceholder.style.color = '#64748B';
                permTriggerPlaceholder.style.fontWeight = '400';
            } else {
                permTriggerPlaceholder.textContent = `${count} custom permission${count > 1 ? 's' : ''} selected`;
                permTriggerPlaceholder.style.color = '#0F172A';
                permTriggerPlaceholder.style.fontWeight = '600';
            }
        }

        if (permSummaryList) {
            if (count === 0) {
                permSummaryList.innerHTML = '<span style="font-size: 11.5px; color: #94A3B8; font-style: italic;">No custom permissions selected yet. Use standard role default or check options above.</span>';
            } else {
                permSummaryList.innerHTML = checkedBoxes.map(cb => {
                    const labelText = cb.dataset.label || cb.value;
                    return `
                        <span class="co-badge-pill blue-soft" style="display: inline-flex; align-items: center; gap: 6px; font-size: 11.5px; padding: 4px 10px; border-radius: 6px;">
                            <span>${escapeHtml(labelText)}</span>
                            <button type="button" class="co-perm-chip-remove" data-val="${cb.value}" title="Remove permission" style="background: none; border: none; color: #2563EB; cursor: pointer; padding: 0; font-size: 14px; line-height: 1; font-weight: 700;">&times;</button>
                        </span>
                    `;
                }).join('');

                permSummaryList.querySelectorAll('.co-perm-chip-remove').forEach(btn => {
                    btn.addEventListener('click', (e) => {
                        e.stopPropagation();
                        const val = btn.dataset.val;
                        const targetCb = document.querySelector(`.co-perm-checkbox[value="${val}"]`);
                        if (targetCb) {
                            targetCb.checked = false;
                            updateCustomPermissionsUI();
                        }
                    });
                });
            }
        }
    };

    // Helper to update radio cards UI & visibility of custom perms wrapper
    const updateRadioCardsUI = () => {
        if (radioDefault && radioDefault.checked) {
            if (permCardDefault) {
                permCardDefault.style.background = '#F0F7FF';
                permCardDefault.style.border = '1.5px solid #2563EB';
            }
            if (permCardCustom) {
                permCardCustom.style.background = '#ffffff';
                permCardCustom.style.border = '1px solid #E2E8F0';
            }
            if (customPermWrapper) {
                customPermWrapper.style.display = 'none';
            }
            if (permDropdownMenu) {
                permDropdownMenu.style.display = 'none';
            }
        } else {
            if (permCardDefault) {
                permCardDefault.style.background = '#ffffff';
                permCardDefault.style.border = '1px solid #E2E8F0';
            }
            if (permCardCustom) {
                permCardCustom.style.background = '#F0F7FF';
                permCardCustom.style.border = '1.5px solid #2563EB';
            }
            if (customPermWrapper) {
                customPermWrapper.style.display = 'block';
            }
            updateCustomPermissionsUI();
        }
    };

    if (permCardDefault && radioDefault) {
        permCardDefault.addEventListener('click', () => {
            radioDefault.checked = true;
            updateRadioCardsUI();
        });
    }

    if (permCardCustom && radioCustom) {
        permCardCustom.addEventListener('click', () => {
            radioCustom.checked = true;
            updateRadioCardsUI();
        });
    }

    // Dropdown trigger toggle click
    if (permDropdownTrigger) {
        permDropdownTrigger.addEventListener('click', (e) => {
            e.stopPropagation();
            if (!permDropdownMenu) return;
            const isOpen = permDropdownMenu.style.display === 'block';
            permDropdownMenu.style.display = isOpen ? 'none' : 'block';
            if (permDropdownArrow) {
                permDropdownArrow.style.transform = isOpen ? 'rotate(0deg)' : 'rotate(180deg)';
            }
            if (!isOpen && searchInput) {
                setTimeout(() => searchInput.focus(), 50);
            }
        });
    }

    // Close dropdown menu on outside click
    document.addEventListener('click', (e) => {
        if (customPermWrapper && !customPermWrapper.contains(e.target)) {
            if (permDropdownMenu) permDropdownMenu.style.display = 'none';
            if (permDropdownArrow) permDropdownArrow.style.transform = 'rotate(0deg)';
        }
    });

    // Checkbox change events
    document.querySelectorAll('.co-perm-checkbox').forEach(cb => {
        cb.addEventListener('change', () => {
            updateCustomPermissionsUI();
        });
    });

    if (btnSelectAllPerms) {
        btnSelectAllPerms.addEventListener('click', (e) => {
            e.stopPropagation();
            document.querySelectorAll('.co-perm-checkbox').forEach(cb => {
                if (cb.closest('.co-perm-item-label').style.display !== 'none') {
                    cb.checked = true;
                }
            });
            updateCustomPermissionsUI();
        });
    }

    if (btnDeselectAllPerms) {
        btnDeselectAllPerms.addEventListener('click', (e) => {
            e.stopPropagation();
            document.querySelectorAll('.co-perm-checkbox').forEach(cb => {
                if (cb.closest('.co-perm-item-label').style.display !== 'none') {
                    cb.checked = false;
                }
            });
            updateCustomPermissionsUI();
        });
    }

    // Dynamic message & subtext generator based on role / dept
    const updateDynamicContent = () => {
        const roleVal = roleSelect?.options[roleSelect.selectedIndex]?.text || 'Recruiter';
        const deptVal = deptSelect?.value || 'Engineering';

        if (permDefaultSubtext) {
            permDefaultSubtext.textContent = `Apply the standard ${roleVal} role permissions`;
        }

        // Fill default template message if empty or auto-generated
        if (messageInput && (!messageInput.value || messageInput.dataset.isAuto === 'true')) {
            const defaultMsg = `You're invited to join TechNova Solutions on HirrApp. You'll be joining as a ${roleVal} in the ${deptVal} team.`;
            messageInput.value = defaultMsg;
            messageInput.dataset.isAuto = 'true';
            updateMessageCounter();
        }
    };

    const updateMessageCounter = () => {
        if (messageInput && counterEl) {
            const len = messageInput.value.length;
            counterEl.textContent = `${len}/500`;
        }
    };

    if (messageInput) {
        messageInput.addEventListener('input', () => {
            messageInput.dataset.isAuto = 'false';
            updateMessageCounter();
        });
    }

    if (roleSelect) {
        roleSelect.addEventListener('change', () => {
            if (messageInput && messageInput.dataset.isAuto === 'true') {
                messageInput.value = '';
            }
            updateDynamicContent();
        });
    }

    if (deptSelect) {
        deptSelect.addEventListener('change', () => {
            if (messageInput && messageInput.dataset.isAuto === 'true') {
                messageInput.value = '';
            }
            updateDynamicContent();
        });
    }

    if (inviteBtn && modal) {
        inviteBtn.addEventListener('click', () => {
            modal.style.display = 'flex';
            if (radioDefault) radioDefault.checked = true;
            updateRadioCardsUI();
            updateDynamicContent();
            updateMessageCounter();
        });
    }

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
        if (form) form.reset();
        if (searchInput) {
            searchInput.value = '';
            filterPermissions();
        }
        document.querySelectorAll('.co-perm-checkbox').forEach(cb => cb.checked = false);
        if (permDropdownMenu) permDropdownMenu.style.display = 'none';
        if (permDropdownArrow) permDropdownArrow.style.transform = 'rotate(0deg)';
        if (messageInput) messageInput.dataset.isAuto = 'true';
        updateCustomPermissionsUI();
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const email = emailInput?.value?.trim();
            const fullName = fullnameInput?.value?.trim();
            const role = roleSelect?.value || 'RECRUITER';
            const department = deptSelect?.value || 'Engineering';
            const accessType = radioCustom?.checked ? 'CUSTOM' : 'DEFAULT';
            const permissions = radioCustom?.checked 
                ? Array.from(document.querySelectorAll('.co-perm-checkbox:checked')).map(cb => cb.value)
                : [];
            const personalMessage = messageInput?.value?.trim();
            const expiresIn = document.getElementById('co-invite-expires')?.value || '7';
            const sendEmailNotification = document.getElementById('co-invite-send-email')?.checked ?? true;

            if (!email) {
                showNotification('error', 'Please enter a valid email address.');
                return;
            }

            const submitBtn = document.getElementById('co-invite-modal-submit');
            if (submitBtn) {
                submitBtn.disabled = true;
                const origText = submitBtn.innerHTML;
                submitBtn.innerHTML = `
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" style="animation: spin 1s linear infinite;"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg>
                    <span>Sending...</span>
                `;
            }

            try {
                const res = await teamInvitationsApi.inviteMember(currentCompanyId, {
                    email,
                    fullName,
                    department,
                    role,
                    accessType,
                    permissions,
                    personalMessage,
                    expiresInDays: parseInt(expiresIn) || 7,
                    sendEmailNotification
                });

                if (res && (res.success || res.id || res.data)) {
                    const invData = res.data || res;
                    const token = invData.token;
                    const inviteUrl = token ? `${window.location.origin}/auth/invitation/index.html?token=${encodeURIComponent(token)}` : null;

                    closeModal();
                    await loadTeamData();

                    if (inviteUrl) {
                        showConfirmModal({
                            title: '🎉 Invitation Created & Email Dispatched!',
                            message: `An invitation email has been dispatched to <strong>${escapeHtml(email)}</strong>.<br><br>If the recipient doesn't receive the email (e.g. spam/filter or SMTP delay), you can copy the direct invitation link below to share manually:`,
                            target: inviteUrl,
                            actionText: 'Copy Invitation Link',
                            cancelText: 'Close',
                            isDanger: false,
                            onConfirm: async () => {
                                try {
                                    await navigator.clipboard.writeText(inviteUrl);
                                    showNotification('success', `Invitation link copied to clipboard for ${email}!`);
                                } catch (e) {
                                    showNotification('info', `Invitation link: ${inviteUrl}`);
                                }
                            }
                        });
                    } else {
                        showNotification('success', `Invitation successfully sent to ${email}!`);
                    }
                } else {
                    showNotification('error', res?.message || 'Failed to send invitation. Please try again.');
                }
            } catch (err) {
                console.error('Error inviting member:', err);
                showNotification('error', 'Error sending invitation: ' + (err.message || 'Server error'));
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = `
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg>
                        <span>Send Invitation</span>
                    `;
                }
            }
        });
    }
}

// ==================================================
// DATA FETCH & METRICS
// ==================================================
async function loadTeamData() {
    if (!currentCompanyId) return;

    try {
        const [membersRes, statsRes, invitesRes, deletedRes] = await Promise.all([
            teamInvitationsApi.getTeamMembers(currentCompanyId),
            teamInvitationsApi.getTeamStats(currentCompanyId),
            teamInvitationsApi.getInvitations(currentCompanyId),
            teamInvitationsApi.getDeletedMembers(currentCompanyId)
        ]);

        activeMembers = (membersRes && membersRes.data && Array.isArray(membersRes.data)) ? membersRes.data : [];
        const rawInvites = (invitesRes && invitesRes.data && Array.isArray(invitesRes.data)) ? invitesRes.data : [];
        pendingInvitations = rawInvites.filter(inv => !inv.status || inv.status === 'PENDING');
        deletedMembers = (deletedRes && deletedRes.data && Array.isArray(deletedRes.data)) ? deletedRes.data : [];

        // Update Top Metric Cards
        const stats = statsRes?.data || statsRes || {};
        const activeCount = stats.activeMembersCount !== undefined ? stats.activeMembersCount : activeMembers.length;
        const pendingCount = pendingInvitations.length;
        const deletedCount = stats.deletedMembersCount !== undefined ? stats.deletedMembersCount : deletedMembers.length;

        let privilegedCount = 0;
        if (stats.roleBreakdown) {
            privilegedCount = (stats.roleBreakdown['COMPANY_OWNER'] || 0) + (stats.roleBreakdown['COMPANY_ADMIN'] || 0);
        } else {
            privilegedCount = activeMembers.filter(m => m.role === 'COMPANY_OWNER' || m.role === 'COMPANY_ADMIN' || m.role === 'OWNER' || m.role === 'ADMIN').length;
        }

        const elActiveSeats = document.getElementById('co-stat-active-seats');
        if (elActiveSeats) elActiveSeats.textContent = activeCount;

        const elPendingInvites = document.getElementById('co-stat-pending-invites');
        if (elPendingInvites) elPendingInvites.textContent = pendingCount;

        const elPrivileged = document.getElementById('co-stat-privileged-admins');
        if (elPrivileged) elPrivileged.textContent = privilegedCount;

        // Update Tabs Text Counts
        const tabActive = document.getElementById('co-tab-active');
        if (tabActive) tabActive.textContent = `Active Collaborators (${activeCount})`;

        const tabPending = document.getElementById('co-tab-pending');
        if (tabPending) tabPending.textContent = `Pending Invitations (${pendingCount})`;

        const tabDeactivated = document.getElementById('co-tab-deactivated');
        if (tabDeactivated) tabDeactivated.textContent = `Deactivated / Suspended (${deletedCount})`;

        populateDepartmentFilter();
        renderCurrentTabView();

    } catch (e) {
        console.error('Error loading team data from API:', e);
    }
}

function populateDepartmentFilter() {
    const deptSelect = document.getElementById('co-filter-dept');
    if (!deptSelect) return;
    const depts = new Set();
    activeMembers.forEach(m => {
        if (m.department && m.department.trim()) depts.add(m.department.trim());
    });
    pendingInvitations.forEach(m => {
        if (m.department && m.department.trim()) depts.add(m.department.trim());
    });
    deletedMembers.forEach(m => {
        if (m.department && m.department.trim()) depts.add(m.department.trim());
    });

    let html = '<option value="">All Departments</option>';
    depts.forEach(d => {
        const val = d.toLowerCase();
        html += `<option value="${escapeHtml(val)}" ${selectedDept === val ? 'selected' : ''}>${escapeHtml(d)}</option>`;
    });
    deptSelect.innerHTML = html;
}

// ==================================================
// RENDER VIEWS
// ==================================================
function renderCurrentTabView() {
    const grid = document.getElementById('co-member-grid');
    if (!grid) return;

    let items = [];
    if (currentTab === 'pending') {
        items = pendingInvitations;
    } else if (currentTab === 'deactivated') {
        items = deletedMembers;
    } else {
        items = activeMembers;
    }

    // Apply search and filter criteria
    let filtered = items.filter(item => {
        const nameStr = (item.name || item.fullName || (item.firstName ? `${item.firstName} ${item.lastName || ''}` : '') || '').toLowerCase();
        const emailStr = (item.email || '').toLowerCase();
        const deptStr = (item.department || '').toLowerCase();
        const roleStr = (item.role || '').toLowerCase();
        const titleStr = (item.title || item.designation || '').toLowerCase();

        let matchesSearch = !searchKeyword || nameStr.includes(searchKeyword) || emailStr.includes(searchKeyword) || deptStr.includes(searchKeyword) || titleStr.includes(searchKeyword);
        let matchesRole = !selectedRole || roleStr.includes(selectedRole);
        let matchesDept = !selectedDept || deptStr.includes(selectedDept);

        return matchesSearch && matchesRole && matchesDept;
    });

    const totalItems = filtered.length;
    const totalPages = Math.ceil(totalItems / pageSize) || 1;
    if (currentPage > totalPages) currentPage = totalPages;
    if (currentPage < 1) currentPage = 1;

    const startItem = totalItems === 0 ? 0 : (currentPage - 1) * pageSize + 1;
    const endItem = Math.min(currentPage * pageSize, totalItems);

    // Toolbar seats info & Pagination info
    const seatsInfo = document.getElementById('co-cmd-seats-info');
    if (seatsInfo) {
        seatsInfo.innerHTML = `<span>Showing <strong>${startItem}–${endItem}</strong> of <strong>${totalItems}</strong> team seats</span>`;
    }

    const pagInfo = document.getElementById('co-pag-info') || document.querySelector('.co-pag-info');
    if (pagInfo) {
        pagInfo.innerHTML = `Showing <span class="co-pag-highlight">${startItem}–${endItem}</span> of <span class="co-pag-highlight">${totalItems}</span> team seats`;
    }

    renderPaginationControls(totalPages);

    if (totalItems === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px 20px; text-align: center; background: #ffffff; border-radius: 14px; border: 1px dashed #CBD5E1;">
                <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5" style="margin: 0 auto 12px; display: block;"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                <h4 style="font-size: 15px; font-weight: 600; color: #1E293B; margin: 0 0 4px;">No team members found</h4>
                <p style="font-size: 13px; color: #64748B; margin: 0;">Try adjusting your search query or role/department filters.</p>
            </div>
        `;
        return;
    }

    const paginatedItems = filtered.slice((currentPage - 1) * pageSize, currentPage * pageSize);

    if (currentTab === 'pending') {
        renderPendingGrid(paginatedItems, grid);
    } else if (currentTab === 'deactivated') {
        renderDeactivatedGrid(paginatedItems, grid);
    } else {
        renderActiveGrid(paginatedItems, grid);
    }
}

function renderPaginationControls(totalPages) {
    const pagesContainer = document.getElementById('co-pag-pages');
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');

    if (prevBtn) {
        if (currentPage <= 1) {
            prevBtn.classList.add('disabled');
            prevBtn.disabled = true;
        } else {
            prevBtn.classList.remove('disabled');
            prevBtn.disabled = false;
        }
    }

    if (nextBtn) {
        if (currentPage >= totalPages) {
            nextBtn.classList.add('disabled');
            nextBtn.disabled = true;
        } else {
            nextBtn.classList.remove('disabled');
            nextBtn.disabled = false;
        }
    }

    if (pagesContainer) {
        let buttonsHtml = '';
        for (let i = 1; i <= totalPages; i++) {
            buttonsHtml += `<button type="button" class="co-pag-num ${i === currentPage ? 'active' : ''}" data-page="${i}">${i}</button>`;
        }
        pagesContainer.innerHTML = buttonsHtml;

        pagesContainer.querySelectorAll('.co-pag-num').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const pageNum = parseInt(e.currentTarget.getAttribute('data-page')) || 1;
                currentPage = pageNum;
                renderCurrentTabView();
            });
        });
    }
}

function renderActiveGrid(members, container) {
    container.innerHTML = members.map(m => {
        const name = m.name || m.fullName || (m.firstName ? `${m.firstName} ${m.lastName || ''}` : 'Team Member');
        const initials = name.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase();
        const role = (m.role || 'MEMBER').toUpperCase();
        const email = m.email || '';
        const dept = m.department || 'Executive Management';
        const title = m.title || m.designation || mapRoleToTitle(role);
        const avatarClass = role.includes('OWNER') ? 'dark' : (role.includes('ADMIN') ? 'blue' : (role.includes('RECRUITER') ? 'purple' : (role.includes('HIRING') ? 'amber' : 'emerald')));
        const badgeClass = role.includes('OWNER') ? 'dark' : (role.includes('ADMIN') ? 'blue' : (role.includes('RECRUITER') ? 'purple' : (role.includes('HIRING') ? 'amber' : 'emerald')));

        return `
            <div class="co-mem-card" data-member-id="${m.id}">
                <div class="co-mc-header">
                    <div class="co-mc-avatar ${avatarClass}">${escapeHtml(initials)}</div>
                    <div class="co-mc-identity">
                        <div class="co-mc-name-line">
                            <h3 class="co-mc-name">${escapeHtml(name)}</h3>
                            <span class="co-role-badge ${badgeClass}">${escapeHtml(role)}</span>
                        </div>
                        <p class="co-mc-email">${escapeHtml(email)}</p>
                    </div>
                    <div class="co-dropdown-wrap">
                        <button type="button" class="co-btn-icon-more co-btn-three-dots" data-id="${m.id}" title="More Actions">⋮</button>
                        <div class="co-action-dropdown hidden">
                            <button type="button" class="co-dropdown-item dd-view-details" data-id="${m.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                View Full Details
                            </button>
                            <button type="button" class="co-dropdown-item dd-edit-role" data-id="${m.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                                Edit Role & Access
                            </button>
                            <button type="button" class="co-dropdown-item dd-audit-trail" data-id="${m.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                                Audit Log History
                            </button>
                            <button type="button" class="co-dropdown-item dd-resend-mfa" data-id="${m.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                                Security Check / MFA
                            </button>
                            <button type="button" class="co-dropdown-item danger dd-remove-member" data-id="${m.id}" data-name="${escapeHtml(name)}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                Deactivate Member
                            </button>
                        </div>
                    </div>
                </div>

                <p class="co-mc-role">${escapeHtml(title)}</p>
                <p class="co-mc-subdept">${escapeHtml(dept)}</p>

                <div class="co-mc-scope-box">
                    <span class="co-mc-sb-title">ACCESS SCOPE & AUTHORITY</span>
                    <p class="co-mc-sb-desc">${escapeHtml(m.accessType || 'Standard Authority')} • RBAC Configured</p>
                </div>

                <div class="co-mc-security-row">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <span class="co-mc-status-pill green">● Active Account</span>
                        <span style="color: #CBD5E1;">•</span>
                        <span>MFA Enforced</span>
                    </div>
                    <span class="co-active-time"><span class="co-status-dot green"></span> Active recently</span>
                </div>

                <div class="co-mc-footer">
                    <button type="button" class="co-btn-mem-outline primary co-btn-view-details" data-id="${m.id}">View Details</button>
                    <button type="button" class="co-btn-mem-outline co-btn-manage-access" data-id="${m.id}">Manage Access</button>
                </div>
            </div>
        `;
    }).join('');

    bindDropdownsAndActions(container);
}

function renderPendingGrid(invitations, container) {
    container.innerHTML = invitations.map(inv => {
        const name = inv.fullName || inv.name || inv.email.split('@')[0];
        const initials = name.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase();
        const role = (inv.role || 'MEMBER').toUpperCase();
        const email = inv.email || '';
        const dept = inv.department || 'General';
        const inviteToken = inv.token || '';
        const inviteLink = inviteToken ? `${window.location.origin}/auth/invitation/index.html?token=${encodeURIComponent(inviteToken)}` : '';

        return `
            <div class="co-mem-card" data-invite-id="${inv.id}">
                <div class="co-mc-header">
                    <div class="co-mc-avatar blue">${escapeHtml(initials)}</div>
                    <div class="co-mc-identity">
                        <div class="co-mc-name-line">
                            <h3 class="co-mc-name">${escapeHtml(name)}</h3>
                            <span class="co-role-badge blue">${escapeHtml(role)}</span>
                        </div>
                        <p class="co-mc-email">${escapeHtml(email)}</p>
                    </div>
                    <div class="co-dropdown-wrap">
                        <button type="button" class="co-btn-icon-more co-btn-three-dots" data-id="${inv.id}" title="More Actions">⋮</button>
                        <div class="co-action-dropdown hidden">
                            <button type="button" class="co-dropdown-item dd-copy-invite-link" data-id="${inv.id}" data-link="${escapeHtml(inviteLink)}" data-email="${escapeHtml(email)}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                Copy Invitation Link
                            </button>
                            <button type="button" class="co-dropdown-item dd-view-details" data-id="${inv.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                View Details
                            </button>
                            <button type="button" class="co-dropdown-item co-btn-resend-invite" data-id="${inv.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 4v6h-6"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                                Resend Email
                            </button>
                            <button type="button" class="co-dropdown-item danger co-btn-revoke-invite" data-id="${inv.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                                Revoke Invitation
                            </button>
                        </div>
                    </div>
                </div>

                <p class="co-mc-role">Invitation Awaiting Acceptance</p>
                <p class="co-mc-subdept">${escapeHtml(dept)} • Invited by ${escapeHtml(inv.invitedBy || 'Admin')}</p>

                <div class="co-mc-scope-box">
                    <span class="co-mc-sb-title">INVITATION LIFECYCLE</span>
                    <p class="co-mc-sb-desc">Expires: ${inv.expiresAt ? formatExpDate(inv.expiresAt) : 'In 7 Days'}</p>
                </div>

                <div class="co-mc-security-row">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <span class="co-mc-status-pill yellow">● Invitation Sent</span>
                        <span style="color: #CBD5E1;">•</span>
                        <span>Mail Dispatched</span>
                    </div>
                    <span class="co-active-time"><span class="co-status-dot yellow"></span> Pending</span>
                </div>

                <div class="co-mc-footer">
                    <button type="button" class="co-btn-mem-outline primary co-btn-copy-invite-link" data-id="${inv.id}" data-link="${escapeHtml(inviteLink)}" data-email="${escapeHtml(email)}" title="Copy join link to clipboard">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                        <span>Copy Link</span>
                    </button>
                    <button type="button" class="co-btn-mem-outline co-btn-resend-invite" data-id="${inv.id}">Resend</button>
                    <button type="button" class="co-btn-mem-outline danger-outline co-btn-revoke-invite" data-id="${inv.id}">Revoke</button>
                </div>
            </div>
        `;
    }).join('');

    bindDropdownsAndActions(container);
}

function renderDeactivatedGrid(members, container) {
    container.innerHTML = members.map(m => {
        const name = m.name || m.fullName || (m.firstName ? `${m.firstName} ${m.lastName || ''}` : 'Former Member');
        const initials = name.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase();
        const role = (m.role || 'MEMBER').toUpperCase();
        const email = m.email || '';
        const dept = m.department || 'General';

        return `
            <div class="co-mem-card" data-member-id="${m.id}" style="opacity: 0.95; background: #F8FAFC;">
                <div class="co-mc-header">
                    <div class="co-mc-avatar" style="background: #FEF2F2; color: #DC2626;">${escapeHtml(initials)}</div>
                    <div class="co-mc-identity">
                        <div class="co-mc-name-line">
                            <h3 class="co-mc-name" style="color: #334155;">${escapeHtml(name)}</h3>
                            <span class="co-role-badge" style="background: #FEF2F2; color: #DC2626; border: 1px solid #FECACA;">DEACTIVATED</span>
                        </div>
                        <p class="co-mc-email">${escapeHtml(email)}</p>
                    </div>
                    <div class="co-dropdown-wrap">
                        <button type="button" class="co-btn-icon-more co-btn-three-dots" data-id="${m.id}" title="More Actions">⋮</button>
                        <div class="co-action-dropdown hidden">
                            <button type="button" class="co-dropdown-item dd-view-details" data-id="${m.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                View Details
                            </button>
                            <button type="button" class="co-dropdown-item co-btn-restore-member" data-id="${m.id}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                                Restore Account Access
                            </button>
                            <button type="button" class="co-dropdown-item danger co-btn-permanent-delete-member" data-id="${m.id}" data-name="${escapeHtml(name)}">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                                Delete Permanently
                            </button>
                        </div>
                    </div>
                </div>

                <p class="co-mc-role">${escapeHtml(role)} (Access Revoked)</p>
                <p class="co-mc-subdept">${escapeHtml(dept)}</p>

                <div class="co-mc-scope-box" style="background: #FEF2F2; border: 1px solid #FEE2E2;">
                    <span class="co-mc-sb-title" style="color: #991B1B;">DEACTIVATED POOL</span>
                    <p class="co-mc-sb-desc" style="color: #B91C1C;">Soft deleted in pool • Restore or delete permanently</p>
                </div>

                <div class="co-mc-security-row">
                    <div style="display: flex; align-items: center; gap: 8px;">
                        <span class="co-mc-status-pill red" style="color: #EF4444;">● Deactivated</span>
                        <span style="color: #CBD5E1;">•</span>
                        <span>Access Revoked</span>
                    </div>
                    <span class="co-active-time"><span class="co-status-dot red" style="background: #EF4444;"></span> Inactive</span>
                </div>

                <div class="co-mc-footer" style="gap: 8px;">
                    <button type="button" class="co-btn-mem-outline co-btn-restore-member" data-id="${m.id}" style="color: #16A34A; border-color: #BBF7D0; flex: 1;">Restore</button>
                    <button type="button" class="co-btn-mem-outline danger-outline co-btn-permanent-delete-member" data-id="${m.id}" data-name="${escapeHtml(name)}" style="flex: 1;">Delete</button>
                </div>
            </div>
        `;
    }).join('');

    bindDropdownsAndActions(container);
}

function bindDropdownsAndActions(container) {
    // 1. Three-dots toggle
    container.querySelectorAll('.co-btn-three-dots').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const wrap = e.currentTarget.closest('.co-dropdown-wrap');
            const card = e.currentTarget.closest('.co-mem-card');
            const dropdown = wrap?.querySelector('.co-action-dropdown');
            
            document.querySelectorAll('.co-action-dropdown').forEach(d => {
                if (d !== dropdown) d.classList.add('hidden');
            });

            document.querySelectorAll('.co-mem-card').forEach(c => {
                if (c !== card) c.classList.remove('dropdown-open');
            });

            if (dropdown) {
                const isOpening = dropdown.classList.contains('hidden');
                dropdown.classList.toggle('hidden');
                if (card) {
                    card.classList.toggle('dropdown-open', isOpening);
                }
            }
        });
    });

    // 2. View Details buttons & dropdown items
    container.querySelectorAll('.co-btn-view-details, .dd-view-details, .co-btn-view-details-invite, .co-btn-view-details-deactivated').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            const category = currentTab === 'pending' ? 'pending' : (currentTab === 'deactivated' ? 'deactivated' : 'active');
            let item = null;
            if (category === 'pending') {
                item = pendingInvitations.find(inv => String(inv.id) === String(memberId));
            } else if (category === 'deactivated') {
                item = deletedMembers.find(m => String(m.id) === String(memberId));
            } else {
                item = activeMembers.find(m => String(m.id) === String(memberId));
            }
            if (item) openMemberDetailsModal(item, category);
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
        });
    });

    // 3. Manage Access / Edit Role
    container.querySelectorAll('.co-btn-manage-access, .dd-edit-role').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            const member = activeMembers.find(m => String(m.id) === String(memberId));
            if (member) openEditRoleModal(member);
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
        });
    });

    // 4. Audit Trail
    container.querySelectorAll('.dd-audit-trail').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const member = activeMembers.find(m => String(m.id) === String(memberId));
            const memberName = member?.name || member?.fullName || member?.email || 'this member';
            showConfirmModal({
                title: 'Export Audit Log History',
                message: `Are you sure you want to export and download governance audit log history for ${memberName}?`,
                target: `${memberName} (${member?.email || 'Active Member'})`,
                actionText: 'Export Audit Log',
                isDanger: false,
                onConfirm: async () => {
                    try {
                        showNotification('info', `Generating audit log export for ${memberName}...`);
                        await teamInvitationsApi.exportAuditLogsCsv(currentCompanyId);
                        showNotification('success', `Audit log history successfully generated for ${memberName}.`);
                    } catch (err) {
                        showNotification('error', 'Failed to export audit log: ' + (err.message || 'Server error'));
                    }
                }
            });
        });
    });

    // 5. Security Reset / MFA
    container.querySelectorAll('.dd-resend-mfa').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const member = activeMembers.find(m => String(m.id) === String(memberId));
            const memberName = member?.name || member?.fullName || member?.email || 'this member';
            showConfirmModal({
                title: 'Security Check & MFA Reset',
                message: `Are you sure you want to trigger a security check and send MFA reset instructions to ${memberName}?`,
                target: `${member?.email || memberName}`,
                actionText: 'Send MFA Reset',
                isDanger: false,
                onConfirm: async () => {
                    try {
                        await teamInvitationsApi.sendSecurityReset(currentCompanyId, memberId);
                        showNotification('success', `Security check and MFA reset instructions sent to ${member?.email || memberName}.`);
                    } catch (err) {
                        showNotification('error', 'Failed to send security reset: ' + (err.message || 'Server error'));
                    }
                }
            });
        });
    });

    // 5.5 Copy Invitation Link
    container.querySelectorAll('.co-btn-copy-invite-link, .dd-copy-invite-link').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const link = e.currentTarget.getAttribute('data-link');
            const email = e.currentTarget.getAttribute('data-email') || 'recipient';
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));

            if (link) {
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText(link).then(() => {
                        showNotification('success', `Invitation link copied to clipboard for ${email}!`);
                    }).catch(err => {
                        fallbackCopyText(link, email);
                    });
                } else {
                    fallbackCopyText(link, email);
                }
            } else {
                showNotification('error', 'Invitation token link unavailable.');
            }
        });
    });

    const fallbackCopyText = (text, email) => {
        const tempInput = document.createElement('input');
        tempInput.value = text;
        document.body.appendChild(tempInput);
        tempInput.select();
        document.execCommand('copy');
        document.body.removeChild(tempInput);
        showNotification('success', `Invitation link copied to clipboard for ${email}!`);
    };

    // 6. Resend Invitation
    container.querySelectorAll('.co-btn-resend-invite').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const inviteId = e.currentTarget.getAttribute('data-id');
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const inv = pendingInvitations.find(i => String(i.id) === String(inviteId));
            const email = inv?.email || 'recipient';
            showConfirmModal({
                title: 'Resend Team Invitation',
                message: `Resend invitation email link to ${email}?`,
                target: email,
                actionText: 'Resend Invitation',
                isDanger: false,
                onConfirm: async () => {
                    try {
                        await teamInvitationsApi.resendInvitation(currentCompanyId, inviteId);
                        await loadTeamData();
                        showNotification('success', `Invitation email resent successfully to ${email}!`);
                    } catch (err) {
                        showNotification('error', `Error resending invitation: ${err.message}`);
                    }
                }
            });
        });
    });

    // 7. Revoke Invitation
    container.querySelectorAll('.co-btn-revoke-invite').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const inviteId = e.currentTarget.getAttribute('data-id');
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const inv = pendingInvitations.find(i => String(i.id) === String(inviteId));
            const email = inv?.email || 'recipient';
            showConfirmModal({
                title: 'Revoke Team Invitation',
                message: `Are you sure you want to revoke the invitation for ${email}? The recipient will no longer be able to use the join link.`,
                target: email,
                actionText: 'Revoke Invitation',
                isDanger: true,
                onConfirm: async () => {
                    try {
                        await teamInvitationsApi.revokeInvitation(currentCompanyId, inviteId);
                        await loadTeamData();
                        showNotification('success', `Invitation for ${email} has been revoked.`);
                    } catch (err) {
                        showNotification('error', `Error revoking invitation: ${err.message}`);
                    }
                }
            });
        });
    });

    // 8. Restore Member
    container.querySelectorAll('.co-btn-restore-member').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const member = deletedMembers.find(m => String(m.id) === String(memberId));
            const memberName = member?.name || member?.fullName || member?.email || 'former member';
            showConfirmModal({
                title: 'Restore Account Access',
                message: `Are you sure you want to restore workspace seat access for ${memberName}?`,
                target: `${memberName} (${member?.email || ''})`,
                actionText: 'Restore Access',
                isDanger: false,
                onConfirm: async () => {
                    try {
                        await teamInvitationsApi.restoreMember(currentCompanyId, memberId);
                        await loadTeamData();
                        showNotification('success', `Account access restored for ${memberName}.`);
                    } catch (err) {
                        showNotification('error', `Error restoring member: ${err.message}`);
                    }
                }
            });
        });
    });

    // 9. Deactivate / Remove Member (Soft Delete -> Moves to Deactivated Pool)
    container.querySelectorAll('.dd-remove-member').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            const memberName = e.currentTarget.getAttribute('data-name') || 'this member';
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const member = activeMembers.find(m => String(m.id) === String(memberId));
            showConfirmModal({
                title: 'Deactivate Team Member',
                message: `Are you sure you want to deactivate ${memberName}? This user will immediately lose access and move to the deactivated pool.`,
                target: `${memberName} (${member?.email || ''})`,
                actionText: 'Deactivate Member',
                isDanger: true,
                onConfirm: async () => {
                    try {
                        await teamInvitationsApi.removeMember(currentCompanyId, memberId);
                        await loadTeamData();
                        showNotification('success', `${memberName} has been deactivated and moved to the deactivated pool.`);
                    } catch (err) {
                        showNotification('error', `Error deactivating member: ${err.message}`);
                    }
                }
            });
        });
    });

    // 10. Permanently Delete Member (From Deactivated Pool -> Hard Delete from DB)
    container.querySelectorAll('.co-btn-permanent-delete-member').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const memberId = e.currentTarget.getAttribute('data-id');
            const memberName = e.currentTarget.getAttribute('data-name') || 'this member';
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
            const member = deletedMembers.find(m => String(m.id) === String(memberId));
            showConfirmModal({
                title: 'Permanently Delete Member',
                message: `Are you sure you want to permanently delete ${memberName}? This action CANNOT be undone and will completely purge this record from the database.`,
                target: `${memberName} (${member?.email || ''})`,
                actionText: 'Delete Permanently',
                isDanger: true,
                onConfirm: async () => {
                    try {
                        await teamInvitationsApi.permanentlyDeleteMember(currentCompanyId, memberId);
                        await loadTeamData();
                        showNotification('success', `${memberName} has been permanently deleted from the database.`);
                    } catch (err) {
                        showNotification('error', `Error permanently deleting member: ${err.message}`);
                    }
                }
            });
        });
    });
}

function setupEditRoleModal() {
    const modal = document.getElementById('co-edit-role-modal-overlay');
    const closeBtn = document.getElementById('co-er-modal-close');
    const cancelBtn = document.getElementById('co-er-modal-cancel');
    const form = document.getElementById('co-edit-role-form');

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
        if (form) form.reset();
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const memberId = document.getElementById('co-er-member-id')?.value;
            const role = document.getElementById('co-er-role')?.value;
            const dept = document.getElementById('co-er-dept')?.value;
            const scope = document.getElementById('co-er-scope')?.value;
            const title = document.getElementById('co-er-title')?.value?.trim();
            const workEmail = document.getElementById('co-er-work-email')?.value?.trim();
            const phone = document.getElementById('co-er-phone')?.value?.trim();
            const empType = document.getElementById('co-er-emp-type')?.value;

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                const res = await teamInvitationsApi.updateMember(currentCompanyId, memberId, {
                    role: role,
                    department: dept,
                    accessType: scope,
                    title: title || mapRoleToTitle(role),
                    workEmail: workEmail || null,
                    phone: phone || null,
                    employmentType: empType || 'FULL_TIME'
                });

                if (res && (res.success || res.id || res.data)) {
                    showNotification('success', `Role and work profile updated successfully!`);
                    closeModal();
                    await loadTeamData();
                } else {
                    showNotification('error', res?.message || 'Failed to update member role');
                }
            } catch (err) {
                console.error('Error updating role:', err);
                showNotification('error', 'Error updating role: ' + (err.message || 'Server error'));
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Save Access Configuration';
                }
            }
        });
    }
}

function openEditRoleModal(member) {
    const detailsModal = document.getElementById('co-member-details-modal-overlay');
    if (detailsModal) detailsModal.style.display = 'none';

    const modal = document.getElementById('co-edit-role-modal-overlay');
    if (!modal) return;

    const name = member.name || member.fullName || member.email;
    const role = (member.role || 'RECRUITER').toUpperCase();
    const dept = member.department || 'Executive Management';
    const scope = member.accessType || 'FULL';

    document.getElementById('co-er-member-id').value = member.id || '';
    document.getElementById('co-er-name').value = name;

    const elTitle = document.getElementById('co-er-title');
    if (elTitle) elTitle.value = member.title || mapRoleToTitle(role);

    const elWorkEmail = document.getElementById('co-er-work-email');
    if (elWorkEmail) elWorkEmail.value = member.workEmail || member.email || '';

    const elPhone = document.getElementById('co-er-phone');
    if (elPhone) elPhone.value = member.phone || '';

    const elEmpType = document.getElementById('co-er-emp-type');
    if (elEmpType) elEmpType.value = member.employmentType || 'FULL_TIME';
    
    const selRole = document.getElementById('co-er-role');
    if (selRole) selRole.value = role.includes('OWNER') ? 'COMPANY_OWNER' : (role.includes('ADMIN') ? 'COMPANY_ADMIN' : role);

    const selDept = document.getElementById('co-er-dept');
    if (selDept) selDept.value = dept;

    const selScope = document.getElementById('co-er-scope');
    if (selScope) selScope.value = scope;

    modal.style.display = 'flex';
}

function setupDetailsModal() {
    const modal = document.getElementById('co-member-details-modal-overlay');
    const closeBtn = document.getElementById('co-md-modal-close');
    const doneBtn = document.getElementById('co-md-modal-done');

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (doneBtn) doneBtn.addEventListener('click', closeModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && modal && modal.style.display === 'flex') {
            closeModal();
        }
    });
}

function openMemberDetailsModal(item, category = 'active') {
    const editModal = document.getElementById('co-edit-role-modal-overlay');
    if (editModal) editModal.style.display = 'none';

    const modal = document.getElementById('co-member-details-modal-overlay');
    if (!modal) return;

    const name = item.name || item.fullName || (item.firstName ? `${item.firstName} ${item.lastName || ''}` : item.email?.split('@')[0] || 'Team Member');
    const initials = name.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase();
    const role = (item.role || 'MEMBER').toUpperCase();
    const email = item.email || '';
    const dept = item.department || 'Executive Management';
    const title = item.title || item.designation || mapRoleToTitle(role);
    const avatarClass = role.includes('OWNER') ? 'dark' : (role.includes('ADMIN') ? 'blue' : 'dark-blue');
    const badgeClass = role.includes('OWNER') ? 'dark' : (role.includes('ADMIN') ? 'blue' : 'blue');

    const elAvatar = document.getElementById('co-md-avatar');
    if (elAvatar) {
        elAvatar.className = `co-mc-avatar ${avatarClass}`;
        elAvatar.textContent = initials;
    }

    const elName = document.getElementById('co-md-name');
    if (elName) elName.textContent = name;

    const elBadge = document.getElementById('co-md-role-badge');
    if (elBadge) {
        elBadge.className = `co-role-badge ${badgeClass}`;
        elBadge.textContent = role;
    }

    const elEmail = document.getElementById('co-md-email');
    if (elEmail) elEmail.textContent = email;

    const elTitle = document.getElementById('co-md-title');
    if (elTitle) elTitle.textContent = title;

    const elDept = document.getElementById('co-md-dept');
    if (elDept) elDept.textContent = dept;

    const elAccessTitle = document.getElementById('co-md-access-title');
    const elAccessDesc = document.getElementById('co-md-access-desc');
    const elRbacTag = document.getElementById('co-md-rbac-tag');

    if (category === 'pending') {
        if (elAccessTitle) elAccessTitle.textContent = 'PENDING INVITATION LIFECYCLE';
        if (elAccessDesc) elAccessDesc.textContent = `Invitation dispatched by ${item.invitedBy || 'Admin'}. Expires ${item.expiresAt ? formatExpDate(item.expiresAt) : 'in 7 days'}.`;
        if (elRbacTag) elRbacTag.textContent = 'Invitation Pending';
    } else if (category === 'deactivated') {
        if (elAccessTitle) elAccessTitle.textContent = 'DEACTIVATED / ACCESS REVOKED';
        if (elAccessDesc) elAccessDesc.textContent = 'This account has been suspended and soft-deleted. Workspace access is currently blocked.';
        if (elRbacTag) elRbacTag.textContent = 'Suspended Account';
    } else {
        if (elAccessTitle) elAccessTitle.textContent = `${(item.accessType || 'FULL').toUpperCase()} ACCESS & AUTHORITY`;
        if (elAccessDesc) elAccessDesc.textContent = role.includes('OWNER') 
            ? 'Root enterprise privileges including workspace settings, billing management, team governance, and recruitment authority.' 
            : `${item.accessType || 'Standard'} authority with RBAC permissions configured for ${dept}.`;
        if (elRbacTag) elRbacTag.textContent = 'RBAC Configured';
    }

    const elMfa = document.getElementById('co-md-mfa');
    if (elMfa) {
        if (category === 'deactivated') {
            elMfa.style.color = '#64748B';
            elMfa.innerHTML = 'Disabled';
        } else {
            elMfa.style.color = '#059669';
            elMfa.innerHTML = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg> MFA Enforced';
        }
    }

    const elStatus = document.getElementById('co-md-status');
    if (elStatus) {
        if (category === 'pending') {
            elStatus.style.color = '#D97706';
            elStatus.innerHTML = '<span class="co-status-dot yellow"></span> Pending Invitation';
        } else if (category === 'deactivated') {
            elStatus.style.color = '#DC2626';
            elStatus.innerHTML = '<span class="co-status-dot red" style="background:#EF4444;"></span> Suspended Account';
        } else {
            elStatus.style.color = '#059669';
            elStatus.innerHTML = '<span class="co-status-dot green"></span> Active Account';
        }
    }

    const elId = document.getElementById('co-md-id');
    if (elId) elId.textContent = item.id ? `#${item.id}` : '#N/A';

    const elLastActive = document.getElementById('co-md-last-active');
    if (elLastActive) {
        if (category === 'pending') {
            elLastActive.textContent = 'Awaiting Accept';
        } else if (category === 'deactivated') {
            elLastActive.textContent = 'Deactivated';
        } else {
            elLastActive.textContent = item.lastActive || 'Active recently';
        }
    }

    const elCaps = document.getElementById('co-md-capabilities');
    if (elCaps) {
        let capsHtml = '';
        if (role.includes('OWNER') || role.includes('ADMIN')) {
            capsHtml = `
                <span style="font-size: 12px; background: #EFF6FF; color: #1D4ED8; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Full Workspace & Governance Admin</span>
                <span style="font-size: 12px; background: #EFF6FF; color: #1D4ED8; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Requisition & Headcount Approver</span>
                <span style="font-size: 12px; background: #EFF6FF; color: #1D4ED8; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Full Candidate Pipeline Access</span>
                <span style="font-size: 12px; background: #EFF6FF; color: #1D4ED8; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Audit Logs & Export Security Data</span>
            `;
        } else if (role.includes('RECRUITER')) {
            capsHtml = `
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Create & Manage Requisitions</span>
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Candidate Sourcing & Messaging</span>
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Schedule Interviews & Scorecards</span>
            `;
        } else if (role.includes('HIRING_MANAGER')) {
            capsHtml = `
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Department Headcount Approval</span>
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Requisition Lead Review</span>
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Candidate Offer Sign-off</span>
            `;
        } else {
            capsHtml = `
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Panel Candidate Evaluation</span>
                <span style="font-size: 12px; background: #F1F5F9; color: #334155; padding: 4px 10px; border-radius: 6px; font-weight: 500;">✓ Interview Feedback Scorecards</span>
            `;
        }
        elCaps.innerHTML = capsHtml;
    }

    modal.style.display = 'flex';
}

function mapRoleToTitle(role) {
    if (role === 'COMPANY_OWNER' || role === 'OWNER') return 'Chief Executive Officer & Owner';
    if (role === 'COMPANY_ADMIN' || role === 'ADMIN') return 'Company Administrator';
    if (role === 'RECRUITER') return 'Talent Acquisition Partner';
    if (role === 'HIRING_MANAGER') return 'Hiring Manager';
    if (role === 'INTERVIEWER') return 'Panel Evaluator';
    return 'Team Member';
}

function formatExpDate(dateStr) {
    try {
        const d = new Date(dateStr);
        return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    } catch (e) {
        return 'In 7 Days';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

// ==================================================
// UI POPUP CONFIRMATION & TOAST NOTIFICATION HELPERS
// ==================================================
function showConfirmModal({ title, message, target, actionText, cancelText, isDanger = false, hideTarget = false, onConfirm }) {
    const modal = document.getElementById('co-confirm-modal-overlay');
    if (!modal) return;

    const elTitle = document.getElementById('co-confirm-title');
    const elMsg = document.getElementById('co-confirm-message');
    const elTargetBox = document.getElementById('co-confirm-meta-box');
    const elTarget = document.getElementById('co-confirm-target');
    const elIconWrap = document.getElementById('co-confirm-icon-wrap');
    const elIconSvg = document.getElementById('co-confirm-icon-svg');
    const btnAction = document.getElementById('co-confirm-btn-action');
    const btnCancel = document.getElementById('co-confirm-btn-cancel');
    const btnClose = document.getElementById('co-confirm-modal-close');

    if (elTitle) elTitle.textContent = title || 'Confirm Action';
    if (elMsg) elMsg.innerHTML = message || 'Are you sure you want to proceed with this operation?';
    
    if (hideTarget) {
        if (elTargetBox) elTargetBox.style.display = 'none';
    } else {
        if (elTargetBox) {
            elTargetBox.style.display = 'block';
            if (target && (target.startsWith('http://') || target.startsWith('https://'))) {
                elTargetBox.innerHTML = `
                    <div style="font-size: 11px; font-weight: 700; color: #64748B; text-transform: uppercase; margin-bottom: 4px; letter-spacing: 0.04em;">Direct Invitation Join Link:</div>
                    <div style="word-break: break-all; font-family: monospace; font-size: 11.5px; color: #2563EB; background: #EFF6FF; padding: 8px 12px; border-radius: 6px; border: 1px solid #DBEAFE; user-select: all;">${escapeHtml(target)}</div>
                `;
            } else {
                elTargetBox.innerHTML = `Target: <strong id="co-confirm-target" style="color: #1E293B;">${escapeHtml(target || 'Selected Member')}</strong>`;
            }
        }
    }

    if (btnCancel) btnCancel.textContent = cancelText || 'Cancel';
    if (btnAction) btnAction.textContent = actionText || 'Confirm';

    if (isDanger) {
        if (elIconWrap) {
            elIconWrap.style.background = '#FEF2F2';
            elIconWrap.style.color = '#DC2626';
        }
        if (elIconSvg) {
            elIconSvg.innerHTML = '<path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/>';
        }
        if (btnAction) {
            btnAction.style.background = '#DC2626';
        }
    } else {
        if (elIconWrap) {
            elIconWrap.style.background = '#EFF6FF';
            elIconWrap.style.color = '#2563EB';
        }
        if (elIconSvg) {
            elIconSvg.innerHTML = '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>';
        }
        if (btnAction) {
            btnAction.style.background = '#2563EB';
        }
    }

    const closeModal = () => {
        modal.style.display = 'none';
        btnAction.onclick = null;
    };

    if (btnCancel) btnCancel.onclick = closeModal;
    if (btnClose) btnClose.onclick = closeModal;
    modal.onclick = (e) => { if (e.target === modal) closeModal(); };

    btnAction.onclick = async () => {
        closeModal();
        if (typeof onConfirm === 'function') {
            await onConfirm();
        }
    };

    modal.style.display = 'flex';
}

function showNotification(type = 'success', message = '') {
    let container = document.getElementById('co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'co-toast-container';
        container.style.cssText = 'position: fixed; top: 24px; right: 24px; z-index: 9999; display: flex; flex-direction: column; gap: 10px; max-width: 400px;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    const isError = type === 'error';
    const bg = isError ? '#FEF2F2' : '#F0FDF4';
    const border = isError ? '#FCA5A5' : '#86EFAC';
    const color = isError ? '#991B1B' : '#166534';
    const icon = isError 
        ? '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>'
        : '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>';

    toast.style.cssText = `background: ${bg}; border: 1px solid ${border}; color: ${color}; padding: 12px 16px; border-radius: 10px; font-size: 13px; font-weight: 500; display: flex; align-items: center; gap: 10px; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); animation: dropFadeIn 0.25s ease-out; font-family: inherit;`;
    toast.innerHTML = `
        <span style="flex-shrink: 0; display: flex;">${icon}</span>
        <span style="flex: 1; line-height: 1.4;">${escapeHtml(message)}</span>
        <button type="button" style="background: none; border: none; font-size: 16px; color: ${color}; opacity: 0.6; cursor: pointer; padding: 0 4px;" onclick="this.parentElement.remove()">&times;</button>
    `;

    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.3s ease-out';
        setTimeout(() => toast.remove(), 300);
    }, 4500);
}

