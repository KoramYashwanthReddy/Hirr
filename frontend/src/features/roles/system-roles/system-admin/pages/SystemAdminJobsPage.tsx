import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useSystemAdminJobs } from '../hooks/useSystemAdminJobs';
import {
  JobsHeaderSection,
  JobsListSection,
  SystemAdminFooterSection,
} from '../sections';
import { JobStatsSection } from '../components/jobs';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminJobsPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Job Requisitions">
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
          onSelectJob={(job) => navigate(`/system-admin/jobs/${job.id}`)}
          onUpdateStatus={updateStatus}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
