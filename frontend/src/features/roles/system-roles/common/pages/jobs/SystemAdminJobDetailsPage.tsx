import React from 'react';
import { useParams } from 'react-router-dom';
import { useJobDetail } from '../../../system-admin/hooks/useJobDetail';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import {
  JobDetailsHeaderSection,
  JobDetailsContentSection,
  SystemAdminFooterSection,
} from '../../../system-admin/sections';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminJobDetailsPageProps {
  activeRole?: string;
  basePath?: string;
}

export const SystemAdminJobDetailsPage: React.FC<SystemAdminJobDetailsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  basePath = '/system-admin/jobs',
}) => {
  const { id } = useParams<{ id: string }>();
  const {
    job,
    company,
    applications,
    activityLogs,
    activeTab,
    isLoading,
    isUpdating,
    error,
    setActiveTab,
    updateStatus,
    refresh,
  } = useJobDetail(id);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle={job ? job.title : 'Job Requisition'}>
      <main className={systemAdminStyles.main}>
        <JobDetailsHeaderSection
          job={job}
          jobId={id || ''}
          activeTab={activeTab}
          applicationsCount={applications.length}
          activityCount={activityLogs.length}
          isLoading={isLoading}
          basePath={basePath}
          onTabChange={setActiveTab}
          onRefresh={refresh}
        />

        {error || (!isLoading && !job) ? (
          <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-rose-500">
            {error || 'Job requisition not found in platform directory.'}
          </div>
        ) : (
          job && (
            <JobDetailsContentSection
              job={job}
              company={company}
              applications={applications}
              activityLogs={activityLogs}
              activeTab={activeTab}
              isLoading={isLoading}
              isUpdating={isUpdating}
              onUpdateStatus={updateStatus}
            />
          )
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemJobDetailsPage = SystemAdminJobDetailsPage;
