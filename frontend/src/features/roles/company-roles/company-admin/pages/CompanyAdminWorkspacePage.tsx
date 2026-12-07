import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { COMPANY_ADMIN_NAV_GROUPS } from '../../common/data/company-role-navs.data';
import { CompanyAdminDashboardSection } from '../sections/CompanyAdminDashboardSection';
import { CompanyAdminRecruitmentSection, CompanyAdminRecruitmentView } from '../sections/CompanyAdminRecruitmentSection';
import { CompanyAdminGovernanceSection, CompanyAdminGovView } from '../sections/CompanyAdminGovernanceSection';

export type CompanyAdminView = 'dashboard' | CompanyAdminRecruitmentView | CompanyAdminGovView;

const TITLES: Record<CompanyAdminView, string> = {
  dashboard: 'Company Admin Dashboard',
  jobs: 'Company Jobs',
  applications: 'Applications',
  pipeline: 'Hiring Pipeline',
  interviews: 'Interviews',
  calendar: 'Interview Calendar',
  team: 'Team & Invitations',
  audit: 'Audit Logs',
  intelligence: 'Talent Intelligence',
  reports: 'Reports & Analytics',
  profile: 'Company Profile',
  settings: 'Profile Settings',
};

export const CompanyAdminWorkspacePage: React.FC<{ view: CompanyAdminView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={TITLES[view]} roleLabel="Company Admin" navGroups={COMPANY_ADMIN_NAV_GROUPS}>
    {view === 'dashboard' && <CompanyAdminDashboardSection />}
    {(view === 'jobs' || view === 'applications' || view === 'pipeline' || view === 'interviews' || view === 'calendar') && (
      <CompanyAdminRecruitmentSection view={view} />
    )}
    {(view === 'team' || view === 'audit' || view === 'intelligence' || view === 'reports' || view === 'profile' || view === 'settings') && (
      <CompanyAdminGovernanceSection view={view} />
    )}
  </CompanyRoleLayout>
);
