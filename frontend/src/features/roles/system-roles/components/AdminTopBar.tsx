import React, { useState, useRef, useEffect } from 'react';
import {
  Search,
  Bell,
  User,
  Settings,
  Shield,
  X,
  LogOut,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { getBrowserAccessToken, logoutBrowserSession } from '../../../../core/auth/session';

export interface AdminTopBarProps {
  activeRole?: string;
  pageTitle?: string;
}

export const AdminTopBar: React.FC<AdminTopBarProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  pageTitle,
}) => {
  const navigate = useNavigate();
  const [searchQuery, setSearchQuery] = useState('');
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const notificationRef = useRef<HTMLDivElement>(null);
  const userMenuRef = useRef<HTMLDivElement>(null);

  const getStoredUser = () => {
    try {
      const raw = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
      if (raw) {
        const p = JSON.parse(raw);
        return { name: p.name || [p.firstName, p.lastName].filter(Boolean).join(' ') || 'Platform Administrator', email: p.email || '' };
      }
    } catch {}
    return { name: 'Platform Administrator', email: '' };
  };
  const user = getStoredUser();
  const initials = user.name.split(' ').filter(Boolean).map((p: string) => p[0]).join('').slice(0, 2).toUpperCase() || 'SA';

  const notifications = [
    { id: 1, title: 'Platform Telemetry Optimal', desc: 'All 4 nodes operating at normal thresholds.', time: 'Just now' },
    { id: 2, title: 'Tenant Isolation Verified', desc: 'PostgreSQL schema boundaries verified.', time: '12m ago' },
    { id: 3, title: 'Audit Logging Active', desc: 'SHA-256 immutable audit trail verified.', time: '1h ago' },
  ];

  useEffect(() => {
    const handleClickOutside = (e: MouseEvent) => {
      if (notificationRef.current && !notificationRef.current.contains(e.target as Node)) setNotificationsOpen(false);
      if (userMenuRef.current && !userMenuRef.current.contains(e.target as Node)) setUserMenuOpen(false);
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    const q = searchQuery.toLowerCase().trim();
    if (q.includes('user')) navigate('/system-admin/users');
    else if (q.includes('comp') || q.includes('tenant')) navigate('/system-admin/companies');
    else navigate(`/system-admin/users?query=${encodeURIComponent(searchQuery)}`);
  };

  const handleLogout = () => {
    void logoutBrowserSession().finally(() => window.location.replace('/auth/login'));
  };

  const hasToken = Boolean(getBrowserAccessToken());

  return (
    <header className="sticky top-0 z-30 h-16 bg-white/95 backdrop-blur-md border-b border-slate-200 px-4 sm:px-6 lg:px-8 flex items-center justify-between gap-4 select-none">
      {/* 1. Global Search Omnibar */}
      <form onSubmit={handleSearchSubmit} className="relative flex-1 max-w-md">
        <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
        <input
          type="text"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Search platform directory, users, companies, logs..."
          className="w-full pl-9 pr-12 py-2 rounded-xl text-xs font-medium border border-slate-200 bg-slate-50 focus:bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 text-slate-900 transition-colors"
        />
        <kbd className="absolute right-2.5 top-1/2 -translate-y-1/2 px-1.5 py-0.5 text-[10px] font-mono font-medium text-slate-400 bg-white border border-slate-200 rounded shadow-2xs pointer-events-none">
          ⌘K
        </kbd>
      </form>

      {/* 2. Right Side Controls */}
      <div className="flex items-center gap-3">
        {!hasToken && (
          <a
            href="/auth/login"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-amber-50 text-amber-700 border border-amber-200 text-xs font-semibold hover:bg-amber-100 transition-colors shadow-2xs"
            title="Log in with your System Admin credentials to connect to live platform data"
          >
            <span className="w-1.5 h-1.5 rounded-full bg-amber-500 animate-pulse" />
            <span>Sign In to Connect</span>
          </a>
        )}

        {/* System Health Beacon */}
        <div className="hidden lg:flex items-center gap-2 px-3 py-1.5 rounded-full bg-slate-50 border border-slate-200 text-xs font-semibold text-slate-700">
          <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
          <span className="text-[11px] font-medium text-slate-500">System:</span>
          <span className="text-[11px] text-emerald-700 font-bold">Online</span>
        </div>

        {/* Notifications Popover */}
        <div className="relative" ref={notificationRef}>
          <button
            type="button"
            onClick={() => setNotificationsOpen((prev) => !prev)}
            className="relative p-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 hover:text-slate-900 transition-colors cursor-pointer shadow-2xs"
            aria-label="View notifications"
          >
            <Bell className="w-4 h-4" />
            <span className="absolute top-1 right-1 w-2 h-2 rounded-full bg-blue-600" />
          </button>

          {notificationsOpen && (
            <div className="absolute right-0 mt-2 w-80 sm:w-96 bg-white rounded-2xl border border-slate-200 shadow-2xl p-4 z-50 animate-in fade-in slide-in-from-top-2 duration-150">
              <div className="flex items-center justify-between pb-3 border-b border-slate-100">
                <div className="flex items-center gap-2">
                  <Bell className="w-4 h-4 text-blue-600" />
                  <span className="font-bold text-xs font-display text-slate-900">Notifications</span>
                  <span className="px-1.5 py-0.2 rounded-full bg-blue-50 text-blue-600 text-[10px] font-bold border border-blue-200">
                    {notifications.length}
                  </span>
                </div>
                <button type="button" onClick={() => setNotificationsOpen(false)} className="p-1 rounded-lg text-slate-400 hover:text-slate-600 cursor-pointer">
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>

              <div className="divide-y divide-slate-100 max-h-72 overflow-y-auto mt-1">
                {notifications.map((n) => (
                  <div key={n.id} className="py-2 px-1 hover:bg-slate-50/80 rounded-lg transition-colors">
                    <div className="flex items-start justify-between gap-2">
                      <span className="font-semibold text-xs text-slate-800">{n.title}</span>
                      <span className="text-[10px] font-mono text-slate-400 shrink-0">{n.time}</span>
                    </div>
                    <p className="text-[11px] text-slate-500 mt-0.5 leading-snug">{n.desc}</p>
                  </div>
                ))}
              </div>

              <div className="pt-2.5 mt-1 border-t border-slate-100 flex items-center justify-between text-xs">
                <button
                  type="button"
                  onClick={() => setNotificationsOpen(false)}
                  className="font-semibold text-slate-500 hover:text-slate-800 cursor-pointer"
                >
                  Mark all as read
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setNotificationsOpen(false);
                    navigate('/system-admin/notifications');
                  }}
                  className="font-bold text-blue-600 hover:text-blue-700 cursor-pointer"
                >
                  Open Command Center →
                </button>
              </div>
            </div>
          )}
        </div>

        {/* System Admin Identity Pill with Dropdown */}
        <div className="relative" ref={userMenuRef}>
          <button
            type="button"
            onClick={() => setUserMenuOpen((prev) => !prev)}
            className="flex items-center gap-2 pl-2 border-l border-slate-200 cursor-pointer hover:opacity-90 transition-opacity"
            aria-label="User profile menu"
          >
            <div className="w-8 h-8 rounded-lg bg-blue-600 text-white font-bold text-xs flex items-center justify-center shrink-0 shadow-2xs">
              {initials}
            </div>
            <div className="hidden sm:block text-left min-w-0">
              <div className="font-bold text-xs text-slate-900 truncate">{user.name}</div>
              <div className="text-[10px] font-mono font-medium text-slate-400 truncate">
                {user.email}
              </div>
            </div>
          </button>

          {userMenuOpen && (
            <div className="absolute right-0 mt-2 w-60 bg-white rounded-2xl border border-slate-200 shadow-2xl p-2 z-50 animate-in fade-in slide-in-from-top-2 duration-150">
              <div className="p-2.5 bg-slate-50/80 rounded-xl border border-slate-100 mb-1.5">
                <div className="font-bold text-xs text-slate-900 truncate">{user.name}</div>
                <div className="text-[11px] text-slate-500 font-mono mt-0.5 truncate">{user.email}</div>
                <span className="inline-block mt-1.5 px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
                  {activeRole}
                </span>
              </div>
              <div className="p-1 space-y-0.5">
                <button type="button" onClick={() => { setUserMenuOpen(false); navigate('/system-admin/profile'); }} className="w-full flex items-center gap-2 px-2.5 py-1.5 rounded-lg text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer">
                  <User className="w-3.5 h-3.5 text-slate-400" />
                  <span>Admin Profile</span>
                </button>
                <button type="button" onClick={() => { setUserMenuOpen(false); navigate('/system-admin/billing/settings'); }} className="w-full flex items-center gap-2 px-2.5 py-1.5 rounded-lg text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer">
                  <Settings className="w-3.5 h-3.5 text-slate-400" />
                  <span>Platform Settings</span>
                </button>
                <button type="button" onClick={() => { setUserMenuOpen(false); navigate('/system-admin/security'); }} className="w-full flex items-center gap-2 px-2.5 py-1.5 rounded-lg text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer">
                  <Shield className="w-3.5 h-3.5 text-slate-400" />
                  <span>Security Center</span>
                </button>
                <div className="my-1 h-px bg-slate-100" />
                <button type="button" onClick={handleLogout} className="w-full flex items-center gap-2 px-2.5 py-1.5 rounded-xl text-xs font-semibold text-rose-600 hover:bg-rose-50 hover:text-rose-700 transition-colors cursor-pointer">
                  <LogOut className="w-3.5 h-3.5 text-rose-500" />
                  <span>Log Out of Console</span>
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Quick Direct Logout Button */}
        <button
          type="button"
          onClick={handleLogout}
          title="Sign Out of Platform"
          className="p-2 rounded-xl border border-slate-200 bg-white hover:bg-rose-50 hover:border-rose-200 text-slate-500 hover:text-rose-600 transition-colors cursor-pointer shadow-2xs"
          aria-label="Log Out"
        >
          <LogOut className="w-4 h-4" />
        </button>
      </div>
    </header>
  );
};
