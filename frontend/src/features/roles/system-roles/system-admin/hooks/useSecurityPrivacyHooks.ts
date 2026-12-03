import { useState, useEffect, useCallback } from 'react';
import { securityPrivacyApi } from '../api/security-privacy.api';
import { PrivacySummary, PrivacyRequest } from '../types/system-admin-security.types';

export function useSecurityPrivacy() {
  const [summary, setSummary] = useState<PrivacySummary | null>(null);
  const [requests, setRequests] = useState<PrivacyRequest[]>([]);
  const [loading, setLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, reqData] = await Promise.all([
        securityPrivacyApi.getSummary().catch(() => null),
        securityPrivacyApi.listRequests().catch(() => []),
      ]);
      setSummary(sumData);
      setRequests(reqData);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const submitRequest = async (subject: string, type: string) => {
    await securityPrivacyApi.submitRequest({ subjectIdentifier: subject, requestType: type });
    await loadData();
  };

  const previewDeletion = async (subject: string) => {
    return await securityPrivacyApi.generateDeletionPreview(subject);
  };

  return {
    summary,
    requests,
    loading,
    refresh: loadData,
    submitRequest,
    previewDeletion,
  };
}
