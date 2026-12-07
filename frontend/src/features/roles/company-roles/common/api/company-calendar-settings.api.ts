import { companyRequest } from './company-api.client';
import {
  AvailabilityExceptionItem,
  CalendarConnectionItem,
  CalendarUserPreferences,
  CreateAvailabilityExceptionPayload,
  SupportedTimezoneItem,
  WorkingHoursConfig,
} from '../types/company-calendar.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const companyCalendarSettingsApi = {
  async getWorkingHours(): Promise<WorkingHoursConfig> {
    return companyRequest<WorkingHoursConfig>('/api/v1/availability/working-hours');
  },

  async updateWorkingHours(payload: WorkingHoursConfig): Promise<WorkingHoursConfig> {
    return companyRequest<WorkingHoursConfig>('/api/v1/availability/working-hours', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  async getExceptions(): Promise<AvailabilityExceptionItem[]> {
    return unwrapList(await companyRequest<AvailabilityExceptionItem[]>('/api/v1/availability/exceptions'));
  },

  async createException(payload: CreateAvailabilityExceptionPayload): Promise<AvailabilityExceptionItem> {
    return companyRequest<AvailabilityExceptionItem>('/api/v1/availability/exceptions', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  async getConnections(): Promise<CalendarConnectionItem[]> {
    return unwrapList(await companyRequest<CalendarConnectionItem[]>('/api/v1/calendar/connections'));
  },

  async triggerSync(connectionId: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/calendar/connections/${connectionId}/sync`, { method: 'POST' });
  },

  async disconnect(connectionId: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/calendar/connections/${connectionId}`, { method: 'DELETE' });
  },

  async getPreferences(): Promise<CalendarUserPreferences> {
    return companyRequest<CalendarUserPreferences>('/api/v1/calendars/preferences');
  },

  async updatePreferences(payload: CalendarUserPreferences): Promise<CalendarUserPreferences> {
    return companyRequest<CalendarUserPreferences>('/api/v1/calendars/preferences', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  async resetPreferences(): Promise<CalendarUserPreferences> {
    return companyRequest<CalendarUserPreferences>('/api/v1/calendars/preferences/reset', { method: 'POST' });
  },

  async getSupportedTimezones(): Promise<SupportedTimezoneItem[]> {
    return unwrapList(await companyRequest<SupportedTimezoneItem[]>('/api/v1/calendar/timezone/supported'));
  },
};
