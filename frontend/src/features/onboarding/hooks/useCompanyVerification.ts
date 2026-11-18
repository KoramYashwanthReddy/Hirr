import { useState, useEffect, useCallback } from 'react';
import { onboardingApi } from '../api/onboarding.api';
import { verificationWorkspaceApi } from '../api/verification.api';
import {
  CompanyVerificationStatus,
  VerificationCaseOverview,
  VerificationWorkflow,
  VerificationDocument,
  VerificationCorrectionItem,
  VerificationAnalyticsData,
  VerificationCompanyProfile,
  VerificationTabKey,
  CompanyMembership,
} from '../types/onboarding.types';

export const useCompanyVerification = () => {
  const [memberships, setMemberships] = useState<CompanyMembership[]>([]);
  const [companyId, setCompanyId] = useState<string | number | null>(null);
  const [statusData, setStatusData] = useState<CompanyVerificationStatus | null>(null);
  const [overview, setOverview] = useState<VerificationCaseOverview | null>(null);
  const [workflow, setWorkflow] = useState<VerificationWorkflow | null>(null);
  const [evidence, setEvidence] = useState<VerificationDocument[]>([]);
  const [corrections, setCorrections] = useState<VerificationCorrectionItem[]>([]);
  const [analytics, setAnalytics] = useState<VerificationAnalyticsData | null>(null);
  const [profile, setProfile] = useState<VerificationCompanyProfile | null>(null);
  const [activeTab, setActiveTab] = useState<VerificationTabKey>('overview');
  const [isLoading, setIsLoading] = useState(true);
  const [isUploading, setIsUploading] = useState(false);
  const [isSyncing, setIsSyncing] = useState(false);
  const [feedback, setFeedback] = useState<{ message: string; type: 'success' | 'error' } | null>(null);
  const [user] = useState<{ name?: string; email?: string; role?: string } | null>(() => {
    try {
      const stored = localStorage.getItem('hyrr_user_data') || localStorage.getItem('user');
      return stored ? JSON.parse(stored) : null;
    } catch {
      return null;
    }
  });

  const handleLogout = () => {
    ['hyrr_access_token', 'token', 'hyrr_refresh_token', 'hyrr_user_data', 'user'].forEach((k) => localStorage.removeItem(k));
    window.location.replace('/login');
  };

  const fetchMemberships = useCallback(async () => {
    const res = await verificationWorkspaceApi.getMemberships();
    if (res.success && res.data && res.data.length > 0) {
      setMemberships(res.data);
      const saved = localStorage.getItem('hyrr_company_id');
      const found = res.data.find((m) => String(m.companyId) === String(saved));
      setCompanyId(found ? found.companyId : res.data[0].companyId);
    }
  }, []);

  const fetchWorkspace = useCallback(async () => {
    try {
      const empty = <T>(): Promise<{ success: boolean; data?: T }> => Promise.resolve({ success: false });
      const [sRes, wRes, oRes, eRes, cRes, aRes, pRes] = await Promise.all([
        onboardingApi.getCompanyVerificationStatus(),
        companyId ? verificationWorkspaceApi.getWorkflow(companyId) : empty<VerificationWorkflow>(),
        companyId ? verificationWorkspaceApi.getOverview(companyId) : empty<VerificationCaseOverview>(),
        companyId ? verificationWorkspaceApi.getEvidence(companyId) : empty<VerificationDocument[]>(),
        companyId ? verificationWorkspaceApi.getCorrections(companyId) : empty<VerificationCorrectionItem[]>(),
        companyId ? verificationWorkspaceApi.getAnalytics(companyId) : empty<VerificationAnalyticsData>(),
        companyId ? verificationWorkspaceApi.getCompanyInfo(companyId) : empty<VerificationCompanyProfile>(),
      ]);
      if (sRes.success && sRes.data) setStatusData(sRes.data);
      if (wRes.success && wRes.data) setWorkflow(wRes.data);
      if (oRes.success && oRes.data) setOverview(oRes.data);
      if (eRes.success && eRes.data) setEvidence(eRes.data);
      if (cRes.success && cRes.data) setCorrections(cRes.data);
      if (aRes.success && aRes.data) setAnalytics(aRes.data);
      if (pRes.success && pRes.data) setProfile(pRes.data);
    } catch {
      setFeedback({ message: 'Error loading verification workspace.', type: 'error' });
    } finally {
      setIsLoading(false);
    }
  }, [companyId]);

  useEffect(() => {
    fetchMemberships();
  }, [fetchMemberships]);

  useEffect(() => {
    fetchWorkspace();
  }, [fetchWorkspace]);

  const handleUploadDocument = async (documentType: string, file: File, stageKey?: string) => {
    const caseId = statusData?.caseId || overview?.caseId || localStorage.getItem('hyrr_case_id') || '0';
    setIsUploading(true);
    setFeedback(null);
    const res = await verificationWorkspaceApi.uploadEvidence(caseId, documentType, file, stageKey);
    if (res.success) {
      setFeedback({ message: 'Document uploaded successfully.', type: 'success' });
      await fetchWorkspace();
    } else {
      setFeedback({ message: res.message || 'Upload failed.', type: 'error' });
    }
    setIsUploading(false);
  };

  const handleReconcileSync = async () => {
    if (!companyId || isSyncing) return;
    setIsSyncing(true);
    await verificationWorkspaceApi.reconcileStatus(companyId);
    await fetchWorkspace();
    setIsSyncing(false);
    setFeedback({ message: 'Verification status reconciled and synced.', type: 'success' });
  };

  const handleUpdateProfile = async (data: Partial<VerificationCompanyProfile>) => {
    if (!companyId) return;
    const res = await verificationWorkspaceApi.updateCompanyInfo(companyId, data);
    if (res.success && res.data) {
      setProfile(res.data);
      setFeedback({ message: 'Company information updated successfully.', type: 'success' });
    } else {
      setFeedback({ message: res.message || 'Failed to update company information.', type: 'error' });
    }
  };

  return {
    memberships,
    companyId,
    setCompanyId,
    statusData,
    overview,
    workflow,
    evidence,
    corrections,
    analytics,
    profile,
    activeTab,
    setActiveTab,
    isLoading,
    isUploading,
    isSyncing,
    feedback,
    setFeedback,
    handleUploadDocument,
    handleReconcileSync,
    handleUpdateProfile,
    handleLogout,
    user,
    refreshStatus: fetchWorkspace,
  };
};
