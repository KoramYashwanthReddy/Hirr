import { calendarClient } from '/js/calendar/calendar-client.js';

export const calendarApi = {
    async getEvents(month = 10, year = 2026) {
        const startMonth = month < 10 ? `0${month}` : `${month}`;
        const start = `${year}-${startMonth}-01T00:00:00`;
        const end = `${year}-${startMonth}-31T23:59:59`;

        const events = await calendarClient.getUnifiedEvents(start, end);
        if (Array.isArray(events) && events.length > 0) {
            return events.map(e => {
                const dt = new Date(e.startTime);
                const dateStr = dt.toISOString().split('T')[0];
                const timeStr = dt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
                const link = e.interviewId ? 
                    `/app/recruiter/interview-details/interview-details.html?id=${e.interviewId}` :
                    '#';

                return {
                    id: String(e.id),
                    title: e.title,
                    date: dateStr,
                    time: timeStr,
                    type: e.eventType || 'Event',
                    link: link,
                    color: e.color || '#4F46E5'
                };
            });
        }
        return [];
    }
};
