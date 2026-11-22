import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  ChevronLeft, ChevronRight, ChevronDown, X, ExternalLink, Shield, LogOut,
} from 'lucide-react';
import { ADMIN_NAV_ITEMS } from '../data/admin-sidebar.data';
import { AdminSidebarProps, AdminNavItem } from '../types/admin-layout.types';

export const AdminSidebar: React.FC<AdminSidebarProps> = ({
  isCollapsed,
  onToggleCollapse,
  activeRole = 'SYSTEM_ADMIN',
  mobileOpen = false,
  onCloseMobile,
}) => {
  const location = useLocation();
  const [expandedItems, setExpandedItems] = useState<Record<string, boolean>>({});

  const toggleExpand = (id: string) => setExpandedItems((prev) => ({ ...prev, [id]: !prev[id] }));

  const isItemActive = (item: AdminNavItem) => {
    const p = location.pathname;
    if (p === item.path || p === `${item.path}/`) return true;
    if (item.path === '/system-admin') {
      return p === '/system-admin' || p === '/system-admin/' || p === '/app/system-admin' || p === '/app/system-admin/';
    }
    if (item.path !== '/' && p.startsWith(`${item.path}/`)) return true;
    return item.subItems?.some((sub) => p === sub.path) ?? false;
  };

  const handleLogout = () => {
    ['hyrr_access_token', 'token', 'auth_token', 'hyrr_auth_token', 'hyrr_refresh_token', 'hyrr_user_data', 'user'].forEach((k) => localStorage.removeItem(k));
    sessionStorage.clear();
    window.location.replace('/auth/login');
  };

  const badgeStyles: Record<string, string> = {
    live: 'bg-emerald-50 text-emerald-700 border border-emerald-200 font-semibold',
    audit: 'bg-indigo-50 text-indigo-700 border border-indigo-200 font-semibold',
    kyb: 'bg-amber-50 text-amber-700 border border-amber-200 font-semibold',
    ledger: 'bg-emerald-50 text-emerald-700 border border-emerald-200 font-semibold',
    radar: 'bg-rose-50 text-rose-700 border border-rose-200 font-semibold',
    sla: 'bg-sky-50 text-sky-700 border border-sky-200 font-semibold',
    neutral: 'bg-slate-100 text-slate-700 border border-slate-200 font-semibold',
  };

  return (
    <>
      {mobileOpen && (
        <div className="fixed inset-0 z-40 bg-slate-900/40 backdrop-blur-xs md:hidden" onClick={onCloseMobile} />
      )}

      <aside
        className={`fixed md:sticky top-0 left-0 z-50 h-screen bg-white border-r border-slate-200 text-slate-800 flex flex-col transition-all duration-300 ease-in-out shrink-0 select-none shadow-xs ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full md:translate-x-0'
        } ${isCollapsed ? 'w-20' : 'w-64'}`}
      >
        {/* Brand Header */}
        <div className="h-16 px-4 flex items-center justify-between border-b border-slate-100">
          <div className="flex items-center gap-3 overflow-hidden">
            <div className="w-9 h-9 rounded-xl bg-[#0A0A0A] flex items-center justify-center text-white shrink-0 shadow-xs">
              <svg width="18" height="18" viewBox="0 0 32 32" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
                <path d="M9.5 7V25M22.5 7V25M9.5 16H22.5" stroke="#FFFFFF" strokeWidth="3.2" strokeLinecap="round" strokeLinejoin="round"/>
              </svg>
            </div>
            {!isCollapsed && (
              <div className="flex flex-col truncate">
                <div className="flex items-center font-display font-bold text-sm tracking-tight text-slate-900 leading-tight">
                  <span>Hyrr</span><span className="text-blue-600 font-black">.</span>
                  <span className="ml-1.5 px-1.5 py-0.5 rounded text-[9px] font-bold font-mono bg-blue-50 text-blue-700 border border-blue-200 uppercase tracking-wider shrink-0">Admin</span>
                </div>
                <span className="text-[10px] font-mono tracking-wider text-slate-400 uppercase font-semibold">Enterprise Console</span>
              </div>
            )}
          </div>

          <button
            type="button"
            onClick={onToggleCollapse}
            aria-label={isCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            className="hidden md:flex p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
          >
            {isCollapsed ? <ChevronRight className="w-4 h-4" /> : <ChevronLeft className="w-4 h-4" />}
          </button>
          {mobileOpen && (
            <button type="button" onClick={onCloseMobile} className="md:hidden p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100">
              <X className="w-5 h-5" />
            </button>
          )}
        </div>

        {/* Navigation Item List */}
        <nav className="flex-1 overflow-y-auto px-2.5 py-4 space-y-1.5 scrollbar-thin">
          {!isCollapsed && (
            <div className="px-3 pb-2 text-[10px] font-mono uppercase tracking-widest text-slate-400 font-bold">
              Platform Navigation
            </div>
          )}

          {ADMIN_NAV_ITEMS.map((item) => {
            const active = isItemActive(item);
            const hasSub = !isCollapsed && Boolean(item.subItems && item.subItems.length > 0);
            const isExpanded = hasSub && (expandedItems[item.id] !== undefined ? expandedItems[item.id] : active);
            const Icon = item.icon;

            const linkContent = (
              <>
                <Icon className={`shrink-0 transition-colors ${active ? 'text-white' : 'text-slate-400 group-hover:text-slate-600'} ${isCollapsed ? 'w-5 h-5' : 'w-4 h-4'}`} />
                {!isCollapsed && (
                  <div className="flex items-center justify-between flex-1 truncate">
                    <span className="text-xs font-semibold truncate">{item.label}</span>
                    <div className="flex items-center gap-1.5 shrink-0 ml-2">
                      {item.badge && (
                        <span className={`text-[9px] font-mono px-1.5 py-0.5 rounded-sm font-semibold tracking-wide whitespace-nowrap shrink-0 ${active ? 'bg-white/20 text-white border border-white/30' : badgeStyles[item.badgeVariant || 'neutral']}`}>
                          {item.badge}
                        </span>
                      )}
                      {item.isExternal && <ExternalLink className="w-2.5 h-2.5 text-slate-400" />}
                      {hasSub && (
                        <ChevronDown className={`w-3.5 h-3.5 transition-transform duration-200 shrink-0 ${isExpanded ? 'rotate-180' : ''} ${active ? 'text-white' : 'text-slate-400'}`} />
                      )}
                    </div>
                  </div>
                )}
              </>
            );

            const baseClasses = `group flex items-center gap-3 rounded-xl transition-all duration-150 cursor-pointer ${
              isCollapsed ? 'justify-center p-3' : 'px-3 py-2.5'
            } ${active ? 'bg-blue-600 text-white font-bold shadow-xs shadow-blue-600/20' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100/80 font-medium'}`;

            return (
              <div key={item.id} className="space-y-1">
                {item.isExternal ? (
                  <a href={item.path} title={isCollapsed ? item.label : undefined} className={baseClasses}>{linkContent}</a>
                ) : (
                  <Link to={item.path} title={isCollapsed ? item.label : undefined} className={baseClasses} onClick={() => { if (hasSub) toggleExpand(item.id); }}>
                    {linkContent}
                  </Link>
                )}

                {hasSub && isExpanded && (
                  <div className="ml-7 pl-2.5 border-l border-slate-200 space-y-1 py-1">
                    {item.subItems!.map((sub) => {
                      const isSubActive = location.pathname === sub.path || location.pathname === `${sub.path}/` || (sub.path !== '/' && location.pathname.startsWith(`${sub.path}/`));
                      return (
                        <Link
                          key={sub.id}
                          to={sub.path}
                          className={`flex items-center justify-between px-2.5 py-1.5 rounded-lg text-xs transition-colors ${
                            isSubActive ? 'text-blue-700 font-bold bg-blue-50 border border-blue-200/60' : 'text-slate-500 hover:text-slate-800 hover:bg-slate-100/60 font-medium'
                          }`}
                        >
                          <span>{sub.label}</span>
                          <div className="flex items-center gap-1.5">
                            {sub.badge && <span className="text-[9px] font-mono px-1.5 py-0.2 rounded font-semibold bg-slate-200/70 text-slate-700">{sub.badge}</span>}
                            {isSubActive && <span className="w-1.5 h-1.5 rounded-full bg-blue-600" />}
                          </div>
                        </Link>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </nav>

        {/* Footer: User Identity, Active Role & Logout */}
        <div className="p-3 border-t border-slate-100 bg-slate-50/60">
          <div className={`flex items-center gap-2.5 rounded-xl p-2 bg-white border border-slate-200/80 shadow-xs ${isCollapsed ? 'justify-center flex-col' : 'justify-between'}`}>
            <div className="flex items-center gap-2.5 min-w-0">
              <div
                title="System Super Admin"
                className="w-8 h-8 rounded-lg text-white font-bold text-xs flex items-center justify-center shrink-0 bg-blue-600 border border-blue-700/20 shadow-xs"
              >
                SA
              </div>
              {!isCollapsed && (
                <div className="flex flex-col truncate min-w-0">
                  <span className="text-xs font-bold text-slate-800 truncate">System Admin</span>
                  <span className="text-[10px] font-mono text-emerald-700 font-semibold flex items-center gap-1">
                    <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" />
                    {activeRole}
                  </span>
                </div>
              )}
            </div>

            <button
              type="button"
              onClick={handleLogout}
              title="Sign Out of Platform"
              className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 transition-colors cursor-pointer shrink-0"
              aria-label="Log Out"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        </div>
      </aside>
    </>
  );
};
