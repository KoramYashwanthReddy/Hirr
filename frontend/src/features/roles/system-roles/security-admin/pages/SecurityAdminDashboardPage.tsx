import React from 'react';
import { useSecurityAdmin } from '../hooks/useSecurityAdmin';
import { SecurityAdminHeader } from '../components/SecurityAdminHeader';
import { SecurityThreatRadar } from '../components/SecurityThreatRadar';
import { IamPrivilegedPoliciesTable } from '../components/IamPrivilegedPoliciesTable';
import { IncidentQuarantineStream } from '../components/IncidentQuarantineStream';
import { CryptographicKeyRotationCard } from '../components/CryptographicKeyRotationCard';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { securityAdminStyles } from '../styles/security-admin.styles';

export const SecurityAdminDashboardPage: React.FC = () => {
  const {
    data,
    isLoading,
    isExecuting,
    lastResult,
    refreshData,
    triggerKeyRotation,
    triggerQuarantine,
  } = useSecurityAdmin();

  return (
    <AdminConsoleLayout activeRole="SECURITY_ADMIN" pageTitle="Security Admin">
      <div className={securityAdminStyles.main}>
        <SecurityAdminHeader
          data={data}
          isLoading={isLoading}
          onRefresh={refreshData}
        />

        <SecurityThreatRadar data={data} />

        <IamPrivilegedPoliciesTable policies={data.privilegedPolicies} />

        <IncidentQuarantineStream
          events={data.recentSecurityEvents}
          isExecuting={isExecuting}
          onQuarantine={triggerQuarantine}
        />

        <CryptographicKeyRotationCard
          keys={data.cryptographicKeys}
          isExecuting={isExecuting}
          onRotateKey={triggerKeyRotation}
        />
      </div>
    </AdminConsoleLayout>
  );
};
