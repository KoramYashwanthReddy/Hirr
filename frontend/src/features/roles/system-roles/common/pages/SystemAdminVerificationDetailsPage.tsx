import React from 'react';
import { useParams } from 'react-router-dom';
import { useVerificationDetail } from '../../system-admin/hooks/useVerificationDetail';
import {
  VerificationCaseHeaderSection,
  VerificationCaseContentSection,
  SystemAdminFooterSection,
} from '../../system-admin/sections';
import { AdminConsoleLayout } from '../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../system-admin/styles/system-admin.styles';

export interface SystemAdminVerificationDetailsPageProps {
  activeRole?: string;
}

export const SystemAdminVerificationDetailsPage: React.FC<SystemAdminVerificationDetailsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { companyId } = useParams<{ companyId: string }>();
  const {
    verification,
    events,
    stages,
    selectedStageKey,
    activeTab,
    isLoading,
    isSubmitting,
    setSelectedStageKey,
    setActiveTab,
    submitDecision,
    reviewStage,
    refresh,
  } = useVerificationDetail(companyId ?? null);

  return (
    <AdminConsoleLayout
      activeRole={activeRole}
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
          stages={stages}
          selectedStageKey={selectedStageKey}
          activeTab={activeTab}
          isLoading={isLoading}
          isSubmitting={isSubmitting}
          onSelectStage={setSelectedStageKey}
          onReviewStage={reviewStage}
          onSubmitDecision={submitDecision}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemVerificationDetailsPage = SystemAdminVerificationDetailsPage;
