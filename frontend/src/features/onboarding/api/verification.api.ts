import {
  CompanyMembership,
  VerificationWorkflow,
  VerificationCaseOverview,
  VerificationCompanyProfile,
  VerificationCorrectionItem,
  VerificationConversation,
  VerificationMessage,
  VerificationAnalyticsData,
  VerificationDocument,
} from '../types/onboarding.types';

const JSON_HEADERS = { 'Content-Type': 'application/json', Accept: 'application/json' };

const getAuthHeaders = (): Record<string, string> => {
  const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
  return token ? { Authorization: `Bearer ${token}` } : {};
};

async function apiFetch<T>(url: string, options: RequestInit = {}): Promise<{ success: boolean; data?: T; message?: string }> {
  try {
    const res = await fetch(url, {
      ...options,
      headers: { ...JSON_HEADERS, ...getAuthHeaders(), ...(options.headers || {}) },
    });
    const json = await res.json().catch(() => null);
    if (!res.ok) return { success: false, message: json?.message || `HTTP ${res.status}` };
    return { success: true, data: (json?.data !== undefined ? json.data : json) as T };
  } catch (err) {
    return { success: false, message: err instanceof Error ? err.message : 'Network error' };
  }
}

export const verificationWorkspaceApi = {
  getMemberships: () => apiFetch<CompanyMembership[]>('/api/company/my-memberships'),
  getWorkflow: (companyId: string | number) =>
    apiFetch<VerificationWorkflow>(`/api/company-verification/workflow?companyId=${encodeURIComponent(companyId)}`),
  getOverview: (companyId: string | number) =>
    apiFetch<VerificationCaseOverview>(`/api/v1/company-verification/overview?companyId=${encodeURIComponent(companyId)}`),
  getCompanyInfo: (companyId: string | number) =>
    apiFetch<VerificationCompanyProfile>(`/api/v1/company-verification/company-info?companyId=${encodeURIComponent(companyId)}`),
  updateCompanyInfo: (companyId: string | number, data: Partial<VerificationCompanyProfile>) =>
    apiFetch<VerificationCompanyProfile>(`/api/v1/company-verification/company-info?companyId=${encodeURIComponent(companyId)}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    }),
  getEvidence: (companyId: string | number) =>
    apiFetch<VerificationDocument[]>(`/api/v1/company-verification/evidence?companyId=${encodeURIComponent(companyId)}`),
  getCorrections: (companyId: string | number) =>
    apiFetch<VerificationCorrectionItem[]>(`/api/v1/company-verification/corrections?companyId=${encodeURIComponent(companyId)}`),
  respondToCorrection: (companyId: string | number, correctionId: string | number, responseText: string) =>
    apiFetch(`/api/v1/company-verification/corrections/${encodeURIComponent(correctionId)}/respond?companyId=${encodeURIComponent(companyId)}`, {
      method: 'POST',
      body: JSON.stringify({ response: responseText }),
    }),
  startStage: (companyId: string | number, stageKey: string) =>
    apiFetch(`/api/company-verification/workflow/stages/${encodeURIComponent(stageKey)}/start?companyId=${encodeURIComponent(companyId)}`, {
      method: 'POST',
    }),
  saveStageDraft: (companyId: string | number, stageKey: string, dataMap: Record<string, unknown>) =>
    apiFetch(`/api/company-verification/workflow/stages/${encodeURIComponent(stageKey)}/save?companyId=${encodeURIComponent(companyId)}`, {
      method: 'PUT',
      body: JSON.stringify({ stageKey, dataMap }),
    }),
  submitStage: (companyId: string | number, stageKey: string, dataMap: Record<string, unknown>, declarationAccepted: boolean, submissionNotes?: string) =>
    apiFetch(`/api/v1/company-verification/stages/${encodeURIComponent(stageKey)}/submit?companyId=${encodeURIComponent(companyId)}`, {
      method: 'POST',
      body: JSON.stringify({ stageKey, declarationAccepted, stageData: dataMap, submissionNotes }),
    }),
  uploadEvidence: async (caseId: string, documentType: string, file: File, stageKey?: string) => {
    const typeMapping: Record<string, string> = {
      TAX_IDENTIFICATION_DOCUMENT: 'TAX_REGISTRATION',
      DOMAIN_OWNERSHIP_PROOF: 'OTHER',
      UTILITY_BILL_LEASE: 'UTILITY_BILL',
      AUTHORIZED_SIGNATORY_LETTER: 'AUTHORIZATION_LETTER',
    };
    const resolvedType = typeMapping[documentType] || documentType;
    const formData = new FormData();
    formData.append('caseId', caseId);
    formData.append('documentType', resolvedType);
    formData.append('file', file);
    if (stageKey) formData.append('stageKey', stageKey);
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
    try {
      const res = await fetch('/api/company-verification/documents', {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        body: formData,
      });
      const json = await res.json().catch(() => null);
      if (!res.ok) return { success: false, message: json?.message || 'Upload failed' };
      return { success: true, data: json?.data || json };
    } catch (err) {
      return { success: false, message: err instanceof Error ? err.message : 'Network error' };
    }
  },
  getConversations: (companyId: string | number) =>
    apiFetch<VerificationConversation[]>(`/api/v1/company-verification/communications/conversations?companyId=${encodeURIComponent(companyId)}`),
  getMessages: (companyId: string | number, conversationId: string | number) =>
    apiFetch<VerificationMessage[]>(
      `/api/v1/company-verification/communications/conversations/${encodeURIComponent(conversationId)}/messages?companyId=${encodeURIComponent(companyId)}`
    ),
  sendMessage: (
    companyId: string | number,
    conversationId: string | number,
    payload: { content: string; messageType?: string; attachmentDocumentId?: string }
  ) =>
    apiFetch(
      `/api/v1/company-verification/communications/conversations/${encodeURIComponent(conversationId)}/messages?companyId=${encodeURIComponent(companyId)}`,
      { method: 'POST', body: JSON.stringify(payload) }
    ),
  createConversation: (
    companyId: string | number,
    payload: { topic: string; initialMessage: string; stageType?: string; correctionRequestId?: string }
  ) =>
    apiFetch<VerificationConversation>(`/api/v1/company-verification/communications/conversations?companyId=${encodeURIComponent(companyId)}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getAnalytics: (companyId: string | number) =>
    apiFetch<VerificationAnalyticsData>(`/api/v1/company-verification/reports/analytics?companyId=${encodeURIComponent(companyId)}`),
  reconcileStatus: (companyId: string | number) =>
    apiFetch(`/api/v1/company-verification/sync/reconcile?companyId=${encodeURIComponent(companyId)}`, { method: 'POST' }),
};
