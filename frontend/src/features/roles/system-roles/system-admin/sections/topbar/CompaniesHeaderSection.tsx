import React from 'react';
import { CompaniesHeader, CompaniesHeaderProps } from '../../components/topbar';

export const CompaniesHeaderSection: React.FC<CompaniesHeaderProps> = (props) => {
  return (
    <section aria-label="Companies Directory Header">
      <CompaniesHeader {...props} />
    </section>
  );
};
