import { LegalSectionItem } from '../types/landing.types';

export const PRIVACY_SECTIONS_PART1: LegalSectionItem[] = [
  {
    id: 'controller-processor-scope',
    title: '1. Corporate Scope & Controller vs. Processor Roles',
    badge: 'GDPR Art. 4 & 28 / CCPA',
    content: [
      'Hirr Technologies, Inc. operates an enterprise hiring and career infrastructure platform. Depending on your relationship with the Platform, our legal obligations adjust accordingly:',
    ],
    subsections: [
      {
        title: 'Individual Candidate Accounts (Data Controller)',
        paragraphs: [
          'When you create a personal candidate profile, upload a CV, or monitor job applications independently, Hirr acts as the Data Controller responsible for your personal information.',
        ],
        listItems: [
          'Identity data (name, email, phone number, location).',
          'Professional credentials (employment history, education, skills, portfolio links).',
          'Consent records and application preferences.',
        ],
      },
      {
        title: 'Enterprise & Employer Accounts (Data Processor)',
        paragraphs: [
          'When candidates submit applications directly to enterprise employer workspaces (LLCs, Corporations, Recruitment Agencies), the employer acts as the primary Data Controller. Hirr processes candidate telemetry and evaluation scores strictly as a Data Processor under our enterprise Data Processing Addendum (DPA).',
        ],
      },
    ],
    regulatoryReferences: ['EU GDPR Art. 4(7), 4(8)', 'California CPRA § 1798.140'],
  },
  {
    id: 'data-collection-categories',
    title: '2. Information We Collect & Lawful Basis',
    badge: 'GDPR Art. 6 / DPDPA 2023',
    content: [
      'We process personal and organizational data only where sanctioned by valid legal bases: contractual necessity (Art. 6(1)(b)), legitimate business interests (Art. 6(1)(f)), legal obligation (Art. 6(1)(c)), or explicit user consent (Art. 6(1)(a)).',
    ],
    subsections: [
      {
        title: 'Information Categories Collected',
        paragraphs: ['Our collection is strictly bound to hiring operations:'],
        listItems: [
          'Account & Auth Data: Verified email, password hash (Argon2id/BCrypt), multi-factor 2FA credentials, and SSO tokens.',
          'Recruitment Pipeline Data: Interview stages, assessment scorecards, feedback notes, and salary benchmarks.',
          'Encrypted Document Vault: Resumes, portfolios, cover letters, and corporate employer verification documents.',
          'Technical Audit Trails: W3C trace IDs, IP addresses, session identifiers, and tenant-scoped operational logs.',
        ],
      },
      {
        title: 'Zero Data Brokerage Guarantee',
        paragraphs: [
          'Hirr never sells, rents, monetizes, or trades personal candidate profiles or employer hiring records to data brokers, ad networks, or credit bureaus.',
        ],
      },
    ],
  },
];
