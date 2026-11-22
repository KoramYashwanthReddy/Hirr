import React from 'react';
import { RecentUsersTable, RecentUsersTableProps } from '../../components/users';

export const RecentUsersSection: React.FC<RecentUsersTableProps> = (props) => {
  return (
    <section aria-label="Recent Users Directory">
      <RecentUsersTable {...props} />
    </section>
  );
};
