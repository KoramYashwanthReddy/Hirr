import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { INTERVIEWER_NAV_GROUPS } from '../../common/data/company-role-navs.data';
import { InterviewerDashboardSection, InterviewerInterviewsSection } from '../sections/InterviewerDashboardSection';
import { InterviewerSecondarySection, InterviewerSecondaryView } from '../sections/InterviewerSecondarySection';

export type InterviewerView = 'dashboard' | 'interviews' | 'interview-details' | 'calendar' | InterviewerSecondaryView;

const TITLES: Record<InterviewerView, string> = {
  dashboard: 'Interviewer Dashboard',
  interviews: 'My Interviews',
  'interview-details': 'Interview Details',
  calendar: 'Interview Calendar',
  evaluations: 'Evaluations',
  'evaluation-form': 'Evaluation Form',
  candidates: 'Candidates',
  'candidate-profile': 'Candidate Profile',
  notifications: 'Notifications',
  profile: 'Profile',
  settings: 'Settings',
};

export const InterviewerWorkspacePage: React.FC<{ view: InterviewerView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={TITLES[view]} roleLabel="Interviewer" navGroups={INTERVIEWER_NAV_GROUPS}>
    {view === 'dashboard' && <InterviewerDashboardSection />}
    {(view === 'interviews' || view === 'interview-details' || view === 'calendar') && (
      <InterviewerInterviewsSection view={view} />
    )}
    {view !== 'dashboard' && view !== 'interviews' && view !== 'interview-details' && view !== 'calendar' && (
      <InterviewerSecondarySection view={view} />
    )}
  </CompanyRoleLayout>
);
