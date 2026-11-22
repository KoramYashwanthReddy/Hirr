import { useState, useEffect, useCallback } from 'react';
import { CompanyVerificationItem, VerificationEventItem } from '../types/system-admin.types';
import { systemAdminVerificationsApi } from '../api/system-admin-verifications.api';

export type VerificationDetailTab = 'signals' | 'profile' | 'history' | 'decision';

export const useVerificationDetail = (companyId: number | string | null) => {
  const [verification, setVerification] = useState<CompanyVerificationItem | null>(null);
  const [events, setEvents] = useState<VerificationEventItem[]>([]);
  const [activeTab, setActiveTab] = useState<VerificationDetailTab>('signals');
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);

  const fetchDetail = useCallback(async (id: number | string) => {
    setIsLoading(true);
    try {
      const [v, ev] = await Promise.all([
        systemAdminVerificationsApi.getVerificationDetails(id),
        systemAdminVerificationsApi.getVerificationEvents(id),
      ]);
      setVerification(v);
      setEvents(ev);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    if (companyId) {
      setActiveTab('signals');
      fetchDetail(companyId);
    } else {
      setVerification(null);
      setEvents([]);
    }
  }, [companyId, fetchDetail]);

  const submitDecision = async (
    action: string,
    reason?: string,
    internalNotes?: string,
    requestedInformationItems?: string[]
  ): Promise<boolean> => {
    if (!companyId) return false;
    setIsSubmitting(true);
    try {
      const updated = await systemAdminVerificationsApi.handleReviewAction(companyId, {
        action,
        reason,
        internalNotes,
        requestedInformationItems,
      });
      if (updated) {
        setVerification(updated);
        // Refresh events to show new event
        const ev = await systemAdminVerificationsApi.getVerificationEvents(companyId);
        setEvents(ev);
        return true;
      }
      return false;
    } finally {
      setIsSubmitting(false);
    }
  };

  return {
    verification,
    events,
    activeTab,
    isLoading,
    isSubmitting,
    setActiveTab,
    submitDecision,
    refresh: () => companyId && fetchDetail(companyId),
  };
};
