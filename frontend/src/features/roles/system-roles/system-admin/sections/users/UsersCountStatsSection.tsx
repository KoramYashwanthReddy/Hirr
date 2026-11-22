import React from 'react';
import { UsersCountStatsCard, UsersCountStatsCardProps } from '../../components/users';

export const UsersCountStatsSection: React.FC<UsersCountStatsCardProps> = (props) => {
  return (
    <section aria-label="Users Directory Statistics">
      <UsersCountStatsCard {...props} />
    </section>
  );
};
