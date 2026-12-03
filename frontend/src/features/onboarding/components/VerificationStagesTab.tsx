import React, { useState, useMemo } from 'react';
import {
  VerificationWorkflow,
  VerificationTabKey,
  VerificationCompanyProfile,
  VerificationCorrectionItem,
  VerificationCaseOverview,
  CompanyVerificationStatus,
  VerificationDocument,
} from '../types/onboarding.types';
import { buildDynamicStagesData } from '../data/verificationStages.data';
import { VerificationStageOverviewView } from './VerificationStageOverviewView';
import { VerificationTimelineView } from './VerificationTimelineView';
import { VerificationStageDetailView } from './VerificationStageDetailView';
import { VerificationStageFormModal } from './VerificationStageFormModal';
import { verificationWorkspaceApi } from '../api/verification.api';

interface StagesTabProps {
  workflow?: VerificationWorkflow | null;
  companyId: string | number | null;
  onRefresh: () => void;
  onUploadEvidence: (docType: string, file: File, stageKey?: string) => Promise<void>;
  isUploading: boolean;
  onNavigateTab?: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
  profile?: VerificationCompanyProfile | null;
  user?: { name?: string; email?: string; role?: string } | null;
  overview?: VerificationCaseOverview | null;
  corrections?: VerificationCorrectionItem[];
  statusData?: CompanyVerificationStatus | null;
  evidence?: VerificationDocument[];
  activeStageKey?: string;
  onSelectStage?: (stageKey: string) => void;
  isExternalModalOpen?: boolean;
  onCloseExternalModal?: () => void;
  externalModalStageKey?: string | null;
  onActivateWorkspace?: () => void;
}

const STAGE_KEYS = ['stage1', 'stage2', 'stage3', 'stage4', 'stage5', 'stage6'] as const;

export const VerificationStagesTab: React.FC<StagesTabProps> = ({
  companyId,
  onRefresh,
  onUploadEvidence,
  isUploading,
  onNavigateTab,
  onOpenGuideModal,
  profile = null,
  user = null,
  workflow = null,
  overview = null,
  corrections = [],
  evidence = [],
  activeStageKey = 'stage1',
  onSelectStage,
  isExternalModalOpen = false,
  onCloseExternalModal,
  externalModalStageKey = null,
  onActivateWorkspace,
}) => {
  const [internalModalOpen, setInternalModalOpen] = useState(false);
  const [internalModalStageKey, setInternalModalStageKey] = useState<string | null>(null);

  const [localModifications, setLocalModifications] = useState<Record<string, { note: string; timestamp: string; fields?: Record<string, string> }>>(() => {
    try {
      const raw = localStorage.getItem('hyrr_stage_modifications');
      return raw ? JSON.parse(raw) : {};
    } catch {
      return {};
    }
  });

  const savedDossier = useMemo(() => {
    try {
      const raw = localStorage.getItem('hyrr_registration_dossier');
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }, []);

  const stagesData = useMemo(() => {
    const rawStages = workflow?.stages && workflow.stages.length > 0 ? workflow.stages : (overview as any)?.stages || [];
    const data = buildDynamicStagesData({
      rawStages,
      overview,
      evidence,
      corrections,
      profile,
      user,
      savedDossier,
    });
    Object.entries(localModifications).forEach(([stKey, mod]) => {
      if (data[stKey]) {
        data[stKey].companyResponse = mod.note;
        data[stKey].companyResponseAt = mod.timestamp;
        if (mod.fields) {
          Object.entries(mod.fields).forEach(([fKey, val]) => {
            if (data[stKey].filledData[fKey]) {
              data[stKey].filledData[fKey].value = val;
            }
          });
        }
        data[stKey].status = 'UNDER_REVIEW';
        data[stKey].statusLabel = 'Pending Approval • In Review';
        data[stKey].reviewNotes = `Modifications submitted by applicant on ${mod.timestamp}. Awaiting compliance review.`;
      }
    });
    return data;
  }, [workflow, overview, evidence, corrections, profile, user, savedDossier, localModifications]);

  const handleSubmitModal = async (stageId: string, formValues: Record<string, string>, responseNote: string, file?: File | null) => {
    const now = new Date().toLocaleString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit' });
    const updated = { ...localModifications, [stageId]: { note: responseNote, timestamp: now, fields: formValues } };
    setLocalModifications(updated);
    localStorage.setItem('hyrr_stage_modifications', JSON.stringify(updated));

    if (file && onUploadEvidence) {
      await onUploadEvidence('SUPPORTING_EVIDENCE', file, stagesData[stageId]?.canonicalKey || stageId);
    }

    if (companyId) {
      const canonical = stagesData[stageId]?.canonicalKey || stageId;
      const matched = corrections.find((c) => c.stageKey === canonical || c.stageKey === stageId);
      if (matched) {
        await verificationWorkspaceApi.respondToCorrection(companyId, matched.id, responseNote);
      } else {
        await verificationWorkspaceApi.saveStageDraft(companyId, canonical, { formValues, responseNote });
      }
      onRefresh();
    }
  };

  const handleStageSelect = (key: string) => {
    if (onSelectStage) {
      onSelectStage(key);
    } else if (onNavigateTab) {
      onNavigateTab(key as VerificationTabKey);
    }
  };

  const isModalOpen = isExternalModalOpen || internalModalOpen;
  const modalStageKey = externalModalStageKey || internalModalStageKey || activeStageKey;
  const modalStage = stagesData[modalStageKey] || stagesData[activeStageKey] || null;

  const currentStage = stagesData[activeStageKey] || null;

  return (
    <div className="space-y-6 w-full">
      {/* Main Content Area without duplicate sidebar */}
      {activeStageKey === 'stages' || activeStageKey === 'overview' ? (
        <VerificationStageOverviewView
          stagesData={stagesData}
          onSelectStage={handleStageSelect}
          onOpenGuideModal={onOpenGuideModal}
          onNavigateTimeline={() => handleStageSelect('timeline')}
          onActivateWorkspace={onActivateWorkspace}
        />
      ) : activeStageKey === 'timeline' ? (
        <VerificationTimelineView
          stagesData={stagesData}
          onSelectStage={handleStageSelect}
          onNavigateOverview={() => handleStageSelect('stages')}
          onOpenGuideModal={onOpenGuideModal}
        />
      ) : currentStage ? (
        <VerificationStageDetailView
          stage={currentStage}
          allStageIds={[...STAGE_KEYS]}
          onSelectStage={handleStageSelect}
          onSubmitModification={(sId, note, file) => handleSubmitModal(sId, {}, note, file)}
          onOpenFormModal={() => {
            setInternalModalStageKey(activeStageKey);
            setInternalModalOpen(true);
          }}
          isUploading={isUploading}
        />
      ) : null}

      {/* Stage Modifications Form Dialog */}
      <VerificationStageFormModal
        isOpen={isModalOpen}
        onClose={() => {
          setInternalModalOpen(false);
          setInternalModalStageKey(null);
          if (onCloseExternalModal) onCloseExternalModal();
        }}
        stage={modalStage}
        onSubmit={handleSubmitModal}
        isUploading={isUploading}
      />
    </div>
  );
};
