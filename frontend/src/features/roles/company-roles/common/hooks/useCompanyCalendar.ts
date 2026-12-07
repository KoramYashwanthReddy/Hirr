import { useCallback, useEffect, useState } from 'react';
import { companyCalendarApi } from '../api/company-calendar.api';
import { companyCalendarSettingsApi } from '../api/company-calendar-settings.api';
import { CompanyApiError } from '../types/company-common.types';
import {
  AvailabilityExceptionItem,
  CalendarConnectionItem,
  CalendarEventItem,
  CalendarSummary,
  CalendarUserPreferences,
  CreateAvailabilityExceptionPayload,
  CreateCalendarEventPayload,
  SupportedTimezoneItem,
  TeamWorkloadSummary,
  WorkingHoursConfig,
} from '../types/company-calendar.types';

function monthBoundsIso(anchor: Date): { start: string; end: string } {
  const s = new Date(anchor.getFullYear(), anchor.getMonth(), 1, 0, 0, 0);
  const e = new Date(anchor.getFullYear(), anchor.getMonth() + 1, 0, 23, 59, 59);
  return { start: s.toISOString().slice(0, 19), end: e.toISOString().slice(0, 19) };
}

export function useCompanyCalendar() {
  const [anchorDate, setAnchorDate] = useState(() => new Date());
  const [primaryCal, setPrimaryCal] = useState<CalendarSummary | null>(null);
  const [events, setEvents] = useState<CalendarEventItem[]>([]);
  const [workload, setWorkload] = useState<TeamWorkloadSummary | null>(null);
  const [workingHours, setWorkingHours] = useState<WorkingHoursConfig | null>(null);
  const [exceptions, setExceptions] = useState<AvailabilityExceptionItem[]>([]);
  const [connections, setConnections] = useState<CalendarConnectionItem[]>([]);
  const [preferences, setPreferences] = useState<CalendarUserPreferences | null>(null);
  const [timezones, setTimezones] = useState<SupportedTimezoneItem[]>([]);
  const [search, setSearch] = useState('');
  const [eventType, setEventType] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    const { start, end } = monthBoundsIso(anchorDate);
    try {
      const [cal, evs, wl, wh, ex, conn, prefs, tzs] = await Promise.all([
        companyCalendarApi.getPrimaryCalendar().catch(() => null),
        companyCalendarApi.getUnifiedEvents({ start, end, search, type: eventType || undefined }),
        companyCalendarApi.getTeamWorkload(start, end).catch(() => null),
        companyCalendarSettingsApi.getWorkingHours().catch(() => null),
        companyCalendarSettingsApi.getExceptions().catch(() => []),
        companyCalendarSettingsApi.getConnections().catch(() => []),
        companyCalendarSettingsApi.getPreferences().catch(() => null),
        companyCalendarSettingsApi.getSupportedTimezones().catch(() => []),
      ]);
      setPrimaryCal(cal);
      setEvents(evs);
      setWorkload(wl);
      setWorkingHours(wh);
      setExceptions(ex);
      setConnections(conn);
      setPreferences(prefs);
      setTimezones(tzs);
    } catch (err) {
      const apiErr = err as CompanyApiError;
      setError({
        status: apiErr?.status || 500,
        message: apiErr?.message || 'Unable to load calendar workspace.',
        correlationId: apiErr?.correlationId,
      });
    } finally {
      setLoading(false);
    }
  }, [anchorDate, search, eventType]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  return {
    anchorDate,
    setAnchorDate,
    primaryCal,
    events,
    workload,
    workingHours,
    exceptions,
    connections,
    preferences,
    timezones,
    search,
    setSearch,
    eventType,
    setEventType,
    loading,
    error,
    reload: loadAll,
    createEvent: async (payload: CreateCalendarEventPayload) => {
      const calId = primaryCal?.id || (await companyCalendarApi.getPrimaryCalendar()).id;
      await companyCalendarApi.createEvent(calId, payload);
      await loadAll();
    },
    rescheduleEvent: async (id: number, s: string, e: string, r?: string) => {
      await companyCalendarApi.rescheduleEvent(id, s, e, r);
      await loadAll();
    },
    cancelEvent: async (id: number, r?: string) => { await companyCalendarApi.cancelEvent(id, r); await loadAll(); },
    rsvpEvent: async (id: number, s: 'ACCEPTED' | 'DECLINED' | 'TENTATIVE') => { await companyCalendarApi.rsvpEvent(id, s); await loadAll(); },
    saveWorkingHours: async (wh: WorkingHoursConfig) => { setWorkingHours(await companyCalendarSettingsApi.updateWorkingHours(wh)); },
    addException: async (p: CreateAvailabilityExceptionPayload) => { await companyCalendarSettingsApi.createException(p); await loadAll(); },
    syncConnection: async (id: number) => { await companyCalendarSettingsApi.triggerSync(id); await loadAll(); },
    disconnectConnection: async (id: number) => { await companyCalendarSettingsApi.disconnect(id); await loadAll(); },
    savePreferences: async (p: CalendarUserPreferences) => { setPreferences(await companyCalendarSettingsApi.updatePreferences(p)); },
    resetPreferences: async () => { setPreferences(await companyCalendarSettingsApi.resetPreferences()); },
  };
}
