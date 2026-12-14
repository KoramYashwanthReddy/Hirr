import React, { useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { CompanyContextInfo, CompanyNavGroup } from '../../types/company-common.types';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { resolveCompanyRoleNav } from '../../data/resolveCompanyRoleNav';
import { ensureCompanyToken, getStoredCompanyId, resolveActiveCompany } from '../../api/company-api.client';
import { getBrowserAccessToken, getCurrentUserRole } from '../../../../../../core/auth/session';
import { CompanyRoleSidebar } from '../sidebar/CompanyRoleSidebar';
import { CompanyRoleTopBar } from '../topbar/CompanyRoleTopBar';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';

export interface CompanyRoleLayoutProps {
  pageTitle: string;
  roleLabel?: string;
  activeRole?: string;
  navGroups?: CompanyNavGroup[];
  children: React.ReactNode;
}

export const CompanyRoleLayout: React.FC<CompanyRoleLayoutProps> = ({
  pageTitle,
  roleLabel,
  activeRole,
  navGroups,
  children,
}) => {
  const { pathname } = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try { return localStorage.getItem('hirr_company_sidebar_collapsed') === '1'; } catch { return false; }
  });
  const [ready, setReady] = useState(() => Boolean(getBrowserAccessToken() && getStoredCompanyId()));

  const toggleSidebar = () => {
    setSidebarCollapsed((prev) => {
      const next = !prev;
      try { localStorage.setItem('hirr_company_sidebar_collapsed', next ? '1' : '0'); } catch { /* ignore */ }
      return next;
    });
  };
  const [authFailed, setAuthFailed] = useState(false);
  const [company, setCompany] = useState<CompanyContextInfo | null>(() => {
    const storedId = getStoredCompanyId();
    if (!storedId) return null;
    try {
      const name = localStorage.getItem('current_company_name') || `Company #${storedId}`;
      return { id: Number(storedId), name, role: getCurrentUserRole() || undefined };
    } catch {
      return { id: Number(storedId), name: `Company #${storedId}` };
    }
  });

  useEffect(() => {
    let active = true;
    (async () => {
      const token = await ensureCompanyToken();
      if (!active) return;
      if (!token) {
        setAuthFailed(true);
        setReady(true);
        return;
      }
      const resolved = await resolveActiveCompany();
      if (!active) return;
      setCompany(resolved);
      setReady(true);
    })();
    return () => {
      active = false;
    };
  }, []);

  if (!ready) {
    return (
      <div className="min-h-screen bg-[#FAFAFA] dark:bg-[#09090B] flex items-center justify-center p-6">
        <div className="w-full max-w-md">
          <CompanyStateBanner variant="loading" title={`Loading ${pageTitle}`} />
        </div>
      </div>
    );
  }

  if (authFailed) {
    return (
      <div className="min-h-screen bg-[#FAFAFA] dark:bg-[#09090B] flex items-center justify-center p-6">
        <div className="w-full max-w-md">
          <CompanyStateBanner
            variant="forbidden"
            title="Authentication Required"
            message="Please sign in with an authorized company account to access this workspace."
            actionLabel="Go to Sign In"
            onAction={() => window.location.replace('/auth/login/')}
          />
        </div>
      </div>
    );
  }

  const resolvedNav = resolveCompanyRoleNav(pathname, activeRole || company?.role || getCurrentUserRole());
  const effectiveNavGroups = navGroups ?? resolvedNav.navGroups;
  const resolvedRoleLabel =
    roleLabel || resolvedNav.roleLabel || company?.role?.replace(/_/g, ' ') || getCurrentUserRole()?.replace(/_/g, ' ') || 'Workspace';

  return (
    <div className={companyRoleStyles.shell}>
      <CompanyRoleSidebar
        groups={effectiveNavGroups}
        roleLabel={resolvedRoleLabel}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
        collapsed={sidebarCollapsed}
        onToggleCollapse={toggleSidebar}
      />
      <div className={companyRoleStyles.mainColumn}>
        <CompanyRoleTopBar
          pageTitle={pageTitle}
          company={company}
          onOpenMobile={() => setMobileOpen(true)}
          sidebarCollapsed={sidebarCollapsed}
          onToggleSidebar={toggleSidebar}
        />
        <main className={companyRoleStyles.mainContent}>{children}</main>
      </div>
    </div>
  );
};
