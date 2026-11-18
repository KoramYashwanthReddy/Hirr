import { LegalSectionItem } from '../types/landing.types';

export const TERMS_SECTIONS_PART1: LegalSectionItem[] = [
  {
    id: 'acceptance-corporate-eligibility',
    title: '1. Agreement to Terms & Corporate Eligibility',
    badge: 'Enterprise B2B Agreement',
    content: [
      'These Terms of Service ("Terms") constitute a legally binding agreement between Hirr Technologies, Inc. ("Hirr", "we", "us") and the individual or business entity ("Customer", "you") accessing or utilizing the Hirr platform.',
    ],
    subsections: [
      {
        title: 'Authorized Corporate Entity Types',
        paragraphs: ['We license the Platform across several verified entity classes:'],
        listItems: [
          'Individual Candidates: Natural persons accessing personal workspaces to discover jobs and track career milestones.',
          'Small & Medium Businesses (SMBs): Registered business entities (LLCs, Corporations, Partnerships, Solopreneurs) conducting in-house recruiting.',
          'Enterprise & Multinational Corporations: Multi-subsidiary organizations operating high-volume talent pipelines under master service agreements.',
          'Recruitment & Staffing Agencies: Licensed third-party search firms representing corporate clients with agency-candidate disclosure warranties.',
          'Public Sector & Educational Institutions: Accredited non-profits and universities utilizing academic talent workspaces.',
        ],
      },
      {
        title: 'Signatory Authority',
        paragraphs: [
          'If you register an account on behalf of a corporation, you warrant that you possess full corporate power and legal authority to bind that entity to these Terms.',
        ],
      },
    ],
  },
  {
    id: 'tenancy-rbac-governance',
    title: '2. Multi-Tenancy, Role-Based Access & Account Security',
    badge: 'ISO 27001 Access Control',
    content: [
      'Hirr enforces strict multi-tenant boundaries at the software, cache, and database layers to prevent unauthorized cross-company visibility.',
    ],
    subsections: [
      {
        title: 'Role-Based Access Control (RBAC) Hierarchy',
        paragraphs: ['Each corporate workspace assigns members explicit authorities:'],
        listItems: [
          'Company Owner: Primary contract owner holding billing authority, audit log access, and workspace deletion rights.',
          'Company Admin: Workspace administrator managing hiring pipelines, integrations, and member permissions.',
          'Recruiter & Hiring Manager: Pipeline operators reviewing submissions, initiating stages, and scoring interviews.',
          'Interviewer: Limited evaluator submitting stage-specific rubric scores without access to broader candidate vaults.',
          'Candidate: Individual jobseeker retaining exclusive control over their personal credentials and privacy preferences.',
        ],
      },
      {
        title: 'Credential Security & Two-Factor Authentication (2FA)',
        paragraphs: [
          'Enterprise workspaces must enforce mandatory Two-Factor Authentication (2FA) or SAML 2.0 / OIDC corporate Single Sign-On (SSO). Accounts may not share login credentials across multiple individuals.',
        ],
      },
    ],
  },
  {
    id: 'commercial-billing-sla',
    title: '3. Commercial Terms, Billing Tiers & Enterprise SLA',
    badge: '99.9% Uptime Commitment',
    content: [
      'Subscription terms, fee structures, and service availability are governed by your selected platform tier:',
    ],
    subsections: [
      {
        title: 'Billing & Invoicing Governance',
        paragraphs: [
          'Paid subscriptions are billed in advance on a recurring monthly or annual basis. Enterprise contracts are eligible for Net-30 invoicing upon credit approval. All fees are exclusive of applicable national, state, or local taxes (VAT, GST, sales tax).',
        ],
      },
      {
        title: '99.9% Enterprise Service Level Agreement (SLA)',
        paragraphs: [
          'For Enterprise Tier customers, Hirr commits to 99.9% monthly platform availability, excluding scheduled maintenance windows announced at least 72 hours in advance. Failure to meet the SLA entitles the customer to proportional service credits against subsequent billing cycles.',
        ],
      },
    ],
  },
];
