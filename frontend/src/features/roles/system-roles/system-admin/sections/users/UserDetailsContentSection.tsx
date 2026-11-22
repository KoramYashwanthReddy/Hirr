import React from 'react';
import {
  UserDetailData,
  UserJobPostingItem,
  UserJobApplicationItem,
  UserActivityLogItem,
} from '../../types/system-admin.types';
import {
  UserDetailProfileTab,
  UserDetailJobsTab,
  UserDetailApplicationsTab,
  UserDetailActivityTab,
  UserDetailAdminTab,
} from '../../components/users/modal';

export interface UserDetailsContentSectionProps {
  detail: UserDetailData | null;
  jobs: UserJobPostingItem[];
  applications: UserJobApplicationItem[];
  activity: UserActivityLogItem[];
  activeTab: 'profile' | 'jobs' | 'applications' | 'activity' | 'admin';
  isLoading: boolean;
  isUpdatingStatus: boolean;
  onToggleStatus: () => void;
}

export const UserDetailsContentSection: React.FC<UserDetailsContentSectionProps> = ({
  detail,
  jobs,
  applications,
  activity,
  activeTab,
  isLoading,
  isUpdatingStatus,
  onToggleStatus,
}) => {
  if (isLoading && !detail) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
        <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
        <span>Loading complete user profile and activity records...</span>
      </div>
    );
  }

  if (!detail) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-rose-500">
        Failed to load user profile from platform API.
      </div>
    );
  }

  return (
    <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-6 sm:p-8">
      {activeTab === 'profile' && <UserDetailProfileTab detail={detail} />}
      {activeTab === 'jobs' && <UserDetailJobsTab jobs={jobs} userRole={detail.role} />}
      {activeTab === 'applications' && <UserDetailApplicationsTab applications={applications} userRole={detail.role} />}
      {activeTab === 'activity' && <UserDetailActivityTab activity={activity} />}
      {activeTab === 'admin' && (
        <UserDetailAdminTab
          detail={detail}
          isUpdatingStatus={isUpdatingStatus}
          onToggleStatus={onToggleStatus}
        />
      )}
    </div>
  );
};
