import React from 'react';
import { VerificationStagesTab } from './VerificationStagesTab';
import { VerificationCompanyInfoTab } from './VerificationCompanyInfoTab';
import { VerificationDocumentsTab } from './VerificationDocumentsTab';
import { VerificationCorrectionsTab } from './VerificationCorrectionsTab';
import { VerificationCommunicationTab } from './VerificationCommunicationTab';
import { VerificationAnalyticsTab } from './VerificationAnalyticsTab';
import { VerificationGuideTab } from './VerificationGuideTab';

interface Props {
  activeTab: any;
  setActiveTab: (tab: any) => void;
  companyId: any;
  workflow: any;
  profile: any;
  user: any;
  overview: any;
  corrections: any;
  statusData: any;
  evidence: any;
  analytics: any;
  isUploading: boolean;
  isFormModalOpen: boolean;
  formModalStageKey: string | null;
  onRefresh: () => void;
  onUploadDocument: (dt: any, f: any) => any;
  onUpdateProfile: (p: any) => any;
  onOpenGuideModal: () => void;
  onCloseFormModal: () => void;
  onActivateWorkspace: () => void;
}

export const VerificationTabContent: React.FC<Props> = ({
  activeTab, setActiveTab, companyId, workflow, profile, user, overview,
  corrections, statusData, evidence, analytics, isUploading, isFormModalOpen,
  formModalStageKey, onRefresh, onUploadDocument, onUpdateProfile,
  onOpenGuideModal, onCloseFormModal, onActivateWorkspace,
}) => (
  <div className="flex-1 min-w-0 w-full space-y-6">
    {(activeTab === 'overview' || activeTab === 'stages' || activeTab === 'timeline' || activeTab.startsWith('stage')) && (
      <VerificationStagesTab
        workflow={workflow}
        companyId={companyId}
        onRefresh={onRefresh}
        onUploadEvidence={onUploadDocument}
        isUploading={isUploading}
        onNavigateTab={setActiveTab}
        onOpenGuideModal={onOpenGuideModal}
        profile={profile}
        user={user}
        overview={overview}
        corrections={corrections}
        statusData={statusData}
        evidence={evidence}
        activeStageKey={activeTab === 'stages' || activeTab === 'overview' ? 'overview' : activeTab}
        onSelectStage={(k) => setActiveTab(k as any)}
        isExternalModalOpen={isFormModalOpen}
        onCloseExternalModal={onCloseFormModal}
        externalModalStageKey={formModalStageKey}
        onActivateWorkspace={onActivateWorkspace}
      />
    )}
    {activeTab === 'company-info' && (
      <VerificationCompanyInfoTab profile={profile} onSave={onUpdateProfile} onNavigateTab={setActiveTab} onOpenGuideModal={onOpenGuideModal} />
    )}
    {activeTab === 'documents' && (
      <VerificationDocumentsTab evidence={evidence} onUpload={(dt, f) => onUploadDocument(dt, f)} isUploading={isUploading} onNavigateTab={setActiveTab} onOpenGuideModal={onOpenGuideModal} />
    )}
    {activeTab === 'corrections' && (
      <VerificationCorrectionsTab corrections={corrections} companyId={companyId} onRefresh={onRefresh} onNavigateTab={setActiveTab} onOpenGuideModal={onOpenGuideModal} />
    )}
    {activeTab === 'communication' && (
      <VerificationCommunicationTab companyId={companyId} evidence={evidence} onNavigateTab={setActiveTab} onOpenGuideModal={onOpenGuideModal} />
    )}
    {activeTab === 'analytics' && (
      <VerificationAnalyticsTab analytics={analytics} companyId={companyId} onNavigateTab={setActiveTab} onOpenGuideModal={onOpenGuideModal} />
    )}
    {activeTab === 'guide' && <VerificationGuideTab onNavigateTab={setActiveTab} />}
  </div>
);
