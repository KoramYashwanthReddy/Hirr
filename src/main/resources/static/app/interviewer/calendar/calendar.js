import { calendarApi } from './calendar.api.js';

let currentView = 'month';
let eventsList = [];

export async function initCalendar() {
    setupViewSwitching();
    setupNavControls();
    await loadEvents();
}

function setupViewSwitching() {
    const btns = document.querySelectorAll('.iv-view-btn');
    btns.forEach(btn => {
        btn.addEventListener('click', () => {
            btns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            currentView = btn.getAttribute('data-view');
            renderGrid();
        });
    });
}

function setupNavControls() {
    const prev = document.getElementById('cal-prev');
    const next = document.getElementById('cal-next');
    const today = document.getElementById('cal-today');

    if (prev) prev.onclick = () => loadEvents();
    if (next) next.onclick = () => loadEvents();
    if (today) today.onclick = () => loadEvents();
}

async function loadEvents() {
    try {
        const res = await calendarApi.getCalendarEvents(currentView);
        if (res && res.success && res.data) {
            eventsList = res.data;
            renderGrid();
        }
    } catch (e) {
        console.error('Failed to load calendar events:', e);
    }
}

function renderGrid() {
    const container = document.getElementById('calendar-grid-container');
    if (!container) return;

    // Month grid for October 2026
    const daysHeader = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    
    let html = '<div class="iv-month-grid">';
    
    daysHeader.forEach(d => {
        html += `<div class="iv-day-header">${d}</div>`;
    });

    // October 2026 starts on Thursday (index 4)
    // 31 days
    // 4 padding days at start
    for (let p = 27; p <= 30; p++) {
        html += `<div class="iv-day-cell other-month"><span class="iv-day-num">${p}</span></div>`;
    }

    for (let day = 1; day <= 31; day++) {
        const dateStr = `2026-10-${String(day).padStart(2, '0')}`;
        const isToday = day === 5;
        const dayEvents = eventsList.filter(e => e.date === dateStr);

        html += `<div class="iv-day-cell ${isToday ? 'today-cell' : ''}">`;
        html += `<span class="iv-day-num">${day}</span>`;

        dayEvents.forEach(ev => {
            const statusClass = ev.status.toLowerCase();
            html += `
                <a href="/app/interviewer/interview-details/interview-details.html?id=${ev.id}" class="iv-cal-event ${statusClass}">
                    <div class="event-time">${ev.time} (${ev.duration})</div>
                    <div class="event-title">${ev.candidateName}</div>
                </a>
            `;
        });

        html += `</div>`;
    }

    // trailing padding
    for (let t = 1; t <= 7; t++) {
        html += `<div class="iv-day-cell other-month"><span class="iv-day-num">${t}</span></div>`;
    }

    html += '</div>';
    container.innerHTML = html;
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCalendar);
} else {
    initCalendar();
}
