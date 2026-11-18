import { LegalSectionItem } from '../types/landing.types';

export const PRIVACY_SECTIONS_PART2: LegalSectionItem[] = [
  {
    id: 'subject-rights-compliance',
    title: '3. Data Subject Rights & Regulatory Invocations',
    badge: 'GDPR Arts. 15-22 / CCPA / DPDPA',
    content: [
      'Regardless of geographical location, Hirr provides enterprise-level privacy protections and guarantees enforceable data subject rights:',
    ],
    subsections: [
      {
        title: 'Guaranteed Statutory Rights',
        paragraphs: ['Users may execute the following rights at any time:'],
        listItems: [
          'Right to Access & Portability: Export your complete portfolio and application logs in machine-readable JSON format.',
          'Right to Rectification: Correct inaccurate biographical or employment milestones in real time.',
          'Right to Erasure ("Right to Be Forgotten"): Request complete, irreversible purge of personal records and documents.',
          'Right to Opt-Out of Automated Profiling: Request human review for automated screening metrics.',
          'Right to Restrict Processing: Suspend candidate distribution during dispute resolution.',
        ],
      },
    ],
    regulatoryReferences: ['GDPR Arts. 15-22', 'CCPA § 1798.100', 'India DPDPA Sec. 11-13'],
  },
  {
    id: 'ai-algorithmic-transparency',
    title: '4. AI Algorithmic Transparency & Bias Protections',
    badge: 'NYC Local Law 144 / EU AI Act',
    content: [
      'In compliance with NYC Local Law 144 and EU Artificial Intelligence Act guidelines for high-risk employment systems:',
    ],
    subsections: [
      {
        title: 'Algorithmic Fairness Standards',
        paragraphs: [
          'All automated resume parsing, candidate semantic matching, and interview transcription tools undergo annual bias audit verification by independent third-party assessors.',
          'Candidate documents are NEVER used to train public generative foundational AI models without separate, explicit enterprise opt-in agreements.',
        ],
      },
    ],
  },
  {
    id: 'security-retention-transfers',
    title: '5. Security Architecture, Cross-Border Transfers & Retention',
    badge: 'SOC 2 Type II / ISO 27001:2022',
    content: [
      'Data security is enforced across all logical and physical layers:',
    ],
    subsections: [
      {
        title: 'Technical Safeguards & Isolation',
        paragraphs: ['We implement deterministic multi-tenant security controls:'],
        listItems: [
          'Row-level company tenancy isolation (company_id enforcement on all database queries).',
          'AES-256 GCM encryption at rest and TLS 1.3 encryption for all transport channels.',
          'Automated 30-day irreversible purge upon account termination or erasure request.',
          'EU Standard Contractual Clauses (SCCs) for international transatlantic transfers.',
        ],
      },
    ],
    regulatoryReferences: ['ISO/IEC 27001:2022', 'SOC 2 Type II', 'EU SCCs Decision 2021/914'],
  },
];
