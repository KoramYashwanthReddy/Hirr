import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, Check, CheckCheck, MailOpen, Settings, Trash2 } from 'lucide-react';
import { companyTopbarApi, TopBarNotificationItem } from '../../api/company-topbar.api';
import { companyNotificationsApi } from '../../api/company-notifications.api';

function resolveNotificationsBasePath(): string {
  const path = window.location.pathname;
  if (path.includes('company-admin')) return '/app/company-admin/notifications/';
  if (path.includes('hiring-manager')) return '/app/hiring-manager/notifications/';
  if (path.includes('interviewer')) return '/app/interviewer/notifications/';
  if (path.includes('recruiter')) return '/app/recruiter/notifications/';
  return '/app/company-owner/notifications/';
}

export const TopBarNotifications: React.FC = () => {
  const [open, setOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [items, setItems] = useState<TopBarNotificationItem[]>([]);
  const [loading, setLoading] = useState(false);
  const wrapRef = useRef<HTMLDivElement>(null);
  const basePath = resolveNotificationsBasePath();

  const loadCount = useCallback(async () => {
    setUnreadCount(await companyTopbarApi.getUnreadCount());
  }, []);

  const loadList = useCallback(async () => {
    setLoading(true);
    try {
      const [list, count] = await Promise.all([
        companyTopbarApi.listNotifications().catch(() => []),
        companyTopbarApi.getUnreadCount(),
      ]);
      setItems(list);
      setUnreadCount(count);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCount();
    const onClickOutside = (e: MouseEvent) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', onClickOutside);
    return () => document.removeEventListener('mousedown', onClickOutside);
  }, [loadCount]);

  useEffect(() => {
    let es: EventSource | null = null;
    let active = true;
    companyNotificationsApi
      .createStreamTicket()
      .then(({ ticket }) => {
        if (!active || !ticket) return;
        es = new EventSource(`/api/v1/notifications/stream?ticket=${encodeURIComponent(ticket)}`);
        es.addEventListener('notification', () => {
          void loadCount();
          if (open) void loadList();
        });
        es.onerror = () => es?.close();
      })
      .catch(() => {
        // Non-blocking fallback when SSE is unavailable
      });
    return () => {
      active = false;
      es?.close();
    };
  }, [loadCount, loadList, open]);

  const handleToggle = () => {
    const next = !open;
    setOpen(next);
    if (next) void loadList();
  };

  const handleToggleRead = async (n: TopBarNotificationItem) => {
    if (n.status === 'UNREAD') await companyTopbarApi.markAsRead(n.id);
    else await companyNotificationsApi.markAsUnread(n.id);
    await loadList();
  };

  const handleMarkAll = async () => {
    await companyTopbarApi.markAllAsRead();
    await loadList();
  };

  const handleDismiss = async (id: number) => {
    await companyTopbarApi.dismissNotification(id);
    await loadList();
  };

  return (
    <div ref={wrapRef} className="relative">
      <button
        type="button"
        onClick={handleToggle}
        aria-label="Notifications"
        aria-expanded={open}
        className="relative p-2 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA] hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] transition-colors cursor-pointer"
      >
        <Bell className="w-4 h-4" />
        {unreadCount > 0 && (
          <span className="absolute -top-1 -right-1 min-w-[16px] h-4 px-1 rounded-full bg-[#2563EB] text-white text-[10px] font-bold flex items-center justify-center">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 mt-2 w-80 sm:w-96 bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl shadow-lg z-50 overflow-hidden">
          <div className="px-4 py-3 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
            <span className="font-display text-sm font-semibold">Notifications</span>
            <div className="flex items-center gap-3">
              {unreadCount > 0 && (
                <button type="button" onClick={handleMarkAll} className="inline-flex items-center gap-1 text-xs text-[#2563EB] hover:underline cursor-pointer">
                  <CheckCheck className="w-3.5 h-3.5" /> Mark all read
                </button>
              )}
              <Link to={`${basePath}?tab=settings`} onClick={() => setOpen(false)} title="Notification Settings" className="text-[#71717A] hover:text-[#09090B] dark:hover:text-[#FAFAFA]">
                <Settings className="w-3.5 h-3.5" />
              </Link>
            </div>
          </div>
          <div className="max-h-96 overflow-y-auto divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
            {loading ? (
              <div className="p-4 text-xs text-[#71717A]">Loading notifications...</div>
            ) : items.length === 0 ? (
              <div className="p-6 text-center text-xs text-[#71717A]">You&apos;re all caught up.</div>
            ) : (
              items.map((n) => (
                <div key={n.id} className={`p-3.5 text-xs flex items-start justify-between gap-2 ${n.status === 'UNREAD' ? 'bg-blue-50/40 dark:bg-blue-950/20' : ''}`}>
                  <div className="min-w-0">
                    <div className="font-medium text-[#09090B] dark:text-[#FAFAFA]">{n.title || n.type || 'Notification'}</div>
                    {n.message && <p className="text-[#52525B] dark:text-[#A1A1AA] mt-0.5 line-clamp-2">{n.message}</p>}
                    {n.createdAt && <div className="text-[10px] font-mono text-[#71717A] mt-1">{new Date(n.createdAt).toLocaleString()}</div>}
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    <button
                      type="button"
                      onClick={() => void handleToggleRead(n)}
                      title={n.status === 'UNREAD' ? 'Mark as read' : 'Mark as unread'}
                      className="p-1 rounded hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-[#2563EB] cursor-pointer"
                    >
                      {n.status === 'UNREAD' ? <Check className="w-3.5 h-3.5" /> : <MailOpen className="w-3.5 h-3.5" />}
                    </button>
                    <button type="button" onClick={() => void handleDismiss(n.id)} title="Dismiss" className="p-1 rounded hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-[#71717A] cursor-pointer">
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
          <div className="px-4 py-2.5 border-t border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B] flex items-center justify-between text-xs">
            <Link to={basePath} onClick={() => setOpen(false)} className="font-medium text-[#2563EB] hover:underline">
              Open Notification Center
            </Link>
            <Link to={`${basePath}?tab=settings`} onClick={() => setOpen(false)} className="text-[#52525B] dark:text-[#A1A1AA] hover:underline">
              Preferences
            </Link>
          </div>
        </div>
      )}
    </div>
  );
};
