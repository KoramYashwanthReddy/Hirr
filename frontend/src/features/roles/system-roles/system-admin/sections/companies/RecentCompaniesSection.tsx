import React from 'react';
import { RecentCompaniesTable, RecentCompaniesTableProps } from '../../components/companies';

export const RecentCompaniesSection: React.FC<RecentCompaniesTableProps> = (props) => {
  return (
    <section aria-label="Recent Companies Directory">
      <RecentCompaniesTable {...props} />
    </section>
  );
};
