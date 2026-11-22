import React from 'react';
import { SystemAdminUsersTable, SystemAdminUsersTableProps } from '../../components/users';

export const SystemAdminUsersSection: React.FC<SystemAdminUsersTableProps> = (props) => {
  return (
    <section aria-label="System Users Directory Table">
      <SystemAdminUsersTable {...props} />
    </section>
  );
};
