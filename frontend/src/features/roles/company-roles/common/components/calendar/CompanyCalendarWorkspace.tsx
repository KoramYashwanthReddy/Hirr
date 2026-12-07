import React, { useState } from 'react';
import { Calendar as CalendarIcon, ChevronLeft, ChevronRight, List, Plus, RefreshCw, Search } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStatGrid } from '../metrics/CompanyStatGrid';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { CalendarMonthGrid } from './CalendarMonthGrid';
import { CalendarEventModal } from './CalendarEventModal';
import { CalendarWorkloadPanel } from './CalendarWorkloadPanel';
import { CalendarAvailabilityPanel } from './CalendarAvailabilityPanel';
import { useCompanyCalendar } from '../../hooks/useCompanyCalendar';
import { KpiMetricItem } from '../../types/company-common.types';
import { CalendarEventItem } from '../../types/company-calendar.types';

type CalTab = 'schedule' | 'workload' | 'availability';

export const CompanyCalendarWorkspace: React.FC = () => {
  const cal = useCompanyCalendar();
  const [tab, setTab] = useState<CalTab>('schedule');
  const [viewMode, setViewMode] = useState<'month' | 'agenda'>('month');
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedEvent, setSelectedEvent] = useState<CalendarEventItem | null>(null);

  if (cal.error) {
    return (
      <CompanyStateBanner
        variant={cal.error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load calendar workspace"
        message={cal.error.message}
        correlationId={cal.error.correlationId}
        onRetry={cal.reload}
      />
    );
  }

  const monthLabel = cal.anchorDate.toLocaleString(undefined, { month: 'long', year: 'numeric' });
  const shiftMonth = (delta: number) => {
    cal.setAnchorDate(new Date(cal.anchorDate.getFullYear(), cal.anchorDate.getMonth() + delta, 1));
  };

  const kpis: KpiMetricItem[] = [
    { label: 'Events This Month', value: cal.events.length, tone: 'blue' },
    { label: 'Team Interviews', value: cal.workload?.totalTeamInterviews ?? 0, tone: 'green' },
    { label: 'Connected Syncs', value: cal.connections.length, tone: 'default' },
    { label: 'Conflicts', value: cal.workload?.conflictCount ?? 0, tone: (cal.workload?.conflictCount ?? 0) > 0 ? 'red' : 'default' },
  ];

  const typeOptions = Array.from(new Set(cal.events.map((e) => e.eventType).filter(Boolean) as string[]));

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <CalendarIcon className="w-5 h-5 text-[#2563EB]" />
            <h2 className="font-display text-lg font-semibold tracking-tight">Interview & Team Calendar</h2>
          </div>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Coordinate interviews, team availability, interviewer workload, and external calendar sync.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={cal.reload} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className="w-4 h-4" /> Refresh
          </button>
          <button type="button" onClick={() => setCreateOpen(true)} className={companyRoleStyles.primaryBtn}>
            <Plus className="w-4 h-4" /> Schedule Event
          </button>
        </div>
      </div>

      <CompanyStatGrid items={kpis} />

      <div className="border-b border-[#E4E4E7] dark:border-[#27272A] flex gap-6 overflow-x-auto text-sm font-medium">
        {([
          ['schedule', 'Schedule & Events'],
          ['workload', 'Team Workload'],
          ['availability', 'Availability & Sync'],
        ] as const).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={`pb-3 whitespace-nowrap border-b-2 transition-colors cursor-pointer ${
              tab === key
                ? 'border-[#2563EB] text-[#2563EB]'
                : 'border-transparent text-[#52525B] dark:text-[#A1A1AA] hover:text-[#09090B] dark:hover:text-[#FAFAFA]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {cal.loading ? (
        <CompanyStateBanner variant="loading" title="Loading Calendar Workspace" />
      ) : (
        <>
          {tab === 'schedule' && (
            <div className="space-y-4">
              <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  <button type="button" onClick={() => shiftMonth(-1)} className={companyRoleStyles.secondaryBtn} aria-label="Previous month">
                    <ChevronLeft className="w-4 h-4" />
                  </button>
                  <button type="button" onClick={() => cal.setAnchorDate(new Date())} className={companyRoleStyles.secondaryBtn}>
                    Today
                  </button>
                  <button type="button" onClick={() => shiftMonth(1)} className={companyRoleStyles.secondaryBtn} aria-label="Next month">
                    <ChevronRight className="w-4 h-4" />
                  </button>
                  <span className="font-display text-base font-semibold ml-2">{monthLabel}</span>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <div className="relative">
                    <Search className="w-3.5 h-3.5 text-[#71717A] absolute left-3 top-2.5" />
                    <input
                      type="search"
                      value={cal.search}
                      onChange={(e) => cal.setSearch(e.target.value)}
                      placeholder="Search events..."
                      className={`${companyRoleStyles.input} pl-8 w-44`}
                    />
                  </div>
                  <select value={cal.eventType} onChange={(e) => cal.setEventType(e.target.value)} className={`${companyRoleStyles.input} w-36`}>
                    <option value="">All Types</option>
                    {typeOptions.map((t) => <option key={t} value={t}>{t}</option>)}
                  </select>
                  <button type="button" onClick={() => setViewMode(viewMode === 'month' ? 'agenda' : 'month')} className={companyRoleStyles.secondaryBtn}>
                    <List className="w-4 h-4" /> {viewMode === 'month' ? 'Agenda View' : 'Month Grid'}
                  </button>
                </div>
              </div>

              {viewMode === 'month' ? (
                <CalendarMonthGrid anchorDate={cal.anchorDate} events={cal.events} onSelectEvent={setSelectedEvent} />
              ) : (
                <CompanyDataTable<CalendarEventItem>
                  rows={cal.events}
                  getRowKey={(r) => r.id}
                  emptyTitle="No events scheduled"
                  emptyMessage="Create an interview or team event to populate this schedule."
                  emptyActionLabel="Schedule Event"
                  onEmptyAction={() => setCreateOpen(true)}
                  columns={[
                    { key: 'title', header: 'Event', render: (r) => <span className="font-medium">{r.title}</span> },
                    { key: 'time', header: 'Start', render: (r) => <span className="text-xs font-mono">{new Date(r.startTime).toLocaleString()}</span> },
                    { key: 'type', header: 'Type', render: (r) => <span className={companyRoleStyles.badge}>{r.eventType || 'EVENT'}</span> },
                    { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'CONFIRMED'}</span> },
                    { key: 'open', header: 'Manage', render: (r) => <button type="button" onClick={() => setSelectedEvent(r)} className={companyRoleStyles.secondaryBtn}>Details</button> },
                  ]}
                />
              )}
            </div>
          )}

          {tab === 'workload' && <CalendarWorkloadPanel workload={cal.workload} />}

          {tab === 'availability' && (
            <CalendarAvailabilityPanel
              workingHours={cal.workingHours}
              exceptions={cal.exceptions}
              connections={cal.connections}
              preferences={cal.preferences}
              timezones={cal.timezones}
              onSaveWorkingHours={cal.saveWorkingHours}
              onAddException={cal.addException}
              onSyncConnection={cal.syncConnection}
              onDisconnect={cal.disconnectConnection}
              onSavePreferences={cal.savePreferences}
            />
          )}
        </>
      )}

      <CalendarEventModal
        openCreate={createOpen}
        selectedEvent={selectedEvent}
        timezones={cal.timezones}
        onClose={() => { setCreateOpen(false); setSelectedEvent(null); }}
        onCreate={cal.createEvent}
        onReschedule={cal.rescheduleEvent}
        onCancel={cal.cancelEvent}
        onRsvp={cal.rsvpEvent}
      />
    </div>
  );
};
