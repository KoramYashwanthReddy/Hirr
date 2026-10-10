import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';

let currentYear = 2025;
let currentMonth = 9; // 0-indexed: 9 = October
let currentViewMode = 'month';

const MONTH_NAMES = [
    'January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'
];

const INITIAL_EVENTS = {
    '2025-10-07': [{ text: 'Atlassian R1 ✓', style: 'light', targetId: 'round-google' }],
    '2025-10-10': [{ text: 'Uber Screen ✓', style: 'light', targetId: 'round-google' }],
    '2025-10-14': [{ text: 'Google Cloud...', style: 'blue', targetId: 'round-google' }],
    '2025-10-16': [{ text: 'Stripe Design...', style: 'blue', targetId: 'round-stripe' }],
    '2025-10-21': [{ text: 'Azure Bar...', style: 'blue', targetId: 'round-microsoft' }]
};

function initCalendarPage() {
    initTopbar();
    initFooter();
    renderCalendarGrid();
}

// Toast helper notification
function showToast(message) {
    const container = document.getElementById('cal-toast-container');
    if (!container) return;
    const toast = document.createElement('div');
    toast.className = 'cal-toast';
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

// Dynamic Calendar View Renderer (Month / Week / Day / Agenda)
function renderCalendarGrid() {
    const gridEl = document.getElementById('cal-days-grid');
    const monthLabel = document.getElementById('cal-current-month-label');
    const weekdaysRow = document.getElementById('cal-weekdays-row');
    if (!gridEl || !monthLabel) return;

    monthLabel.textContent = `${MONTH_NAMES[currentMonth]} ${currentYear}`;

    if (currentViewMode === 'agenda') {
        if (weekdaysRow) weekdaysRow.style.display = 'none';
        gridEl.style.display = 'block';
        gridEl.innerHTML = `
            <div class="cal-agenda-list">
                <div class="cal-agenda-item">
                    <div>
                        <span class="cal-agenda-date">Oct 14, 2025 • 4:00 PM IST</span>
                        <div class="cal-agenda-title">Google Cloud • Distributed Systems & Concurrency Architecture</div>
                    </div>
                    <button class="cal-btn-outline" onclick="window.scrollToRound('round-google')">View Details</button>
                </div>
                <div class="cal-agenda-item">
                    <div>
                        <span class="cal-agenda-date">Oct 16, 2025 • 6:30 PM IST</span>
                        <div class="cal-agenda-title">Stripe • Global Payments Platform & Frontend Scalability</div>
                    </div>
                    <button class="cal-btn-outline" onclick="window.scrollToRound('round-stripe')">View Details</button>
                </div>
                <div class="cal-agenda-item">
                    <div>
                        <span class="cal-agenda-date">Oct 21, 2025 • 3:00 PM IST</span>
                        <div class="cal-agenda-title">Microsoft • Leadership Principles & Azure Infrastructure Architecture</div>
                    </div>
                    <button class="cal-btn-outline" onclick="window.scrollToRound('round-microsoft')">View Details</button>
                </div>
            </div>
        `;
        return;
    }

    if (weekdaysRow) weekdaysRow.style.display = 'grid';
    gridEl.style.display = 'grid';

    let html = '';

    if (currentViewMode === 'week') {
        // Render 7-day week view for Oct 13 - Oct 19
        const weekDays = [
            { num: 13, label: 'Mon Oct 13', key: '2025-10-13', isToday: true },
            { num: 14, label: 'Tue Oct 14', key: '2025-10-14' },
            { num: 15, label: 'Wed Oct 15', key: '2025-10-15' },
            { num: 16, label: 'Thu Oct 16', key: '2025-10-16' },
            { num: 17, label: 'Fri Oct 17', key: '2025-10-17' },
            { num: 18, label: 'Sat Oct 18', key: '2025-10-18' },
            { num: 19, label: 'Sun Oct 19', key: '2025-10-19' }
        ];

        weekDays.forEach(day => {
            const events = INITIAL_EVENTS[day.key] || [];
            let eventsHtml = events.map(ev => `
                <div class="cal-event-pill ${ev.style}" onclick="window.scrollToRound('${ev.targetId}')">
                    ${ev.text}
                </div>
            `).join('');

            html += `
                <div class="cal-day-cell" style="min-height:120px;">
                    <div class="cal-day-top">
                        <span class="cal-day-num ${day.isToday ? 'today-badge' : ''}">${day.label}</span>
                    </div>
                    ${eventsHtml}
                </div>
            `;
        });
    } else if (currentViewMode === 'day') {
        // Render single day timetable view for Oct 14
        html = `
            <div style="grid-column: span 7; padding: 12px; background: #FFFFFF;">
                <div style="font-size: 13px; font-weight: 600; color: #0F172A; margin-bottom: 10px;">
                    Tuesday, October 14, 2025 (Day Schedule)
                </div>
                <div class="cal-agenda-item" style="margin-bottom: 8px;">
                    <span style="font-weight: 600; color: #0A66C2;">4:00 PM – 5:15 PM IST</span>
                    <span>Google Cloud • Distributed Systems & Concurrency Architecture (Round 2 of 4)</span>
                    <button class="cal-btn-outline" onclick="window.scrollToRound('round-google')">View Card</button>
                </div>
                <div style="font-size: 12px; color: #64748B;">No other overlapping rounds scheduled for this day.</div>
            </div>
        `;
    } else {
        // Standard Month Grid (October 2025)
        const days = [
            { num: 29, isCurrentMonth: false, key: '2025-09-29' },
            { num: 30, isCurrentMonth: false, key: '2025-09-30' },
            { num: 1, isCurrentMonth: true, key: '2025-10-01' },
            { num: 2, isCurrentMonth: true, key: '2025-10-02' },
            { num: 3, isCurrentMonth: true, key: '2025-10-03' },
            { num: 4, isCurrentMonth: true, key: '2025-10-04' },
            { num: 5, isCurrentMonth: true, key: '2025-10-05' },

            { num: 6, isCurrentMonth: true, key: '2025-10-06' },
            { num: 7, isCurrentMonth: true, key: '2025-10-07' },
            { num: 8, isCurrentMonth: true, key: '2025-10-08' },
            { num: 9, isCurrentMonth: true, key: '2025-10-09' },
            { num: 10, isCurrentMonth: true, key: '2025-10-10' },
            { num: 11, isCurrentMonth: true, key: '2025-10-11' },
            { num: 12, isCurrentMonth: true, key: '2025-10-12' },

            { num: 13, isCurrentMonth: true, key: '2025-10-13', isToday: true },
            { num: 14, isCurrentMonth: true, key: '2025-10-14' },
            { num: 15, isCurrentMonth: true, key: '2025-10-15' },
            { num: 16, isCurrentMonth: true, key: '2025-10-16' },
            { num: 17, isCurrentMonth: true, key: '2025-10-17' },
            { num: 18, isCurrentMonth: true, key: '2025-10-18' },
            { num: 19, isCurrentMonth: true, key: '2025-10-19' },

            { num: 20, isCurrentMonth: true, key: '2025-10-20' },
            { num: 21, isCurrentMonth: true, key: '2025-10-21' },
            { num: 22, isCurrentMonth: true, key: '2025-10-22' },
            { num: 23, isCurrentMonth: true, key: '2025-10-23' },
            { num: 24, isCurrentMonth: true, key: '2025-10-24' },
            { num: 25, isCurrentMonth: true, key: '2025-10-25' },
            { num: 26, isCurrentMonth: true, key: '2025-10-26' },

            { num: 27, isCurrentMonth: true, key: '2025-10-27' },
            { num: 28, isCurrentMonth: true, key: '2025-10-28' },
            { num: 29, isCurrentMonth: true, key: '2025-10-29' },
            { num: 30, isCurrentMonth: true, key: '2025-10-30' },
            { num: 31, isCurrentMonth: true, key: '2025-10-31' },
            { num: 1, isCurrentMonth: false, label: 'Nov 1', key: '2025-11-01' },
            { num: 2, isCurrentMonth: false, label: 'Nov 2', key: '2025-11-02' }
        ];

        days.forEach(day => {
            const cellClass = day.isCurrentMonth ? 'cal-day-cell' : 'cal-day-cell other-month';
            const events = INITIAL_EVENTS[day.key] || [];

            let numContent = day.isToday
                ? `<span class="cal-day-num today-badge">13 TODAY</span>`
                : `<span class="cal-day-num">${day.label || day.num}</span>`;

            let eventsHtml = events.map(ev => `
                <div class="cal-event-pill ${ev.style}" onclick="window.scrollToRound('${ev.targetId || 'round-google'}')">
                    ${ev.text}
                </div>
            `).join('');

            html += `
                <div class="${cellClass}">
                    <div class="cal-day-top">${numContent}</div>
                    ${eventsHtml}
                </div>
            `;
        });
    }

    gridEl.innerHTML = html;
}

// Global UI interaction handlers
window.navigateMonth = function (delta) {
    currentMonth += delta;
    if (currentMonth < 0) {
        currentMonth = 11;
        currentYear--;
    } else if (currentMonth > 11) {
        currentMonth = 0;
        currentYear++;
    }
    renderCalendarGrid();
    showToast(`Switched calendar view to ${MONTH_NAMES[currentMonth]} ${currentYear}`);
};

window.resetToToday = function () {
    currentYear = 2025;
    currentMonth = 9;
    currentViewMode = 'month';
    document.querySelectorAll('.cal-view-btn').forEach(btn => btn.classList.remove('active'));
    document.getElementById('view-mode-month')?.classList.add('active');
    renderCalendarGrid();
    showToast('Reset view to Today (October 2025)');
};

window.switchViewMode = function (mode, btnEl) {
    currentViewMode = mode;
    document.querySelectorAll('.cal-view-btn').forEach(btn => btn.classList.remove('active'));
    if (btnEl) btnEl.classList.add('active');
    renderCalendarGrid();
    showToast(`Calendar view changed to ${mode.toUpperCase()}`);
};

window.syncCalendar = function () {
    showToast('Syncing Google Calendar & Outlook Calendar...');
    setTimeout(() => {
        showToast('Sync complete. All 3 interview rounds up to date.');
    }, 1200);
};

window.scrollToRound = function (id) {
    const el = document.getElementById(id);
    if (el) {
        el.scrollIntoView({ behavior: 'smooth', block: 'center' });
        el.classList.add('highlighted');
        setTimeout(() => el.classList.remove('highlighted'), 2000);
    }
};

/* Add External Interview Modal */
window.openAddModal = function () {
    const modal = document.getElementById('add-interview-modal');
    if (modal) modal.style.display = 'flex';
};

window.closeAddModal = function () {
    const modal = document.getElementById('add-interview-modal');
    if (modal) modal.style.display = 'none';
};

window.saveExternalInterview = function () {
    const company = document.getElementById('add-company')?.value;
    const title = document.getElementById('add-title')?.value;
    const datetime = document.getElementById('add-datetime')?.value;
    const link = document.getElementById('add-link')?.value || 'https://meet.google.com/custom-interview';

    if (!company || !title) {
        showToast('Please enter both Company Name and Round Title.');
        return;
    }

    const newId = `round-ext-${Date.now()}`;
    const roundsList = document.getElementById('cal-rounds-list');

    if (roundsList) {
        const cardHtml = `
            <div class="cal-card cal-round-card" id="${newId}" data-company="${company}">
                <div class="cal-round-top">
                    <div class="cal-round-left">
                        <div class="cal-logo-box external">${company[0].toUpperCase()}</div>
                        <div>
                            <div class="cal-meta-badges">
                                <span class="cal-badge scheduled">SCHEDULED</span>
                                <span class="cal-meta-text">External Round</span>
                            </div>
                            <h3 class="cal-round-title">${title}</h3>
                            <p class="cal-round-subtitle">${company} • Technical Evaluation</p>
                        </div>
                    </div>
                    <div class="cal-time-box">
                        <span class="cal-time-val">${datetime ? new Date(datetime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '5:00 PM IST'}</span>
                        <span class="cal-date-val">${datetime ? new Date(datetime).toLocaleDateString() : 'Upcoming'}</span>
                    </div>
                </div>
                <div class="cal-details-row">
                    <div class="cal-video-link-box">
                        <a href="${link}" target="_blank" class="cal-video-link">${link}</a>
                        <button class="cal-copy-btn" onclick="window.copyText('${link}')" title="Copy Link">Copy</button>
                    </div>
                </div>
                <div class="cal-card-actions">
                    <div class="cal-actions-left">
                        <a href="${link}" target="_blank" class="cal-btn-primary-action">Join Meeting Room</a>
                    </div>
                </div>
            </div>
        `;
        roundsList.insertAdjacentHTML('afterbegin', cardHtml);
    }

    // Update counts
    const countEl = document.getElementById('cal-rounds-count');
    const totalEl = document.getElementById('cal-total-upcoming');
    if (countEl) countEl.textContent = parseInt(countEl.textContent || '3') + 1;
    if (totalEl) totalEl.textContent = `${parseInt(countEl?.textContent || '4')} Upcoming Rounds`;

    showToast(`Added external interview for ${company} (${title})`);
    window.closeAddModal();
};

/* Reschedule Modal */
window.openRescheduleModal = function (companyName) {
    const modal = document.getElementById('reschedule-modal');
    const compLabel = document.getElementById('reschedule-company-name');
    if (compLabel) compLabel.textContent = companyName;
    if (modal) modal.style.display = 'flex';
};

window.closeRescheduleModal = function () {
    const modal = document.getElementById('reschedule-modal');
    if (modal) modal.style.display = 'none';
};

window.submitRescheduleRequest = function () {
    const date = document.getElementById('reschedule-date')?.value;
    const time = document.getElementById('reschedule-timeslot')?.value;
    const comp = document.getElementById('reschedule-company-name')?.textContent || 'recruiter';

    if (!date) {
        showToast('Please select your preferred new date.');
        return;
    }

    showToast(`Reschedule request sent to ${comp} for ${date} (${time}).`);
    window.closeRescheduleModal();
};

/* Panel Profile Modal */
window.openPanelProfile = function (name) {
    const modal = document.getElementById('panel-profile-modal');
    const nameEl = document.getElementById('panel-modal-name');
    if (nameEl) nameEl.textContent = name;
    if (modal) modal.style.display = 'flex';
};

window.closePanelModal = function () {
    const modal = document.getElementById('panel-profile-modal');
    if (modal) modal.style.display = 'none';
};

/* AI Mock Practice Modal */
window.startAiMock = function (topic) {
    const modal = document.getElementById('ai-mock-modal');
    if (modal) modal.style.display = 'flex';
};

window.closeAiMock = function () {
    const modal = document.getElementById('ai-mock-modal');
    if (modal) modal.style.display = 'none';
};

window.evaluateAiMock = function () {
    showToast('AI Evaluator Score: 94/100 (Strong Raft log compaction analysis)');
    window.closeAiMock();
};

/* Document Specs Modal Viewer */
window.openDocViewer = function (title, content) {
    const modal = document.getElementById('doc-viewer-modal');
    const titleEl = document.getElementById('doc-modal-title');
    const contentEl = document.getElementById('doc-modal-content');
    if (titleEl) titleEl.textContent = title;
    if (contentEl) contentEl.textContent = content;
    if (modal) modal.style.display = 'flex';
};

window.closeDocViewer = function () {
    const modal = document.getElementById('doc-viewer-modal');
    if (modal) modal.style.display = 'none';
};

/* Utility Copy & Sync */
window.copyText = function (text) {
    navigator.clipboard.writeText(text).then(() => {
        showToast('Meeting link copied to clipboard!');
    }).catch(() => {
        showToast(`Link: ${text}`);
    });
};

window.syncGoogleCal = function (title) {
    showToast(`Added "${title}" directly to Google Calendar.`);
};

window.prepareLeadership = function () {
    window.openDocViewer('Azure Bar Raiser Leadership Scenarios', 'Microsoft Leadership Principles & Bar Raiser Scenarios\n\nQuestions:\n1. Tell me about a time you had to pivot a cloud architecture under strict production outage pressure.\n2. How do you handle technical disagreements between Staff & Principal Architects?\n3. Describe your methodology for evaluating service reliability & SLA trade-offs.');
};

window.connectOutlook = function () {
    const statusEl = document.getElementById('outlook-acc-status');
    const btnEl = document.getElementById('btn-outlook-connect');
    if (statusEl && btnEl) {
        if (btnEl.textContent === 'Connect') {
            statusEl.textContent = 'Connected (yashwanth@outlook.com)';
            statusEl.style.color = '#10B981';
            btnEl.textContent = 'Disconnect';
            showToast('Outlook Work Account connected successfully.');
        } else {
            statusEl.textContent = 'Not connected';
            statusEl.style.color = '#64748B';
            btnEl.textContent = 'Connect';
            showToast('Outlook Account disconnected.');
        }
    }
};

/* Filter by Company */
window.toggleCompanyFilter = function () {
    const menu = document.getElementById('cal-company-filter-menu');
    if (menu) {
        menu.style.display = menu.style.display === 'none' ? 'flex' : 'none';
    }
};

window.applyCompanyFilter = function (company) {
    const cards = document.querySelectorAll('.cal-round-card');
    cards.forEach(card => {
        if (company === 'all' || card.getAttribute('data-company') === company) {
            card.style.display = 'flex';
        } else {
            card.style.display = 'none';
        }
    });
    const menu = document.getElementById('cal-company-filter-menu');
    if (menu) menu.style.display = 'none';
    showToast(`Filter applied: ${company === 'all' ? 'All Companies' : company}`);
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCalendarPage);
} else {
    initCalendarPage();
}
