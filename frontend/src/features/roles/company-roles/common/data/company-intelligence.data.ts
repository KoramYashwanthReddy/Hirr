import { IntelligencePeriod } from '../types/company-intelligence.types';

export const COMPANY_INTELLIGENCE_PERIODS: { value: IntelligencePeriod; label: string }[] = [
  { value: '7d', label: 'Last 7 Days' },
  { value: '30d', label: 'Last 30 Days' },
  { value: '90d', label: 'Last 90 Days' },
  { value: 'all', label: 'All Time' },
];
