import React from 'react';
import {
  CompanyDetailData,
  CompanyTeamMemberItem,
  CompanyJobItem,
  CompanyApplicationItem,
  CompanyActivityItem,
} from '../../types/system-admin.types';
import { CompanyModalTab } from '../../hooks/useCompanyDetail';
import {
  CompanyDetailOverviewTab,
  CompanyDetailTeamTab,
  CompanyDetailJobsTab,
  CompanyDetailApplicationsTab,
  CompanyDetailActivityTab,
  CompanyDetailGovernanceTab,
} from '../../components/companies/modal';

export interface CompanyDetailsContentSectionProps {
  company: CompanyDetailData | null;
  team: CompanyTeamMemberItem[];
  jobs: CompanyJobItem[];
  applications: CompanyApplicationItem[];
  activity: CompanyActivityItem[];
  activeTab: CompanyModalTab;
  isLoading: boolean;
  isUpdating: boolean;
  onUpdateStatus: (status: string) => void;
  onToggleVerification: () => void;
}

export const CompanyDetailsContentSection: React.FC<CompanyDetailsContentSectionProps> = ({
  company,
  team,
  jobs,
  applications,
  activity,
  activeTab,
  isLoading,
  isUpdating,
  onUpdateStatus,
  onToggleVerification,
}) => {
  if (isLoading && !company) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
        <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
        <span>Loading complete company workspace and governance profile...</span>
      </div>
    );
  }

  if (!company) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-rose-500">
        Failed to load company workspace from platform API.
      </div>
    );
  }

  return (
    <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-6 sm:p-8">
      {activeTab === 'overview' && <CompanyDetailOverviewTab company={company} />}
      {activeTab === 'team' && <CompanyDetailTeamTab team={team} />}
      {activeTab === 'jobs' && <CompanyDetailJobsTab jobs={jobs} />}
      {activeTab === 'applications' && <CompanyDetailApplicationsTab applications={applications} />}
      {activeTab === 'activity' && <CompanyDetailActivityTab activity={activity} />}
      {activeTab === 'governance' && (
        <CompanyDetailGovernanceTab
          company={company}
          isUpdating={isUpdating}
          onUpdateStatus={onUpdateStatus}
          onToggleVerification={onToggleVerification}
        />
      )}
    </div>
  );
};
