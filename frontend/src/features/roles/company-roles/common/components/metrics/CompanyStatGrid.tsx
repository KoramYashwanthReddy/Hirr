import React from 'react';
import { KpiMetricItem } from '../../types/company-common.types';
import { companyRoleStyles } from '../../styles/company-roles.styles';

export interface CompanyStatGridProps {
  items: KpiMetricItem[];
}

const TONE_CLASSES: Record<NonNullable<KpiMetricItem['tone']>, string> = {
  default: 'text-[#09090B] dark:text-[#FAFAFA]',
  blue: 'text-[#2563EB] dark:text-[#3B82F6]',
  green: 'text-emerald-600 dark:text-emerald-400',
  amber: 'text-amber-600 dark:text-amber-400',
  red: 'text-red-600 dark:text-red-400',
};

export const CompanyStatGrid: React.FC<CompanyStatGridProps> = ({ items }) => {
  if (!items.length) return null;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {items.map((item) => (
        <div key={item.label} className={companyRoleStyles.card}>
          <div className="text-xs font-medium text-[#52525B] dark:text-[#A1A1AA]">{item.label}</div>
          <div className={`mt-2 font-display text-2xl font-bold tracking-tight ${TONE_CLASSES[item.tone || 'default']}`}>
            {item.value}
          </div>
          {item.subtext && <div className="mt-1 text-xs text-[#71717A]">{item.subtext}</div>}
        </div>
      ))}
    </div>
  );
};
