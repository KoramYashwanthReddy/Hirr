import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  ChevronLeft, ChevronRight, ChevronDown, X, ExternalLink,
} from 'lucide-react';
import { ADMIN_NAV_ITEMS } from '../data/admin-sidebar.data';
import { AdminSidebarProps, AdminNavItem } from '../types/admin-layout.types';
import { AdminSidebarProfile } from './AdminSidebarProfile';
import { logoutBrowserSession } from '../../../../core/auth/session';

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

  const matchesPath = (current: string, target: string) => {
    const normalized = current.replace(/^\/app(?=\/)/, '').replace(/^\/super-admin(?=\/|$)/, '/system-admin');
    return normalized === target || normalized === `${target}/` || current === target || current === `${target}/`;
  };

  const isItemActive = (item: AdminNavItem) => {
    const p = location.pathname;
    if (matchesPath(p, item.path)) return true;
    if (item.path === '/system-admin') {
      return matchesPath(p, '/system-admin');
    }
    const normalized = p.replace(/^\/app(?=\/)/, '').replace(/^\/super-admin(?=\/|$)/, '/system-admin');
    if (item.path !== '/' && normalized.startsWith(`${item.path}/`)) return true;
    return item.subItems?.some((sub) => matchesPath(p, sub.path)) ?? false;
  };

  const handleLogout = () => {
    void logoutBrowserSession().finally(() => window.location.replace('/auth/login'));
  };

  return (
    <>
      {mobileOpen && (
        <div className="fixed inset-0 z-40 bg-slate-900/40 backdrop-blur-xs md:hidden" onClick={onCloseMobile} />
      )}

      <aside
        className={`fixed md:sticky top-0 left-0 z-50 h-screen bg-white border-r border-slate-200 text-slate-800 flex flex-col transition-all duration-300 ease-in-out shrink-0 select-none shadow-xs ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full md:translate-x-0'
        } ${isCollapsed ? 'w-16' : 'w-64'}`}
      >
        {/* Brand Header */}
        <div className={`h-16 flex items-center border-b border-slate-100 transition-all ${
          isCollapsed ? 'px-2 justify-center' : 'px-4 justify-between'
        }`}>
          {isCollapsed ? (
            <button
              type="button"
              onClick={onToggleCollapse}
              aria-label="Expand sidebar"
              title="Expand sidebar"
              className="w-8 h-8 rounded-xl bg-[#0A0A0A] flex items-center justify-center text-white shrink-0 shadow-xs hover:ring-2 hover:ring-blue-500/30 transition-all cursor-pointer group"
            >
              <svg width="14" height="14" viewBox="0 0 32 32" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true" className="group-hover:hidden">
                <path d="M9.5 7V25M22.5 7V25M9.5 16H22.5" stroke="#FFFFFF" strokeWidth="3.2" strokeLinecap="round" strokeLinejoin="round"/>
              </svg>
              <ChevronRight className="w-3.5 h-3.5 text-white hidden group-hover:block" />
            </button>
          ) : (
            <>
              <div className="flex items-center gap-3 min-w-0">
                <div className="w-9 h-9 rounded-xl bg-[#0A0A0A] flex items-center justify-center text-white shrink-0 shadow-xs">
                  <svg width="18" height="18" viewBox="0 0 32 32" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
                    <path d="M9.5 7V25M22.5 7V25M9.5 16H22.5" stroke="#FFFFFF" strokeWidth="3.2" strokeLinecap="round" strokeLinejoin="round"/>
                  </svg>
                </div>
                <div className="flex flex-col truncate">
                  <div className="flex items-center font-display font-bold text-sm tracking-tight text-slate-900 leading-tight">
                    <span>Hyrr</span><span className="text-blue-600 font-black">.</span>
                    <span className="ml-1.5 px-1.5 py-0.5 rounded text-[9px] font-bold font-mono bg-blue-50 text-blue-700 border border-blue-200 uppercase tracking-wider shrink-0">Admin</span>
                  </div>
                  <span className="text-[10px] font-mono tracking-wider text-slate-400 uppercase font-semibold">Enterprise Console</span>
                </div>
              </div>

              <button
                type="button"
                onClick={onToggleCollapse}
                aria-label="Collapse sidebar"
                className="hidden md:flex p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
            </>
          )}

          {mobileOpen && (
            <button type="button" onClick={onCloseMobile} className="md:hidden p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100">
              <X className="w-5 h-5" />
            </button>
          )}
        </div>

        {/* Navigation Item List */}
        <nav className={`flex-1 overflow-y-auto space-y-1 [scrollbar-width:none] [-ms-overflow-style:none] [&::-webkit-scrollbar]:hidden ${
          isCollapsed ? 'px-2 py-2' : 'px-2.5 py-4 space-y-1.5'
        }`}>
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
                <Icon
                  className={`shrink-0 transition-colors ${active ? 'text-white' : 'text-slate-400 group-hover:text-slate-600'} ${isCollapsed ? 'w-3.5 h-3.5' : 'w-4 h-4'}`}
                  strokeWidth={1.8}
                />
                {!isCollapsed && (
                  <div className="flex items-center justify-between flex-1 truncate">
                    <span className="text-xs font-semibold truncate">{item.label}</span>
                    <div className="flex items-center gap-1.5 shrink-0 ml-2">
                      {item.isExternal && <ExternalLink className="w-2.5 h-2.5 text-slate-400" />}
                      {hasSub && (
                        <ChevronDown className={`w-3.5 h-3.5 transition-transform duration-200 shrink-0 ${isExpanded ? 'rotate-180' : ''} ${active ? 'text-white' : 'text-slate-400'}`} />
                      )}
                    </div>
                  </div>
                )}
              </>
            );

            const baseClasses = `group flex items-center rounded-xl transition-all duration-150 cursor-pointer ${
              isCollapsed ? 'justify-center w-8 h-8 mx-auto' : 'px-3 py-2.5 gap-3'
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
                      const isSubActive =
                        location.pathname === sub.path ||
                        location.pathname === `${sub.path}/` ||
                        location.pathname === `/app${sub.path}` ||
                        location.pathname === `/app${sub.path}/`;
                      return (
                        <Link
                          key={sub.id}
                          to={sub.path}
                          className={`flex items-center justify-between px-2.5 py-1.5 rounded-lg text-xs transition-colors ${
                            isSubActive ? 'text-blue-700 font-bold bg-blue-50 border border-blue-200/60' : 'text-slate-500 hover:text-slate-800 hover:bg-slate-100/60 font-medium'
                          }`}
                        >
                          <span className="truncate">{sub.label}</span>
                          {isSubActive && <span className="w-1.5 h-1.5 rounded-full bg-blue-600 shrink-0" />}
                        </Link>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </nav>

        {/* Footer: User Identity & Profile Popover */}
        <div className={`border-t border-slate-100 bg-slate-50/60 ${isCollapsed ? 'p-2 flex justify-center' : 'p-3'}`}>
          <AdminSidebarProfile
            isCollapsed={isCollapsed}
            activeRole={activeRole}
            onLogout={handleLogout}
          />
        </div>
      </aside>
    </>
  );
};
