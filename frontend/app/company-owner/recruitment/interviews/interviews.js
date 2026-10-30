// ==================================================
// COMPANY OWNER RECRUITMENT - INTERVIEWS COMMAND JS
// Location: company-owner/recruitment/interviews/interviews.js
// ==================================================

import { interviewsApi } from './interviews.api.js';

let currentPage = 1;
let pageSize = 6;
let totalItems = 48;
let currentTabFilter = 'all';
let searchQuery = '';
let statusFilterVal = '';
let platformFilterVal = '';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initInterviews() {
    setupEventListeners();
    setupPaginationListeners();
    await loadInterviews();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInterviews);
} else {
    initInterviews();
}

// ==================================================
// EVENT LISTENERS SETUP
// ==================================================
// ==================================================
// EVENT LISTENERS SETUP & MODAL POPUPS
// ==================================================
function setupEventListeners() {
    // Modal Close button & backdrop click
    const closeBtn = document.getElementById('co-modal-close');
    const cancelBtn = document.getElementById('modal-btn-cancel');
    const backdrop = document.getElementById('co-global-modal');

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);
    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeModal();
        });
    }

    // Schedule interview action button
    const scheduleBtn = document.getElementById('co-btn-schedule-interview');
    if (scheduleBtn) {
        scheduleBtn.addEventListener('click', () => {
            openModal({
                title: 'Schedule New Interview Round',
                iconSvg: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="12" y1="11" x2="12" y2="17"/><line x1="9" y1="14" x2="15" y2="14"/></svg>`,
                bodyHtml: `
                    <form id="co-modal-sched-form">
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Candidate Name *</label>
                            <select class="co-modal-select" required>
                                <option>Priya Sharma (Senior Java Developer)</option>
                                <option>Rohit Verma (Frontend Engineer)</option>
                                <option>Alex Johnson (Principal Architect)</option>
                                <option>Sneha Latha (Staff Product Designer)</option>
                            </select>
                        </div>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Interview Stage / Round *</label>
                            <select class="co-modal-select" required>
                                <option>Round 1: System Architecture & Coding</option>
                                <option>Round 2: Distributed Systems Deep Dive</option>
                                <option>Round 3: Executive & Culture Fit</option>
                            </select>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
                            <div class="co-modal-form-group">
                                <label class="co-modal-label">Date *</label>
                                <input type="date" class="co-modal-input" value="2026-10-06" required>
                            </div>
                            <div class="co-modal-form-group">
                                <label class="co-modal-label">Time *</label>
                                <input type="time" class="co-modal-input" value="14:30" required>
                            </div>
                        </div>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Interviewer Panel Lead *</label>
                            <select class="co-modal-select" required>
                                <option>Vikram Sen (VP Cloud Systems)</option>
                                <option>Ananya Rao (Dir. Product Design)</option>
                                <option>Dr. Aris Thorne (Head of Applied AI)</option>
                            </select>
                        </div>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Video Conference Platform</label>
                            <select class="co-modal-select">
                                <option>Google Meet (Auto-generated link)</option>
                                <option>Zoom Video Room</option>
                                <option>Hirr Encrypted Enterprise Room</option>
                            </select>
                        </div>
                    </form>
                `,
                confirmText: 'Dispatch Invites & Schedule →',
                onConfirm: () => {
                    showToast('Interview round scheduled and calendar invites dispatched!', 'success');
                }
            });
        });
    }

    // Top Filter Tabs (All Upcoming vs Happening Today)
    const filterTabs = document.querySelectorAll('.co-cmd-tab');
    filterTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            filterTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentTabFilter = tab.getAttribute('data-filter') || 'all';
            currentPage = 1;
            filterAndPaginateCards();
        });
    });

    // Real-time Search Input
    const searchInput = document.getElementById('co-search-interviews');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            searchQuery = e.target.value.trim().toLowerCase();
            currentPage = 1;
            filterAndPaginateCards();
        });
    }

    // Status Dropdown Filter
    const statusSelect = document.getElementById('co-filter-status');
    if (statusSelect) {
        statusSelect.addEventListener('change', (e) => {
            statusFilterVal = e.target.value;
            currentPage = 1;
            filterAndPaginateCards();
        });
    }

    // Platform Dropdown Filter
    const platformSelect = document.getElementById('co-filter-platform');
    if (platformSelect) {
        platformSelect.addEventListener('change', (e) => {
            platformFilterVal = e.target.value;
            currentPage = 1;
            filterAndPaginateCards();
        });
    }

    setupDropdownListeners();
}

// ==================================================
// REUSABLE MODAL POPUP ENGINE
// ==================================================
export function openModal({ title, iconSvg, bodyHtml, confirmText = 'Confirm', cancelText = 'Cancel', isDanger = false, onConfirm }) {
    const backdrop = document.getElementById('co-global-modal');
    const modalTitle = document.getElementById('modal-title');
    const modalIcon = document.getElementById('modal-icon');
    const modalBody = document.getElementById('modal-body');
    const modalConfirmBtn = document.getElementById('modal-btn-confirm');
    const modalCancelBtn = document.getElementById('modal-btn-cancel');

    if (!backdrop) return;

    modalTitle.textContent = title;
    modalBody.innerHTML = bodyHtml;
    modalConfirmBtn.textContent = confirmText;
    modalCancelBtn.textContent = cancelText;

    if (iconSvg) {
        modalIcon.innerHTML = iconSvg;
    }

    if (isDanger) {
        modalIcon.className = 'co-mh-icon danger';
        modalConfirmBtn.className = 'co-btn-modal-primary danger';
    } else {
        modalIcon.className = 'co-mh-icon';
        modalConfirmBtn.className = 'co-btn-modal-primary';
    }

    backdrop.classList.add('active');

    // Re-bind click event to strip previous listeners
    const newConfirmBtn = modalConfirmBtn.cloneNode(true);
    modalConfirmBtn.parentNode.replaceChild(newConfirmBtn, modalConfirmBtn);

    newConfirmBtn.addEventListener('click', () => {
        if (onConfirm) onConfirm();
        closeModal();
    });
}

export function closeModal() {
    const backdrop = document.getElementById('co-global-modal');
    if (backdrop) {
        backdrop.classList.remove('active');
    }
}

// ==================================================
// DROPDOWN MENU & ACTION EVENT HANDLERS
// ==================================================
function setupDropdownListeners() {
    document.addEventListener('click', (e) => {
        const menuBtn = e.target.closest('.co-ic-menu-btn');
        const dropdownItem = e.target.closest('.co-ic-dropdown-item');
        const joinBtn = e.target.closest('.co-btn-ic-primary');
        const rubricBtn = e.target.closest('.co-btn-ic-outline');

        // 1. Join Call Button Popup
        if (joinBtn) {
            e.stopPropagation();
            const card = joinBtn.closest('.co-icard');
            const candName = card ? (card.querySelector('.co-ic-cand-name')?.innerText || 'Priya Sharma') : 'Priya Sharma';
            const roundTitle = card ? (card.querySelector('.co-ic-round-sub')?.innerText || 'Round 2: Technical Interview') : 'Round 2: Technical Interview';
            const timeText = card ? (card.querySelector('.co-ic-tb-line')?.innerText || 'Today • 3:00 PM IST') : 'Today • 3:00 PM IST';
            const roomLink = 'https://meet.google.com/hirr-sys-deep';

            openModal({
                title: 'Join Live Interview Room',
                iconSvg: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>`,
                bodyHtml: `
                    <div class="co-modal-detail-card">
                        <div class="co-m-row"><span class="co-m-label">Candidate:</span><span class="co-m-val">${candName}</span></div>
                        <div class="co-m-row"><span class="co-m-label">Round:</span><span class="co-m-val">${roundTitle}</span></div>
                        <div class="co-m-row"><span class="co-m-label">Scheduled Time:</span><span class="co-m-val">${timeText}</span></div>
                        <div class="co-m-row"><span class="co-m-label">Platform:</span><span class="co-m-val">Google Meet (Encrypted HD)</span></div>
                    </div>
                    <div class="co-modal-form-group">
                        <label class="co-modal-label">Meeting Room Link</label>
                        <input type="text" class="co-modal-input" value="${roomLink}" readonly>
                    </div>
                `,
                confirmText: 'Launch Video Room →',
                onConfirm: () => {
                    window.open(roomLink, '_blank');
                }
            });
            return;
        }

        // 2. Rubric & CV Button Popup
        if (rubricBtn && !rubricBtn.closest('.co-modal-footer')) {
            e.stopPropagation();
            const card = rubricBtn.closest('.co-icard');
            const candName = card ? (card.querySelector('.co-ic-cand-name')?.innerText || 'Priya Sharma') : 'Priya Sharma';
            const roleText = card ? (card.querySelector('.co-ic-cand-role')?.innerText || 'Senior Java Developer') : 'Senior Java Developer';

            openModal({
                title: `${candName} — Rubric & Evaluation Dossier`,
                iconSvg: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>`,
                bodyHtml: `
                    <div class="co-modal-detail-card">
                        <div class="co-m-row"><span class="co-m-label">Candidate Match Score:</span><span class="co-m-val" style="color:#047857;">⭐ 9.4 / 10 (94% Match)</span></div>
                        <div class="co-m-row"><span class="co-m-label">Target Position:</span><span class="co-m-val">${roleText}</span></div>
                    </div>
                    <div class="co-modal-form-group">
                        <label class="co-modal-label">Evaluation Rubric Breakdown</label>
                        <div style="display:flex; flex-direction:column; gap:8px; margin-top:6px;">
                            <div class="co-m-row"><span>System Architecture:</span><strong>9.5 / 10</strong></div>
                            <div class="co-m-row"><span>Distributed Systems & Concurrency:</span><strong>9.2 / 10</strong></div>
                            <div class="co-m-row"><span>Technical Leadership:</span><strong>9.5 / 10</strong></div>
                        </div>
                    </div>
                `,
                confirmText: 'Download Resume (PDF)',
                onConfirm: () => {
                    showToast(`Downloading candidate resume dossier for ${candName}...`, 'success');
                }
            });
            return;
        }

        // 3. Toggle dropdown menu on 3-dots click
        if (menuBtn) {
            e.stopPropagation();
            const wrapper = menuBtn.closest('.co-ic-menu-wrapper');
            const dropdown = wrapper ? wrapper.querySelector('.co-ic-dropdown-menu') : null;

            // Close all other open dropdowns first
            document.querySelectorAll('.co-ic-dropdown-menu.show').forEach(menu => {
                if (menu !== dropdown) {
                    menu.classList.remove('show');
                    const otherBtn = menu.closest('.co-ic-menu-wrapper')?.querySelector('.co-ic-menu-btn');
                    if (otherBtn) otherBtn.classList.remove('active');
                }
            });

            if (dropdown) {
                const isOpen = dropdown.classList.contains('show');
                if (isOpen) {
                    dropdown.classList.remove('show');
                    menuBtn.classList.remove('active');
                } else {
                    dropdown.classList.add('show');
                    menuBtn.classList.add('active');
                }
            }
            return;
        }

        // 4. Handle dropdown item action click
        if (dropdownItem) {
            e.stopPropagation();
            const card = dropdownItem.closest('.co-icard');
            const candName = card ? (card.querySelector('.co-ic-cand-name')?.innerText || 'Candidate') : 'Candidate';
            
            // Close active dropdown menu
            const dropdownMenu = dropdownItem.closest('.co-ic-dropdown-menu');
            if (dropdownMenu) {
                dropdownMenu.classList.remove('show');
                const btn = dropdownMenu.closest('.co-ic-menu-wrapper')?.querySelector('.co-ic-menu-btn');
                if (btn) btn.classList.remove('active');
            }

            if (dropdownItem.classList.contains('action-reschedule')) {
                openModal({
                    title: `Reschedule Round for ${candName}`,
                    iconSvg: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><polyline points="12 10 12 14 15 14"/></svg>`,
                    bodyHtml: `
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">New Interview Date</label>
                            <input type="date" class="co-modal-input" value="2026-10-08">
                        </div>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">New Start Time</label>
                            <input type="time" class="co-modal-input" value="15:00">
                        </div>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Reason for Rescheduling</label>
                            <input type="text" class="co-modal-input" placeholder="Panelist conflict / Candidate request...">
                        </div>
                    `,
                    confirmText: 'Confirm Reschedule →',
                    onConfirm: () => {
                        showToast(`Interview rescheduled for ${candName}!`, 'success');
                    }
                });
            } else if (dropdownItem.classList.contains('action-panel')) {
                openModal({
                    title: `Re-assign Interviewer Panel for ${candName}`,
                    iconSvg: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-3-3.87"/><path d="M9 21v-2a4 4 0 0 1 3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/><circle cx="9" cy="7" r="4"/></svg>`,
                    bodyHtml: `
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Lead Interviewer</label>
                            <select class="co-modal-select">
                                <option>Vikram Sen (VP Cloud Systems)</option>
                                <option>Rahul Sharma (Staff SRE)</option>
                                <option>Ananya Rao (Dir. Product Design)</option>
                            </select>
                        </div>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Co-Interviewer / Observer</label>
                            <select class="co-modal-select">
                                <option>Rahul Sharma (Staff SRE)</option>
                                <option>Deepika Sen (VP People)</option>
                                <option>Vikram Malhotra (Company Owner)</option>
                            </select>
                        </div>
                    `,
                    confirmText: 'Update Panel Re-assignment →',
                    onConfirm: () => {
                        showToast(`Interviewer panel updated for ${candName}!`, 'success');
                    }
                });
            } else if (dropdownItem.classList.contains('action-reminder')) {
                showToast(`Candidate notification reminder sent to ${candName}!`, 'success');
            } else if (dropdownItem.classList.contains('action-resume')) {
                showToast(`Opening candidate resume/CV for ${candName}...`, 'info');
            } else if (dropdownItem.classList.contains('action-copy')) {
                const link = dropdownItem.getAttribute('data-link') || 'https://meet.google.com/hirr';
                if (navigator.clipboard) {
                    navigator.clipboard.writeText(link).then(() => {
                        showToast('Meeting link copied to clipboard!', 'success');
                    });
                }
            } else if (dropdownItem.classList.contains('action-cancel')) {
                openModal({
                    title: `Cancel Interview for ${candName}`,
                    iconSvg: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>`,
                    isDanger: true,
                    bodyHtml: `
                        <p style="color:#B91C1C; font-weight:500; margin-bottom:12px;">Are you sure you want to cancel this interview round for <strong>${candName}</strong>?</p>
                        <div class="co-modal-form-group">
                            <label class="co-modal-label">Cancellation Reason</label>
                            <input type="text" class="co-modal-input" placeholder="Candidate withdrew / Requisition closed...">
                        </div>
                    `,
                    confirmText: 'Yes, Cancel Interview',
                    onConfirm: () => {
                        showToast(`Interview for ${candName} cancelled.`, 'warning');
                    }
                });
            }
            return;
        }

        // Clicked outside — close all open dropdown menus
        document.querySelectorAll('.co-ic-dropdown-menu.show').forEach(menu => {
            menu.classList.remove('show');
            const btn = menu.closest('.co-ic-menu-wrapper')?.querySelector('.co-ic-menu-btn');
            if (btn) btn.classList.remove('active');
        });
    });
}

function showToast(message, type = 'info') {
    let container = document.querySelector('.co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.className = 'co-toast-container';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `co-toast ${type}`;
    let iconSvg = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>';
    if (type === 'success') {
        iconSvg = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>';
    } else if (type === 'warning') {
        iconSvg = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>';
    }

    toast.innerHTML = `${iconSvg}<span>${message}</span>`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.animation = 'coToastOut 0.2s cubic-bezier(0.16, 1, 0.3, 1) forwards';
        setTimeout(() => toast.remove(), 200);
    }, 3200);
}

// ==================================================
// PAGINATION LISTENERS & STATE
// ==================================================
function setupPaginationListeners() {
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');
    const sizeSelect = document.getElementById('co-pag-size-select');
    const pageNumContainer = document.getElementById('co-pag-pages');

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (currentPage > 1) {
                currentPage--;
                updatePaginationUI();
                filterAndPaginateCards();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            const maxPages = Math.ceil(totalItems / pageSize);
            if (currentPage < maxPages) {
                currentPage++;
                updatePaginationUI();
                filterAndPaginateCards();
            }
        });
    }

    if (pageNumContainer) {
        pageNumContainer.addEventListener('click', (e) => {
            const target = e.target.closest('.co-pag-num');
            if (target && !target.classList.contains('active')) {
                const page = parseInt(target.innerText, 10);
                if (!isNaN(page)) {
                    currentPage = page;
                    updatePaginationUI();
                    filterAndPaginateCards();
                }
            }
        });
    }

    if (sizeSelect) {
        sizeSelect.addEventListener('change', (e) => {
            pageSize = parseInt(e.target.value, 10) || 6;
            currentPage = 1;
            updatePaginationUI();
            filterAndPaginateCards();
        });
    }
}

function updatePaginationUI() {
    const maxPages = Math.max(1, Math.ceil(totalItems / pageSize));
    const prevBtn = document.getElementById('co-pag-prev');
    const nextBtn = document.getElementById('co-pag-next');
    const rangeSpan = document.getElementById('co-pag-range');
    const totalSpan = document.getElementById('co-pag-total');
    const pageNumContainer = document.getElementById('co-pag-pages');

    // Update range text
    const start = Math.min((currentPage - 1) * pageSize + 1, totalItems);
    const end = Math.min(currentPage * pageSize, totalItems);
    if (rangeSpan) rangeSpan.innerText = totalItems > 0 ? `${start}–${end}` : '0';
    if (totalSpan) totalSpan.innerText = totalItems.toString();

    // Update prev/next disabled state
    if (prevBtn) {
        if (currentPage <= 1) prevBtn.classList.add('disabled');
        else prevBtn.classList.remove('disabled');
    }
    if (nextBtn) {
        if (currentPage >= maxPages) nextBtn.classList.add('disabled');
        else nextBtn.classList.remove('disabled');
    }

    // Render page numbers
    if (pageNumContainer) {
        let buttonsHtml = '';
        for (let i = 1; i <= Math.min(maxPages, 4); i++) {
            buttonsHtml += `<button type="button" class="co-pag-num ${i === currentPage ? 'active' : ''}">${i}</button>`;
        }
        if (maxPages > 4) {
            if (maxPages > 5 && currentPage < maxPages - 1) {
                buttonsHtml += `<span class="co-pag-dots">…</span>`;
            }
            buttonsHtml += `<button type="button" class="co-pag-num ${currentPage === maxPages ? 'active' : ''}">${maxPages}</button>`;
        }
        pageNumContainer.innerHTML = buttonsHtml;
    }
}

// ==================================================
// FILTER & PAGINATE CARDS
// ==================================================
function filterAndPaginateCards() {
    const cards = document.querySelectorAll('.co-icard');
    let visibleCount = 0;

    cards.forEach((card) => {
        const text = card.innerText.toLowerCase();
        let matches = true;

        // Search query match
        if (searchQuery && !text.includes(searchQuery)) {
            matches = false;
        }

        // Tab filter match
        if (currentTabFilter === 'today' && !text.includes('today') && !text.includes('starts in')) {
            matches = false;
        }

        // Status filter match
        if (statusFilterVal && !text.includes(statusFilterVal)) {
            matches = false;
        }

        // Platform filter match
        if (platformFilterVal && !text.includes(platformFilterVal)) {
            matches = false;
        }

        if (matches) {
            visibleCount++;
            // Calculate item index within pagination range
            if (visibleCount > (currentPage - 1) * pageSize && visibleCount <= currentPage * pageSize) {
                card.style.display = 'flex';
            } else {
                card.style.display = 'none';
            }
        } else {
            card.style.display = 'none';
        }
    });

    totalItems = visibleCount;
    updatePaginationUI();
}

// ==================================================
// API DATA FETCH & INTEGRATION
// ==================================================
async function loadInterviews() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = localStorage.getItem('current_company_id') || localStorage.getItem('active_company_id');
        if (!companyId && userStr) {
            try {
                const user = JSON.parse(userStr);
                companyId = user.companyId || user.company_id;
            } catch (_) {}
        }
        if (!companyId) {
            const activeCtxStr = localStorage.getItem('company_active_context');
            if (activeCtxStr) {
                try {
                    const ctx = JSON.parse(activeCtxStr);
                    companyId = ctx.companyId || ctx.id;
                } catch (_) {}
            }
        }

        const res = await interviewsApi.getInterviews(companyId);
        if (res && res.data) {
            const list = Array.isArray(res.data) ? res.data : (res.data.content || []);
            if (list.length > 0) {
                console.log('Live backend interviews dataset retrieved:', list);
            }
        }
    } catch (e) {
        console.warn('Interviews loaded with Stitch standard panel schedule dataset.');
    }
    filterAndPaginateCards();
}
