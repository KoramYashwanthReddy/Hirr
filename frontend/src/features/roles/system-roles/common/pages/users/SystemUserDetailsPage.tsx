import React from 'react';
import { useParams } from 'react-router-dom';
import { useUserDetail } from '../../../system-admin/hooks/useUserDetail';
import {
  UserDetailsHeaderSection,
  UserDetailsContentSection,
  SystemAdminFooterSection,
} from '../../../system-admin/sections';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemUserDetailsPageProps {
  activeRole?: string;
  basePath?: string;
}

export const SystemUserDetailsPage: React.FC<SystemUserDetailsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  basePath = '/system-admin/users',
}) => {
  const { id } = useParams<{ id: string }>();
  const {
    detail,
    jobs,
    applications,
    activity,
    activeTab,
    isLoading,
    isUpdatingStatus,
    setActiveTab,
    toggleUserStatus,
    refresh,
  } = useUserDetail(id ?? null);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle={detail?.name || 'User Profile'}>
      <main className={systemAdminStyles.main}>
        <UserDetailsHeaderSection
          detail={detail}
          userId={id ?? ''}
          activeTab={activeTab}
          jobsCount={jobs.length}
          applicationsCount={applications.length}
          activityCount={activity.length}
          isLoading={isLoading}
          basePath={basePath}
          onTabChange={setActiveTab}
          onRefresh={refresh}
        />

        <UserDetailsContentSection
          detail={detail}
          jobs={jobs}
          applications={applications}
          activity={activity}
          activeTab={activeTab}
          isLoading={isLoading}
          isUpdatingStatus={isUpdatingStatus}
          onToggleStatus={toggleUserStatus}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAdminUserDetailsPage = SystemUserDetailsPage;
