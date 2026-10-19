import { calendarClient } from '/js/calendar/calendar-client.js';

export const calendarApi = {
    async getCalendarEvents(view = 'month', date = '2026-10-01') {
        const events = await calendarClient.getUnifiedEvents();
        if (Array.isArray(events) && events.length > 0) {
            const mapped = events.map(e => {
                const dt = new Date(e.startTime);
                const dateStr = dt.toISOString().split('T')[0];
                const timeStr = dt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
                return {
                    id: e.id,
                    candidateId: e.createdByUserId || 101,
                    candidateName: e.title,
                    position: e.description || 'Candidate Interview',
                    round: e.interviewRound || 'Interview Round',
                    date: dateStr,
                    time: timeStr,
                    duration: '45m',
                    type: e.eventType || 'Video',
                    status: e.status || 'Upcoming'
                };
            });
            return { success: true, data: mapped };
        }
        return { success: true, data: [] };
    }
};
