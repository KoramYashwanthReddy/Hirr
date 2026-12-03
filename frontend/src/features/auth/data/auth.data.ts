import { SsoProvider, LanguageOption } from '../types/auth.types';

export const SUPPORTED_LANGUAGES: LanguageOption[] = [
  { code: 'en-global', label: 'English / Global' },
  { code: 'en-us', label: 'English (US)' },
  { code: 'es', label: 'Español' },
  { code: 'fr', label: 'Français' },
  { code: 'de', label: 'Deutsch' },
  { code: 'ja', label: '日本語' },
];

export const SSO_PROVIDERS: SsoProvider[] = [
  {
    id: 'google',
    name: 'Google',
    title: 'Sign in with Google',
    ariaLabel: 'Sign in with your Google account',
  },
  {
    id: 'apple',
    name: 'Apple',
    title: 'Sign in with Apple',
    ariaLabel: 'Sign in with your Apple account',
  },
  {
    id: 'microsoft',
    name: 'Microsoft',
    title: 'Sign in with Microsoft',
    ariaLabel: 'Sign in with your Microsoft account',
  },
];

export const ROLE_REDIRECT_MAP: Record<string, string> = {
  SUPER_ADMIN: '/app/superadmin/',
  ADMIN: '/app/admin/',
  SYSTEM_ADMIN: '/system-admin',
  SECURITY_ADMIN: '/security-admin',
  COMPLIANCE_ADMIN: '/compliance-admin',
  AUDIT_ADMIN: '/audit-admin',
  FINANCE_ADMIN: '/finance-admin',
  BILLING_ADMIN: '/billing-admin',
  BILLING_OPERATIONS_SPECIALIST: '/billing-operations',
  REFUND_DISPUTE_SPECIALIST: '/refund-disputes',
  REVENUE_TAX_SPECIALIST: '/revenue-tax',
  CREDITS_ENTITLEMENT_SPECIALIST: '/credits-entitlement',
  COMPANY_OWNER: '/app/company-owner/dashboard/',
  COMPANY_ADMIN: '/app/company-admin/',
  RECRUITER: '/app/recruiter/',
  HIRING_MANAGER: '/app/hiring-manager/',
  INTERVIEWER: '/app/interviewer/',
  SUPPORT_AGENT: '/app/support-agent/',
  SUPPORT_SPECIALIST: '/app/support-specialist/',
  SUPPORT_LEAD: '/app/support-lead/',
  SUPPORT_MANAGER: '/app/support-manager/',
  SUPPORT_ADMIN: '/app/support-admin/',
  SUPPORT_AUDITOR: '/app/support-auditor/',
  TECHNICAL_SUPPORT_SPECIALIST: '/app/technical-support-specialist/',
  BILLING_SUPPORT_SPECIALIST: '/app/billing-support-specialist/',
  TRUST_SAFETY_SPECIALIST: '/app/trust-safety-specialist/',
  SUPPORT_TEAM_LEAD: '/app/support-team-lead/',
  ESCALATION_MANAGER: '/app/escalation-manager/',
  CUSTOMER_SUCCESS_MANAGER: '/app/customer-success-manager/',
  SUPPORT_QUALITY_AUDITOR: '/app/support-quality-auditor/',
  USER: '/app/user/',
  CANDIDATE: '/app/user/',
};

export const AUTH_FOOTER_LINKS = [
  { label: 'Privacy', href: '/landing/privacy' },
  { label: 'Terms', href: '/landing/terms' },
  { label: 'Security', href: '/landing/trust-center' },
];

export const evaluatePasswordStrength = (pass: string) => {
  const checks = {
    length: Array.from(pass).length >= 15,
    upper: /[A-Z]/.test(pass),
    lower: /[a-z]/.test(pass),
    number: /[0-9]/.test(pass),
    special: /[!@#$%^&*()\-_=+\[\]{};:'",.<>?/\\|`~]/.test(pass),
  };

  let score = 0;
  if (checks.length) score++;
  if (checks.upper) score++;
  if (checks.lower) score++;
  if (checks.number) score++;
  if (checks.special) score++;

  if (score <= 1) {
    return { score, label: 'Very Weak', color: 'bg-red-500', segments: 1, checks };
  }
  if (score === 2) {
    return { score, label: 'Weak', color: 'bg-amber-500', segments: 1, checks };
  }
  if (score === 3) {
    return { score, label: 'Fair', color: 'bg-yellow-500', segments: 2, checks };
  }
  if (score === 4) {
    return { score, label: 'Good', color: 'bg-blue-500', segments: 3, checks };
  }
  return { score, label: 'Strong', color: 'bg-emerald-500', segments: 4, checks };
};
