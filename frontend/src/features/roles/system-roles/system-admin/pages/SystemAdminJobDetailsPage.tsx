import React from 'react';
import { useParams } from 'react-router-dom';
import { useJobDetail } from '../hooks/useJobDetail';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import {
  JobDetailsHeaderSection,
  JobDetailsContentSection,
  SystemAdminFooterSection,
} from '../sections';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminJobDetailsPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const {
    job,
    applications,
    activeTab,
    isLoading,
    isUpdating,
    error,
    setActiveTab,
    updateStatus,
    refresh,
  } = useJobDetail(id);

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle={job ? job.title : 'Job Requisition'}>
      <main className={systemAdminStyles.main}>
        <JobDetailsHeaderSection
          job={job}
          jobId={id || ''}
          activeTab={activeTab}
          applicationsCount={applications.length}
          isLoading={isLoading}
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
              applications={applications}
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
