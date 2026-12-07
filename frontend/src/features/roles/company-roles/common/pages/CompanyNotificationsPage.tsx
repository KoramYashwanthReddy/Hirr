import React from 'react';
import { CompanyRoleLayout, CompanyNotificationsWorkspace } from '../components';

export const CompanyNotificationsPage: React.FC = () => (
  <CompanyRoleLayout pageTitle="Notifications">
    <CompanyNotificationsWorkspace />
  </CompanyRoleLayout>
);
