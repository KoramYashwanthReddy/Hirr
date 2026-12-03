import React from 'react';
import { useParams } from 'react-router-dom';
import { useCompanyDetail } from '../../system-admin/hooks/useCompanyDetail';
import {
  CompanyDetailsHeaderSection,
  CompanyDetailsContentSection,
  SystemAdminFooterSection,
} from '../../system-admin/sections';
import { AdminConsoleLayout } from '../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../system-admin/styles/system-admin.styles';

export interface SystemAdminCompanyDetailsPageProps {
  activeRole?: string;
}

export const SystemAdminCompanyDetailsPage: React.FC<SystemAdminCompanyDetailsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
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
    <AdminConsoleLayout activeRole={activeRole} pageTitle={company?.name || 'Company Workspace'}>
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

export const SystemCompanyDetailsPage = SystemAdminCompanyDetailsPage;
