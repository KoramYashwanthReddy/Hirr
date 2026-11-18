import { LegalDocumentData } from '../types/landing.types';
import { PRIVACY_SECTIONS_PART1 } from './privacy-content.data';
import { PRIVACY_SECTIONS_PART2 } from './privacy-rights.data';

export const PRIVACY_DOCUMENT_DATA: LegalDocumentData = {
  documentType: 'privacy',
  title: 'Global Privacy Policy & Data Protection Charter',
  eyebrow: 'REGULATORY COMPLIANCE & SOVEREIGNTY',
  lastUpdated: 'November 2026',
  effectiveDate: 'November 17, 2026',
  jurisdictionSummary: [
    'EU / UK GDPR (Regulation 2016/679)',
    'California CCPA / CPRA (Cal. Civ. Code § 1798.100)',
    'India DPDPA (Digital Personal Data Protection Act 2023)',
    'SOC 2 Type II & ISO/IEC 27001:2022 Certified',
    'NYC Local Law 144 (AEDT Audit Conformance)',
  ],
  governanceHighlights: [
    {
      label: 'Zero Data Brokerage',
      description: 'We never sell, rent, or monetize your resume or recruitment metrics.',
    },
    {
      label: 'Cryptographic Row Isolation',
      description: 'PostgreSQL row-level tenant context isolation with AES-256 at rest.',
    },
    {
      label: 'Right to Complete Erasure',
      description: 'One-click automated data export and 30-day deterministic scrub cycle.',
    },
    {
      label: 'Audited AI Architecture',
      description: 'Independent algorithmic bias audits in compliance with NYC Local Law 144.',
    },
  ],
  corporateTiersCoverage: [
    {
      tier: 'Candidate / Personal',
      badge: 'Individual Jobseeker',
      description: 'Direct candidate data subject rights, CV storage, and application tracking.',
      keyCommitments: [
        'Direct GDPR/CCPA subject access rights',
        'Full portfolio encryption and export',
        'Zero tracking without explicit consent',
      ],
    },
    {
      tier: 'SMB & Growth Workspaces',
      badge: 'Corporate (LLC / Inc)',
      description: 'Standard employer workspaces managing up to 1,000 active candidate records.',
      keyCommitments: [
        'Standard Data Processing Addendum (DPA)',
        'Tenant data isolation via company_id',
        'Role-based hiring member permissions',
      ],
    },
    {
      tier: 'Enterprise & Multinational',
      badge: 'B2B Enterprise',
      description: 'Global recruiting teams, staffing agencies, and high-volume talent operations.',
      keyCommitments: [
        'Custom Data Processing Addendum & SCCs',
        'Dedicated encryption key management (BYOK)',
        'Custom data residency region binding',
      ],
    },
  ],
  sections: [...PRIVACY_SECTIONS_PART1, ...PRIVACY_SECTIONS_PART2],
  contactDesk: {
    title: 'Data Protection Officer (DPO) & Privacy Governance Desk',
    role: 'Office of the Global Data Protection Officer',
    email: 'dpo@hyrrapp.com',
    address: 'Hirr Technologies, Inc., 100 Montgomery St, Suite 1400, San Francisco, CA 94104',
    dpoNotice:
      'European Union and United Kingdom residents may submit formal Data Subject Access Requests (DSAR) directly to dpo@hyrrapp.com with guaranteed statutory response within 30 calendar days.',
  },
};
