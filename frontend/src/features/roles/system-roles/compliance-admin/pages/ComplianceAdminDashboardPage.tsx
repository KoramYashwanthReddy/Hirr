import React from 'react';
import { useComplianceAdmin } from '../hooks/useComplianceAdmin';
import { ComplianceAdminHeader } from '../components/ComplianceAdminHeader';
import { StatutoryVerificationPipeline } from '../components/StatutoryVerificationPipeline';
import { RegulatoryFrameworksCard } from '../components/RegulatoryFrameworksCard';
import { AccessibilitySlaMatrix } from '../components/AccessibilitySlaMatrix';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { complianceAdminStyles } from '../styles/compliance-admin.styles';

export const ComplianceAdminDashboardPage: React.FC = () => {
  const { data, isLoading, isAdjudicating, refreshData, adjudicateStage } =
    useComplianceAdmin();

  return (
    <AdminConsoleLayout activeRole="COMPLIANCE_ADMIN" pageTitle="Compliance Admin">
      <div className={complianceAdminStyles.main}>
        <ComplianceAdminHeader
          data={data}
          isLoading={isLoading}
          onRefresh={refreshData}
        />

        <AccessibilitySlaMatrix
          wcagScore={data.wcagAccessibilityScore}
          slaTarget={data.slaTurnaroundTarget}
        />

        <StatutoryVerificationPipeline
          stages={data.stages}
          isAdjudicating={isAdjudicating}
          onAdjudicate={adjudicateStage}
        />

        <RegulatoryFrameworksCard frameworks={data.frameworks} />
      </div>
    </AdminConsoleLayout>
  );
};
