import { useState, useEffect, useCallback } from 'react';
import { CompanyVerificationItem, VerificationEventItem } from '../types/system-admin.types';
import {
  VerificationWorkflowCaseItem,
  VerificationWorkflowStageItem,
} from '../types/verification-stages.types';
import { systemAdminVerificationsApi } from '../api/system-admin-verifications.api';
import { buildDefaultStages } from '../utils/verification-stages.utils';

export type VerificationDetailTab = 'stages' | 'signals' | 'profile' | 'history' | 'decision';

export const useVerificationDetail = (companyId: number | string | null) => {
  const [verification, setVerification] = useState<CompanyVerificationItem | null>(null);
  const [events, setEvents] = useState<VerificationEventItem[]>([]);
  const [workflowCase, setWorkflowCase] = useState<VerificationWorkflowCaseItem | null>(null);
  const [stages, setStages] = useState<VerificationWorkflowStageItem[]>([]);
  const [selectedStageKey, setSelectedStageKey] = useState<string>('REGISTRATION');
  const [activeTab, setActiveTab] = useState<VerificationDetailTab>('stages');
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);

  const fetchDetail = useCallback(async (id: number | string) => {
    setIsLoading(true);
    try {
      const [v, ev, wf] = await Promise.all([
        systemAdminVerificationsApi.getVerificationDetails(id),
        systemAdminVerificationsApi.getVerificationEvents(id),
        systemAdminVerificationsApi.getVerificationWorkflow(id),
      ]);
      setVerification(v);
      setEvents(ev);
      setWorkflowCase(wf);
      if (wf?.stages && wf.stages.length > 0) {
        setStages(wf.stages);
        setSelectedStageKey(wf.currentStageKey || wf.stages[0].stageKey);
      } else {
        const defaults = buildDefaultStages(v);
        setStages(defaults);
        setSelectedStageKey('REGISTRATION');
      }
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    if (companyId) {
      setActiveTab('stages');
      fetchDetail(companyId);
    } else {
      setVerification(null);
      setEvents([]);
      setWorkflowCase(null);
      setStages([]);
    }
  }, [companyId, fetchDetail]);

  const submitDecision = async (
    action: string,
    reason?: string,
    internalNotes?: string,
    requestedItems?: string[]
  ): Promise<boolean> => {
    if (!companyId) return false;
    setIsSubmitting(true);
    try {
      const updated = await systemAdminVerificationsApi.handleReviewAction(companyId, {
        action,
        reason,
        internalNotes,
        requestedInformationItems: requestedItems,
      });
      if (updated) {
        setVerification(updated);
        const [ev, wf] = await Promise.all([
          systemAdminVerificationsApi.getVerificationEvents(companyId),
          systemAdminVerificationsApi.getVerificationWorkflow(companyId),
        ]);
        setEvents(ev);
        if (wf?.stages?.length) setStages(wf.stages);
        else setStages(buildDefaultStages(updated));
        return true;
      }
      return false;
    } finally {
      setIsSubmitting(false);
    }
  };

  const reviewStage = async (
    stageKey: string,
    decision: string,
    notes?: string,
    reason?: string,
    requestedFields?: string[]
  ): Promise<boolean> => {
    if (!companyId) return false;
    setIsSubmitting(true);
    try {
      const updatedStage = await systemAdminVerificationsApi.reviewWorkflowStage(stageKey, companyId, {
        decision,
        notes,
        reason,
        requestedFields,
      });
      if (updatedStage) {
        setStages((prev) =>
          prev.map((s) => (s.stageKey === stageKey ? { ...s, ...updatedStage } : s))
        );
      } else {
        const nextStatus = decision === 'APPROVE' ? 'COMPLETED' : decision === 'REJECT' ? 'REJECTED' : 'ACTION_REQUIRED';
        setStages((prev) =>
          prev.map((s) => (s.stageKey === stageKey ? { ...s, status: nextStatus, reviewNotes: notes } : s))
        );
      }
      return true;
    } finally {
      setIsSubmitting(false);
    }
  };

  return {
    verification,
    events,
    workflowCase,
    stages,
    selectedStageKey,
    activeTab,
    isLoading,
    isSubmitting,
    setSelectedStageKey,
    setActiveTab,
    submitDecision,
    reviewStage,
    refresh: () => companyId && fetchDetail(companyId),
  };
};
