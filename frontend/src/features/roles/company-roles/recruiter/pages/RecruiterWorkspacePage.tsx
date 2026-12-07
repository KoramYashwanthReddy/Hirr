import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { RECRUITER_NAV_GROUPS } from '../../common/data/company-role-navs.data';
import { RecruiterDashboardSection, RecruiterPipelineSection, RecruiterPipelineView } from '../sections/RecruiterPipelineSection';
import { RecruiterSecondarySection, RecruiterSecondaryView } from '../sections/RecruiterSecondarySection';

export type RecruiterView = 'dashboard' | RecruiterPipelineView | RecruiterSecondaryView;

const PIPELINE_VIEWS = new Set<string>(['jobs', 'job-details', 'applications', 'application-details', 'pipeline', 'candidates', 'candidate-profile', 'talent-pools', 'screening', 'calendar']);

const TITLES: Record<RecruiterView, string> = {
  dashboard: 'Recruiter Dashboard', jobs: 'Jobs', 'job-details': 'Job Details',
  applications: 'Applications', 'application-details': 'Application Details', pipeline: 'Hiring Pipeline',
  candidates: 'Candidates', 'candidate-profile': 'Candidate Profile', 'talent-pools': 'Talent Pools',
  screening: 'Screening', interviews: 'Interviews', 'interview-details': 'Interview Details',
  'interview-scheduling': 'Schedule Interview', calendar: 'Calendar', feedback: 'Interview Feedback',
  decisions: 'Hiring Decisions', offers: 'Offers', 'offer-details': 'Offer Details',
  calibration: 'Calibration', communications: 'Communications', referrals: 'Referrals',
  tasks: 'Recruiter Tasks', workflows: 'Workflows', analytics: 'Recruiter Analytics',
  notifications: 'Notifications', profile: 'Profile', settings: 'Settings',
};

export const RecruiterWorkspacePage: React.FC<{ view: RecruiterView }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={TITLES[view]} roleLabel="Recruiter" navGroups={RECRUITER_NAV_GROUPS}>
    {view === 'dashboard' && <RecruiterDashboardSection />}
    {PIPELINE_VIEWS.has(view) && <RecruiterPipelineSection view={view as RecruiterPipelineView} />}
    {view !== 'dashboard' && !PIPELINE_VIEWS.has(view) && <RecruiterSecondarySection view={view as RecruiterSecondaryView} />}
  </CompanyRoleLayout>
);
