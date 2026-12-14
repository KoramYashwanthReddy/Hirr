import React, { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  CreditCard, Gauge, LifeBuoy, LogOut, Moon, Settings, Sparkles, Sun, UserCog,
} from 'lucide-react';
import { getCurrentUserData, logoutBrowserSession } from '../../../../../../core/auth/session';
import { UpgradePlanModal } from '../billing/UpgradePlanModal';

export interface CompanySidebarProfileMenuProps {
  roleLabel: string;
  collapsed?: boolean;
  onNavigate?: () => void;
}

export const CompanySidebarProfileMenu: React.FC<CompanySidebarProfileMenuProps> = ({
  roleLabel,
  collapsed = false,
  onNavigate,
}) => {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const roleBase = pathname.startsWith('/app/company-admin') || pathname.startsWith('/company-admin')
    ? '/app/company-admin'
    : pathname.startsWith('/app/hiring-manager') || pathname.startsWith('/hiring-manager')
      ? '/app/hiring-manager'
      : pathname.startsWith('/app/interviewer') || pathname.startsWith('/interviewer')
        ? '/app/interviewer'
        : pathname.startsWith('/app/recruiter') || pathname.startsWith('/recruiter')
          ? '/app/recruiter'
          : '/app/company-owner';
  const isOwner = roleBase === '/app/company-owner';
  const [open, setOpen] = useState(false);
  const [upgradeOpen, setUpgradeOpen] = useState(false);
  const [signingOut, setSigningOut] = useState(false);
  const [isDark, setIsDark] = useState(() => document.documentElement.classList.contains('dark'));
  const wrapRef = useRef<HTMLDivElement>(null);

  const user = getCurrentUserData();
  const displayName = user?.name || user?.email || roleLabel;
  const displayEmail = user?.email || '';
  const initials = displayName.trim().charAt(0).toUpperCase() || 'U';

  useEffect(() => {
    const onOutside = (e: MouseEvent) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onOutside);
    window.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onOutside);
      window.removeEventListener('keydown', onKey);
    };
  }, []);

  const go = (path: string) => {
    setOpen(false);
    onNavigate?.();
    navigate(path);
  };

  const toggleTheme = () => {
    const next = !isDark;
    document.documentElement.classList.toggle('dark', next);
    try { localStorage.setItem('theme', next ? 'dark' : 'light'); } catch { /* ignore */ }
    setIsDark(next);
  };

  const handleSignOut = () => {
    if (signingOut) return;
    setSigningOut(true);
    setOpen(false);
    void logoutBrowserSession().finally(() => {
      window.location.replace('/auth/login/');
    });
  };

  return (
    <div ref={wrapRef} className="relative p-2.5 border-t border-[#E4E4E7] dark:border-[#27272A]">
      <button
        type="button"
        onClick={() => setOpen((p) => !p)}
        aria-expanded={open}
        aria-label="Open account menu"
        title={collapsed ? displayName : undefined}
        className={`w-full flex items-center ${collapsed ? 'md:justify-center px-1.5' : 'justify-between px-2.5'} py-2 rounded-lg hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] transition-colors cursor-pointer`}
      >
        <div className="flex items-center gap-2.5 min-w-0">
          <span className="w-8 h-8 shrink-0 rounded-full bg-[#2563EB] text-white font-display font-semibold text-xs flex items-center justify-center">
            {initials}
          </span>
          {!collapsed && (
            <div className="text-left min-w-0">
              <div className="text-xs font-semibold text-[#09090B] dark:text-[#FAFAFA] truncate">{displayName}</div>
              {displayEmail && <div className="text-[11px] text-[#71717A] truncate">{displayEmail}</div>}
            </div>
          )}
        </div>
        {!collapsed && <Settings className={`w-4 h-4 text-[#71717A] transition-transform ${open ? 'rotate-45 text-[#2563EB]' : ''}`} />}
      </button>

      {open && (
        <div
          role="menu"
          className="absolute bottom-full left-2.5 mb-2 w-64 bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl shadow-xl z-50 py-2 text-xs"
        >
          {isOwner && (
            <>
              <div className="px-3.5 py-1.5 text-[10px] font-semibold uppercase tracking-wider text-[#71717A]">Account</div>
              <button type="button" role="menuitem" onClick={() => go('/app/company-owner/business/usage-limits/')} className="w-full px-3.5 py-2 flex items-center gap-2.5 hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-left cursor-pointer">
                <Gauge className="w-4 h-4 text-[#52525B] dark:text-[#A1A1AA]" />
                <span>Usage &amp; Quotas</span>
              </button>
              <button type="button" role="menuitem" onClick={() => go('/app/company-owner/business/subscription-billing/')} className="w-full px-3.5 py-2 flex items-center gap-2.5 hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-left cursor-pointer">
                <CreditCard className="w-4 h-4 text-[#52525B] dark:text-[#A1A1AA]" />
                <span>Manage Subscription</span>
              </button>
              <button
                type="button"
                role="menuitem"
                onClick={() => { setOpen(false); setUpgradeOpen(true); }}
                className="w-full px-3.5 py-2 flex items-center gap-2.5 hover:bg-[#EFF6FF] dark:hover:bg-blue-950/30 text-[#2563EB] font-medium text-left cursor-pointer"
              >
                <Sparkles className="w-4 h-4" />
                <span>Upgrade Plan</span>
              </button>
              <div className="my-1.5 border-t border-[#E4E4E7] dark:border-[#27272A]" />
            </>
          )}
          <div className="px-3.5 py-1.5 text-[10px] font-semibold uppercase tracking-wider text-[#71717A]">Preferences</div>
          <button type="button" role="menuitem" onClick={() => go(`${roleBase}/settings/`)} className="w-full px-3.5 py-2 flex items-center gap-2.5 hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-left cursor-pointer">
            <UserCog className="w-4 h-4 text-[#52525B] dark:text-[#A1A1AA]" />
            <span>Profile Settings</span>
          </button>
          <button type="button" role="menuitem" onClick={toggleTheme} className="w-full px-3.5 py-2 flex items-center justify-between hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-left cursor-pointer">
            <span className="flex items-center gap-2.5">
              {isDark ? <Sun className="w-4 h-4 text-[#52525B] dark:text-[#A1A1AA]" /> : <Moon className="w-4 h-4 text-[#52525B] dark:text-[#A1A1AA]" />}
              <span>Theme</span>
            </span>
            <span className="text-[11px] text-[#71717A]">{isDark ? 'Dark' : 'Light'}</span>
          </button>

          <div className="my-1.5 border-t border-[#E4E4E7] dark:border-[#27272A]" />
          {isOwner && (
            <button type="button" role="menuitem" onClick={() => go('/app/company-owner/tickets/')} className="w-full px-3.5 py-2 flex items-center gap-2.5 hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] text-left cursor-pointer">
              <LifeBuoy className="w-4 h-4 text-[#52525B] dark:text-[#A1A1AA]" />
              <span>Support &amp; Help Center</span>
            </button>
          )}
          <button type="button" role="menuitem" disabled={signingOut} onClick={handleSignOut} className="w-full px-3.5 py-2 flex items-center gap-2.5 hover:bg-red-50 dark:hover:bg-red-950/30 text-red-600 dark:text-red-400 text-left cursor-pointer disabled:opacity-60">
            <LogOut className="w-4 h-4" />
            <span>{signingOut ? 'Signing Out...' : 'Sign Out'}</span>
          </button>
        </div>
      )}

      <UpgradePlanModal isOpen={upgradeOpen} onClose={() => setUpgradeOpen(false)} />
    </div>
  );
};
