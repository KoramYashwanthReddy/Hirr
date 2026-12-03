import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { JmlLifecycleSection } from '../../../system-admin/sections/security/JmlLifecycleSection';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';

export interface SystemAdminJmlLifecyclePageProps {
  activeRole?: string;
}

export const SystemAdminJmlLifecyclePage: React.FC<SystemAdminJmlLifecyclePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Joiner-Mover-Leaver Lifecycle">
      <main className={systemAdminStyles.main}>
        <JmlLifecycleSection readOnly={readOnly} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
