import React from 'react';
import { CompanyVerificationItem, VerificationEventItem } from '../../types/system-admin.types';
import { VerificationWorkflowStageItem } from '../../types/verification-stages.types';
import { VerificationDetailTab } from '../../hooks/useVerificationDetail';
import {
  VerificationStagesStepperTab,
  VerificationSignalsTab,
  VerificationProfileTab,
  VerificationEventsTab,
  VerificationDecisionTab,
} from '../../components/verification/detail';

export interface VerificationCaseContentSectionProps {
  verification: CompanyVerificationItem | null;
  events: VerificationEventItem[];
  stages: VerificationWorkflowStageItem[];
  selectedStageKey: string;
  activeTab: VerificationDetailTab;
  isLoading: boolean;
  isSubmitting: boolean;
  onSelectStage: (stageKey: string) => void;
  onReviewStage: (stageKey: string, decision: string, notes?: string) => Promise<boolean>;
  onSubmitDecision: (
    action: string,
    reason?: string,
    internalNotes?: string,
    requestedItems?: string[]
  ) => Promise<boolean>;
}

export const VerificationCaseContentSection: React.FC<VerificationCaseContentSectionProps> = ({
  verification,
  events,
  stages,
  selectedStageKey,
  activeTab,
  isLoading,
  isSubmitting,
  onSelectStage,
  onReviewStage,
  onSubmitDecision,
}) => {
  if (isLoading && !verification) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
        <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
        <span>Loading verification case dossier and compliance signals...</span>
      </div>
    );
  }

  if (!verification) {
    return (
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-rose-500">
        Failed to load company verification case from platform API.
      </div>
    );
  }

  return (
    <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-6 sm:p-8">
      {activeTab === 'stages' && (
        <VerificationStagesStepperTab
          verification={verification}
          stages={stages}
          selectedStageKey={selectedStageKey}
          isSubmitting={isSubmitting}
          onSelectStage={onSelectStage}
          onReviewStage={onReviewStage}
          onFinalApprove={() =>
            onSubmitDecision('APPROVE', undefined, 'Authoritative KYB verification clearance granted')
          }
        />
      )}
      {activeTab === 'signals' && <VerificationSignalsTab verification={verification} />}
      {activeTab === 'profile' && <VerificationProfileTab verification={verification} />}
      {activeTab === 'history' && <VerificationEventsTab events={events} />}
      {activeTab === 'decision' && (
        <VerificationDecisionTab
          verification={verification}
          isSubmitting={isSubmitting}
          onSubmitDecision={onSubmitDecision}
        />
      )}
    </div>
  );
};
