import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdmin } from '../../../hooks/useSystemAdmin';
import {
  SystemAdminHeaderSection,
  SystemAdminSubNavSection,
  PlatformMetricsSection,
  RecentCompaniesSection,
  RecentUsersSection,
  SystemAdminFooterSection,
} from '../../../sections';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export const SystemAdminDashboardPage: React.FC = () => {
  const navigate = useNavigate();
  const { dashboardMetrics, isLoading, refreshDashboard } = useSystemAdmin();
  const [activeTab, setActiveTab] = useState('all');

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="System Admin">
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
