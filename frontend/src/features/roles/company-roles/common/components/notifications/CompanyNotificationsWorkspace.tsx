import React, { useMemo, useState } from 'react';
import { Bell, CalendarClock, Check, CheckCheck, MailOpen, RefreshCw, Search, Settings, Trash2 } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { useCompanyNotifications } from '../../hooks/useCompanyNotifications';
import { CompanyStatGrid, CompanyStateBanner } from '../index';
import { NotificationPreferencesPanel } from './NotificationPreferencesPanel';

type NotifTab = 'inbox' | 'reminders' | 'settings';
type CategoryFilter = 'ALL' | 'APPLICATION' | 'INTERVIEW' | 'CALENDAR' | 'VERIFICATION' | 'REFERRAL';

export const CompanyNotificationsWorkspace: React.FC = () => {
  const initialTab = new URLSearchParams(window.location.search).get('tab') === 'settings' ? 'settings' : 'inbox';
  const [tab, setTab] = useState<NotifTab>(initialTab);
  const [category, setCategory] = useState<CategoryFilter>('ALL');
  const [search, setSearch] = useState('');
  const n = useCompanyNotifications();

  const filteredItems = useMemo(() => {
    const q = search.trim().toLowerCase();
    return n.items.filter((item) => {
      const t = (item.type || '').toUpperCase();
      if (category !== 'ALL' && !t.includes(category)) return false;
      if (!q) return true;
      return (item.title || '').toLowerCase().includes(q) || (item.message || '').toLowerCase().includes(q) || t.toLowerCase().includes(q);
    });
  }, [n.items, category, search]);

  const channelsLabel = n.preferences
    ? [n.preferences.inAppNotificationsEnabled && 'In-App', n.preferences.emailNotificationsEnabled && 'Email'].filter(Boolean).join(' + ') || 'Disabled'
    : '—';

  const kpis = [
    { label: 'Unread Alerts', value: n.unreadCount, tone: n.unreadCount > 0 ? ('blue' as const) : ('green' as const) },
    { label: 'Total Notifications', value: n.pageData?.totalElements ?? n.items.length, tone: 'default' as const },
    { label: 'Scheduled Reminders', value: n.reminders.length, tone: 'default' as const },
    { label: 'Active Channels', value: `${channelsLabel} (${n.preferences?.calendarReminderLeadTimeMinutes ?? 15}m)`, tone: 'default' as const },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">Notification Center &amp; Preferences</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Real-time SSE alerts, scheduled calendar reminders, and granular channel &amp; domain preferences.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button type="button" onClick={() => setTab('inbox')} className={tab === 'inbox' ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
            <Bell className="w-4 h-4" /> Inbox
          </button>
          <button type="button" onClick={() => setTab('reminders')} className={tab === 'reminders' ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
            <CalendarClock className="w-4 h-4" /> Reminders ({n.reminders.length})
          </button>
          <button type="button" onClick={() => setTab('settings')} className={tab === 'settings' ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
            <Settings className="w-4 h-4" /> Settings
          </button>
          <button type="button" onClick={() => void n.reload()} disabled={n.loading} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${n.loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      {n.notice && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-800">{n.notice}</div>}
      {n.error && <CompanyStateBanner variant={n.error.status === 403 ? 'forbidden' : 'error'} title="Notification error" message={n.error.message} correlationId={n.error.correlationId} onRetry={n.reload} />}

      <CompanyStatGrid items={kpis} />

      {tab === 'settings' ? (
        <NotificationPreferencesPanel preferences={n.preferences} loading={n.prefsLoading} saving={n.savingPrefs} onSave={n.savePreferences} />
      ) : tab === 'reminders' ? (
        n.remindersLoading ? (
          <CompanyStateBanner variant="loading" title="Loading Scheduled Reminders" />
        ) : n.reminders.length === 0 ? (
          <CompanyStateBanner variant="empty" title="No Scheduled Reminders" message="Upcoming interview and calendar event reminders will appear here." />
        ) : (
          <div className={`${companyRoleStyles.card} !p-0 divide-y divide-[#E4E4E7] dark:divide-[#27272A]`}>
            {n.reminders.map((r) => (
              <div key={r.id} className="p-4 flex items-center justify-between gap-3 text-xs">
                <div>
                  <div className="font-semibold">{r.eventTitle || `Event #${r.eventId}`}</div>
                  <div className="text-[#71717A] mt-0.5">
                    {r.remindAt ? new Date(r.remindAt).toLocaleString() : 'Scheduled'} · {r.channel || 'IN_APP'} · {r.status || 'PENDING'}
                  </div>
                </div>
                <button type="button" onClick={() => void n.cancelReminder(r.id)} className={companyRoleStyles.secondaryBtn}>
                  <Trash2 className="w-3.5 h-3.5" /> Cancel
                </button>
              </div>
            ))}
          </div>
        )
      ) : (
        <div className="space-y-4">
          <div className="flex flex-col lg:flex-row gap-3 justify-between items-stretch lg:items-center">
            <div className="relative flex-1 max-w-sm">
              <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
              <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search notifications..." aria-label="Search notifications" className={`${companyRoleStyles.input} pl-9`} />
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {(['ALL', 'APPLICATION', 'INTERVIEW', 'CALENDAR', 'VERIFICATION', 'REFERRAL'] as const).map((cat) => (
                <button
                  key={cat}
                  type="button"
                  onClick={() => setCategory(cat)}
                  className={`px-2.5 py-1.5 rounded-lg text-xs font-medium border cursor-pointer ${
                    category === cat ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'bg-white dark:bg-[#18181B] border-[#E4E4E7] dark:border-[#27272A]'
                  }`}
                >
                  {cat === 'ALL' ? 'All' : cat.charAt(0) + cat.slice(1).toLowerCase()}
                </button>
              ))}
              <button type="button" onClick={() => n.setUnreadOnly(!n.unreadOnly)} className={`px-3 py-1.5 rounded-lg text-xs font-medium border cursor-pointer ${n.unreadOnly ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'bg-white dark:bg-[#18181B] border-[#E4E4E7] dark:border-[#27272A]'}`}>
                {n.unreadOnly ? 'Unread Only' : 'All Statuses'}
              </button>
              <select value={n.sortDirection} onChange={(e) => n.setSortDirection(e.target.value as 'desc' | 'asc')} aria-label="Sort order" className={`${companyRoleStyles.input} !w-auto`}>
                <option value="desc">Newest First</option>
                <option value="asc">Oldest First</option>
              </select>
              {n.unreadCount > 0 && (
                <button type="button" onClick={() => void n.markAllRead()} className={companyRoleStyles.secondaryBtn}>
                  <CheckCheck className="w-4 h-4" /> Mark All Read
                </button>
              )}
            </div>
          </div>

          {n.loading && n.items.length === 0 ? (
            <CompanyStateBanner variant="loading" title="Loading Notifications" />
          ) : filteredItems.length === 0 ? (
            <CompanyStateBanner variant="empty" title="You're all caught up" message={n.unreadOnly ? 'No unread notifications remain.' : 'No notifications match your current filter.'} />
          ) : (
            <div className={`${companyRoleStyles.card} !p-0 divide-y divide-[#E4E4E7] dark:divide-[#27272A] overflow-hidden`}>
              {filteredItems.map((item) => {
                const isUnread = item.status === 'UNREAD';
                return (
                  <div key={item.id} className={`p-4 flex flex-col sm:flex-row sm:items-start justify-between gap-3 ${isUnread ? 'bg-blue-50/40 dark:bg-blue-950/20' : ''}`}>
                    <div className="min-w-0 space-y-1">
                      <div className="flex items-center gap-2 flex-wrap">
                        {isUnread && <span className="w-2 h-2 rounded-full bg-[#2563EB] shrink-0" aria-label="Unread" />}
                        <span className="text-sm font-semibold text-[#09090B] dark:text-[#FAFAFA]">{item.title || item.type || 'Notification'}</span>
                        {item.type && <span className={companyRoleStyles.badge}>{item.type.replace(/_/g, ' ')}</span>}
                      </div>
                      {item.message && <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{item.message}</p>}
                      {item.createdAt && <div className="text-[11px] font-mono text-[#71717A]">{new Date(item.createdAt).toLocaleString()}</div>}
                    </div>
                    <div className="flex items-center gap-1.5 shrink-0">
                      <button type="button" onClick={() => void n.toggleRead(item)} className={companyRoleStyles.secondaryBtn}>
                        {isUnread ? <Check className="w-3.5 h-3.5" /> : <MailOpen className="w-3.5 h-3.5" />}
                        {isUnread ? 'Read' : 'Unread'}
                      </button>
                      <button type="button" onClick={() => void n.dismiss(item.id)} aria-label="Dismiss notification" className="p-2 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-[#71717A] hover:text-red-600 cursor-pointer">
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}

          {n.pageData && n.pageData.totalPages > 1 && (
            <div className="flex items-center justify-between text-xs text-[#52525B]">
              <span>Page {n.page + 1} of {n.pageData.totalPages}</span>
              <div className="flex gap-2">
                <button type="button" disabled={n.page <= 0} onClick={() => n.setPage(n.page - 1)} className={companyRoleStyles.secondaryBtn}>Previous</button>
                <button type="button" disabled={n.page + 1 >= n.pageData.totalPages} onClick={() => n.setPage(n.page + 1)} className={companyRoleStyles.secondaryBtn}>Next</button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
