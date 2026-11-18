import { LegalDocumentData } from '../types/landing.types';
import { TERMS_SECTIONS_PART1 } from './terms-content.data';
import { TERMS_SECTIONS_PART2 } from './terms-legal.data';

export const TERMS_DOCUMENT_DATA: LegalDocumentData = {
  documentType: 'terms',
  title: 'Enterprise Master Terms of Service & Commercial Agreement',
  eyebrow: 'COMMERCIAL LICENSING & GOVERNANCE',
  lastUpdated: 'November 2026',
  effectiveDate: 'November 17, 2026',
  jurisdictionSummary: [
    'Enforceable Commercial Master Agreement',
    'Equal Employment Opportunity (EEOC / Title VII / ADA)',
    'NYC Local Law 144 (AEDT Bias Audit Compliance)',
    'State of Delaware Governing Jurisdiction & AAA Arbitration',
    'Enterprise 99.9% Availability SLA Commitment',
  ],
  governanceHighlights: [
    {
      label: '100% Customer Data Ownership',
      description: 'You retain full and exclusive ownership of all uploaded candidate data and company pipelines.',
    },
    {
      label: 'Enterprise 99.9% SLA',
      description: 'Guaranteed uptime with contractual service credits for enterprise corporate subscriptions.',
    },
    {
      label: 'Multi-Tenant Security Invariants',
      description: 'Row-level company_id database isolation and mandatory 2FA/SSO credential controls.',
    },
    {
      label: 'Equal Opportunity Mandate',
      description: 'Zero tolerance for discriminatory hiring practices or fraudulent recruitment postings.',
    },
  ],
  corporateTiersCoverage: [
    {
      tier: 'Candidate / Personal',
      badge: 'Individual Jobseeker',
      description: 'Free candidate workspace for portfolio tracking, CV management, and interview monitoring.',
      keyCommitments: [
        'Zero cost personal workspace',
        'Direct data portability and deletion rights',
        'Candidate protection against recruitment fraud',
      ],
    },
    {
      tier: 'SMB & Startup Workspaces',
      badge: 'Commercial (LLC / Inc)',
      description: 'Self-serve monthly and annual plans for small businesses and growing talent teams.',
      keyCommitments: [
        'Credit card and standard automated invoicing',
        'Role-based access control for hiring teams',
        'Standard 30-day cancellation flexibility',
      ],
    },
    {
      tier: 'Enterprise & Multinational',
      badge: 'Fortune 500 & Global B2B',
      description: 'Custom corporate contracts, dedicated customer success manager, custom SLA, and Net-30 invoicing.',
      keyCommitments: [
        'Contractual 99.9% Uptime SLA with credits',
        'Mutual intellectual property indemnification',
        'Corporate SAML 2.0 / OIDC SSO enforcement',
      ],
    },
  ],
  sections: [...TERMS_SECTIONS_PART1, ...TERMS_SECTIONS_PART2],
  contactDesk: {
    title: 'Corporate Legal Affairs & Contract Governance Desk',
    role: 'Office of the General Counsel',
    email: 'legal@hyrrapp.com',
    address: 'Hirr Technologies, Inc., 100 Montgomery St, Suite 1400, San Francisco, CA 94104',
    dpoNotice:
      'For inquiries concerning custom master services agreements, enterprise Data Processing Addenda (DPA), or corporate vendor evaluations, contact legal@hyrrapp.com.',
  },
};
