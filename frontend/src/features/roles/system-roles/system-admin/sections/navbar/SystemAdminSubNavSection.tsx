import React from 'react';
import { SystemAdminSubNav, SystemAdminSubNavProps } from '../../components/navbar';

export const SystemAdminSubNavSection: React.FC<SystemAdminSubNavProps> = (props) => {
  return (
    <section aria-label="Operations Navigation Bar">
      <SystemAdminSubNav {...props} />
    </section>
  );
};
