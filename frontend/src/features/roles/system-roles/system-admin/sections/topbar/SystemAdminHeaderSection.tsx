import React from 'react';
import { SystemAdminHeader, SystemAdminHeaderProps } from '../../components/topbar';

export const SystemAdminHeaderSection: React.FC<SystemAdminHeaderProps> = (props) => {
  return (
    <section aria-label="Cluster Infrastructure Header">
      <SystemAdminHeader {...props} />
    </section>
  );
};
