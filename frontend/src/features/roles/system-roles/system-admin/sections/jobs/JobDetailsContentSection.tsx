import React from 'react';
import { SystemAdminJobItem, JobApplicationItem } from '../../types/system-admin.types';
import { JobDetailTab } from '../../hooks/useJobDetail';
import {
  JobDetailOverviewTab,
  JobDetailApplicationsTab,
  JobDetailGovernanceTab,
} from '../../components/jobs';

export interface JobDetailsContentSectionProps {
  job: SystemAdminJobItem;
  applications: JobApplicationItem[];
  activeTab: JobDetailTab;
  isLoading: boolean;
  isUpdating: boolean;
  onUpdateStatus: (status: string, reason?: string) => Promise<boolean>;
}

export const JobDetailsContentSection: React.FC<JobDetailsContentSectionProps> = ({
  job,
  applications,
  activeTab,
  isLoading,
  isUpdating,
  onUpdateStatus,
}) => {
  if (isLoading) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
        <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
        <span>Loading requisition specifications &amp; applicants...</span>
      </div>
    );
  }

  return (
    <div className="pt-1">
      {activeTab === 'overview' && <JobDetailOverviewTab job={job} />}
      {activeTab === 'applications' && (
        <JobDetailApplicationsTab applications={applications} jobTitle={job.title} />
      )}
      {activeTab === 'governance' && (
        <JobDetailGovernanceTab
          job={job}
          isUpdating={isUpdating}
          onUpdateStatus={onUpdateStatus}
        />
      )}
    </div>
  );
};
