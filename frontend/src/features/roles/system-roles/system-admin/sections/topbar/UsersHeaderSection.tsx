import React from 'react';
import { UsersHeader, UsersHeaderProps } from '../../components/topbar';

export const UsersHeaderSection: React.FC<UsersHeaderProps> = (props) => {
  return (
    <section aria-label="Users Directory Header">
      <UsersHeader {...props} />
    </section>
  );
};
