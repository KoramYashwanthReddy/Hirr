import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  GuidedTicketConfig,
  GuidedTicketPayload,
  SupportAttachmentItem,
  SupportCustomField,
  SupportDashboardData,
  SupportFeedbackEligibility,
  SupportFeedbackRecord,
  SupportMessageItem,
  SupportPreferences,
  SupportTicketFilters,
  SupportTicketPage,
  SupportTicketSummary,
  SupportTicketTimeline,
} from '../types/company-support.types';

export const companySupportApi = {
  async getDashboard(): Promise<SupportDashboardData> {
    const companyId = await resolveActiveCompanyId();
    const qs = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
    return companyRequest<SupportDashboardData>(`/api/v1/support/customer/dashboard${qs}`);
  },

  async searchTickets(filters: SupportTicketFilters, page = 0, size = 15): Promise<SupportTicketPage> {
    const companyId = await resolveActiveCompanyId();
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (companyId) params.set('companyId', companyId);
    if (filters.query.trim()) params.set('query', filters.query.trim());
    if (filters.status) params.set('status', filters.status);
    if (filters.priority) params.set('priority', filters.priority);
    return companyRequest<SupportTicketPage>(`/api/v1/support/customer/tickets/search?${params.toString()}`);
  },

  async getGuidedConfig(): Promise<GuidedTicketConfig> {
    return companyRequest<GuidedTicketConfig>('/api/v1/support/ticket-requests/configuration');
  },

  async getCustomFields(categoryId?: number, subcategoryId?: number): Promise<SupportCustomField[]> {
    const params = new URLSearchParams();
    if (categoryId) params.set('categoryId', String(categoryId));
    if (subcategoryId) params.set('subcategoryId', String(subcategoryId));
    const qs = params.toString();
    return companyRequest<SupportCustomField[]>(`/api/v1/support/ticket-requests/custom-fields${qs ? `?${qs}` : ''}`);
  },

  async submitGuidedTicket(payload: GuidedTicketPayload): Promise<SupportTicketSummary> {
    const companyId = await resolveActiveCompanyId();
    const idempotencyKey = payload.idempotencyKey || `sup-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    return companyRequest<SupportTicketSummary>('/api/v1/support/ticket-requests/guided-submit', {
      method: 'POST',
      headers: { 'Idempotency-Key': idempotencyKey },
      body: JSON.stringify({ ...payload, companyId: payload.companyId || companyId || undefined, channel: 'WEB_PORTAL', idempotencyKey }),
    });
  },

  async getTimeline(reference: string): Promise<SupportTicketTimeline> {
    return companyRequest<SupportTicketTimeline>(`/api/v1/support/customer/tickets/${encodeURIComponent(reference)}/timeline`);
  },

  async getMessages(reference: string): Promise<SupportMessageItem[]> {
    const res = await companyRequest<{ content?: SupportMessageItem[]; messages?: SupportMessageItem[] }>(
      `/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages?page=0&size=50`
    );
    return res?.content || res?.messages || [];
  },

  async postMessage(reference: string, content: string): Promise<SupportMessageItem> {
    return companyRequest<SupportMessageItem>(
      `/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages`,
      { method: 'POST', body: JSON.stringify({ content, clientIdempotencyKey: `msg-${Date.now()}` }) }
    );
  },

  async getAttachments(reference: string): Promise<SupportAttachmentItem[]> {
    const res = await companyRequest<SupportAttachmentItem[] | { attachments?: SupportAttachmentItem[] }>(
      `/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`
    );
    return Array.isArray(res) ? res : res?.attachments || [];
  },

  async uploadAttachment(reference: string, file: File): Promise<SupportAttachmentItem> {
    const form = new FormData();
    form.append('file', file);
    return companyRequest<SupportAttachmentItem>(
      `/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`,
      { method: 'POST', body: form }
    );
  },

  async getFeedbackEligibility(reference: string): Promise<SupportFeedbackEligibility> {
    return companyRequest<SupportFeedbackEligibility>(
      `/api/v1/support/tickets/${encodeURIComponent(reference)}/feedback/eligibility`
    );
  },

  async submitFeedback(reference: string, rating: number, comment?: string): Promise<SupportFeedbackRecord> {
    return companyRequest<SupportFeedbackRecord>(
      `/api/v1/support/tickets/${encodeURIComponent(reference)}/feedback`,
      { method: 'POST', body: JSON.stringify({ rating, comment, idempotencyKey: `fb-${reference}-${Date.now()}` }) }
    );
  },

  async getPreferences(): Promise<SupportPreferences> {
    return companyRequest<SupportPreferences>('/api/v1/support/preferences');
  },

  async updatePreferences(prefs: SupportPreferences): Promise<SupportPreferences> {
    return companyRequest<SupportPreferences>('/api/v1/support/preferences', {
      method: 'PUT',
      body: JSON.stringify(prefs),
    });
  },
};
