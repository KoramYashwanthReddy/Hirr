export interface CareerPerk {
  id: string;
  title: string;
  description: string;
  accent: 'error' | 'warning' | 'pro';
}

export type CareerDepartment = 'All' | 'Engineering' | 'Infrastructure' | 'Product';

export interface CareerOpening {
  id: string;
  title: string;
  team: string;
  department: Exclude<CareerDepartment, 'All'>;
  location: string;
  type: string;
  experience: string;
}

export const CAREERS_DEPARTMENTS: CareerDepartment[] = [
  'All',
  'Engineering',
  'Infrastructure',
  'Product',
];

export const CAREERS_PERKS: CareerPerk[] = [
  {
    id: 'healthcare',
    title: 'Comprehensive Healthcare',
    description:
      '100% paid medical, dental, and vision coverage for employees and dependents from day one.',
    accent: 'error',
  },
  {
    id: 'remote-first',
    title: 'Flexible Remote-First',
    description:
      'Work from where you are most productive with dedicated home-office equipment stipends.',
    accent: 'warning',
  },
  {
    id: 'equity-salary',
    title: 'Competitive Equity & Salary',
    description:
      'Top 10th percentile compensation packages paired with meaningful long-term equity ownership.',
    accent: 'pro',
  },
];

export const CAREERS_OPENINGS: CareerOpening[] = [
  {
    id: 'senior-distributed-backend',
    title: 'Senior Distributed Backend Engineer (Java 21 / Spring Boot)',
    team: 'Platform Core',
    department: 'Engineering',
    location: 'San Francisco, CA / Remote',
    type: 'Full-time',
    experience: '5+ yrs',
  },
  {
    id: 'staff-frontend-architect',
    title: 'Staff Frontend Architect (React / TypeScript)',
    team: 'Design Systems & App Engine',
    department: 'Engineering',
    location: 'New York, NY / Remote',
    type: 'Full-time',
    experience: '7+ yrs',
  },
  {
    id: 'senior-devops-sre',
    title: 'Senior DevOps / SRE Infrastructure Engineer',
    team: 'Site Reliability',
    department: 'Infrastructure',
    location: 'Remote (US/EU)',
    type: 'Full-time',
    experience: '5+ yrs',
  },
  {
    id: 'principal-pm-ats',
    title: 'Principal Product Manager — ATS & Integrations',
    team: 'Enterprise Product',
    department: 'Product',
    location: 'San Francisco, CA / Remote',
    type: 'Full-time',
    experience: '8+ yrs',
  },
];
