import type { FooterColumn, NavItem } from '../types/landing.types';

export const LANDING_NAV_ITEMS: NavItem[] = [
  { label: 'Find Roles', href: '/#find-roles', isRoute: true },
  { label: 'Application Tracker', href: '/#application-tracker', isRoute: true },
  { label: 'Resume Tools', href: '/#resume-tools', isRoute: true },
  { label: 'Interview Prep', href: '/#interview-prep', isRoute: true },
  { label: 'Organizations', href: '/organization', isRoute: true },
];

export const FOOTER_COLUMNS: FooterColumn[] = [
  {
    heading: 'Platform',
    links: [
      { label: 'Explore Roles', href: '/#find-roles', isRoute: true },
      { label: 'Application Tracker', href: '/#application-tracker', isRoute: true },
      { label: 'Resume Checklist', href: '/#resume-tools', isRoute: true },
      { label: 'Interview Prep', href: '/#interview-prep', isRoute: true },
      { label: 'Pricing & Plans', href: '/pricing', isRoute: true },
    ],
  },
  {
    heading: 'Resources',
    links: [
      { label: 'Career Guides', href: '/guides', isRoute: true },
      { label: 'Resume Templates', href: '/templates', isRoute: true },
      { label: 'Help Center', href: '/help-center', isRoute: true },
      { label: 'Engineering Blog', href: '/blog', isRoute: true },
      { label: 'System Status', href: '/system-status', isRoute: true },
    ],
  },
  {
    heading: 'Company',
    links: [
      { label: 'About Hirr', href: '/about', isRoute: true },
      { label: 'For Organizations', href: '/organization', isRoute: true },
      { label: 'Register Company', href: '/company-register', isRoute: true },
      { label: 'Transparency Report', href: '/system-status', isRoute: true },
      { label: 'Careers', href: '/careers', isRoute: true },
    ],
  },
  {
    heading: 'Legal',
    links: [
      { label: 'Privacy Policy', href: '/privacy', isRoute: true },
      { label: 'Candidate Terms', href: '/terms', isRoute: true },
      { label: 'Security', href: '/trust-center', isRoute: true },
      { label: 'Cookies', href: '/data-policy', isRoute: true },
    ],
  },
];
