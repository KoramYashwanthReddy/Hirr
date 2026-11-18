import { LegalSectionItem } from '../types/landing.types';

export const TERMS_SECTIONS_PART2: LegalSectionItem[] = [
  {
    id: 'acceptable-use-compliance',
    title: '4. Acceptable Use Policy & Equal Opportunity Employment',
    badge: 'EEOC Title VII / ADA Compliance',
    content: [
      'Customers must maintain the integrity of the recruitment ecosystem and adhere to federal, state, and international hiring standards.',
    ],
    subsections: [
      {
        title: 'Non-Discrimination Mandate',
        paragraphs: [
          'All employers must strictly comply with Title VII of the Civil Rights Act, the Americans with Disabilities Act (ADA), the Age Discrimination in Employment Act (ADEA), and international equal-opportunity mandates. Fraudulent job postings, ghost jobs, pay-to-work schemes, and multi-level marketing (MLM) solicitations are grounds for immediate termination.',
        ],
      },
      {
        title: 'Platform Integrity & Reverse Engineering Restrictions',
        paragraphs: ['Users agree NOT to:'],
        listItems: [
          'Scrape candidate profiles, parse database endpoints, or extract proprietary salary benchmark models.',
          'Probe, scan, or test the vulnerability of any system or network without prior written authorization.',
          'Interfere with or circumvent security measures, rate limiters, or multi-tenant database safeguards.',
        ],
      },
    ],
  },
  {
    id: 'ai-governance-regulations',
    title: '5. AI Recruitment Governance & Human-in-the-Loop Oversight',
    badge: 'NYC AEDT LL144 / EU AI Act',
    content: [
      'Hirr provides automated screening, resume structuring, and semantic matching technologies under strict regulatory governance:',
    ],
    subsections: [
      {
        title: 'Compliance Guarantees',
        paragraphs: [
          'All automated employment decision tools (AEDTs) conform to NYC Local Law 144 and undergo independent annual bias audits. Employers retain sole responsibility for final hiring decisions. Candidates reserve the statutory right to request human-in-the-loop review of any automated parsing or semantic score.',
        ],
      },
    ],
  },
  {
    id: 'data-ownership-indemnity-disputes',
    title: '6. 100% Data Ownership, Indemnification & Governing Law',
    badge: 'Delaware Law / AAA Arbitration',
    content: [
      'Legal protections, intellectual property allocations, and liability standards:',
    ],
    subsections: [
      {
        title: 'Customer Data Ownership',
        paragraphs: [
          'Customers retain 100% exclusive intellectual property ownership of all customer data, candidate profiles, interview rubrics, and internal communications uploaded to their workspace.',
        ],
      },
      {
        title: 'Mutual Indemnification & Limitation of Liability',
        paragraphs: [
          'Hirr defends and indemnifies customers against third-party claims alleging that the Platform infringes valid intellectual property rights. Except for gross negligence, willful misconduct, or indemnification obligations, neither party shall be liable for indirect, incidental, or consequential damages, and aggregate liability shall not exceed fees paid in the prior twelve (12) months.',
        ],
      },
      {
        title: 'Governing Law & Dispute Resolution',
        paragraphs: [
          'These Terms are governed by the laws of the State of Delaware, without regard to conflict of law principles. Any dispute shall be resolved through binding confidential arbitration administered by the American Arbitration Association (AAA) under its Commercial Arbitration Rules.',
        ],
      },
    ],
    regulatoryReferences: ['State of Delaware General Corporation Law', 'AAA Commercial Rules'],
  },
];
