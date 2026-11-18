import type { HeroStatItem, TransparencyPillarItem } from '../types/landing.types';

export const HERO_STATS: HeroStatItem[] = [
  {
    value: '0',
    label: 'UNVERIFIED JOB LISTINGS',
    subtext: '100% Direct-to-ATS',
    accentSubtext: true,
  },
  {
    value: '100%',
    label: 'UPFRONT SALARY DATA',
    subtext: 'Verified Base Ranges',
    accentSubtext: false,
  },
  {
    value: '≤ 48h',
    label: 'RESPONSE SLA GOAL',
    subtext: 'Tracked & Benchmarked',
    accentSubtext: true,
  },
  {
    value: 'Direct',
    label: 'EMPLOYER PIPELINES',
    subtext: 'Zero Third-Party Spam',
    accentSubtext: false,
  },
];

export const TRANSPARENCY_PILLARS: TransparencyPillarItem[] = [
  {
    number: '01',
    category: 'DISCOVERY',
    title: 'Upfront Role Clarity',
    description:
      'Full compensation bands, exact tech stacks, and hiring timelines published before you ever click apply.',
    footerMetric: '0% Ambiguous Listings',
  },
  {
    number: '02',
    category: 'TRANSPARENCY',
    title: 'Live Status Tracking',
    description:
      'Real-time visibility as your application moves from review to screening without vanishing into a black hole.',
    footerMetric: 'Real-Time Stage Updates',
  },
  {
    number: '03',
    category: 'READINESS',
    title: 'ATS & Skill Alignment',
    description:
      'Pre-submit resume validation checks your formatting and core technical skills against role requirements.',
    footerMetric: 'Instant Format Verification',
  },
  {
    number: '04',
    category: 'PREPARATION',
    title: 'Structured Interview Prep',
    description:
      'Access round-by-round interview formats, technical topic checklists, and post-round reflection logs.',
    footerMetric: 'Round-by-Round Blueprints',
  },
];
