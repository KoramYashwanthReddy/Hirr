import React, { useState, useEffect } from 'react';
import { LogOut, Building2, Loader2 } from 'lucide-react';
import { CompanyMembership } from '../types/onboarding.types';

interface HeaderProps {
  memberships?: CompanyMembership[];
  selectedCompanyId?: string | number | null;
  onSelectCompany?: (id: string | number) => void;
  onSync?: () => void;
  isSyncing?: boolean;
  user?: { name?: string; email?: string; role?: string } | null;
  onLogout: () => void;
  companyName?: string;
  caseId?: string;
  statusLabel?: string;
  onOpenGuideModal?: () => void;
}

export const CompanyVerificationHeader: React.FC<HeaderProps> = ({
  memberships = [],
  selectedCompanyId,
  onSelectCompany,
  user,
  onLogout,
  companyName = 'Enterprise Workspace',
  caseId = 'CASE-VERIFICATION',
  statusLabel = 'Under Active Review',
}) => {
  const displayName = user?.name || 'Workspace Administrator';
  const displayEmail = user?.email || 'admin@company.com';
  const initials = displayName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((w) => w[0].toUpperCase())
    .join('') || 'CO';

  const [isScrolled, setIsScrolled] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const handleLogoutClick = () => {
    if (isLoggingOut) return;
    setIsLoggingOut(true);
    onLogout();
  };

  useEffect(() => {
    const handleScroll = () => {
      setIsScrolled(window.scrollY > 80);
    };

    handleScroll();
    window.addEventListener('scroll', handleScroll, { passive: true });
    return () => window.removeEventListener('scroll', handleScroll);
  }, []);

  return (
    <header className="bg-white border-b border-zinc-200 text-zinc-900 sticky top-0 z-30 shadow-2xs">
      {/* Primary Clean Header Bar */}
      <div className="max-w-7xl mx-auto px-4 sm:px-6 py-3 flex items-center justify-between gap-3">
        {/* Left: Minimal Clean Brand + Smooth Scrolled Company Info */}
        <div className="flex items-center gap-3 min-w-0">
          <a
            href="/"
            className="font-bold text-lg font-display tracking-tight text-zinc-900 hover:text-blue-600 transition-colors shrink-0"
          >
            Hirr.
          </a>

          {/* Smooth Animated Company Identifier - Appears when scrolled down */}
          <div
            className={`flex items-center gap-2.5 transition-all duration-300 ease-out overflow-hidden ${
              isScrolled
                ? 'opacity-100 translate-y-0 max-w-xl pl-3 border-l border-zinc-200'
                : 'opacity-0 -translate-y-2 max-w-0 pointer-events-none'
            }`}
          >
            <div className="w-6 h-6 rounded-lg bg-blue-50 border border-blue-200 text-blue-600 flex items-center justify-center shrink-0">
              <Building2 size={13} />
            </div>
            <span className="font-bold text-xs sm:text-sm text-zinc-900 truncate max-w-[180px] sm:max-w-[280px]">
              {companyName}
            </span>
            <span className="font-mono text-[10px] px-1.5 py-0.5 rounded bg-zinc-100 text-zinc-600 border border-zinc-200 shrink-0 hidden sm:inline">
              {caseId}
            </span>
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 shrink-0 hidden md:inline">
              {statusLabel}
            </span>
          </div>
        </div>

        {/* Right: Clean User Profile + Logout */}
        <div className="flex items-center gap-3 shrink-0">
          {memberships.length > 1 && onSelectCompany && (
            <select
              value={selectedCompanyId || ''}
              onChange={(e) => onSelectCompany(e.target.value)}
              className="text-xs font-medium px-2.5 py-1.5 rounded-lg border border-zinc-200 bg-white text-zinc-800 focus:outline-none focus:ring-1 focus:ring-blue-500"
            >
              {memberships.map((m) => (
                <option key={m.companyId} value={m.companyId}>
                  {m.companyName}
                </option>
              ))}
            </select>
          )}

          {/* User Profile Card */}
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-full bg-zinc-900 text-white flex items-center justify-center font-bold text-xs shadow-2xs">
              {initials}
            </div>
            <div className="hidden md:block text-left text-xs leading-tight">
              <span className="font-semibold block text-zinc-900 truncate max-w-[150px]">
                {displayName}
              </span>
              <span className="text-[10px] text-zinc-500 block truncate max-w-[150px]">
                {displayEmail}
              </span>
            </div>
          </div>

          {/* Logout Action */}
          <button
            type="button"
            disabled={isLoggingOut}
            onClick={handleLogoutClick}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold text-zinc-700 hover:text-red-700 hover:bg-red-50 border border-zinc-200 hover:border-red-200 transition-all duration-150 active:scale-95 cursor-pointer ml-1 disabled:cursor-not-allowed disabled:opacity-60"
            title="Sign out of company workspace"
          >
            {isLoggingOut ? <Loader2 size={13} className="animate-spin text-red-600" /> : <LogOut size={13} className="text-zinc-500" />}
            <span className="hidden sm:inline">{isLoggingOut ? 'Logging out...' : 'Log Out'}</span>
          </button>
        </div>
      </div>
    </header>
  );
};
