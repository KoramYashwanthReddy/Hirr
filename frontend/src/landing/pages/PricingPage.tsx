export { PricingPage, default } from '../../features/landing/pages/PricingPage';
// Re-export canonical plan definitions for legacy test suites
export const canonicalPlans = [
  { id: 'FREE', name: 'Free / Starter', price: '₹0' },
  { id: 'PREMIUM', name: 'Pro Candidate', price: '₹499' },
  { id: 'PRO', name: 'Pro Organization / ATS', price: '₹2,999' },
];
