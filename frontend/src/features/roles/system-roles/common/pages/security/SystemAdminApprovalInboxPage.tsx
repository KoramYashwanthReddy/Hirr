import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { ApprovalInboxSection } from '../../../system-admin/sections/security/ApprovalInboxSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminApprovalInboxPageProps {
  activeRole?: string;
}

export const SystemAdminApprovalInboxPage: React.FC<SystemAdminApprovalInboxPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => (
  <AdminConsoleLayout activeRole={activeRole} pageTitle="Governance Approval Inbox">
    <main className={systemAdminStyles.main}>
      <ApprovalInboxSection activeRole={activeRole} />
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>
);
