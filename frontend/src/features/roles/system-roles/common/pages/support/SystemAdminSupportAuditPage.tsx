import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportAuditPageProps {
  activeRole?: string;
}

export const SystemAdminSupportAuditPage: React.FC<SystemAdminSupportAuditPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="audit" />;
};

export const SystemSupportAuditPage = SystemAdminSupportAuditPage;
