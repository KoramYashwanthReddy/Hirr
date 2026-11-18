export interface OrganizationStatItem {
  value: string;
  label: string;
  subtext: string;
  accent?: boolean;
}

export interface OrganizationPillarItem {
  number: string;
  category: string;
  title: string;
  description: string;
  metric: string;
}

export interface OrganizationFeatureItem {
  id: string;
  badge: string;
  title: string;
  description: string;
  capabilities: string[];
  tag: string;
}

export interface OrganizationStepItem {
  step: string;
  title: string;
  description: string;
  deliverables: string[];
}

export interface ComparisonRowItem {
  feature: string;
  legacyAts: string;
  hirrPlatform: string;
}

export const ORGANIZATION_HERO_STATS: OrganizationStatItem[] = [
  {
    value: '45%',
    label: 'FASTER TIME-TO-HIRE',
    subtext: 'Accelerated requisition cycles from opening to offer accept',
    accent: true,
  },
  {
    value: '3.2x',
    label: 'FEEDBACK TURNAROUND',
    subtext: 'Standardized scorecards completed within 2h of panel debrief',
  },
  {
    value: '100%',
    label: 'SOC 2 & AUDIT READY',
    subtext: 'Immutable timestamped logs for all candidate reviews & decisions',
    accent: true,
  },
  {
    value: '0',
    label: 'SPREADSHEETS REQUIRED',
    subtext: 'Unified hiring pipeline across recruiters, interviewers & leadership',
  },
];

export const ORGANIZATION_KEY_PILLARS: OrganizationPillarItem[] = [
  {
    number: '01',
    category: 'GOVERNANCE',
    title: 'Multi-Role Team Seats (RBAC)',
    description:
      'Granular permissions for Company Owners, Admins, Recruiters, Hiring Managers, and Interviewers with strict tenant isolation.',
    metric: '5 Role Tiers',
  },
  {
    number: '02',
    category: 'EVALUATION',
    title: 'Structured Rubric Scorecards',
    description:
      'Standardize interview evaluations with objective rubrics, weighted competencies, and blind feedback collection to minimize cognitive bias.',
    metric: 'Anti-Bias Rubrics',
  },
  {
    number: '03',
    category: 'BRAND TRUST',
    title: 'Verified Corporate Identity',
    description:
      'Domain validation and automated company legitimacy checks to build candidate trust, attract top performers, and prevent fraud.',
    metric: 'Verified Employer Badge',
  },
  {
    number: '04',
    category: 'PIPELINE',
    title: 'Collaborative Kanban Workspaces',
    description:
      'Real-time stage transitions with automated candidate notifications, eliminating candidate drop-off and communication black holes.',
    metric: 'Zero-Ghosting SLAs',
  },
];

export const ORGANIZATION_FEATURES: OrganizationFeatureItem[] = [
  {
    id: 'verified-sourcing',
    badge: 'TALENT DISCOVERY',
    title: 'Pre-Verified Candidate Pipeline',
    description:
      'Source high-intent software engineers, product leaders, and design talent with upfront verified skills, work history, and compensation expectations.',
    capabilities: [
      'Instant candidate qualification verification',
      'Direct messaging with responsive talent pool',
      'Transparent salary and notice-period expectations',
    ],
    tag: 'Talent Pool',
  },
  {
    id: 'structured-scorecards',
    badge: 'OBJECTIVE EVALUATION',
    title: 'Rubric-Driven Interview Scorecards',
    description:
      'Replace subjective gut feelings with standardized evaluation scorecards. Define required competencies and collect blind ratings before panel syncs.',
    capabilities: [
      'Custom rubric templates for technical & behavioral rounds',
      'Blind rating submission to prevent interviewer anchoring',
      'Automated candidate scorecard aggregation & debrief logs',
    ],
    tag: 'Anti-Bias',
  },
  {
    id: 'multi-role-rbac',
    badge: 'TEAM GOVERNANCE',
    title: 'Role-Based Team Workspaces (RBAC)',
    description:
      'Keep sensitive executive compensation and requisitions safe. Configure role-based access for Owners, Admins, Recruiters, Managers, and Interviewers.',
    capabilities: [
      'Granular requisition and salary band access controls',
      'Interviewer-only access restricted to assigned candidates',
      'Multi-company switching for parent orgs & talent agencies',
    ],
    tag: 'Enterprise RBAC',
  },
  {
    id: 'automated-scheduling',
    badge: 'VELOCITY',
    title: 'Automated Interview Scheduling & Calendar Sync',
    description:
      'Eliminate the back-and-forth email scheduling nightmare. Sync interview panel availability with Google Calendar and Microsoft 365 automatically.',
    capabilities: [
      'Multi-interviewer calendar coordination',
      'Self-serve candidate time selection with buffer zones',
      'Automated calendar invites and video meeting link generation',
    ],
    tag: 'Calendar Sync',
  },
  {
    id: 'collaborative-decision-room',
    badge: 'CONSENSUS',
    title: 'Consensus Decision Room & Offer Approvals',
    description:
      'Bring all stakeholders into a unified deliberation hub. Review scorecard aggregates, resolve rating disparities, and route offers through multi-tier approvals.',
    capabilities: [
      'Weighted hiring consensus calculations',
      'Requisition budget and headcount verification',
      'Automated multi-level offer letter sign-off chain',
    ],
    tag: 'Offer Workflow',
  },
  {
    id: 'enterprise-security',
    badge: 'COMPLIANCE',
    title: 'SOC 2 Type II & Tenant-Isolated Data',
    description:
      'Engineered for security-conscious enterprises. PostgreSQL row-level isolation, encrypted candidate records, and immutable audit trails.',
    capabilities: [
      'Tenant isolation with strict X-Company-ID boundary enforcement',
      'Complete audit trail of all candidate profile views and downloads',
      'GDPR, CCPA, and India DPDPA statutory data compliance',
    ],
    tag: 'SOC 2 Ready',
  },
];

export const ORGANIZATION_ONBOARDING_STEPS: OrganizationStepItem[] = [
  {
    step: 'STEP 01',
    title: 'Create & Verify Workspace',
    description:
      'Register your company profile in under 2 minutes. Automated domain matching validates corporate ownership immediately.',
    deliverables: [
      'Custom branded employer URL',
      'Verified corporate badge',
      'Primary administrator account',
    ],
  },
  {
    step: 'STEP 02',
    title: 'Invite Hiring Team & Set Roles',
    description:
      'Add recruiters, hiring managers, and interviewers. Assign granular permissions so everyone sees exactly what they need.',
    deliverables: [
      'Role-based permissions assigned',
      'Team calendar sync linked',
      'Custom notification preferences',
    ],
  },
  {
    step: 'STEP 03',
    title: 'Deploy Requisitions & Rubrics',
    description:
      'Publish job requisitions with upfront compensation bands and assign standardized evaluation rubrics for each stage.',
    deliverables: [
      'Transparent job postings live',
      'Round-by-round scorecards created',
      'Automated candidate status rules configured',
    ],
  },
  {
    step: 'STEP 04',
    title: 'Review, Interview & Hire',
    description:
      'Evaluate incoming verified candidates, run panel interviews with structured scorecards, and extend approved offers quickly.',
    deliverables: [
      'Real-time candidate progression',
      'Consensus panel debriefs',
      'Signed offers with audit trail',
    ],
  },
];

export const COMPARISON_ROWS: ComparisonRowItem[] = [
  {
    feature: 'Candidate Pipeline Visibility',
    legacyAts: 'Chaotic email threads & outdated spreadsheets',
    hirrPlatform: 'Real-time collaborative Kanban with instant status sync',
  },
  {
    feature: 'Interviewer Evaluations',
    legacyAts: 'Unstructured notes subject to halo effect & bias',
    hirrPlatform: 'Objective rubric scorecards with blind rating submissions',
  },
  {
    feature: 'Candidate Transparency',
    legacyAts: 'Opaque application black hole with zero candidate updates',
    hirrPlatform: 'Full candidate milestone tracking; SLA response alarms',
  },
  {
    feature: 'Security & Access Control',
    legacyAts: 'Generic shared logins or clumsy license tiers',
    hirrPlatform: 'Enterprise RBAC, tenant isolation & immutable audit logs',
  },
];
