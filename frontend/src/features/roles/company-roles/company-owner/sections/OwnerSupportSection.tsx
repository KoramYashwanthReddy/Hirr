import React from 'react';
import { CompanyIntegrationsWorkspace, CompanySupportWorkspace } from '../../common/components';

export const OwnerSupportSection: React.FC<{ view: 'tickets' | 'integrations' }> = ({ view }) =>
  view === 'tickets' ? <CompanySupportWorkspace /> : <CompanyIntegrationsWorkspace />;
