import React from 'react';
import { CalendarEventItem } from '../../types/company-calendar.types';

export interface CalendarMonthGridProps {
  anchorDate: Date;
  events: CalendarEventItem[];
  onSelectEvent: (ev: CalendarEventItem) => void;
}

const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

export const CalendarMonthGrid: React.FC<CalendarMonthGridProps> = ({
  anchorDate,
  events,
  onSelectEvent,
}) => {
  const year = anchorDate.getFullYear();
  const month = anchorDate.getMonth();
  const firstDayOfWeek = new Date(year, month, 1).getDay();
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const todayKey = new Date().toISOString().slice(0, 10);

  const cells: Array<number | null> = [];
  for (let i = 0; i < firstDayOfWeek; i++) cells.push(null);
  for (let d = 1; d <= daysInMonth; d++) cells.push(d);
  while (cells.length % 7 !== 0) cells.push(null);

  const eventsByDay = new Map<string, CalendarEventItem[]>();
  events.forEach((ev) => {
    const key = ev.startTime?.slice(0, 10);
    if (!key) return;
    const list = eventsByDay.get(key) || [];
    list.push(ev);
    eventsByDay.set(key, list);
  });

  return (
    <div className="bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B]">
        {WEEKDAYS.map((wd) => (
          <div key={wd} className="px-3 py-2 text-[11px] font-semibold uppercase tracking-wider text-[#52525B] dark:text-[#A1A1AA]">
            {wd}
          </div>
        ))}
      </div>
      <div className="grid grid-cols-7 divide-x divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
        {cells.map((day, idx) => {
          if (day === null) {
            return <div key={`empty-${idx}`} className="min-h-[104px] bg-[#FAFAFA]/50 dark:bg-[#0E0E11]/40" />;
          }
          const dateKey = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
          const dayEvents = eventsByDay.get(dateKey) || [];
          const isToday = dateKey === todayKey;

          return (
            <div key={dateKey} className="min-h-[104px] p-2 space-y-1">
              <div className="flex items-center justify-between">
                <span
                  className={`inline-flex items-center justify-center w-6 h-6 rounded-full text-xs font-medium ${
                    isToday ? 'bg-[#2563EB] text-white font-semibold' : 'text-[#52525B] dark:text-[#A1A1AA]'
                  }`}
                >
                  {day}
                </span>
                {dayEvents.length > 0 && (
                  <span className="text-[10px] font-mono text-[#71717A]">{dayEvents.length}</span>
                )}
              </div>
              <div className="space-y-1">
                {dayEvents.slice(0, 3).map((ev) => (
                  <button
                    key={ev.id}
                    type="button"
                    onClick={() => onSelectEvent(ev)}
                    className="w-full text-left px-1.5 py-1 rounded text-[11px] font-medium truncate bg-[#EFF6FF] dark:bg-blue-950/40 text-[#2563EB] dark:text-[#3B82F6] hover:bg-blue-100 dark:hover:bg-blue-900/50 transition-colors cursor-pointer"
                    title={ev.title}
                  >
                    {ev.startTime?.slice(11, 16)} {ev.title}
                  </button>
                ))}
                {dayEvents.length > 3 && (
                  <div className="text-[10px] text-[#71717A] px-1">+{dayEvents.length - 3} more</div>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
