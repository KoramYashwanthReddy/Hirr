import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdminJobs } from '../../../system-admin/hooks/useSystemAdminJobs';
import {
  JobsHeaderSection,
  JobsListSection,
  SystemAdminFooterSection,
} from '../../../system-admin/sections';
import { JobStatsSection } from '../../../system-admin/components/jobs';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminJobsPageProps {
  activeRole?: string;
  basePath?: string;
}

export const SystemAdminJobsPage: React.FC<SystemAdminJobsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  basePath = '/system-admin/jobs',
}) => {
  const navigate = useNavigate();
  const {
    jobs,
    stats,
    isLoading,
    totalElements,
    totalPages,
    page,
    search,
    statusFilter,
    jobTypeFilter,
    setPage,
    setSearch,
    setStatusFilter,
    setJobTypeFilter,
    updateStatus,
    refresh,
  } = useSystemAdminJobs();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Job Requisitions">
      <main className={systemAdminStyles.main}>
        <JobsHeaderSection
          totalJobs={totalElements}
          isLoading={isLoading}
          onRefresh={refresh}
        />

        <JobStatsSection stats={stats} isLoading={isLoading} />

        <JobsListSection
          jobs={jobs}
          totalElements={totalElements}
          page={page}
          totalPages={totalPages}
          search={search}
          statusFilter={statusFilter}
          jobTypeFilter={jobTypeFilter}
          isLoading={isLoading}
          onSearchChange={setSearch}
          onStatusChange={setStatusFilter}
          onJobTypeChange={setJobTypeFilter}
          onPageChange={setPage}
          onSelectJob={(job) => navigate(`${basePath}/${job.id}`)}
          onUpdateStatus={updateStatus}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemJobsPage = SystemAdminJobsPage;
