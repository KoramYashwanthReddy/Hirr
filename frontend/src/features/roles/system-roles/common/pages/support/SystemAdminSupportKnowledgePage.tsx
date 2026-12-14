import React from 'react';
import { SystemAdminSupportPage } from './SystemAdminSupportPage';

export interface SystemAdminSupportKnowledgePageProps {
  activeRole?: string;
}

export const SystemAdminSupportKnowledgePage: React.FC<SystemAdminSupportKnowledgePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  return <SystemAdminSupportPage activeRole={activeRole} initialTab="knowledge" />;
};

export const SystemSupportKnowledgePage = SystemAdminSupportKnowledgePage;
