import React from 'react';
import { CompaniesCountStatsCard, CompaniesCountStatsCardProps } from '../../components/companies';

export const CompaniesCountStatsSection: React.FC<CompaniesCountStatsCardProps> = (props) => {
  return (
    <section aria-label="Companies Directory Statistics">
      <CompaniesCountStatsCard {...props} />
    </section>
  );
};
