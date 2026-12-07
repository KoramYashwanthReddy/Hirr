import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { HIRING_MANAGER_NAV_GROUPS } from '../../common/data/company-role-navs.data';
import { HiringManagerDashboardSection, HiringManagerRequisitionsSection } from '../sections/HiringManagerSections';
import { HiringManagerSecondarySection, HiringManagerSecondaryView } from '../sections/HiringManagerSecondarySection';

export type HiringManagerView = 'dashboard' | 'jobs' | HiringManagerSecondaryView;

const TITLES: Record<HiringManagerView, string> = {
  dashboard: 'Hiring Manager Dashboard',
  jobs: 'Jobs & Requisitions',
  candidates: 'Candidates',
  decisions: 'Hiring Decisions',
  interviews: 'Interviews',
  calendar: 'Interview Calendar',
  reports: 'Hiring Reports',
  notifications: 'Notifications',
  support: 'Support',
  profile: 'Profile',
  settings: 'Settings',
};

export const HiringManagerWorkspacePage: React.FC<{ view: HiringManagerView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={TITLES[view]} roleLabel="Hiring Manager" navGroups={HIRING_MANAGER_NAV_GROUPS}>
    {view === 'dashboard' && <HiringManagerDashboardSection />}
    {view === 'jobs' && <HiringManagerRequisitionsSection />}
    {view !== 'dashboard' && view !== 'jobs' && <HiringManagerSecondarySection view={view} />}
  </CompanyRoleLayout>
);
