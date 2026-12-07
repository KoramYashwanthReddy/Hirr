import React, { useEffect, useState } from 'react';
import { Calendar, Check, Clock, ExternalLink, MapPin, Plus, X, XCircle } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  CalendarEventItem,
  CreateCalendarEventPayload,
  SupportedTimezoneItem,
} from '../../types/company-calendar.types';

export interface CalendarEventModalProps {
  openCreate: boolean;
  selectedEvent: CalendarEventItem | null;
  timezones: SupportedTimezoneItem[];
  onClose: () => void;
  onCreate: (payload: CreateCalendarEventPayload) => Promise<void>;
  onReschedule: (id: number, startTime: string, endTime: string, reason?: string) => Promise<void>;
  onCancel: (id: number, reason?: string) => Promise<void>;
  onRsvp: (id: number, status: 'ACCEPTED' | 'DECLINED' | 'TENTATIVE') => Promise<void>;
}

export const CalendarEventModal: React.FC<CalendarEventModalProps> = ({
  openCreate,
  selectedEvent,
  timezones,
  onClose,
  onCreate,
  onReschedule,
  onCancel,
  onRsvp,
}) => {
  const [title, setTitle] = useState('');
  const [eventType, setEventType] = useState('INTERVIEW');
  const [startTime, setStartTime] = useState('');
  const [endTime, setEndTime] = useState('');
  const [timezone, setTimezone] = useState('');
  const [location, setLocation] = useState('');
  const [meetingMode, setMeetingMode] = useState('VIDEO');
  const [description, setDescription] = useState('');
  const [rescheduleMode, setRescheduleMode] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setError(null);
    setRescheduleMode(false);
    if (selectedEvent) {
      setStartTime(selectedEvent.startTime?.slice(0, 16) || '');
      setEndTime(selectedEvent.endTime?.slice(0, 16) || '');
    } else if (openCreate) {
      const now = new Date();
      const later = new Date(now.getTime() + 60 * 60 * 1000);
      setTitle('');
      setDescription('');
      setLocation('');
      setStartTime(now.toISOString().slice(0, 16));
      setEndTime(later.toISOString().slice(0, 16));
      setTimezone(timezones[0]?.zoneId || timezones[0]?.id || '');
    }
  }, [openCreate, selectedEvent]);

  if (!openCreate && !selectedEvent) return null;

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onCreate({
        title: title.trim(),
        description: description.trim() || undefined,
        eventType,
        startTime: `${startTime}:00`,
        endTime: `${endTime}:00`,
        timezone: timezone || undefined,
        location: location.trim() || undefined,
        meetingMode,
        generateMeetingLink: meetingMode === 'VIDEO',
      });
      onClose();
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to create event.');
    } finally {
      setBusy(false);
    }
  };

  const handleReschedule = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedEvent) return;
    setBusy(true);
    setError(null);
    try {
      await onReschedule(selectedEvent.id, `${startTime}:00`, `${endTime}:00`);
      onClose();
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to reschedule event.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-2xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Calendar className="w-4 h-4 text-[#2563EB]" />
            <h2 className="font-display text-base font-semibold">
              {selectedEvent ? selectedEvent.title : 'Schedule Calendar Event'}
            </h2>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <div className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}

          {selectedEvent && !rescheduleMode ? (
            <div className="space-y-4 text-xs">
              <div className="flex flex-wrap gap-2">
                {selectedEvent.eventType && <span className={companyRoleStyles.badge}>{selectedEvent.eventType}</span>}
                {selectedEvent.status && <span className={companyRoleStyles.badge}>{selectedEvent.status}</span>}
                {selectedEvent.meetingMode && <span className={companyRoleStyles.badge}>{selectedEvent.meetingMode}</span>}
              </div>
              <div className="space-y-2 p-4 rounded-xl border border-[#E4E4E7] dark:border-[#27272A]">
                <div className="flex items-center gap-2"><Clock className="w-4 h-4 text-[#2563EB]" /> {new Date(selectedEvent.startTime).toLocaleString()} — {new Date(selectedEvent.endTime).toLocaleTimeString()}</div>
                {selectedEvent.location && <div className="flex items-center gap-2"><MapPin className="w-4 h-4 text-[#71717A]" /> {selectedEvent.location}</div>}
                {selectedEvent.meetingLink && (
                  <a href={selectedEvent.meetingLink} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1.5 text-[#2563EB] hover:underline">
                    <ExternalLink className="w-3.5 h-3.5" /> Join Meeting Link
                  </a>
                )}
                {selectedEvent.candidateName && <div>Candidate: <strong>{selectedEvent.candidateName}</strong> ({selectedEvent.jobTitle || 'Role'})</div>}
                {selectedEvent.description && <p className="text-[#52525B] dark:text-[#A1A1AA] pt-1">{selectedEvent.description}</p>}
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
                <div className="flex gap-2">
                  <button type="button" disabled={busy} onClick={() => onRsvp(selectedEvent.id, 'ACCEPTED')} className={companyRoleStyles.secondaryBtn}><Check className="w-3.5 h-3.5 text-emerald-600" /> Accept</button>
                  <button type="button" disabled={busy} onClick={() => onRsvp(selectedEvent.id, 'TENTATIVE')} className={companyRoleStyles.secondaryBtn}>Tentative</button>
                </div>
                <div className="flex gap-2">
                  <button type="button" onClick={() => setRescheduleMode(true)} className={companyRoleStyles.secondaryBtn}>Reschedule</button>
                  <button type="button" disabled={busy} onClick={async () => { await onCancel(selectedEvent.id); onClose(); }} className={`${companyRoleStyles.secondaryBtn} text-red-600`}>
                    <XCircle className="w-3.5 h-3.5" /> Cancel Event
                  </button>
                </div>
              </div>
            </div>
          ) : selectedEvent && rescheduleMode ? (
            <form onSubmit={handleReschedule} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium mb-1">New Start *</label>
                  <input type="datetime-local" required value={startTime} onChange={(e) => setStartTime(e.target.value)} className={companyRoleStyles.input} />
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">New End *</label>
                  <input type="datetime-local" required value={endTime} onChange={(e) => setEndTime(e.target.value)} className={companyRoleStyles.input} />
                </div>
              </div>
              <div className="flex justify-end gap-2">
                <button type="button" onClick={() => setRescheduleMode(false)} className={companyRoleStyles.secondaryBtn}>Back</button>
                <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>Confirm Reschedule</button>
              </div>
            </form>
          ) : (
            <form onSubmit={handleCreate} className="space-y-4">
              <div>
                <label className="block text-xs font-medium mb-1">Event Title *</label>
                <input required value={title} onChange={(e) => setTitle(e.target.value)} placeholder="e.g. Technical Panel Interview" className={companyRoleStyles.input} />
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium mb-1">Event Type</label>
                  <select value={eventType} onChange={(e) => setEventType(e.target.value)} className={companyRoleStyles.input}>
                    <option value="INTERVIEW">Interview</option>
                    <option value="MEETING">Team Meeting</option>
                    <option value="BLOCK">Focus / Block</option>
                    <option value="REMINDER">Reminder</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Meeting Mode</label>
                  <select value={meetingMode} onChange={(e) => setMeetingMode(e.target.value)} className={companyRoleStyles.input}>
                    <option value="VIDEO">Video Call</option>
                    <option value="IN_PERSON">In Person</option>
                    <option value="PHONE">Phone</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Start *</label>
                  <input type="datetime-local" required value={startTime} onChange={(e) => setStartTime(e.target.value)} className={companyRoleStyles.input} />
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">End *</label>
                  <input type="datetime-local" required value={endTime} onChange={(e) => setEndTime(e.target.value)} className={companyRoleStyles.input} />
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Timezone</label>
                  <select value={timezone} onChange={(e) => setTimezone(e.target.value)} className={companyRoleStyles.input}>
                    <option value="">Default</option>
                    {timezones.map((tz) => {
                      const val = tz.zoneId || tz.id || '';
                      return <option key={val} value={val}>{tz.displayName || tz.label || val}</option>;
                    })}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Location</label>
                  <input value={location} onChange={(e) => setLocation(e.target.value)} placeholder="Office room or remote" className={companyRoleStyles.input} />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium mb-1">Description</label>
                <textarea rows={3} value={description} onChange={(e) => setDescription(e.target.value)} className={companyRoleStyles.input} />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Close</button>
                <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> Create Event</button>
              </div>
            </form>
          )}
        </div>
      </div>
    </div>
  );
};
