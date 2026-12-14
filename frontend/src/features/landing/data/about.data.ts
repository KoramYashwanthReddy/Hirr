export interface AboutPrinciple {
  id: string;
  title: string;
  description: string;
  accent: 'pro' | 'success' | 'warning' | 'indigo';
}

export interface AboutMetric {
  label: string;
  value: string;
}

export const ABOUT_METRICS: AboutMetric[] = [
  { label: 'Platform Availability', value: '99.9%' },
  { label: 'Core Stack', value: 'Java 21 / Spring 4' },
  { label: 'Candidate Data Policy', value: 'Zero Resale' },
  { label: 'Pipeline Visibility', value: 'Real-Time' },
];

export const ABOUT_MISSION_PARAGRAPHS: string[] = [
  'We believe job seekers deserve the same high-caliber analytical tooling, automation, and pipeline intelligence that enterprise sales teams and recruitment agencies take for granted.',
  'At the same time, growing organizations need a streamlined, modern collaborative workspace that replaces clunky legacy ATS software with structured scorecards, verified company branding, and seamless candidate communication. HirrApp unites both sides in one high-integrity ecosystem.',
];

export const ABOUT_PRINCIPLES: AboutPrinciple[] = [
  {
    id: 'precision-clarity',
    title: 'Precision & Clarity',
    description:
      'We eliminate the ambiguity of the recruitment funnel by providing clear status visibility, response metrics, and honest timelines.',
    accent: 'pro',
  },
  {
    id: 'privacy-sovereignty',
    title: 'Privacy & Data Sovereignty',
    description:
      'Your career data, resumes, notes, and compensation details belong to you. We never sell personal data or monetize private job search activity.',
    accent: 'success',
  },
  {
    id: 'enterprise-reliability',
    title: 'Enterprise Reliability',
    description:
      'Built on a modern microservices architecture with Spring Boot 4, Redis caching, and resilient database replication for 99.9% platform availability.',
    accent: 'warning',
  },
  {
    id: 'collaborative-hiring',
    title: 'Collaborative Hiring',
    description:
      'Bridging the divide between top-tier candidates and hiring teams through structured evaluation scorecards and transparent communication.',
    accent: 'indigo',
  },
];
