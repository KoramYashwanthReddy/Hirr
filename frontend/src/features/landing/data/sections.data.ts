import type {
  AccountabilityStageItem,
  FeatureSectionContent,
  InterviewRoundItem,
  ScreeningMatrixItem,
} from '../types/landing.types';

export const JOB_DISCOVERY_CONTENT: FeatureSectionContent = {
  id: 'find-roles',
  stepNumber: '01',
  eyebrowLabel: 'VERIFIED JOB DISCOVERY',
  title: 'Filter out noise and apply to roles with upfront clarity.',
  description:
    'Stop scrolling through outdated listings and vague job descriptions. Search verified engineering and product roles with transparent compensation bands, exact tech stacks, and clear hiring timelines.',
  visualPosition: 'right',
  bullets: [
    {
      title: 'Verified Salary & Location Data:',
      description:
        'Every role displays verified compensation ranges and remote/hybrid policies before you apply.',
    },
    {
      title: 'Precision Stack Filtering:',
      description:
        'Filter opportunities directly by core languages, frameworks, seniority level, and role type.',
    },
    {
      title: 'Direct Company Applications:',
      description:
        'Submit your profile straight to the hiring team with zero third-party redirects.',
    },
  ],
};

export const LEGACY_BOARD_PAIN_POINTS: string[] = [
  '“Competitive salary” — hidden until final round interviews',
  'Outdated listings left open for 60+ days after hiring freezes',
  'Generic copy-pasted 15-tool wishlists with unclear focus',
  'Third-party recruiter redirects that harvest your resume',
];

export const APPLICATION_TRACKER_CONTENT: FeatureSectionContent = {
  id: 'application-tracker',
  stepNumber: '02',
  eyebrowLabel: 'REAL-TIME TRACKING',
  title: 'Track every application stage without the guesswork.',
  description:
    'Never wonder if your resume was seen or if a role has already been filled. Hirr tracks your live status across every step so you always know what happens next.',
  visualPosition: 'left',
  bullets: [
    {
      title: 'Live Stage-by-Stage Timeline:',
      description:
        'Watch your application move from initial review to technical rounds in real time.',
    },
    {
      title: 'Response Time Accountability:',
      description:
        'See average company response times and receive instant updates whenever statuses change.',
    },
    {
      title: 'Centralized Application History:',
      description:
        'Keep all your active applications, interview schedules, and notes organized in one place.',
    },
  ],
};

export const ACCOUNTABILITY_STAGES: AccountabilityStageItem[] = [
  {
    step: '01.',
    title: 'Application Submitted & Logged',
    badgeText: 'Instant • Timestamped',
    badgeTone: 'success',
    description:
      'Cryptographically timestamped receipt confirms direct delivery into the employer’s active pipeline.',
  },
  {
    step: '02.',
    title: 'Resume Reviewed by Lead',
    badgeText: '≤ 48h Review Window',
    badgeTone: 'accent',
    description:
      'Hiring team review status updates automatically the moment your application is opened and evaluated.',
  },
  {
    step: '03.',
    title: 'Technical Screening Scheduled',
    badgeText: 'Active Stage • Interviewing',
    badgeTone: 'accent',
    description:
      'Direct calendar scheduling links unlocked with full round visibility, prep checklists, and interviewer roles.',
    highlighted: true,
  },
  {
    step: '04.',
    title: 'Structured Decision & Offer',
    badgeText: 'Zero Ghosting Guarantee',
    badgeTone: 'neutral',
    description:
      'Every candidate receives a clear decision notification or structured offer breakdown—never silence.',
  },
];

export const RESUME_OPTIMIZATION_CONTENT: FeatureSectionContent = {
  id: 'resume-tools',
  stepNumber: '03',
  eyebrowLabel: 'RESUME OPTIMIZATION',
  title: 'Ensure your resume passes screening before you hit submit.',
  description:
    'Format issues and missing core keywords shouldn’t cost you an interview. Validate your resume structure and match your experience against role requirements in seconds.',
  visualPosition: 'right',
  bullets: [
    {
      title: 'Clean Parsing Verification:',
      description:
        'Confirm that your layout, section headers, and experience blocks read cleanly across standard ATS parsers.',
    },
    {
      title: 'Role Alignment Checklist:',
      description:
        'Spot missing technical skills or required domain experience for the exact role you are targeting.',
    },
    {
      title: 'Version Management:',
      description:
        'Maintain tailored resume versions for backend, full-stack, or product engineering tracks effortlessly.',
    },
  ],
};

export const SCREENING_MATRIX_ITEMS: ScreeningMatrixItem[] = [
  {
    index: '1',
    title: 'Structural ATS Parser Syntax',
    badgeText: '100% PARSABLE',
    badgeTone: 'success',
    description:
      'Validated section headers, chronological date formatting, and zero multi-column table traps across standard parser schemas.',
    progressPercent: 100,
  },
  {
    index: '2',
    title: 'Technical Stack Density',
    badgeText: '94% ALIGNMENT',
    badgeTone: 'accent',
    description:
      'Core skills verified against target requisition: Java 21, Spring Boot, PostgreSQL, Redis caching, and REST API design.',
    progressPercent: 94,
  },
  {
    index: '3',
    title: 'Impact & Metrics Audit',
    badgeText: 'STRONG SIGNAL',
    badgeTone: 'primary',
    description:
      '5 of 6 experience blocks include quantified latency, throughput, or reliability outcomes mapped to senior engineering rubrics.',
    progressPercent: 88,
  },
];

export const INTERVIEW_READINESS_CONTENT: FeatureSectionContent = {
  id: 'interview-prep',
  stepNumber: '04',
  eyebrowLabel: 'INTERVIEW READINESS',
  title: 'Walk into every interview knowing the exact format.',
  description:
    'Replace last-minute scrambling with structured preparation. Access round-by-round breakdowns, core technical checklists, and company-specific interview expectations.',
  visualPosition: 'left',
  bullets: [
    {
      title: 'Round-by-Round Breakdowns:',
      description:
        'Know whether to expect DSA problem-solving, system architecture, or live code review ahead of time.',
    },
    {
      title: 'Focused Prep Checklists:',
      description:
        'Track your readiness across data structures, database design, and behavioral topics.',
    },
    {
      title: 'Interview Notes & Takeaways:',
      description:
        'Log feedback and reflections right after each round to improve continuously.',
    },
  ],
};

export const INTERVIEW_ROUNDS: InterviewRoundItem[] = [
  {
    code: 'R1:',
    title: 'Live Coding & Concurrency',
    badgeText: '45 Min • Completed',
    badgeTone: 'success',
    description:
      'Focus areas: Thread-safe data structures, rate-limiting algorithms, and clean API contracts.',
    tags: ['Arrays & Hashing', 'Concurrency', 'API Design', 'JUnit 5'],
  },
  {
    code: 'R2:',
    title: 'Distributed Systems Architecture',
    badgeText: '60 Min • Up Next',
    badgeTone: 'accent',
    description:
      'Focus areas: Designing multi-tenant databases, transactional outbox workflows, and Redis cache invalidation.',
    rubricTitle: 'Core Evaluation Rubric',
    rubricDescription:
      'Demonstrate fault-tolerant schema design, N+1 prevention, and clear trade-off articulation.',
    highlighted: true,
  },
  {
    code: 'R3:',
    title: 'Engineering Culture & System Ownership',
    badgeText: '45 Min • Final Round',
    badgeTone: 'neutral',
    description:
      'Focus areas: Incident post-mortems, cross-team technical alignment, and production operational readiness.',
  },
];
