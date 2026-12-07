import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerJobsSection } from '../sections/OwnerJobsSection';
import { OwnerRecruitmentSection, RecruitmentView } from '../sections/OwnerRecruitmentSection';
import { RECRUITMENT_VIEW_TITLES } from '../data/owner-workspace.data';

export const OwnerRecruitmentPage: React.FC<{ view: RecruitmentView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={RECRUITMENT_VIEW_TITLES[view]}>
    {view === 'jobs' ? <OwnerJobsSection /> : <OwnerRecruitmentSection view={view} />}
  </CompanyRoleLayout>
);
