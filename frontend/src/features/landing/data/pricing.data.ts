import type { PlanDisplay, FeatureMatrixCategory } from '../types/pricing.types';

export const DEFAULT_PLANS: PlanDisplay[] = [
  {
    id: 'FREE',
    name: 'Free / Starter',
    badge: 'STARTER FOREVER',
    price: '₹0',
    period: 'forever',
    description: 'Essential tracking tools for active job seekers starting their career journey.',
    cta: 'Get Started Free',
    popular: false,
    monthlyInr: 0,
    annualInr: 0,
    gstApplicable: false,
    features: [
      'Up to 50 active job applications',
      'Visual drag-and-drop Kanban board',
      'Basic interview calendar view',
      'Standard document storage (5 resumes)',
      'Community knowledge base access',
      'Local currency ₹ INR tracking',
    ],
  },
  {
    id: 'PREMIUM',
    name: 'Pro Candidate',
    badge: 'MOST POPULAR',
    price: '₹499',
    period: '/mo',
    description: 'AI resume scoring, salary intelligence, and automated interview calendar sync.',
    cta: 'Upgrade to Pro',
    popular: true,
    monthlyInr: 499,
    annualInr: 399,
    gstApplicable: true,
    sacCode: '998314',
    features: [
      'Unlimited job applications & archives',
      'Automated Google & Outlook calendar sync',
      'Salary benchmark & percentile intelligence',
      'Resume versioning & ATS score optimizer',
      'Ghost recruiter & fraud detection guard',
      'Export application history (CSV/JSON)',
      'Priority email & in-app chat support',
    ],
  },
  {
    id: 'PRO',
    name: 'Pro Organization / ATS',
    badge: 'ENTERPRISE READY',
    price: '₹2,999',
    period: '/mo',
    description: 'Multi-seat recruiting suite for hiring teams, company owners, and agencies.',
    cta: 'Register Workspace',
    popular: false,
    isContact: false,
    monthlyInr: 2999,
    annualInr: 2399,
    gstApplicable: true,
    sacCode: '998314',
    features: [
      '15 collaborative recruiter & manager seats',
      'Verified job requisition publishing',
      'Structured candidate evaluation scorecards',
      'Automated webhook delivery & REST API',
      'GST B2B tax invoice with Input Tax Credit (ITC)',
      'SOC 2 Type II & DPDP Act 2023 compliance',
      'Dedicated customer success architect',
    ],
  },
];

export const INDIA_COMPLIANCE_ITEMS = [
  {
    title: '18% GST (SAC 998314)',
    badge: 'GOVT TAX COMPLIANT',
    description:
      'Categorized under Service Accounting Code 998314 (IT software services). Split as 9% CGST + 9% SGST for intra-state and 18% IGST for inter-state supply.',
  },
  {
    title: 'B2B Input Tax Credit (ITC)',
    badge: 'SECTION 16 CGST ACT',
    description:
      'Registered Indian businesses receive automated monthly GSTR-1 compliant tax invoices with verified 15-digit GSTIN to claim full Input Tax Credit.',
  },
  {
    title: 'RBI E-Mandate Compliant',
    badge: 'RBI/2020-21/74',
    description:
      'Pre-debit notifications dispatched 24 hours prior to recurring subscription debits. Cancel or adjust mandates anytime in 1 click from your billing portal.',
  },
  {
    title: 'DPDP Act 2023 & Local Residency',
    badge: 'INDIAN DATA RESIDENCY',
    description:
      'Primary database and audit trails hosted in MeitY-empaneled Indian cloud regions (Hyderabad & Mumbai) with AES-256 encryption at rest.',
  },
];

export const FEATURE_MATRIX: FeatureMatrixCategory[] = [
  {
    category: 'Candidate Sourcing & Applications',
    rows: [
      { feature: 'Active application tracking', free: '50 applications', pro: 'Unlimited', enterprise: 'Unlimited' },
      { feature: 'Kanban board & status stages', free: true, pro: true, enterprise: true },
      { feature: 'Calendar auto-sync (Google/Outlook)', free: false, pro: true, enterprise: true },
      { feature: 'Salary benchmark intelligence', free: 'Basic overview', pro: 'Detailed percentiles', enterprise: 'Custom market bands' },
      { feature: 'Impostor recruiter & phantom job shield', free: 'Basic flags', pro: 'Real-time guardian', enterprise: 'Full corporate protection' },
    ],
  },
  {
    category: 'Organization & Collaboration',
    rows: [
      { feature: 'Team member seats (RBAC)', free: '1 seat', pro: '1 seat', enterprise: '15 seats included' },
      { feature: 'Verified job requisition publishing', free: false, pro: false, enterprise: true },
      { feature: 'Structured interview scorecards', free: false, pro: false, enterprise: true },
      { feature: 'Webhooks & REST API access', free: false, pro: false, enterprise: true },
    ],
  },
  {
    category: 'India Tax, Security & Governance',
    rows: [
      { feature: 'GST Tax Invoice with Input Tax Credit', free: false, pro: true, enterprise: true },
      { feature: 'RBI E-Mandate transparency', free: true, pro: true, enterprise: true },
      { feature: 'Local India Data Residency (MeitY)', free: true, pro: true, enterprise: true },
      { feature: 'SOC 2 Type II audit report', free: false, pro: false, enterprise: true },
      { feature: 'TDS Section 194J compliance', free: false, pro: false, enterprise: true },
    ],
  },
];

export const PRICING_FAQS = [
  {
    q: 'How does GST and Input Tax Credit (ITC) work?',
    a: 'All paid plans in India are billed in Indian Rupees (₹ INR) and subject to 18% GST under SAC 998314. If you have an active 15-digit GSTIN, provide it during checkout or in your company settings to receive an automated B2B Tax Invoice that enables your business to claim full Input Tax Credit (ITC).',
  },
  {
    q: 'Are recurring payments compliant with RBI e-mandate rules?',
    a: 'Yes. We strictly adhere to RBI circulars regarding recurring online transactions. You will receive an SMS and email notification at least 24 hours prior to any debit, and you retain complete control to pause, cancel, or modify your recurring subscription mandate at any moment with 1 click.',
  },
  {
    q: 'What payment options are supported in India?',
    a: 'We accept all major Indian payment methods through our integrated payment gateway (Razorpay), including UPI (Google Pay, PhonePe, Paytm, BHIM), RuPay cards, Visa, Mastercard, Net Banking across 50+ Indian banks, and Corporate Net Banking.',
  },
  {
    q: 'Can enterprise clients pay via PO / Invoice with TDS deduction?',
    a: 'Yes. For annual enterprise organization contracts (₹30,000+), we support formal Purchase Orders, NEFT/RTGS bank transfers, and 2% TDS deduction under Section 194J with automated Form 16A reconciliation.',
  },
];
