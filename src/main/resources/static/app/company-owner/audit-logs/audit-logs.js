// ==================================================
// COMPANY OWNER AUDIT LOGS JS — STITCH SYSTEM
// Location: company-owner/audit-logs/audit-logs.js
// ==================================================

import { auditLogsApi } from './audit-logs.api.js';

// Pre-configured rich mock details for system events timeline
const EVENT_DETAILS_MAP = {
    "1": {
        tag: "JOB_CREATED",
        tagColor: "blue",
        status: "Success",
        statusColor: "green",
        title: "Job #102: Senior Java Developer published",
        sub: "A new job post was created and published to the company careers portal.",
        userAvatar: "BR",
        userAvatarColor: "dark",
        userName: "Bhopal R.",
        userRole: "Company Owner",
        userEmail: "owner@company.com",
        time: "Sep 28, 2026 at 10:14 AM",
        timeSub: "(2 hours ago)",
        ip: "103.21.244.18",
        ipLocation: "🇮🇳 Bangalore, Karnataka, India",
        resource: "Job #102 – Senior Java Developer",
        userAgent: "Chrome 117.0.5938.92 (Windows 10)",
        json: {
            "action": "job_created",
            "job_id": 102,
            "title": "Senior Java Developer",
            "department": "Engineering",
            "status": "published",
            "author": "bhopal.r@company.com"
        }
    },
    "2": {
        tag: "MEMBER_INVITED",
        tagColor: "purple",
        status: "Success",
        statusColor: "green",
        title: "Invited k.anand@company.com (Role: RECRUITER)",
        sub: "Team invitation email sent with Recruiter administrative scope.",
        userAvatar: "BR",
        userAvatarColor: "dark",
        userName: "Bhopal R.",
        userRole: "Company Owner",
        userEmail: "owner@company.com",
        time: "Sep 27, 2026 at 04:30 PM",
        timeSub: "(1 day ago)",
        ip: "103.21.244.18",
        ipLocation: "🇮🇳 Bangalore, Karnataka, India",
        resource: "Team User / k.anand@company.com",
        userAgent: "Chrome 117.0.5938.92 (Windows 10)",
        json: {
            "action": "member_invited",
            "email": "k.anand@company.com",
            "role": "RECRUITER",
            "invited_by": "bhopal.r@company.com"
        }
    },
    "3": {
        tag: "AUTH_LOGIN",
        tagColor: "orange",
        status: "Success",
        statusColor: "green",
        title: "2FA authentication verified successfully",
        sub: "Multi-factor authentication challenge passed for user session.",
        userAvatar: "SJ",
        userAvatarColor: "purple",
        userName: "Sarah Jenkins",
        userRole: "Recruiter",
        userEmail: "s.jenkins@company.com",
        time: "Sep 27, 2026 at 09:05 AM",
        timeSub: "(1 day ago)",
        ip: "49.36.88.112",
        ipLocation: "🇮🇳 Mumbai, Maharashtra, India",
        resource: "Auth Session / Token #9042",
        userAgent: "Firefox 118.0 (macOS San Francisco)",
        json: {
            "action": "auth_login",
            "method": "2FA_TOTP",
            "session_id": "sess_90428174",
            "status": "authenticated"
        }
    },
    "4": {
        tag: "PERMISSION_CHANGE",
        tagColor: "green",
        status: "Success",
        statusColor: "green",
        title: "Updated recruiter permissions (Candidates: View, Jobs: Create)",
        sub: "Access control matrix updated for Recruiter role policy.",
        userAvatar: "BR",
        userAvatarColor: "dark",
        userName: "Bhopal R.",
        userRole: "Company Owner",
        userEmail: "owner@company.com",
        time: "Sep 26, 2026 at 06:20 PM",
        timeSub: "(2 days ago)",
        ip: "117.201.32.44",
        ipLocation: "🇮🇳 New Delhi, India",
        resource: "Role Permissions / Recruiter",
        userAgent: "Chrome 117.0.5938.92 (Windows 10)",
        json: {
            "action": "permission_change",
            "target_role": "RECRUITER",
            "granted": ["CANDIDATES_VIEW", "JOBS_CREATE"],
            "revoked": []
        }
    },
    "5": {
        tag: "INTERVIEW_SCHEDULED",
        tagColor: "purple",
        status: "Success",
        statusColor: "green",
        title: "Interview scheduled for Rohit Verma (Job #101)",
        sub: "Technical round interview slot confirmed with Google Meet integration.",
        userAvatar: "MC",
        userAvatarColor: "blue",
        userName: "Michael Chang",
        userRole: "Hiring Manager",
        userEmail: "m.chang@company.com",
        time: "Sep 25, 2026 at 11:18 AM",
        timeSub: "(3 days ago)",
        ip: "203.0.113.27",
        ipLocation: "🇺🇸 San Francisco, CA, USA",
        resource: "Candidate #8812 / Rohit Verma",
        userAgent: "Safari 16.5 (macOS)",
        json: {
            "action": "interview_scheduled",
            "candidate_id": 8812,
            "candidate": "Rohit Verma",
            "job_id": 101,
            "interviewer": "Michael Chang"
        }
    },
    "6": {
        tag: "CANDIDATE_MOVED",
        tagColor: "blue",
        status: "Success",
        statusColor: "green",
        title: "Moved candidate to Interview stage (Riya Mehta)",
        sub: "Candidate pipeline status changed from Screening to Interview.",
        userAvatar: "AR",
        userAvatarColor: "blue",
        userName: "Ananya Rao",
        userRole: "Panel Member",
        userEmail: "a.rao@company.com",
        time: "Sep 25, 2026 at 10:42 AM",
        timeSub: "(3 days ago)",
        ip: "157.51.102.76",
        ipLocation: "🇮🇳 Hyderabad, Telangana, India",
        resource: "Candidate Pipeline / Riya Mehta",
        userAgent: "Chrome 117.0.5938.92 (Windows 10)",
        json: {
            "action": "candidate_moved",
            "candidate": "Riya Mehta",
            "from_stage": "Screening",
            "to_stage": "Interview"
        }
    },
    "7": {
        tag: "LOGIN_FAILED",
        tagColor: "red",
        status: "Failed",
        statusColor: "red",
        title: "Failed login attempt (invalid password)",
        sub: "Security system logged an unsuccessful authentication attempt.",
        userAvatar: "👤",
        userAvatarColor: "gray",
        userName: "Unknown User",
        userRole: "External Client",
        userEmail: "unknown@external.net",
        time: "Sep 24, 2026 at 11:03 PM",
        timeSub: "(4 days ago)",
        ip: "185.199.109.4",
        ipLocation: "🇬🇧 London, United Kingdom",
        resource: "Auth Service / Security Gate",
        userAgent: "Python-urllib/3.10",
        json: {
            "action": "login_failed",
            "reason": "invalid_credentials",
            "attempts": 3,
            "flagged": true
        }
    },
    "8": {
        tag: "PROFILE_UPDATED",
        tagColor: "blue",
        status: "Success",
        statusColor: "green",
        title: "Company profile information updated",
        sub: "Company legal address and billing email updated.",
        userAvatar: "BR",
        userAvatarColor: "dark",
        userName: "Bhopal R.",
        userRole: "Company Owner",
        userEmail: "owner@company.com",
        time: "Sep 24, 2026 at 03:12 PM",
        timeSub: "(4 days ago)",
        ip: "103.21.244.18",
        ipLocation: "🇮🇳 Bangalore, Karnataka, India",
        resource: "Company Profile Settings",
        userAgent: "Chrome 117.0.5938.92 (Windows 10)",
        json: {
            "action": "profile_updated",
            "fields_changed": ["billing_email", "office_address"],
            "updated_by": "bhopal.r@company.com"
        }
    },
    "9": {
        tag: "SUBSCRIPTION_RENEW",
        tagColor: "green",
        status: "Success",
        statusColor: "green",
        title: "Enterprise Pro annual license renewed",
        sub: "System automatically processed plan renewal invoice #INV-9021.",
        userAvatar: "🏢",
        userAvatarColor: "gray",
        userName: "System",
        userRole: "system@hyrrapp.com",
        userEmail: "system@hyrrapp.com",
        time: "Sep 01, 2026 at 12:00 AM",
        timeSub: "(29 days ago)",
        ip: "10.0.4.12",
        ipLocation: "🌐 System Server Cluster",
        resource: "Subscription / Enterprise Plan",
        userAgent: "Hyrr Automated Billing Worker",
        json: {
            "action": "subscription_renew",
            "plan": "Enterprise Pro Annual",
            "invoice_id": "INV-9021",
            "amount": "$2,400.00"
        }
    },
    "10": {
        tag: "USER_DEACTIVATED",
        tagColor: "orange",
        status: "Success",
        statusColor: "green",
        title: "Deactivated user account (marketing@company.com)",
        sub: "User privileges revoked and active session token destroyed.",
        userAvatar: "BR",
        userAvatarColor: "dark",
        userName: "Bhopal R.",
        userRole: "Company Owner",
        userEmail: "owner@company.com",
        time: "Aug 31, 2026 at 05:45 PM",
        timeSub: "(30 days ago)",
        ip: "103.21.244.18",
        ipLocation: "🇮🇳 Bangalore, Karnataka, India",
        resource: "User Account / marketing@company.com",
        userAgent: "Chrome 117.0.5938.92 (Windows 10)",
        json: {
            "action": "user_deactivated",
            "target_email": "marketing@company.com",
            "deactivated_by": "bhopal.r@company.com"
        }
    }
};

let currentPage = 1;
let pageSize = 10;

// ==================================================
// INITIALIZATION
// ==================================================
export async function initAuditLogs() {
    setupEventListeners();
    setupFilterDrawer();
    bindThreeDotsDropdowns();
    bindButtonClickEvents();
    bindPaginationEvents();
    await loadAuditLogs();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initAuditLogs);
} else {
    initAuditLogs();
}

// ==================================================
// TOAST NOTIFICATION HELPER
// ==================================================
function showToast(message, type = 'success') {
    let container = document.getElementById('co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'co-toast-container';
        container.style.cssText = 'position: fixed; top: 24px; right: 24px; z-index: 99999; display: flex; flex-direction: column; gap: 10px; pointer-events: none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.style.cssText = `
        background: ${type === 'success' ? '#0f172a' : '#991b1b'};
        color: #ffffff;
        padding: 12px 18px;
        border-radius: 8px;
        font-size: 13px;
        font-weight: 500;
        box-shadow: 0 10px 25px rgba(0,0,0,0.15);
        display: flex;
        align-items: center;
        gap: 10px;
        pointer-events: auto;
        opacity: 0;
        transform: translateY(-8px);
        transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
    `;

    toast.innerHTML = `
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="${type === 'success' ? '#10b981' : '#f87171'}" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
        <span>${escapeHtml(message)}</span>
    `;

    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(-8px)';
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

// ==================================================
// EVENT LISTENERS & FILTERING
// ==================================================
function setupEventListeners() {
    // Search Bar Input
    const searchInput = document.getElementById('co-audit-search');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            currentPage = 1;
            filterAuditLogs();
        });
    }

    // Filter Dropdowns
    const typeFilter = document.getElementById('co-filter-event-type');
    if (typeFilter) typeFilter.addEventListener('change', () => { currentPage = 1; filterAuditLogs(); });

    const userFilter = document.getElementById('co-filter-user');
    if (userFilter) userFilter.addEventListener('change', () => { currentPage = 1; filterAuditLogs(); });

    const statusFilter = document.getElementById('co-filter-status');
    if (statusFilter) statusFilter.addEventListener('change', () => { currentPage = 1; filterAuditLogs(); });

    // Rows per page dropdown
    const rowsSelect = document.getElementById('co-pag-rows-select');
    if (rowsSelect) {
        rowsSelect.addEventListener('change', (e) => {
            pageSize = parseInt(e.target.value, 10) || 10;
            currentPage = 1;
            filterAuditLogs();
        });
    }

    // Middle Modal Overlay Close Handlers
    const overlay = document.getElementById('co-audit-modal-overlay');
    const closeBtnHeader = document.getElementById('co-btn-close-details');
    const closeBtnFooter = document.getElementById('co-btn-close-details-footer');

    const closeModal = () => {
        if (overlay) overlay.classList.add('hidden');
        document.querySelectorAll('.co-audit-row').forEach(r => r.classList.remove('active'));
    };

    if (closeBtnHeader) closeBtnHeader.addEventListener('click', closeModal);
    if (closeBtnFooter) closeBtnFooter.addEventListener('click', closeModal);

    if (overlay) {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) closeModal();
        });
    }

    // Copy JSON Button inside Modal
    const copyJsonBtn = document.getElementById('co-btn-copy-json');
    if (copyJsonBtn) {
        copyJsonBtn.addEventListener('click', () => {
            const jsonBox = document.getElementById('co-ad-json-box');
            if (jsonBox) {
                navigator.clipboard.writeText(jsonBox.innerText).then(() => {
                    showToast('Event JSON payload copied to clipboard!');
                    const origHtml = copyJsonBtn.innerHTML;
                    copyJsonBtn.innerHTML = `
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        <span>Copied!</span>
                    `;
                    setTimeout(() => copyJsonBtn.innerHTML = origHtml, 1800);
                }).catch(() => {
                    showToast('Failed to copy JSON payload to clipboard', 'error');
                });
            }
        });
    }

    // Document Global Click to Close Dropdowns & Keyboard ESC
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.co-dropdown-wrap')) {
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
        }
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeModal();
            closeFilterDrawer();
            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
        }
    });
}

// ==================================================
// RIGHT SLIDE-IN FILTER DRAWER
// ==================================================
function setupFilterDrawer() {
    const moreFiltersBtn = document.getElementById('co-btn-more-filters');
    const drawerOverlay = document.getElementById('co-filter-drawer-overlay');
    const closeDrawerBtn = document.getElementById('co-btn-close-filter-drawer');
    const resetBtn = document.getElementById('co-btn-reset-filters');
    const applyBtn = document.getElementById('co-btn-apply-filters');

    if (moreFiltersBtn && drawerOverlay) {
        moreFiltersBtn.addEventListener('click', () => {
            drawerOverlay.classList.remove('hidden');
        });
    }

    const closeFilterDrawer = () => {
        if (drawerOverlay) drawerOverlay.classList.add('hidden');
    };

    if (closeDrawerBtn) closeDrawerBtn.addEventListener('click', closeFilterDrawer);

    if (drawerOverlay) {
        drawerOverlay.addEventListener('click', (e) => {
            if (e.target === drawerOverlay) closeFilterDrawer();
        });
    }

    if (resetBtn) {
        resetBtn.addEventListener('click', () => {
            const ipInput = document.getElementById('co-fd-ip-input');
            if (ipInput) ipInput.value = '';

            const roleSelect = document.getElementById('co-fd-role-select');
            if (roleSelect) roleSelect.value = '';

            const searchInput = document.getElementById('co-audit-search');
            if (searchInput) searchInput.value = '';

            currentPage = 1;
            filterAuditLogs();
            closeFilterDrawer();
        });
    }

    if (applyBtn) {
        applyBtn.addEventListener('click', () => {
            const ipInput = document.getElementById('co-fd-ip-input')?.value || '';
            const searchInput = document.getElementById('co-audit-search');
            if (ipInput && searchInput) {
                searchInput.value = ipInput;
            }
            currentPage = 1;
            filterAuditLogs();
            closeFilterDrawer();
        });
    }
}

function closeFilterDrawer() {
    const drawerOverlay = document.getElementById('co-filter-drawer-overlay');
    if (drawerOverlay) drawerOverlay.classList.add('hidden');
}

// ==================================================
// THREE DOTS DROPDOWN ACTIONS
// ==================================================
function bindThreeDotsDropdowns() {
    const tbody = document.getElementById('co-audit-tbody');
    if (!tbody) return;

    tbody.addEventListener('click', (e) => {
        const threeDotsBtn = e.target.closest('.btn-three-dots');
        if (threeDotsBtn) {
            e.stopPropagation();
            const wrap = threeDotsBtn.closest('.co-dropdown-wrap');
            const dropdown = wrap?.querySelector('.co-action-dropdown');

            document.querySelectorAll('.co-action-dropdown').forEach(d => {
                if (d !== dropdown) d.classList.add('hidden');
            });

            if (dropdown) dropdown.classList.toggle('hidden');
            return;
        }

        // Dropdown Items
        const item = e.target.closest('.co-dropdown-item');
        if (item) {
            const row = item.closest('.co-audit-row');
            const eventId = row?.getAttribute('data-event-id');
            const data = EVENT_DETAILS_MAP[eventId];

            if (item.classList.contains('item-view-details')) {
                openEventDetailsModal(row, eventId);
            } else if (item.classList.contains('item-copy-json')) {
                if (data) {
                    navigator.clipboard.writeText(JSON.stringify(data.json, null, 2)).then(() => {
                        showToast('Event JSON payload copied to clipboard!');
                    }).catch(() => {
                        showToast('Failed to copy JSON payload', 'error');
                    });
                }
            } else if (item.classList.contains('item-filter-user')) {
                const searchInput = document.getElementById('co-audit-search');
                if (searchInput && data) {
                    searchInput.value = data.userName;
                    currentPage = 1;
                    filterAuditLogs();
                }
            } else if (item.classList.contains('item-filter-ip')) {
                const searchInput = document.getElementById('co-audit-search');
                if (searchInput && data) {
                    searchInput.value = data.ip;
                    currentPage = 1;
                    filterAuditLogs();
                }
            }

            document.querySelectorAll('.co-action-dropdown').forEach(d => d.classList.add('hidden'));
        }
    });
}

// ==================================================
// DYNAMIC FILTER & PAGINATION MATH
// ==================================================
function filterAuditLogs() {
    const query = (document.getElementById('co-audit-search')?.value || '').toLowerCase().trim();
    const eventType = (document.getElementById('co-filter-event-type')?.value || '').toLowerCase().trim();
    const userVal = (document.getElementById('co-filter-user')?.value || '').toLowerCase().trim();
    const statusVal = (document.getElementById('co-filter-status')?.value || '').toLowerCase().trim();

    const rows = Array.from(document.querySelectorAll('#co-audit-tbody .co-audit-row'));
    let matchingRows = [];

    rows.forEach(row => {
        const text = row.innerText.toLowerCase();
        const matchesQuery = !query || text.includes(query);
        const matchesType = !eventType || text.includes(eventType);
        const matchesUser = !userVal || text.includes(userVal);
        const matchesStatus = !statusVal || text.includes(statusVal);

        if (matchesQuery && matchesType && matchesUser && matchesStatus) {
            matchingRows.push(row);
        } else {
            row.style.display = 'none';
        }
    });

    const totalMatching = matchingRows.length;
    const totalPages = Math.max(1, Math.ceil(totalMatching / pageSize));
    if (currentPage > totalPages) currentPage = totalPages;
    if (currentPage < 1) currentPage = 1;

    const startIndex = (currentPage - 1) * pageSize;
    const endIndex = Math.min(startIndex + pageSize, totalMatching);

    rows.forEach(row => {
        if (matchingRows.includes(row)) {
            const index = matchingRows.indexOf(row);
            if (index >= startIndex && index < endIndex) {
                row.style.display = '';
            } else {
                row.style.display = 'none';
            }
        }
    });

    // Update Pagination Count Info dynamically
    const pagInfo = document.querySelector('.co-pag-info');
    if (pagInfo) {
        const fromNum = totalMatching === 0 ? 0 : startIndex + 1;
        pagInfo.innerHTML = `Showing <span class="co-pag-highlight">${fromNum}–${endIndex}</span> of <span class="co-pag-highlight">${totalMatching}</span> events`;
    }

    renderPaginationControls(totalMatching, totalPages);
}

function renderPaginationControls(totalMatching, totalPages) {
    const pagesContainer = document.querySelector('.co-pag-pages');
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');

    if (prevBtn) {
        if (currentPage <= 1) {
            prevBtn.classList.add('disabled');
        } else {
            prevBtn.classList.remove('disabled');
        }
    }

    if (nextBtn) {
        if (currentPage >= totalPages) {
            nextBtn.classList.add('disabled');
        } else {
            nextBtn.classList.remove('disabled');
        }
    }

    if (pagesContainer) {
        let pagesHTML = '';
        for (let p = 1; p <= totalPages; p++) {
            pagesHTML += `<button type="button" class="co-pag-num ${p === currentPage ? 'active' : ''}" data-page="${p}">${p}</button>`;
        }
        pagesContainer.innerHTML = pagesHTML;

        pagesContainer.querySelectorAll('.co-pag-num').forEach(btn => {
            btn.addEventListener('click', () => {
                const page = parseInt(btn.getAttribute('data-page'), 10);
                if (!isNaN(page) && page !== currentPage) {
                    currentPage = page;
                    filterAuditLogs();
                }
            });
        });
    }
}

// ==================================================
// VIEW LOG BUTTON & MODAL POPUP TRIGGER
// ==================================================
function bindButtonClickEvents() {
    const tbody = document.getElementById('co-audit-tbody');
    if (!tbody) return;

    tbody.addEventListener('click', (e) => {
        const btn = e.target.closest('.co-btn-view-log');
        if (!btn) return;

        const row = btn.closest('.co-audit-row');
        if (!row) return;

        const eventId = row.getAttribute('data-event-id');
        openEventDetailsModal(row, eventId);
    });
}

function openEventDetailsModal(row, eventId) {
    document.querySelectorAll('.co-audit-row').forEach(r => r.classList.remove('active'));
    if (row) row.classList.add('active');

    const overlay = document.getElementById('co-audit-modal-overlay');
    const panelCard = document.getElementById('co-audit-details-panel');

    if (overlay && panelCard) {
        overlay.classList.remove('hidden');
        panelCard.style.animation = 'none';
        panelCard.offsetHeight;
        panelCard.style.animation = '';
    }

    const data = EVENT_DETAILS_MAP[eventId];
    if (!data) return;

    const iconBox = document.getElementById('co-ad-icon-box');
    if (iconBox) iconBox.className = `co-ad-icon-box ${data.tagColor}`;

    const tagEl = document.getElementById('co-ad-event-tag');
    if (tagEl) {
        tagEl.className = `co-event-tag ${data.tagColor}`;
        tagEl.innerText = data.tag;
    }

    const statusEl = document.getElementById('co-ad-status-pill');
    if (statusEl) {
        statusEl.className = `co-status-pill ${data.statusColor}`;
        statusEl.innerText = data.status;
    }

    const titleEl = document.getElementById('co-ad-title');
    if (titleEl) titleEl.innerText = data.title;

    const subEl = document.getElementById('co-ad-sub');
    if (subEl) subEl.innerText = data.sub;

    const avatarEl = document.getElementById('co-ad-user-avatar');
    if (avatarEl) {
        avatarEl.className = `co-avatar ${data.userAvatarColor}`;
        avatarEl.innerText = data.userAvatar;
    }

    const userNameEl = document.getElementById('co-ad-user-name');
    if (userNameEl) userNameEl.innerText = data.userName;

    const userRoleEl = document.getElementById('co-ad-user-role');
    if (userRoleEl) userRoleEl.innerText = data.userRole;

    const userEmailEl = document.getElementById('co-ad-user-email');
    if (userEmailEl) userEmailEl.innerText = data.userEmail;

    const timeEl = document.getElementById('co-ad-time');
    if (timeEl) timeEl.innerText = data.time;

    const timeSubEl = document.getElementById('co-ad-time-sub');
    if (timeSubEl) timeSubEl.innerText = data.timeSub;

    const ipEl = document.getElementById('co-ad-ip');
    if (ipEl) ipEl.innerText = data.ip;

    const ipLocEl = document.getElementById('co-ad-ip-loc');
    if (ipLocEl) ipLocEl.innerText = data.ipLocation;

    const resourceEl = document.getElementById('co-ad-resource');
    if (resourceEl) resourceEl.innerText = data.resource;

    const agentEl = document.getElementById('co-ad-user-agent');
    if (agentEl) agentEl.innerText = data.userAgent;

    const jsonBox = document.getElementById('co-ad-json-box');
    if (jsonBox) jsonBox.innerText = JSON.stringify(data.json, null, 2);
}

// ==================================================
// PAGINATION INTERACTION PREV / NEXT
// ==================================================
function bindPaginationEvents() {
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (currentPage > 1) {
                currentPage--;
                filterAuditLogs();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            const rows = Array.from(document.querySelectorAll('#co-audit-tbody .co-audit-row'));
            const totalMatching = rows.filter(r => r.style.display !== 'none').length;
            const totalPages = Math.max(1, Math.ceil(totalMatching / pageSize));
            if (currentPage < totalPages) {
                currentPage++;
                filterAuditLogs();
            }
        });
    }
}

// ==================================================
// BACKEND API INTEGRATION (REAL DATA SYNC)
// ==================================================
async function getActiveCompanyId() {
    let companyId = null;
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }
    } catch (e) {}

    if (!companyId) {
        try {
            const stored = localStorage.getItem('current_company_id');
            if (stored) companyId = parseInt(stored, 10);
        } catch (e) {}
    }

    return companyId || 1;
}

async function loadAuditLogs() {
    try {
        const companyId = await getActiveCompanyId();

        const [statsRes, logsRes] = await Promise.all([
            auditLogsApi.getAuditStats(companyId).catch(() => null),
            auditLogsApi.getActivityLogs(companyId, { page: 0, size: 100 }).catch(() => null)
        ]);

        if (statsRes && statsRes.data) {
            bindStats(statsRes.data);
        }

        if (logsRes && logsRes.data && Array.isArray(logsRes.data) && logsRes.data.length > 0) {
            renderBackendAuditLogs(logsRes.data);
        } else {
            filterAuditLogs();
        }
    } catch (e) {
        console.warn('Using standard system event timeline for audit logs UI.', e);
        filterAuditLogs();
    }
}

function bindStats(stats) {
    const metricCards = document.querySelectorAll('.co-metrics-grid .co-metric-card .co-mc-val');
    if (metricCards.length >= 5 && stats) {
        if (stats.totalEvents !== undefined) metricCards[0].textContent = stats.totalEvents;
        if (stats.authEvents !== undefined) metricCards[1].textContent = stats.authEvents;
        if (stats.userEvents !== undefined) metricCards[2].textContent = stats.userEvents;
        if (stats.recruitmentEvents !== undefined) metricCards[3].textContent = stats.recruitmentEvents;
        if (stats.systemEvents !== undefined) metricCards[4].textContent = stats.systemEvents;
    }
}

function renderBackendAuditLogs(logsList) {
    const tbody = document.getElementById('co-audit-tbody');
    if (!tbody || !logsList || logsList.length === 0) return;

    tbody.innerHTML = logsList.map((log, index) => {
        const eventId = String(log.id || (index + 1));
        const action = log.actionType || log.action || 'SYSTEM_EVENT';
        const tagColor = getTagColor(action);
        const description = log.description || log.details || 'System activity registered';
        const userName = log.actorName || log.userName || 'Bhopal R.';
        const userRole = log.targetRole || log.userRole || 'Company Owner';
        const initials = userName ? userName.split(' ').map(n=>n[0]).join('').substring(0,2).toUpperCase() : 'BR';
        const ip = log.ipAddress || log.ip || '103.21.244.18';
        const status = (log.status || 'SUCCESS').toUpperCase() === 'SUCCESS' ? 'Success' : 'Failed';
        const statusColor = status === 'Success' ? 'green' : 'red';
        const formattedDate = log.createdAtFormatted || log.date || 'Sep 28, 2026';
        const formattedTime = log.timeFormatted || log.time || '10:14 AM';

        EVENT_DETAILS_MAP[eventId] = {
            tag: action,
            tagColor: tagColor,
            status: status,
            statusColor: statusColor,
            title: description,
            sub: log.details || description,
            userAvatar: initials,
            userAvatarColor: 'dark',
            userName: userName,
            userRole: userRole,
            userEmail: log.targetEmail || 'owner@company.com',
            time: `${formattedDate} at ${formattedTime}`,
            timeSub: `(${formattedDate})`,
            ip: ip,
            ipLocation: log.ipLocation || '🇮🇳 India',
            resource: log.resource || 'System Audit Event',
            userAgent: log.userAgent || 'Chrome 117.0 (Windows 10)',
            json: {
                "id": eventId,
                "action": action.toLowerCase(),
                "description": description,
                "performed_by": userName,
                "role": userRole,
                "ip_address": ip,
                "status": status.toLowerCase(),
                "timestamp": `${formattedDate} ${formattedTime}`
            }
        };

        return `
            <tr class="co-audit-row" data-event-id="${eventId}">
                <td>
                    <div class="co-event-pill-wrap">
                        <div class="co-event-icon ${tagColor}">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                        </div>
                        <span class="co-event-tag ${tagColor}">${escapeHtml(action)}</span>
                    </div>
                </td>
                <td class="co-td-desc">${escapeHtml(description)}</td>
                <td>
                    <div class="co-user-cell">
                        <div class="co-avatar dark">${escapeHtml(initials)}</div>
                        <div class="co-user-text">
                            <span class="name">${escapeHtml(userName)}</span>
                            <span class="role">${escapeHtml(userRole)}</span>
                        </div>
                    </div>
                </td>
                <td><span class="co-ip-text">${escapeHtml(ip)}</span></td>
                <td class="co-td-time">${escapeHtml(formattedDate)}<br><span class="sub">${escapeHtml(formattedTime)}</span></td>
                <td><span class="co-status-pill ${statusColor}">${escapeHtml(status)}</span></td>
                <td class="co-td-actions">
                    <button type="button" class="co-btn-view-log btn-view-event" title="Click to open Event Details popup">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                        <span>View Log</span>
                    </button>
                    <div class="co-dropdown-wrap">
                        <button type="button" class="co-btn-icon-more btn-three-dots" title="More Actions">⋮</button>
                        <div class="co-action-dropdown hidden">
                            <button class="co-dropdown-item item-view-details">
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                <span>View Log Details</span>
                            </button>
                            <button class="co-dropdown-item item-copy-json">
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                                <span>Copy Event JSON</span>
                            </button>
                            <button class="co-dropdown-item item-filter-user">
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                                <span>Filter by ${escapeHtml(userName)}</span>
                            </button>
                            <button class="co-dropdown-item item-filter-ip">
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/></svg>
                                <span>Filter IP: ${escapeHtml(ip)}</span>
                            </button>
                        </div>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    filterAuditLogs();
}

function getTagColor(action) {
    const act = (action || '').toUpperCase();
    if (act.includes('JOB') || act.includes('CANDIDATE')) return 'blue';
    if (act.includes('AUTH') || act.includes('LOGIN')) return 'orange';
    if (act.includes('MEMBER') || act.includes('INTERVIEW')) return 'purple';
    if (act.includes('PERMISSION') || act.includes('SUBSCRIBE')) return 'green';
    if (act.includes('FAIL') || act.includes('DEACTIVATE')) return 'red';
    return 'blue';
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
