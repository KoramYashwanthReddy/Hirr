import React from 'react';
import { useParams } from 'react-router-dom';
import { useUserDetail } from '../hooks/useUserDetail';
import {
  UserDetailsHeaderSection,
  UserDetailsContentSection,
  SystemAdminFooterSection,
} from '../sections';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminUserDetailsPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle={detail?.name || 'User Profile'}>
      <main className={systemAdminStyles.main}>
        <UserDetailsHeaderSection
          detail={detail}
          userId={id ?? ''}
          activeTab={activeTab}
          jobsCount={jobs.length}
          applicationsCount={applications.length}
          activityCount={activity.length}
          isLoading={isLoading}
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
