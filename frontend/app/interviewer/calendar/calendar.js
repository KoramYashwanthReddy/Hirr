import { initSidebar } from '/app/interviewer/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/interviewer/layout/topbar/topbar.js';
import { CalendarView } from '/js/calendar/calendar-view.js';

document.addEventListener('DOMContentLoaded', () => {
    initSidebar();
    initTopbar();

    CalendarView.mount('#iv-calendar-mount', {
        role: 'INTERVIEWER',
        title: 'Interviews & Evaluation Calendar',
        showCreate: false,
        showSharing: false
    });
});
