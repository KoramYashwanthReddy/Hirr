import React, { useEffect, useState } from 'react';
import { Plus, RefreshCw, Save, Trash2 } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  AvailabilityExceptionItem,
  CalendarConnectionItem,
  CalendarUserPreferences,
  CreateAvailabilityExceptionPayload,
  SupportedTimezoneItem,
  WorkingHoursConfig,
} from '../../types/company-calendar.types';

export interface CalendarAvailabilityPanelProps {
  workingHours: WorkingHoursConfig | null;
  exceptions: AvailabilityExceptionItem[];
  connections: CalendarConnectionItem[];
  preferences: CalendarUserPreferences | null;
  timezones: SupportedTimezoneItem[];
  onSaveWorkingHours: (wh: WorkingHoursConfig) => Promise<void>;
  onAddException: (p: CreateAvailabilityExceptionPayload) => Promise<void>;
  onSyncConnection: (id: number) => Promise<void>;
  onDisconnect: (id: number) => Promise<void>;
  onSavePreferences: (p: CalendarUserPreferences) => Promise<void>;
}

export const CalendarAvailabilityPanel: React.FC<CalendarAvailabilityPanelProps> = ({
  workingHours,
  exceptions,
  connections,
  preferences,
  timezones,
  onSaveWorkingHours,
  onAddException,
  onSyncConnection,
  onDisconnect,
  onSavePreferences,
}) => {
  const [wh, setWh] = useState<WorkingHoursConfig>({});
  const [prefs, setPrefs] = useState<CalendarUserPreferences>({});
  const [exDate, setExDate] = useState('');
  const [exReason, setExReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => { if (workingHours) setWh(workingHours); }, [workingHours]);
  useEffect(() => { if (preferences) setPrefs(preferences); }, [preferences]);

  const run = async (fn: () => Promise<void>, msg: string) => {
    setBusy(true);
    setNotice(null);
    try { await fn(); setNotice(msg); } finally { setBusy(false); }
  };

  return (
    <div className="space-y-6">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{notice}</div>}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className={`${companyRoleStyles.card} space-y-4`}>
          <h3 className={companyRoleStyles.sectionTitle}>Working Hours & Timezone</h3>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium mb-1">Start Time</label>
              <input type="time" value={wh.defaultStartTime || prefs.workingHoursStart || ''} onChange={(e) => setWh({ ...wh, defaultStartTime: e.target.value })} className={companyRoleStyles.input} />
            </div>
            <div>
              <label className="block text-xs font-medium mb-1">End Time</label>
              <input type="time" value={wh.defaultEndTime || prefs.workingHoursEnd || ''} onChange={(e) => setWh({ ...wh, defaultEndTime: e.target.value })} className={companyRoleStyles.input} />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Timezone</label>
            <select value={prefs.timezone || wh.timezone || ''} onChange={(e) => { setPrefs({ ...prefs, timezone: e.target.value }); setWh({ ...wh, timezone: e.target.value }); }} className={companyRoleStyles.input}>
              <option value="">Select timezone...</option>
              {timezones.map((tz) => {
                const v = tz.zoneId || tz.id || '';
                return <option key={v} value={v}>{tz.displayName || tz.label || v}</option>;
              })}
            </select>
          </div>
          <div className="flex flex-wrap gap-2">
            <button type="button" disabled={busy} onClick={() => run(() => onSaveWorkingHours(wh), 'Working hours saved.')} className={companyRoleStyles.primaryBtn}><Save className="w-3.5 h-3.5" /> Save Working Hours</button>
            <button type="button" disabled={busy} onClick={() => run(() => onSavePreferences(prefs), 'Preferences saved.')} className={companyRoleStyles.secondaryBtn}>Save Preferences</button>
          </div>
        </section>

        <section className={`${companyRoleStyles.card} space-y-4`}>
          <h3 className={companyRoleStyles.sectionTitle}>Availability Exceptions (Time Off / Blocks)</h3>
          <div className="flex gap-2">
            <input type="date" value={exDate} onChange={(e) => setExDate(e.target.value)} className={companyRoleStyles.input} />
            <input value={exReason} onChange={(e) => setExReason(e.target.value)} placeholder="Reason (e.g. PTO)" className={companyRoleStyles.input} />
            <button type="button" disabled={busy || !exDate} onClick={() => run(async () => { await onAddException({ exceptionDate: exDate, reason: exReason || 'Unavailable', allDay: true }); setExDate(''); setExReason(''); }, 'Availability exception added.')} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> Add</button>
          </div>
          <ul className="space-y-2 text-xs">
            {exceptions.length === 0 ? <li className="text-[#71717A]">No availability exceptions scheduled.</li> : exceptions.map((ex) => (
              <li key={ex.id} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex justify-between">
                <span><strong>{ex.exceptionDate}</strong> — {ex.title || ex.reason || 'Unavailable'}</span>
                <span className={companyRoleStyles.badge}>{ex.allDay ? 'All Day' : `${ex.startTime || ''}-${ex.endTime || ''}`}</span>
              </li>
            ))}
          </ul>
        </section>
      </div>

      <section className={`${companyRoleStyles.card} space-y-3`}>
        <h3 className={companyRoleStyles.sectionTitle}>External Calendar Sync (Google / Microsoft)</h3>
        {connections.length === 0 ? (
          <p className="text-xs text-[#71717A]">No external calendars connected yet.</p>
        ) : (
          <div className="space-y-2">
            {connections.map((c) => (
              <div key={c.id} className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between gap-3 text-xs">
                <div>
                  <div className="font-medium">{c.provider} — {c.accountEmail || c.calendarName}</div>
                  <div className="text-[#71717A]">Status: {c.status}</div>
                </div>
                <div className="flex gap-2">
                  <button type="button" disabled={busy} onClick={() => run(() => onSyncConnection(c.id), 'Calendar sync completed.')} className={companyRoleStyles.secondaryBtn}><RefreshCw className="w-3.5 h-3.5" /> Sync</button>
                  <button type="button" disabled={busy} onClick={() => run(() => onDisconnect(c.id), 'Calendar disconnected.')} className={`${companyRoleStyles.secondaryBtn} text-red-600`}><Trash2 className="w-3.5 h-3.5" /> Disconnect</button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};
