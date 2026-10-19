import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { CalendarView } from '/js/calendar/calendar-view.js';

document.addEventListener('DOMContentLoaded', () => {
    initSidebar();
    initTopbar();

    CalendarView.mount('#rc-calendar-mount', {
        role: 'RECRUITER',
        title: 'Recruitment & Candidate Calendar',
        showCreate: true,
        showSharing: false
    });
});
