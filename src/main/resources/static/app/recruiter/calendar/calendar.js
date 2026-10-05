import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { calendarApi } from './calendar.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadCalendar();
});

async function loadCalendar() {
    const events = await calendarApi.getEvents(10, 2026);
    const grid = document.getElementById('cal-grid');
    if (!grid) return;

    // Render October 2026 month days (31 days)
    let cellsHtml = '';
    // Oct 1 2026 is a Thursday (index 4)
    for (let i = 0; i < 4; i++) {
        cellsHtml += `<div class="rc-cal-cell" style="background:#F8FAFC;"></div>`;
    }

    for (let day = 1; day <= 31; day++) {
        const dateStr = `2026-10-${day < 10 ? '0' + day : day}`;
        const dayEvents = events.filter(e => e.date === dateStr);

        cellsHtml += `
            <div class="rc-cal-cell">
                <div class="rc-cal-num">${day}</div>
                ${dayEvents.map(e => `
                    <a href="${e.link}" class="rc-cal-event" title="${e.title} at ${e.time}">
                        ${e.time} ${e.title}
                    </a>
                `).join('')}
            </div>
        `;
    }

    // append cells
    const heads = grid.querySelectorAll('.rc-cal-day-head');
    heads.forEach(h => grid.appendChild(h)); // keep heads
    grid.innerHTML += cellsHtml;
}
