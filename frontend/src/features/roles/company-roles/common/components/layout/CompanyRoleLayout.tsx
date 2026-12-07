import React, { useEffect, useState } from 'react';
import { CompanyContextInfo, CompanyNavGroup } from '../../types/company-common.types';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { COMPANY_OWNER_NAV_GROUPS } from '../../data/company-nav.data';
import { ensureCompanyToken, resolveActiveCompany } from '../../api/company-api.client';
import { getCurrentUserRole } from '../../../../../../core/auth/session';
import { CompanyRoleSidebar } from '../sidebar/CompanyRoleSidebar';
import { CompanyRoleTopBar } from '../topbar/CompanyRoleTopBar';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';

export interface CompanyRoleLayoutProps {
  pageTitle: string;
  roleLabel?: string;
  navGroups?: CompanyNavGroup[];
  children: React.ReactNode;
}

export const CompanyRoleLayout: React.FC<CompanyRoleLayoutProps> = ({
  pageTitle,
  roleLabel,
  navGroups = COMPANY_OWNER_NAV_GROUPS,
  children,
}) => {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try { return localStorage.getItem('hirr_company_sidebar_collapsed') === '1'; } catch { return false; }
  });
  const [ready, setReady] = useState(false);

  const toggleSidebar = () => {
    setSidebarCollapsed((prev) => {
      const next = !prev;
      try { localStorage.setItem('hirr_company_sidebar_collapsed', next ? '1' : '0'); } catch { /* ignore */ }
      return next;
    });
  };
  const [authFailed, setAuthFailed] = useState(false);
  const [company, setCompany] = useState<CompanyContextInfo | null>(null);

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

  const resolvedRoleLabel =
    roleLabel || company?.role?.replace(/_/g, ' ') || getCurrentUserRole()?.replace(/_/g, ' ') || 'Workspace';

  return (
    <div className={companyRoleStyles.shell}>
      <CompanyRoleSidebar
        groups={navGroups}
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
