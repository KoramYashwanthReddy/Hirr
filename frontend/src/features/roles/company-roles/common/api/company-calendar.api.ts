import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CalendarEventItem,
  CalendarSummary,
  CreateCalendarEventPayload,
  TeamWorkloadSummary,
} from '../types/company-calendar.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const companyCalendarApi = {
  async getPrimaryCalendar(): Promise<CalendarSummary> {
    return companyRequest<CalendarSummary>('/api/v1/calendars/primary');
  },

  async listCalendars(): Promise<CalendarSummary[]> {
    return unwrapList(await companyRequest<{ content?: CalendarSummary[] }>('/api/v1/calendars'));
  },

  async getUnifiedEvents(params: {
    start?: string;
    end?: string;
    type?: string;
    status?: string;
    search?: string;
  }): Promise<CalendarEventItem[]> {
    const cid = await resolveActiveCompanyId();
    const qs = new URLSearchParams();
    if (params.start) qs.set('start', params.start);
    if (params.end) qs.set('end', params.end);
    if (params.type) qs.set('type', params.type);
    if (params.status) qs.set('status', params.status);
    if (params.search?.trim()) qs.set('search', params.search.trim());
    if (cid) qs.set('companyId', cid);
    return unwrapList(
      await companyRequest<CalendarEventItem[]>(`/api/v1/calendars/views/events?${qs.toString()}`)
    );
  },

  async createEvent(calendarId: number, payload: CreateCalendarEventPayload): Promise<CalendarEventItem> {
    return companyRequest<CalendarEventItem>(`/api/v1/calendars/${calendarId}/events`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  async rescheduleEvent(eventId: number, startTime: string, endTime: string, reason?: string): Promise<CalendarEventItem> {
    return companyRequest<CalendarEventItem>(`/api/v1/calendar-events/${eventId}/reschedule`, {
      method: 'POST',
      body: JSON.stringify({ newStartTime: startTime, newEndTime: endTime, reason }),
    });
  },

  async cancelEvent(eventId: number, reason?: string): Promise<void> {
    await companyRequest<unknown>(`/api/v1/calendar-events/${eventId}/cancel`, {
      method: 'POST',
      body: JSON.stringify({ reason: reason || 'Cancelled from calendar workspace' }),
    });
  },

  async rsvpEvent(eventId: number, status: 'ACCEPTED' | 'DECLINED' | 'TENTATIVE'): Promise<void> {
    await companyRequest<unknown>(`/api/v1/calendars/events/${eventId}/rsvp`, {
      method: 'POST',
      body: JSON.stringify({ status }),
    });
  },

  async getTeamWorkload(start?: string, end?: string): Promise<TeamWorkloadSummary> {
    const cid = await resolveActiveCompanyId();
    const qs = new URLSearchParams();
    if (start) qs.set('start', start);
    if (end) qs.set('end', end);
    if (cid) qs.set('companyId', cid);
    return companyRequest<TeamWorkloadSummary>(`/api/v1/calendars/views/workload?${qs.toString()}`);
  },
};
