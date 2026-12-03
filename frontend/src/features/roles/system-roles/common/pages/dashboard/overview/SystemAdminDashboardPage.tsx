import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdmin } from '../../../../system-admin/hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  PlatformMetricsSection,
  RecentCompaniesSection,
  RecentUsersSection,
  SystemAdminFooterSection,
} from '../../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';

export interface SystemAdminDashboardPageProps {
  activeRole?: string;
}

export const SystemAdminDashboardPage: React.FC<SystemAdminDashboardPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const navigate = useNavigate();
  const { dashboardMetrics, isLoading, refreshDashboard } = useSystemAdmin();
  const [activeTab, setActiveTab] = useState('all');

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="System Admin">
      <main className={systemAdminStyles.main}>
        <SystemAdminHeaderSection
          dashboardMetrics={dashboardMetrics}
          isLoading={isLoading}
          onRefresh={refreshDashboard}
        />
        <SystemAdminSubNavSection activeTab={activeTab} onSelectTab={setActiveTab} />
        {(activeTab === 'all' || activeTab === 'overview') && (
          <>
            <PlatformMetricsSection metrics={dashboardMetrics} />
            <RecentCompaniesSection
              companies={dashboardMetrics.recentCompanies}
              onInspectCompany={(id) => navigate(`/system-admin/companies/${id}`)}
            />
            <RecentUsersSection
              users={dashboardMetrics.recentUsers}
              onManageUser={(id) => navigate(`/system-admin/users/${id}`)}
            />
          </>
        )}
        {activeTab === 'companies' && (
          <RecentCompaniesSection
            companies={dashboardMetrics.recentCompanies}
            onInspectCompany={(id) => navigate(`/system-admin/companies/${id}`)}
          />
        )}
        {activeTab === 'users' && (
          <RecentUsersSection
            users={dashboardMetrics.recentUsers}
            onManageUser={(id) => navigate(`/system-admin/users/${id}`)}
          />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemDashboardPage = SystemAdminDashboardPage;
