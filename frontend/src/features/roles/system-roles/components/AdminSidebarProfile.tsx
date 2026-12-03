import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  User,
  Settings,
  Shield,
  FileText,
  Sliders,
  Activity,
  LifeBuoy,
  LogOut,
} from 'lucide-react';

export interface AdminSidebarProfileProps {
  isCollapsed: boolean;
  activeRole?: string;
  onLogout: () => void;
}

export const AdminSidebarProfile: React.FC<AdminSidebarProfileProps> = ({
  isCollapsed,
  activeRole = 'SYSTEM_ADMIN',
  onLogout,
}) => {
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  const getStoredUser = () => {
    try {
      const raw = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
      if (raw) {
        const parsed = JSON.parse(raw);
        const name = parsed.name || [parsed.firstName, parsed.lastName].filter(Boolean).join(' ') || 'Platform Administrator';
        const email = parsed.email || '';
        return { name, email };
      }
    } catch {
      // fallback
    }
    return { name: 'Platform Administrator', email: '' };
  };

  const user = getStoredUser();
  const initials = user.name
    .split(' ')
    .filter(Boolean)
    .map((p: string) => p[0])
    .join('')
    .slice(0, 2)
    .toUpperCase() || 'SA';

  useEffect(() => {
    const handleClickOutside = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setIsOpen(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsOpen(false);
    };

    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, []);

  const handleNavigate = (path: string) => {
    setIsOpen(false);
    navigate(path);
  };

  return (
    <div className="relative w-full" ref={containerRef}>
      {/* Floating Flyout Menu (Gemini / Enterprise Design System) */}
      {isOpen && (
        <div
          role="menu"
          aria-label="Admin Profile Options"
          className={`absolute bg-white/98 backdrop-blur-md rounded-2xl border border-slate-200/90 shadow-2xl p-2 z-50 animate-in fade-in zoom-in-95 duration-150 ${isCollapsed
            ? 'bottom-0 left-full ml-3 w-64'
            : 'bottom-full left-0 mb-2 w-64 sm:w-72'
            }`}
        >
          {/* Section: Account */}
          <div className="px-2.5 pt-1 pb-1.5">
            <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 font-mono">
              Account
            </span>
          </div>
          <div className="p-2 bg-slate-50/90 rounded-xl border border-slate-100 mb-1.5 flex items-center justify-between">
            <div className="min-w-0 flex-1 truncate pr-2">
              <div className="font-bold text-xs text-slate-900 truncate font-display">{user.name}</div>
              <div className="text-[10px] font-mono text-slate-500 truncate mt-0.5">{user.email}</div>
            </div>
            <span className="text-[9px] font-mono font-bold text-blue-700 bg-blue-50 px-1.5 py-0.5 rounded border border-blue-200 shrink-0">
              {activeRole}
            </span>
          </div>

          <div className="space-y-0.5">
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/profile')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <User className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Admin Profile</span>
            </button>
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/security')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <Shield className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Security & IAM Posture</span>
            </button>
          </div>

          {/* Section: Platform Controls */}
          <div className="px-2.5 pt-2 pb-1 mt-1 border-t border-slate-100">
            <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 font-mono">
              Platform Controls
            </span>
          </div>
          <div className="space-y-0.5">
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/billing/settings')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <Settings className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Platform Settings</span>
            </button>
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/feature-flags')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <Sliders className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Feature Flags & Rollouts</span>
            </button>
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/audit')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <FileText className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Audit Trail (SHA-256)</span>
            </button>
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/integrations')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <Activity className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Integrations & Telemetry</span>
            </button>
            <button
              type="button"
              onClick={() => handleNavigate('/system-admin/support')}
              className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-slate-700 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer group"
            >
              <LifeBuoy className="w-4 h-4 text-slate-400 group-hover:text-blue-600 transition-colors shrink-0" />
              <span className="truncate">Support Command Center</span>
            </button>
          </div>

          {/* Section: Session */}
          <div className="my-1.5 h-px bg-slate-100" />
          <button
            type="button"
            onClick={() => {
              setIsOpen(false);
              onLogout();
            }}
            className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-left text-xs font-semibold text-rose-600 hover:bg-rose-50 hover:text-rose-700 transition-colors cursor-pointer group"
          >
            <LogOut className="w-4 h-4 text-rose-500 group-hover:text-rose-600 transition-colors shrink-0" />
            <span>Sign Out of Console</span>
          </button>
        </div>
      )}

      {/* Main Profile Trigger Card in Sidebar (Clean Enterprise Look) */}
      <button
        type="button"
        onClick={() => setIsOpen((prev) => !prev)}
        className={`flex items-center transition-all cursor-pointer text-left group ${isCollapsed
          ? 'w-8 h-8 rounded-xl justify-center mx-auto hover:ring-2 hover:ring-blue-500/20 bg-white border border-slate-200/80 shadow-2xs'
          : 'w-full gap-2.5 rounded-xl p-2 bg-white border border-slate-200/80 hover:border-slate-300 hover:bg-slate-50/80 shadow-2xs justify-between'
          } ${isOpen ? 'ring-2 ring-blue-500/20 border-blue-400' : ''}`}
        aria-label="User profile options"
        aria-haspopup="true"
        aria-expanded={isOpen}
      >
        <div className={`flex items-center min-w-0 ${isCollapsed ? 'justify-center' : 'gap-2.5 flex-1'}`}>
          <div
            title={user.name}
            className={`${isCollapsed ? 'w-6 h-6 text-[10px]' : 'w-7 h-7 text-[11px]'
              } rounded-lg text-white font-bold flex items-center justify-center shrink-0 bg-blue-600 border border-blue-700/20 shadow-xs group-hover:scale-105 transition-transform`}
          >
            {initials}
          </div>
          {!isCollapsed && (
            <div className="flex flex-col truncate min-w-0 flex-1">
              <span className="text-xs font-bold text-slate-800 truncate leading-tight group-hover:text-blue-700 transition-colors">
                {user.name}
              </span>
              <span className="text-[10px] font-mono text-slate-500 truncate leading-tight mt-0.5">
                {user.email}
              </span>
            </div>
          )}
        </div>
      </button>
    </div>
  );
};
