import React, { useState, useEffect, useMemo } from 'react';
import { Menu, ShieldAlert, ArrowRight } from 'lucide-react';
import { AdminSidebar } from './AdminSidebar';
import { AdminTopBar } from './AdminTopBar';
import { AdminConsoleLayoutProps } from '../types/admin-layout.types';
import { ensureAdminAuthHeaders } from '../system-admin/api/system-admin.api';
import { isPlatformAdminRole, getCurrentUserRole, hasRememberedBrowserSession } from '../../../../core/auth/session';

export const AdminConsoleLayout: React.FC<AdminConsoleLayoutProps> = ({
  children,
  activeRole = 'SYSTEM_ADMIN',
  pageTitle,
}) => {
  const [isCollapsed, setIsCollapsed] = useState<boolean>(() => {
    try {
      return localStorage.getItem('hyrr_admin_sidebar_collapsed') === 'true';
    } catch {
      return false;
    }
  });

  const [mobileOpen, setMobileOpen] = useState(false);
  const [sessionReady, setSessionReady] = useState<boolean>(false);

  useEffect(() => {
    ensureAdminAuthHeaders().then(() => setSessionReady(true));
  }, []);

  useEffect(() => {
    try {
      localStorage.setItem('hyrr_admin_sidebar_collapsed', String(isCollapsed));
    } catch {
      // storage unavailable
    }
  }, [isCollapsed]);

  const currentRole = useMemo(() => getCurrentUserRole() || 'USER', []);
  const isAuthorizedAdmin = useMemo(() => {
    // If not logged in at all, allow console to handle its own auth challenge
    if (!hasRememberedBrowserSession()) return true;
    return isPlatformAdminRole(currentRole);
  }, [currentRole]);

  const targetWorkspaceUrl = useMemo(() => {
    switch (currentRole) {
      case 'COMPANY_OWNER':
        return '/app/company-owner/dashboard/dashboard.html';
      case 'COMPANY_ADMIN':
        return '/app/company-admin/';
      case 'RECRUITER':
        return '/app/recruiter/';
      case 'HIRING_MANAGER':
        return '/app/hiring-manager/';
      case 'INTERVIEWER':
        return '/app/interviewer/';
      case 'HR_MANAGER':
        return '/app/hr-manager/';
      default:
        return '/login';
    }
  }, [currentRole]);

  // Deny rendering child components or triggering administrative API queries for non-admin accounts
  if (sessionReady && !isAuthorizedAdmin) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-4 antialiased">
        <div className="max-w-md w-full bg-white rounded-3xl border border-slate-200/90 shadow-xl p-8 text-center space-y-5 animate-in fade-in duration-200">
          <div className="w-14 h-14 mx-auto rounded-2xl bg-amber-500/10 text-amber-600 flex items-center justify-center border border-amber-500/20 shadow-xs">
            <ShieldAlert className="w-7 h-7" />
          </div>
          <div className="space-y-2">
            <span className="text-[10px] font-mono font-bold tracking-widest text-slate-400 uppercase">
              Access Restricted • 403 Forbidden
            </span>
            <h2 className="text-xl font-bold font-display text-slate-900 tracking-tight">
              Platform Administration Only
            </h2>
            <p className="text-xs text-slate-600 leading-relaxed">
              This console is restricted to HirrApp platform administrators. You are currently authenticated with the role <span className="font-semibold text-slate-900">{currentRole.replace(/_/g, ' ')}</span>.
            </p>
          </div>
          <div className="pt-2 flex flex-col sm:flex-row items-center gap-3 justify-center">
            <a
              href={targetWorkspaceUrl}
              className="w-full sm:w-auto px-5 py-2.5 rounded-xl text-xs font-bold text-white bg-slate-900 hover:bg-slate-800 transition-colors shadow-sm inline-flex items-center justify-center gap-1.5"
            >
              <span>Go to {currentRole.replace(/_/g, ' ')} Workspace</span>
              <ArrowRight size={14} />
            </a>
            <a
              href="/login"
              className="w-full sm:w-auto px-4 py-2.5 rounded-xl text-xs font-semibold text-slate-600 hover:text-slate-900 hover:bg-slate-100 transition-colors text-center"
            >
              Switch Account
            </a>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col md:flex-row antialiased">
      {/* Mobile Top Header */}
      <header className="md:hidden h-14 bg-white border-b border-slate-200 px-4 flex items-center justify-between sticky top-0 z-30 shadow-xs">
        <div className="flex items-center gap-2.5">
          <div className="w-7 h-7 rounded-lg bg-[#0A0A0A] flex items-center justify-center text-white shrink-0 shadow-xs">
            <svg width="14" height="14" viewBox="0 0 32 32" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
              <path d="M9.5 7V25M22.5 7V25M9.5 16H22.5" stroke="#FFFFFF" strokeWidth="3.2" strokeLinecap="round" strokeLinejoin="round"/>
            </svg>
          </div>
          <div className="flex items-baseline font-display font-bold text-sm text-slate-900">
            <span>Hyrr</span>
            <span className="text-blue-600 font-black">.</span>
            <span className="ml-1 text-xs font-semibold text-slate-500">{pageTitle || 'Admin'}</span>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setMobileOpen(true)}
          className="p-1.5 rounded-lg text-slate-600 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer"
          aria-label="Open navigation menu"
        >
          <Menu className="w-5 h-5" />
        </button>
      </header>

      {/* Left Collapsible Navigation Bar */}
      <AdminSidebar
        isCollapsed={isCollapsed}
        onToggleCollapse={() => setIsCollapsed((prev) => !prev)}
        activeRole={activeRole}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
      />

      {/* Main Console Workspace with Top Navigation Bar */}
      <div className="flex-1 min-w-0 min-h-screen flex flex-col overflow-x-hidden">
        <AdminTopBar activeRole={activeRole} pageTitle={pageTitle} />
        <div className="flex-1 min-w-0">
          {sessionReady ? children : (
            <div className="flex items-center justify-center min-h-[60vh]">
              <div className="flex flex-col items-center gap-3 text-slate-400">
                <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
                <span className="text-xs font-medium">Connecting to platform...</span>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
