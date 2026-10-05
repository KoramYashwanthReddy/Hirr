import { adminInterviewsApi } from './api.js';

/* ==========================================================================
   INTERVIEWS AUDIT VIEW MODULE
   ========================================================================== */
export let iaInterviewsData = [];
export let iaActiveInterviewId = 201;
export let iaSelectedRowIds = new Set();
export let iaCurrentPage = 1;
export let iaPageSize = 10;
export let iaFilteredInterviewsList = [];

export let schCurrentDate = new Date(2026, 8, 4); // Sept 4, 2026
export let schSelectedDate = new Date(2026, 8, 4);
export let schSelectedTimeSlot = "10:00 AM";

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getInitials(name) {
    if (!name || typeof name !== 'string') return 'US';
    const parts = name.trim().split(/\s+/);
    if (parts.length === 0 || !parts[0]) return 'US';
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export async function loadInterviewsView() {
    const viewContainer = document.getElementById('view-interviews');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'interviews/index.html',
            './interviews/index.html',
            'admin/interviews/index.html',
            '/app/admin/interviews/index.html',
            'interviews/interviews.html',
            './interviews/interviews.html',
            'admin/interviews/interviews.html',
            '/app/admin/interviews/interviews.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-interviews');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    await initInterviewsViewContent();
}
window.loadInterviewsView = loadInterviewsView;

export async function initInterviewsViewContent() {
    initIaEventsOnce();

    try {
        const [interviewsRes, summaryRes] = await Promise.all([
            adminInterviewsApi.getInterviews(0, 1000).catch(e => { console.warn('Could not fetch interviews:', e); return null; }),
            adminInterviewsApi.getInterviewSummary().catch(e => { console.warn('Could not fetch interview summary:', e); return null; })
        ]);

        // Populate summary KPI cards from API
        if (summaryRes) {
            const sum = summaryRes.data || summaryRes;
            const setTxt = (id, val) => { const el = document.getElementById(id); if (el && val != null) el.textContent = val; };
            setTxt('ia-stat-total', sum.totalInterviews ?? sum.total);
            setTxt('ia-stat-completed', sum.completed);
            setTxt('ia-stat-upcoming', sum.upcoming);
            setTxt('ia-stat-cancelled', sum.cancelled);
            const ratingEl = document.getElementById('ia-stat-rating');
            if (ratingEl && sum.averageRating != null) {
                ratingEl.textContent = Number(sum.averageRating).toFixed(1);
            }
        }

        // Populate table rows from API
        let rawItems = [];
        if (interviewsRes) {
            const dataObj = interviewsRes.data || interviewsRes;
            rawItems = dataObj.content || dataObj.items || (Array.isArray(dataObj) ? dataObj : []);
        }

        const statusMap = {
            'SCHEDULED': 'Scheduled',
            'COMPLETED': 'Completed',
            'CANCELLED': 'Cancelled',
            'IN_PROGRESS': 'In Progress',
            'RESCHEDULED': 'Rescheduled',
            'NO_SHOW': 'No Show'
        };

        if (Array.isArray(rawItems) && rawItems.length > 0) {
            const avatarColors = ['#2563EB', '#7C3AED', '#059669', '#D97706', '#DC2626', '#DB2777'];

            iaInterviewsData = rawItems.map((item, idx) => {
                const candidateName = item.candidateName || (item.candidate && item.candidate.name) || `Candidate #${item.id}`;
                const candidateEmail = item.candidateEmail || (item.candidate && item.candidate.email) || `candidate${item.id}@example.com`;
                const candidatePhone = item.candidatePhone || (item.candidate && item.candidate.phone) || '+91 98765 43210';
                const jobTitle = item.jobTitle || 'Software Engineer';
                const company = item.companyName || item.company || 'Hyrr Partner';

                // Map status
                const rawStatus = (item.status || 'SCHEDULED').toString().toUpperCase();
                const displayStatus = statusMap[rawStatus] || 'Scheduled';

                // Interview type
                const typeRaw = item.type || (item.interviewType ? item.interviewType.toString().replace(/_/g, ' ') : 'Technical');

                // Scheduled date
                let scheduledOn = item.scheduledOn || '';
                if (!scheduledOn && item.scheduledAt) {
                    try {
                        const dt = new Date(item.scheduledAt);
                        scheduledOn = dt.toLocaleDateString('en-US', { day: 'numeric', month: 'short', year: 'numeric' })
                            + ', ' + dt.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
                    } catch(e2) { scheduledOn = String(item.scheduledAt).slice(0, 16); }
                }

                // Interviewers list
                let interviewers = [];
                if (Array.isArray(item.interviewers) && item.interviewers.length > 0) {
                    interviewers = item.interviewers.map(iv => ({
                        name: iv.name || 'Interviewer',
                        email: iv.email || 'interviewer@company.com',
                        initials: iv.initials || getInitials(iv.name),
                        role: iv.role || 'Interviewer',
                        colorClass: iv.color || iv.colorClass || '#7C3AED'
                    }));
                } else if (item.interviewerName) {
                    interviewers = [{ name: item.interviewerName, email: item.interviewerEmail || '', initials: getInitials(item.interviewerName), role: 'Lead Interviewer', colorClass: '#7C3AED' }];
                }

                return {
                    id: item.id,
                    candidateName,
                    candidateEmail,
                    candidatePhone,
                    jobTitle,
                    company,
                    type: typeRaw,
                    status: displayStatus,
                    scheduledOn,
                    duration: item.duration || (item.durationMinutes ? item.durationMinutes + ' mins' : '60 mins'),
                    location: item.location || 'Google Meet (Online)',
                    meetLink: item.meetingLink || item.link || '#',
                    interviewers,
                    avatarBg: item.avatarBg || avatarColors[idx % avatarColors.length],
                    notes: []
                };
            });
        }

        renderInterviewsAuditTable(iaInterviewsData, true);
    } catch(e) {
        console.warn('Error initializing interviews view content:', e);
    }
}
window.initInterviewsViewContent = initInterviewsViewContent;

export function renderInterviewsAuditTable(list, resetPage = false) {
    const tbody = document.getElementById('tbl-admin-interviews');
    if (!tbody) return;

    if (list !== undefined) {
        iaFilteredInterviewsList = list || [];
    }
    if (resetPage) {
        iaCurrentPage = 1;
    }

    const total = iaFilteredInterviewsList.length;

    // Update Summary KPI Numbers
    const completed = iaFilteredInterviewsList.filter(i => i.status === 'Completed').length;
    const upcoming = iaFilteredInterviewsList.filter(i => i.status === 'Scheduled' || i.status === 'Rescheduled').length;
    const cancelled = iaFilteredInterviewsList.filter(i => i.status === 'Cancelled').length;

    const setTxt = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.textContent = val;
    };
    if (total > 0) {
        setTxt('ia-stat-total', total);
        setTxt('ia-stat-completed', completed);
        setTxt('ia-stat-upcoming', upcoming);
        setTxt('ia-stat-cancelled', cancelled);
    }

    // Pagination Calculations
    const totalPages = Math.max(1, Math.ceil(total / iaPageSize));
    if (iaCurrentPage > totalPages) iaCurrentPage = totalPages;
    if (iaCurrentPage < 1) iaCurrentPage = 1;

    const startIndex = total === 0 ? 0 : (iaCurrentPage - 1) * iaPageSize;
    const endIndex = Math.min(startIndex + iaPageSize, total);
    const displayStart = total === 0 ? 0 : startIndex + 1;
    const displayEnd = endIndex;

    setTxt('ia-pagination-info', `Showing ${displayStart} to ${displayEnd} of ${total} interviews`);

    // Slice page items
    const pageItems = iaFilteredInterviewsList.slice(startIndex, endIndex);

    if (pageItems.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:40px; color:#64748B;">No interviews found</td></tr>`;
    } else {
        tbody.innerHTML = pageItems.map(item => {
            const initials = getInitials(item.candidateName);
            const typeClass = (item.type || '').toLowerCase();

            let statusPillClass = 'blue';
            if (item.status === 'Completed') statusPillClass = 'green';
            else if (item.status === 'In Progress') statusPillClass = 'orange';
            else if (item.status === 'Cancelled') statusPillClass = 'red';

            const interviewersList = Array.isArray(item.interviewers) ? item.interviewers : [];
            const leadInterviewer = interviewersList[0] || { initials: 'RM' };
            const extraCount = Math.max(0, interviewersList.length - 1);
            const isSelected = iaActiveInterviewId === item.id;
            const isChecked = iaSelectedRowIds.has(item.id);

            return `
                <tr class="${isSelected ? 'selected-row' : ''}" onclick="window.openInterviewDetailPanel(${item.id})">
                    <td class="ia-col-check" style="text-align:center;" onclick="event.stopPropagation();">
                        <input type="checkbox" class="ia-row-check" data-id="${item.id}" ${isChecked ? 'checked' : ''} onchange="window.handleIaRowSelect(event, ${item.id})">
                    </td>
                    <td style="font-weight:700; color:#64748B;">#${item.id}</td>
                    <td>
                        <div class="ia-cand-cell">
                            <div class="ia-avatar-sm" style="background:${item.avatarBg || '#2563EB'};">${initials}</div>
                            <div>
                                <div class="ia-cand-name">${escapeHtml(item.candidateName)}</div>
                                <div class="ia-cand-sub">${escapeHtml(item.candidateEmail)}</div>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div style="font-weight:600; color:#0F172A;">${escapeHtml(item.jobTitle)}</div>
                        <div style="font-size:0.75rem; color:#64748B;">${escapeHtml(item.company)}</div>
                    </td>
                    <td>
                        <span class="ia-type-pill ${typeClass}">${escapeHtml(item.type)}</span>
                    </td>
                    <td>
                        <div class="ia-interviewer-stack">
                            <span class="stack-av">${leadInterviewer.initials || getInitials(leadInterviewer.name)}</span>
                            ${extraCount > 0 ? `<span class="stack-count">+${extraCount}</span>` : ''}
                        </div>
                    </td>
                    <td style="font-size:0.78125rem; color:#475569; white-space:nowrap;">
                        ${escapeHtml(item.scheduledOn)}
                    </td>
                    <td>
                        <span class="ia-status-pill ${statusPillClass}">${escapeHtml(item.status)}</span>
                    </td>
                    <td style="text-align:right;" onclick="event.stopPropagation();">
                        <div class="um-action-group" style="justify-content:flex-end;">
                            <button class="um-btn-view-text" title="View Interview Details" onclick="window.openInterviewDetailPanel(${item.id})">
                                <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                <span>View</span>
                            </button>
                            <button class="um-action-btn" title="Reschedule" onclick="window.openIaRescheduleModal(${item.id})">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                            </button>
                            <button class="um-action-btn danger" title="Cancel Interview" onclick="window.openIaCancelModal(${item.id})">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    }

    renderIaPaginationControls(totalPages);
}

export function renderIaPaginationControls(totalPages) {
    const controlsContainer = document.getElementById('ia-pagination-controls') || document.querySelector('#view-interviews .ia-pagination-controls');
    if (!controlsContainer) return;

    let buttonsHtml = '';

    // Previous Button
    const prevDisabled = iaCurrentPage <= 1 ? 'disabled style="opacity:0.5; cursor:not-allowed;"' : '';
    buttonsHtml += `<button type="button" class="ia-page-btn" ${prevDisabled} onclick="window.changeIaPage(${iaCurrentPage - 1})">&lt;</button>`;

    // Page numbers generation (show max 5 numbered buttons)
    let startPage = Math.max(1, iaCurrentPage - 2);
    let endPage = Math.min(totalPages, startPage + 4);
    if (endPage - startPage < 4) {
        startPage = Math.max(1, endPage - 4);
    }

    if (startPage > 1) {
        buttonsHtml += `<button type="button" class="ia-page-btn ${iaCurrentPage === 1 ? 'active' : ''}" onclick="window.changeIaPage(1)">1</button>`;
        if (startPage > 2) {
            buttonsHtml += `<span style="padding: 0 4px; color: #64748B;">...</span>`;
        }
    }

    for (let p = startPage; p <= endPage; p++) {
        buttonsHtml += `<button type="button" class="ia-page-btn ${p === iaCurrentPage ? 'active' : ''}" onclick="window.changeIaPage(${p})">${p}</button>`;
    }

    if (endPage < totalPages) {
        if (endPage < totalPages - 1) {
            buttonsHtml += `<span style="padding: 0 4px; color: #64748B;">...</span>`;
        }
        buttonsHtml += `<button type="button" class="ia-page-btn ${iaCurrentPage === totalPages ? 'active' : ''}" onclick="window.changeIaPage(${totalPages})">${totalPages}</button>`;
    }

    // Next Button
    const nextDisabled = iaCurrentPage >= totalPages ? 'disabled style="opacity:0.5; cursor:not-allowed;"' : '';
    buttonsHtml += `<button type="button" class="ia-page-btn" ${nextDisabled} onclick="window.changeIaPage(${iaCurrentPage + 1})">&gt;</button>`;

    // Page Size Select Dropdown
    buttonsHtml += `
        <select class="ia-select-sm" id="ia-page-size" onchange="window.changeIaPageSize(this.value)">
            <option value="10" ${iaPageSize === 10 ? 'selected' : ''}>10 per page</option>
            <option value="25" ${iaPageSize === 25 ? 'selected' : ''}>25 per page</option>
            <option value="50" ${iaPageSize === 50 ? 'selected' : ''}>50 per page</option>
            <option value="100" ${iaPageSize === 100 ? 'selected' : ''}>100 per page</option>
        </select>
    `;

    controlsContainer.innerHTML = buttonsHtml;
}

export function changeIaPage(page) {
    const totalPages = Math.max(1, Math.ceil(iaFilteredInterviewsList.length / iaPageSize));
    if (page < 1 || page > totalPages) return;
    iaCurrentPage = page;
    renderInterviewsAuditTable(undefined, false);
}

export function changeIaPageSize(size) {
    iaPageSize = parseInt(size, 10) || 10;
    iaCurrentPage = 1;
    renderInterviewsAuditTable(undefined, false);
}

export function openInterviewDetailPanel(id) {
    iaActiveInterviewId = id;
    const item = iaInterviewsData.find(i => i.id === id) || iaInterviewsData[0];
    if (!item) return;

    // Highlight selected row in table
    renderInterviewsAuditTable(iaInterviewsData);

    const setTxt = (elId, val) => {
        const el = document.getElementById(elId);
        if (el) el.textContent = val || '';
    };

    const initials = getInitials(item.candidateName);
    setTxt('ia-panel-avatar', initials);
    setTxt('ia-panel-cand-name', item.candidateName);
    setTxt('ia-panel-cand-email', item.candidateEmail);
    setTxt('ia-panel-cand-phone', item.candidatePhone || '+91 98765 43210');
    setTxt('ia-panel-cand-location', item.location || 'Bengaluru, Karnataka, India');
    setTxt('ia-panel-job', item.jobTitle);
    setTxt('ia-panel-company', item.company);
    setTxt('ia-panel-type', item.type || 'Technical');
    setTxt('ia-panel-time', item.scheduledOn);
    setTxt('ia-panel-duration', item.duration || '60 minutes');
    setTxt('ia-panel-status-val', item.status);
    setTxt('ia-panel-status-pill', item.status);

    // Update meeting link
    const linkEl = document.getElementById('ia-panel-meet-link');
    if (linkEl) {
        linkEl.href = item.meetLink || '#';
        linkEl.textContent = item.meetLink || 'N/A';
    }

    // Render Interviewers list in card
    const ivStack = document.getElementById('ia-panel-interviewers');
    if (ivStack) {
        const interviewersList = Array.isArray(item.interviewers) && item.interviewers.length > 0 
            ? item.interviewers 
            : [
                { name: 'Rahul Mehta', role: 'Lead Interviewer', email: 'rahul.mehta@technova.com', initials: 'RM', colorClass: 'purple' },
                { name: 'Sneha Jain', role: 'Technical Interviewer', email: 'sneha.jain@technova.com', initials: 'SJ', colorClass: 'orange' }
            ];
        ivStack.innerHTML = interviewersList.map((iv, idx) => {
            const colorClass = iv.colorClass || (idx % 2 === 0 ? 'purple' : 'orange');
            const roleBadgeClass = idx === 0 ? 'blue' : 'cyan';
            return `
                <div class="ia-interviewer-row">
                    <div class="ia-iv-av ${colorClass}">${escapeHtml(iv.initials || getInitials(iv.name))}</div>
                    <div class="ia-iv-info">
                        <div class="ia-iv-name">${escapeHtml(iv.name || 'Interviewer')} <span class="ia-badge-tag ${roleBadgeClass}">${escapeHtml(iv.role || 'Panel Lead')}</span></div>
                        <div class="ia-iv-email">${escapeHtml(iv.email || 'interviewer@technova.com')}</div>
                    </div>
                </div>
            `;
        }).join('');
    }

    // Update Status Pill Color
    const statusPill = document.getElementById('ia-panel-status-pill');
    if (statusPill) {
        statusPill.className = 'ia-status-pill ';
        if (item.status === 'Completed') statusPill.className += 'green';
        else if (item.status === 'In Progress') statusPill.className += 'orange';
        else if (item.status === 'Cancelled') statusPill.className += 'red';
        else statusPill.className += 'blue';
    }

    // Render Notes
    renderIaNotesList(item);

    const overlay = document.getElementById('ia-detail-modal-overlay');
    if (overlay) overlay.classList.add('active');
    const panel = document.getElementById('ia-detail-panel');
    if (panel) panel.style.display = 'flex';
}

export function switchIaTab(tabName) {
    document.querySelectorAll('.ia-tab-btn').forEach(btn => {
        btn.classList.toggle('active', btn.getAttribute('data-tab') === tabName);
    });
    document.querySelectorAll('.ia-tab-content').forEach(content => {
        content.classList.toggle('active', content.id === `ia-tab-${tabName}`);
    });
}

export function renderIaNotesList(item) {
    const listEl = document.getElementById('ia-notes-list');
    if (!listEl) return;

    if (!item.notes || item.notes.length === 0) {
        listEl.innerHTML = `<div style="font-size:0.78125rem; color:#94A3B8; font-style:italic;">No notes added yet for this interview.</div>`;
    } else {
        listEl.innerHTML = item.notes.map(n => `
            <div class="ia-note-item">
                <div class="ia-note-meta"><strong>${escapeHtml(n.author)}</strong> • <span>${escapeHtml(n.time)}</span></div>
                <div class="ia-note-text">${escapeHtml(n.text)}</div>
            </div>
        `).join('');
    }
}

export function closeIaDetailPanel(e) {
    if (e && e.target && e.target.id !== 'ia-detail-modal-overlay' && !e.target.classList.contains('ia-close-btn') && !e.target.closest('.ia-close-btn')) {
        return;
    }
    const overlay = document.getElementById('ia-detail-modal-overlay');
    if (overlay) overlay.classList.remove('active');
}

export function handleIaRowSelect(e, id) {
    if (e.target.checked) {
        iaSelectedRowIds.add(id);
    } else {
        iaSelectedRowIds.delete(id);
    }
    const label = document.getElementById('ia-selected-label');
    if (label) label.textContent = `${iaSelectedRowIds.size} selected`;
}

export function initSchCalendar() {
    renderSchCalendar();
    renderSchTimeSlots();

    const btnPrev = document.getElementById('sch-btn-prev-month');
    const btnNext = document.getElementById('sch-btn-next-month');

    if (btnPrev) {
        btnPrev.onclick = (e) => {
            e.preventDefault();
            schCurrentDate.setMonth(schCurrentDate.getMonth() - 1);
            renderSchCalendar();
        };
    }
    if (btnNext) {
        btnNext.onclick = (e) => {
            e.preventDefault();
            schCurrentDate.setMonth(schCurrentDate.getMonth() + 1);
            renderSchCalendar();
        };
    }

    // Textarea character counter
    const notesArea = document.getElementById('sch-notes-input');
    const counter = document.getElementById('sch-notes-counter');
    if (notesArea && counter) {
        const updateCount = () => {
            counter.textContent = `${notesArea.value.length}/500`;
        };
        notesArea.addEventListener('input', updateCount);
        updateCount();
    }
}

export function renderSchCalendar() {
    const monthLabel = document.getElementById('sch-month-label');
    const daysGrid = document.getElementById('sch-days-grid');
    if (!daysGrid) return;

    const year = schCurrentDate.getFullYear();
    const month = schCurrentDate.getMonth();

    const monthNames = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
    if (monthLabel) {
        monthLabel.textContent = `${monthNames[month]} ${year}`;
    }

    const firstDay = new Date(year, month, 1).getDay();
    const daysInMonth = new Date(year, month + 1, 0).getDate();
    const daysInPrevMonth = new Date(year, month, 0).getDate();

    let html = '';

    // Prev month muted days
    for (let i = firstDay - 1; i >= 0; i--) {
        html += `<span class="day muted">${daysInPrevMonth - i}</span>`;
    }

    // Current month days
    for (let d = 1; d <= daysInMonth; d++) {
        const isSelected = (schSelectedDate.getFullYear() === year && schSelectedDate.getMonth() === month && schSelectedDate.getDate() === d);
        html += `<span class="day ${isSelected ? 'active' : ''}" onclick="window.selectSchCalendarDay(${year}, ${month}, ${d})">${d}</span>`;
    }

    daysGrid.innerHTML = html;
}

export function selectSchCalendarDay(year, month, day) {
    schSelectedDate = new Date(year, month, day);
    renderSchCalendar();

    // Format date string for Step 2 Date input e.g. "4 Sept 2026"
    const monthNamesShort = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sept", "Oct", "Nov", "Dec"];
    const formattedDate = `${day} ${monthNamesShort[month]} ${year}`;

    const dateInput = document.getElementById('ia-sch-date');
    if (dateInput) dateInput.value = formattedDate;

    // Update Time Slots section title
    const slotsTitle = document.getElementById('sch-slots-title');
    if (slotsTitle) {
        slotsTitle.textContent = `Available Time Slots (${formattedDate})`;
    }

    renderSchTimeSlots();
}

export function renderSchTimeSlots() {
    const slotsGrid = document.getElementById('sch-slots-grid');
    if (!slotsGrid) return;

    const allSlots = [
        "09:00 AM", "09:30 AM", "10:00 AM",
        "10:30 AM", "11:00 AM", "11:30 AM",
        "02:00 PM", "02:30 PM", "03:00 PM",
        "03:30 PM", "04:00 PM", "04:30 PM"
    ];

    // Seed busy slots deterministically based on day number
    const daySeed = schSelectedDate.getDate();
    const busyIndex1 = (daySeed * 5) % allSlots.length;
    const busyIndex2 = (daySeed * 7 + 3) % allSlots.length;
    const busySlots = new Set([allSlots[busyIndex1], allSlots[busyIndex2]]);

    let html = '';
    allSlots.forEach(slot => {
        const isBusy = busySlots.has(slot);
        const isSelected = !isBusy && (slot === schSelectedTimeSlot);

        let btnClass = "slot-btn avail";
        if (isBusy) btnClass = "slot-btn busy";
        else if (isSelected) btnClass = "slot-btn selected";

        const clickAttr = isBusy ? '' : `onclick="window.selectSchTimeSlot('${slot}')"`;
        html += `<button type="button" class="${btnClass}" ${clickAttr}>${slot}</button>`;
    });

    slotsGrid.innerHTML = html;
}

export function selectSchTimeSlot(slot) {
    schSelectedTimeSlot = slot;
    renderSchTimeSlots();

    const timeInput = document.getElementById('ia-sch-time');
    if (timeInput) timeInput.value = slot;
}

export function toggleSchAddIvPanel() {
    const panel = document.getElementById('sch-add-iv-panel');
    if (panel) {
        panel.style.display = (panel.style.display === 'none' || !panel.style.display) ? 'block' : 'none';
    }
}

export function addSchInterviewer(name, role, email, initials, colorClass) {
    const list = document.getElementById('sch-interviewers-list');
    if (!list) return;

    const existingEmails = Array.from(list.querySelectorAll('.sch-iv-email')).map(el => el.textContent.trim());
    if (existingEmails.includes(email)) {
        alert(`${name} is already added as an interviewer.`);
        toggleSchAddIvPanel();
        return;
    }

    const card = document.createElement('div');
    card.className = 'sch-iv-card';
    card.innerHTML = `
        <div class="sch-iv-av ${colorClass || 'purple'}">${escapeHtml(initials)}</div>
        <div class="sch-iv-info">
            <div class="sch-iv-name">${escapeHtml(name)}</div>
            <span class="sch-iv-badge ${colorClass === 'blue' ? 'blue' : 'cyan'}">${escapeHtml(role)}</span>
            <div class="sch-iv-email">${escapeHtml(email)}</div>
        </div>
        <button type="button" class="sch-iv-remove" title="Remove Interviewer" onclick="this.closest('.sch-iv-card').remove();">✕</button>
    `;

    list.appendChild(card);
    toggleSchAddIvPanel();
}

export function populateIaScheduleCandDropdown() {
    const select = document.getElementById('ia-sch-cand-select');
    if (!select) return;

    if (iaInterviewsData && iaInterviewsData.length > 0) {
        let html = '';
        iaInterviewsData.forEach((item, idx) => {
            const isSelected = idx === 0 ? 'selected' : '';
            html += `<option value="${item.id}" ${isSelected}>${escapeHtml(item.candidateName)} (${escapeHtml(item.jobTitle)} - ${escapeHtml(item.company)})</option>`;
        });
        html += `<option value="+new">+ Enter New Candidate Details...</option>`;
        select.innerHTML = html;
        if (iaInterviewsData.length > 0) {
            handleIaScheduleCandidateSelect(iaInterviewsData[0].id);
        }
    }
}

export function handleIaScheduleCandidateSelect(candId) {
    const newFields = document.getElementById('ia-sch-new-cand-fields');
    const candBox = document.getElementById('ia-sch-cand-box');

    if (candId === '+new') {
        if (newFields) newFields.style.display = 'flex';
        if (candBox) candBox.style.display = 'none';
        return;
    }

    if (newFields) newFields.style.display = 'none';
    if (candBox) candBox.style.display = 'flex';

    const item = iaInterviewsData.find(i => String(i.id) === String(candId)) || iaInterviewsData[0];
    if (item) {
        const setTxt = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
        setTxt('sch-cand-av-val', getInitials(item.candidateName));
        setTxt('sch-cand-name-val', item.candidateName);
        setTxt('sch-cand-email-val', item.candidateEmail);
        setTxt('sch-cand-phone-val', item.candidatePhone || '+91 98765 43210');
        setTxt('sch-cand-job-val', item.jobTitle);
        setTxt('sch-cand-dept-val', item.company);
    }
}

export function openIaScheduleModal(targetCandId) {
    const modal = document.getElementById('ia-modal-schedule');
    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('ia-modal-schedule');
    }

    populateIaScheduleCandDropdown();

    if (targetCandId) {
        const select = document.getElementById('ia-sch-cand-select');
        if (select) {
            select.value = String(targetCandId);
            handleIaScheduleCandidateSelect(targetCandId);
        }
    }

    initSchCalendar();
}

export function openIaRescheduleModal(id) {
    const targetId = id || iaActiveInterviewId;
    const input = document.getElementById('ia-resch-id');
    if (input) input.value = targetId;

    const modal = document.getElementById('ia-modal-reschedule');
    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('ia-modal-reschedule');
    }
}

export function openIaCancelModal(id) {
    const targetId = id || iaActiveInterviewId;
    const item = iaInterviewsData.find(i => i.id === targetId);
    const candEl = document.getElementById('ia-cancel-cand-name');
    if (candEl && item) candEl.textContent = item.candidateName;

    const modal = document.getElementById('ia-modal-confirm-cancel');
    if (modal) {
        modal.style.display = 'flex';
        modal.classList.add('active');
    }
    if (typeof window.openUmModal === 'function') {
        window.openUmModal('ia-modal-confirm-cancel');
    }
}

export function handleIaMarkCompleteCurrent() {
    const item = iaInterviewsData.find(i => i.id === iaActiveInterviewId);
    if (item) {
        item.status = 'Completed';
        openInterviewDetailPanel(iaActiveInterviewId);
        alert(`Interview session for ${item.candidateName} marked as COMPLETED.`);
    }
}

export function handleIaRescheduleCurrent() {
    openIaRescheduleModal(iaActiveInterviewId);
}

export function handleIaCancelCurrent() {
    openIaCancelModal(iaActiveInterviewId);
}

export function handleIaEditCurrent() {
    openIaRescheduleModal(iaActiveInterviewId);
}

export function openIaFilterModal() {
    const el = document.getElementById('ia-filter-modal-overlay');
    if (el) el.classList.add('active');
}

export function closeIaFilterModal(e) {
    if (e && e.target && e.target.id !== 'ia-filter-modal-overlay' && !e.target.classList.contains('ia-close-btn') && !e.target.closest('.ia-close-btn') && !e.target.classList.contains('ia-btn-primary')) {
        return;
    }
    const el = document.getElementById('ia-filter-modal-overlay');
    if (el) el.classList.remove('active');
}

let iaEventsInitialized = false;
export function initIaEventsOnce() {
    if (iaEventsInitialized) return;
    iaEventsInitialized = true;

    // Search input
    const searchInput = document.getElementById('ia-search-input');
    const filterStatus = document.getElementById('ia-filter-status');
    const filterType = document.getElementById('ia-filter-type');
    const filterJob = document.getElementById('ia-filter-job');
    const filterInterviewer = document.getElementById('ia-filter-interviewer');
    const btnReset = document.getElementById('btn-ia-reset');
    const btnModalReset = document.getElementById('btn-ia-modal-reset');

    const applyIaFilters = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const statusVal = filterStatus ? filterStatus.value : '';
        const typeVal = filterType ? filterType.value : '';
        const jobVal = filterJob ? filterJob.value : '';
        const interviewerVal = filterInterviewer ? filterInterviewer.value : '';

        let activeFilterCount = 0;
        if (statusVal) activeFilterCount++;
        if (typeVal) activeFilterCount++;
        if (jobVal) activeFilterCount++;
        if (interviewerVal) activeFilterCount++;

        const filterBtnLabel = document.getElementById('ia-filter-btn-label');
        if (filterBtnLabel) {
            filterBtnLabel.textContent = activeFilterCount > 0 ? `Filters (${activeFilterCount})` : 'Filters';
        }

        const filtered = iaInterviewsData.filter(i => {
            const matchesQuery = !query || 
                i.candidateName.toLowerCase().includes(query) || 
                i.jobTitle.toLowerCase().includes(query) ||
                i.company.toLowerCase().includes(query);
            const matchesStatus = !statusVal || (i.status === statusVal);
            const matchesType = !typeVal || (i.type === typeVal);
            const matchesJob = !jobVal || (i.jobTitle === jobVal);
            const matchesInterviewer = !interviewerVal || i.interviewers.some(iv => iv.name === interviewerVal);

            return matchesQuery && matchesStatus && matchesType && matchesJob && matchesInterviewer;
        });

        renderInterviewsAuditTable(filtered, true);
    };

    if (searchInput) searchInput.addEventListener('input', applyIaFilters);
    if (filterStatus) filterStatus.addEventListener('change', applyIaFilters);
    if (filterType) filterType.addEventListener('change', applyIaFilters);
    if (filterJob) filterJob.addEventListener('change', applyIaFilters);
    if (filterInterviewer) filterInterviewer.addEventListener('change', applyIaFilters);

    const resetAllFilters = () => {
        if (searchInput) searchInput.value = '';
        if (filterStatus) filterStatus.value = '';
        if (filterType) filterType.value = '';
        if (filterJob) filterJob.value = '';
        if (filterInterviewer) filterInterviewer.value = '';
        applyIaFilters();
    };

    if (btnReset) btnReset.addEventListener('click', resetAllFilters);
    if (btnModalReset) btnModalReset.addEventListener('click', resetAllFilters);

    // Select all check
    const headerCheck = document.getElementById('ia-header-check');
    const selectAllCheck = document.getElementById('ia-select-all');
    const handleSelectAll = (checked) => {
        const rowChecks = document.querySelectorAll('.ia-row-check');
        rowChecks.forEach(cb => {
            cb.checked = checked;
            const id = Number(cb.getAttribute('data-id'));
            if (checked) iaSelectedRowIds.add(id);
            else iaSelectedRowIds.delete(id);
        });
        const label = document.getElementById('ia-selected-label');
        if (label) label.textContent = `${iaSelectedRowIds.size} selected`;
    };

    if (headerCheck) {
        headerCheck.addEventListener('change', (e) => {
            if (selectAllCheck) selectAllCheck.checked = e.target.checked;
            handleSelectAll(e.target.checked);
        });
    }
    if (selectAllCheck) {
        selectAllCheck.addEventListener('change', (e) => {
            if (headerCheck) headerCheck.checked = e.target.checked;
            handleSelectAll(e.target.checked);
        });
    }

    // Batch Action: Mark as Completed
    const btnBatchComplete = document.getElementById('btn-ia-batch-complete');
    if (btnBatchComplete) {
        btnBatchComplete.addEventListener('click', () => {
            if (iaSelectedRowIds.size === 0) {
                alert('Please select at least one interview record.');
                return;
            }
            let count = 0;
            iaInterviewsData.forEach(item => {
                if (iaSelectedRowIds.has(item.id)) {
                    item.status = 'Completed';
                    count++;
                }
            });
            renderInterviewsAuditTable(iaInterviewsData);
            iaSelectedRowIds.clear();
            if (headerCheck) headerCheck.checked = false;
            if (selectAllCheck) selectAllCheck.checked = false;
            const label = document.getElementById('ia-selected-label');
            if (label) label.textContent = '0 selected';
            alert(`Successfully marked ${count} interview(s) as COMPLETED.`);
        });
    }

    // Batch Action: Reschedule
    const btnBatchReschedule = document.getElementById('btn-ia-batch-reschedule');
    if (btnBatchReschedule) {
        btnBatchReschedule.addEventListener('click', () => {
            if (iaSelectedRowIds.size === 0) {
                alert('Please select at least one interview record.');
                return;
            }
            const firstId = Array.from(iaSelectedRowIds)[0];
            openIaRescheduleModal(firstId);
        });
    }

    // Batch Action: Cancel
    const btnBatchCancel = document.getElementById('btn-ia-batch-cancel');
    if (btnBatchCancel) {
        btnBatchCancel.addEventListener('click', () => {
            if (iaSelectedRowIds.size === 0) {
                alert('Please select at least one interview record.');
                return;
            }
            if (!confirm(`Are you sure you want to CANCEL ${iaSelectedRowIds.size} selected interview(s)?`)) return;
            let count = 0;
            iaInterviewsData.forEach(item => {
                if (iaSelectedRowIds.has(item.id)) {
                    item.status = 'Cancelled';
                    count++;
                }
            });
            renderInterviewsAuditTable(iaInterviewsData);
            iaSelectedRowIds.clear();
            if (headerCheck) headerCheck.checked = false;
            if (selectAllCheck) selectAllCheck.checked = false;
            const label = document.getElementById('ia-selected-label');
            if (label) label.textContent = '0 selected';
            alert(`Successfully cancelled ${count} interview(s).`);
        });
    }

    // Batch Action: Export CSV
    const btnExport = document.getElementById('btn-ia-export');
    if (btnExport) {
        btnExport.addEventListener('click', () => {
            const listToExport = iaSelectedRowIds.size > 0 
                ? iaInterviewsData.filter(i => iaSelectedRowIds.has(i.id))
                : iaInterviewsData;
            
            let csv = 'ID,Candidate Name,Candidate Email,Job Title,Company,Interview Type,Scheduled On,Status\n';
            listToExport.forEach(i => {
                csv += `"${i.id}","${i.candidateName}","${i.candidateEmail}","${i.jobTitle}","${i.company}","${i.type}","${i.scheduledOn}","${i.status}"\n`;
            });

            const blob = new Blob([csv], { type: 'text/csv' });
            const url = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = `interviews_export_${Date.now()}.csv`;
            a.click();
            window.URL.revokeObjectURL(url);
        });
    }

    // Batch Action: Delete
    const btnBatchDelete = document.getElementById('btn-ia-batch-delete');
    if (btnBatchDelete) {
        btnBatchDelete.addEventListener('click', () => {
            if (iaSelectedRowIds.size === 0) {
                alert('Please select at least one interview record.');
                return;
            }
            if (!confirm(`Are you sure you want to DELETE ${iaSelectedRowIds.size} selected interview record(s)? This action cannot be undone.`)) return;
            
            const count = iaSelectedRowIds.size;
            iaInterviewsData = iaInterviewsData.filter(i => !iaSelectedRowIds.has(i.id));
            renderInterviewsAuditTable(iaInterviewsData);
            iaSelectedRowIds.clear();
            if (headerCheck) headerCheck.checked = false;
            if (selectAllCheck) selectAllCheck.checked = false;
            const label = document.getElementById('ia-selected-label');
            if (label) label.textContent = '0 selected';
            alert(`Successfully deleted ${count} interview record(s).`);
        });
    }

    // Add note button
    const btnAddNote = document.getElementById('btn-ia-add-note');
    if (btnAddNote) {
        btnAddNote.addEventListener('click', () => {
            const input = document.getElementById('ia-input-note');
            if (!input || !input.value.trim()) return;
            const item = iaInterviewsData.find(i => i.id === iaActiveInterviewId);
            if (item) {
                if (!item.notes) item.notes = [];
                item.notes.unshift({
                    author: 'Super Admin',
                    time: 'Just now',
                    text: input.value.trim()
                });
                input.value = '';
                renderIaNotesList(item);
            }
        });
    }

    // Modal Submit Handlers
    const formSchedule = document.getElementById('form-ia-schedule');
    if (formSchedule) {
        formSchedule.addEventListener('submit', async (e) => {
            e.preventDefault();
            
            const candSelectVal = document.getElementById('ia-sch-cand-select')?.value;
            let candidateName = 'Aarav Sharma';
            let candidateEmail = 'aarav.sharma@gmail.com';
            let candidatePhone = '+91 98765 43210';
            let jobTitle = 'Backend Developer';
            let company = 'TechNova Solutions';

            if (candSelectVal === '+new') {
                candidateName = document.getElementById('ia-sch-new-name')?.value.trim() || 'New Candidate';
                candidateEmail = document.getElementById('ia-sch-new-email')?.value.trim() || 'candidate@example.com';
                candidatePhone = document.getElementById('ia-sch-new-phone')?.value.trim() || '+91 98765 00000';
                jobTitle = document.getElementById('ia-sch-new-job')?.value.trim() || 'Software Engineer';
                company = 'Hyrr Partner';
            } else if (candSelectVal && iaInterviewsData.length > 0) {
                const selectedObj = iaInterviewsData.find(i => String(i.id) === String(candSelectVal)) || iaInterviewsData[0];
                if (selectedObj) {
                    candidateName = selectedObj.candidateName;
                    candidateEmail = selectedObj.candidateEmail;
                    candidatePhone = selectedObj.candidatePhone;
                    jobTitle = selectedObj.jobTitle;
                    company = selectedObj.company;
                }
            }

            const typeEl = document.getElementById('ia-sch-type');
            const typeVal = typeEl ? typeEl.value : 'Technical';
            const dateVal = document.getElementById('ia-sch-date') ? document.getElementById('ia-sch-date').value : '4 Sept 2026';
            const timeVal = document.getElementById('ia-sch-time') ? document.getElementById('ia-sch-time').value : '10:00 AM';
            const durationVal = document.getElementById('ia-sch-duration') ? document.getElementById('ia-sch-duration').value : '60 minutes';
            const meetLinkVal = document.getElementById('ia-sch-meetlink') ? document.getElementById('ia-sch-meetlink').value : 'https://meet.google.com/xyz-abc-def';

            // Collect selected interviewers
            const ivCards = document.querySelectorAll('#sch-interviewers-list .sch-iv-card');
            const interviewersList = Array.from(ivCards).map((card, idx) => {
                const name = card.querySelector('.sch-iv-name') ? card.querySelector('.sch-iv-name').textContent.trim() : 'Interviewer';
                const role = card.querySelector('.sch-iv-badge') ? card.querySelector('.sch-iv-badge').textContent.trim() : 'Interviewer';
                const email = card.querySelector('.sch-iv-email') ? card.querySelector('.sch-iv-email').textContent.trim() : 'interviewer@technova.com';
                const initials = card.querySelector('.sch-iv-av') ? card.querySelector('.sch-iv-av').textContent.trim() : getInitials(name);
                return { name, role, email, initials, colorClass: idx % 2 === 0 ? 'purple' : 'blue' };
            });

            const newObj = {
                id: Math.floor(Math.random() * 900) + 210,
                candidateName: candidateName,
                candidateEmail: candidateEmail,
                candidatePhone: candidatePhone,
                jobTitle: jobTitle,
                company: company,
                type: typeVal,
                interviewers: interviewersList.length > 0 ? interviewersList : [{ name: 'Rahul Mehta', role: 'Lead Interviewer', email: 'rahul.mehta@technova.com', initials: 'RM', colorClass: 'purple' }],
                scheduledOn: `${dateVal}, ${timeVal}`,
                duration: durationVal,
                location: 'Google Meet (Online)',
                meetLink: meetLinkVal,
                status: 'Scheduled',
                avatarBg: '#2563EB',
                notes: []
            };

            iaInterviewsData.unshift(newObj);

            const modal = document.getElementById('ia-modal-schedule');
            if (modal) {
                modal.style.display = 'none';
                modal.classList.remove('active');
            }
            if (typeof window.closeUmModal === 'function') {
                window.closeUmModal('ia-modal-schedule');
            }
            renderInterviewsAuditTable(iaInterviewsData, true);
            alert(`Interview for ${newObj.candidateName} scheduled successfully!`);
        });
    }

    const formReschedule = document.getElementById('form-ia-reschedule');
    if (formReschedule) {
        formReschedule.addEventListener('submit', (e) => {
            e.preventDefault();
            const id = Number(document.getElementById('ia-resch-id').value);
            const dt = document.getElementById('ia-resch-datetime').value;
            const item = iaInterviewsData.find(i => i.id === id);
            if (item && dt) {
                item.scheduledOn = new Date(dt).toLocaleString();
                item.status = 'Scheduled';
                const modal = document.getElementById('ia-modal-reschedule');
                if (modal) {
                    modal.style.display = 'none';
                    modal.classList.remove('active');
                }
                if (typeof window.closeUmModal === 'function') {
                    window.closeUmModal('ia-modal-reschedule');
                }
                openInterviewDetailPanel(id);
                alert(`Interview rescheduled to ${item.scheduledOn}`);
            }
        });
    }

    const btnExecuteCancel = document.getElementById('btn-ia-execute-cancel');
    if (btnExecuteCancel) {
        btnExecuteCancel.addEventListener('click', () => {
            const item = iaInterviewsData.find(i => i.id === iaActiveInterviewId);
            if (item) {
                item.status = 'Cancelled';
                const modal = document.getElementById('ia-modal-confirm-cancel');
                if (modal) {
                    modal.style.display = 'none';
                    modal.classList.remove('active');
                }
                if (typeof window.closeUmModal === 'function') {
                    window.closeUmModal('ia-modal-confirm-cancel');
                }
                openInterviewDetailPanel(iaActiveInterviewId);
                alert(`Interview for ${item.candidateName} has been CANCELLED.`);
            }
        });
    }
}

let iaSelectMode = false;
export function toggleIaSelectMode() {
    iaSelectMode = !iaSelectMode;
    const view = document.getElementById('view-interviews');
    const btn = document.getElementById('btn-ia-toggle-select');
    const label = document.getElementById('ia-select-btn-label');
    if (view) {
        view.classList.toggle('select-mode-active', iaSelectMode);
    }
    if (btn) {
        btn.classList.toggle('active', iaSelectMode);
    }
    if (label) {
        label.textContent = iaSelectMode ? 'Cancel Select' : 'Select';
    }
}

// Global modal fallback handlers
if (typeof window !== 'undefined') {
    if (typeof window.closeUmModal !== 'function') {
        window.closeUmModal = function(modalId) {
            const m = document.getElementById(modalId);
            if (m) {
                m.style.display = 'none';
                m.classList.remove('active');
            }
        };
    }
    if (typeof window.openUmModal !== 'function') {
        window.openUmModal = function(modalId) {
            const m = document.getElementById(modalId);
            if (m) {
                m.style.display = 'flex';
                m.classList.add('active');
            }
        };
    }
}

// Bind to window object for global/inline handler access
if (typeof window !== 'undefined') {
    window.loadInterviewsView = loadInterviewsView;
    window.renderInterviewsAuditTable = renderInterviewsAuditTable;
    window.renderIaPaginationControls = renderIaPaginationControls;
    window.changeIaPage = changeIaPage;
    window.changeIaPageSize = changeIaPageSize;
    window.openInterviewDetailPanel = openInterviewDetailPanel;
    window.switchIaTab = switchIaTab;
    window.renderIaNotesList = renderIaNotesList;
    window.closeIaDetailPanel = closeIaDetailPanel;
    window.handleIaRowSelect = handleIaRowSelect;
    window.initSchCalendar = initSchCalendar;
    window.renderSchCalendar = renderSchCalendar;
    window.selectSchCalendarDay = selectSchCalendarDay;
    window.renderSchTimeSlots = renderSchTimeSlots;
    window.selectSchTimeSlot = selectSchTimeSlot;
    window.toggleSchAddIvPanel = toggleSchAddIvPanel;
    window.addSchInterviewer = addSchInterviewer;
    window.openIaScheduleModal = openIaScheduleModal;
    window.openIaRescheduleModal = openIaRescheduleModal;
    window.openIaCancelModal = openIaCancelModal;
    window.populateIaScheduleCandDropdown = populateIaScheduleCandDropdown;
    window.handleIaScheduleCandidateSelect = handleIaScheduleCandidateSelect;
    window.handleIaMarkCompleteCurrent = handleIaMarkCompleteCurrent;
    window.handleIaRescheduleCurrent = handleIaRescheduleCurrent;
    window.handleIaCancelCurrent = handleIaCancelCurrent;
    window.handleIaEditCurrent = handleIaEditCurrent;
    window.openIaFilterModal = openIaFilterModal;
    window.closeIaFilterModal = closeIaFilterModal;
    window.toggleIaSelectMode = toggleIaSelectMode;
}

window.ensureInterviewsViewLoaded = typeof ensureInterviewsViewLoaded === 'function' ? ensureInterviewsViewLoaded : window.loadInterviewsView;