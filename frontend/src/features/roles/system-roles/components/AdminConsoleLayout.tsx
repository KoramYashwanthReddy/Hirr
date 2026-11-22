import React, { useState, useEffect } from 'react';
import { Menu } from 'lucide-react';
import { AdminSidebar } from './AdminSidebar';
import { AdminTopBar } from './AdminTopBar';
import { AdminConsoleLayoutProps } from '../types/admin-layout.types';
import { ensureAdminAuthHeaders } from '../system-admin/api/system-admin.api';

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

  // Establish auth session before any child hooks fire API calls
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
