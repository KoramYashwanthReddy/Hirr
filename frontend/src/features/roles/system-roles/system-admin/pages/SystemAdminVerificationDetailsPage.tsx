import React from 'react';
import { useParams } from 'react-router-dom';
import { useVerificationDetail } from '../hooks/useVerificationDetail';
import {
  VerificationCaseHeaderSection,
  VerificationCaseContentSection,
  SystemAdminFooterSection,
} from '../sections';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../styles/system-admin.styles';

export const SystemAdminVerificationDetailsPage: React.FC = () => {
  const { companyId } = useParams<{ companyId: string }>();
  const {
    verification,
    events,
    activeTab,
    isLoading,
    isSubmitting,
    setActiveTab,
    submitDecision,
    refresh,
  } = useVerificationDetail(companyId ?? null);

  return (
    <AdminConsoleLayout
      activeRole="SYSTEM_ADMIN"
      pageTitle={verification ? `${verification.companyName} - Verification` : 'KYB Review'}
    >
      <main className={systemAdminStyles.main}>
        <VerificationCaseHeaderSection
          verification={verification}
          companyId={companyId ?? ''}
          activeTab={activeTab}
          eventsCount={events.length}
          isLoading={isLoading}
          onTabChange={setActiveTab}
          onRefresh={() => refresh()}
        />

        <VerificationCaseContentSection
          verification={verification}
          events={events}
          activeTab={activeTab}
          isLoading={isLoading}
          isSubmitting={isSubmitting}
          onSubmitDecision={submitDecision}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
