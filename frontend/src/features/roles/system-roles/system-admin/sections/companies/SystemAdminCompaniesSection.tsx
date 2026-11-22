import React from 'react';
import { SystemAdminCompaniesTable, SystemAdminCompaniesTableProps } from '../../components/companies';

export const SystemAdminCompaniesSection: React.FC<SystemAdminCompaniesTableProps> = (props) => {
  return (
    <section aria-label="System Companies Directory Table">
      <SystemAdminCompaniesTable {...props} />
    </section>
  );
};
