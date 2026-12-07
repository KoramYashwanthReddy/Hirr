import React from 'react';
import { CompanyRoleLayout } from '../../common/components';
import { OwnerSupportSection } from '../sections/OwnerSupportSection';

export const OwnerSupportPage: React.FC<{ view: 'tickets' | 'integrations' }> = ({ view }) => (
  <CompanyRoleLayout pageTitle={view === 'tickets' ? 'Support Tickets' : 'Integrations'}>
    <OwnerSupportSection view={view} />
  </CompanyRoleLayout>
);
