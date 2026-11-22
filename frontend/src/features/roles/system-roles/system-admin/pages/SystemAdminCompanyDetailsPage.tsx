import React from 'react';
import { useParams } from 'react-router-dom';
import { useCompanyDetail } from '../hooks/useCompanyDetail';
import {
  CompanyDetailsHeaderSection,
  CompanyDetailsContentSection,
  SystemAdminFooterSection,
} from '../sections';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminCompanyDetailsPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const {
    company,
    team,
    jobs,
    applications,
    activity,
    activeTab,
    isLoading,
    isUpdating,
    setActiveTab,
    updateStatus,
    toggleVerification,
    refresh,
  } = useCompanyDetail(id ?? null);

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle={company?.name || 'Company Workspace'}>
      <main className={systemAdminStyles.main}>
        <CompanyDetailsHeaderSection
          company={company}
          companyId={id ?? ''}
          activeTab={activeTab}
          teamCount={team.length}
          jobsCount={jobs.length}
          applicationsCount={applications.length}
          activityCount={activity.length}
          isLoading={isLoading}
          onTabChange={setActiveTab}
          onRefresh={refresh}
        />

        <CompanyDetailsContentSection
          company={company}
          team={team}
          jobs={jobs}
          applications={applications}
          activity={activity}
          activeTab={activeTab}
          isLoading={isLoading}
          isUpdating={isUpdating}
          onUpdateStatus={updateStatus}
          onToggleVerification={toggleVerification}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
