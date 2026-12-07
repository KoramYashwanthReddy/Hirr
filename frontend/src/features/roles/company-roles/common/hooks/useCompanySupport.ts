import { useCallback, useEffect, useState } from 'react';
import { companySupportApi } from '../api/company-support.api';
import { companySupportPortalApi } from '../api/company-support-portal.api';
import { CompanyApiError } from '../types/company-common.types';
import {
  GuidedTicketConfig,
  GuidedTicketPayload,
  KnowledgeArticleSummary,
  PublicServiceStatusOverview,
  SupportAttachmentItem,
  SupportDashboardData,
  SupportFeedbackEligibility,
  SupportMessageItem,
  SupportPreferences,
  SupportTicketFilters,
  SupportTicketSummary,
  SupportTicketTimeline,
} from '../types/company-support.types';

export function useCompanySupport() {
  const [dashboard, setDashboard] = useState<SupportDashboardData | null>(null);
  const [tickets, setTickets] = useState<SupportTicketSummary[]>([]);
  const [guidedConfig, setGuidedConfig] = useState<GuidedTicketConfig | null>(null);
  const [preferences, setPreferences] = useState<SupportPreferences | null>(null);
  const [articles, setArticles] = useState<KnowledgeArticleSummary[]>([]);
  const [serviceStatus, setServiceStatus] = useState<PublicServiceStatusOverview | null>(null);
  const [filters, setFilters] = useState<SupportTicketFilters>({ query: '', status: '', priority: '' });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const [selectedTicket, setSelectedTicket] = useState<SupportTicketSummary | null>(null);
  const [timeline, setTimeline] = useState<SupportTicketTimeline | null>(null);
  const [messages, setMessages] = useState<SupportMessageItem[]>([]);
  const [attachments, setAttachments] = useState<SupportAttachmentItem[]>([]);
  const [feedbackEligibility, setFeedbackEligibility] = useState<SupportFeedbackEligibility | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);

  const loadAll = useCallback(async (activeFilters: SupportTicketFilters = filters) => {
    setLoading(true);
    setError(null);
    try {
      const [dash, page, cfg, prefs, kb, status] = await Promise.all([
        companySupportApi.getDashboard().catch(() => null),
        companySupportApi.searchTickets(activeFilters),
        companySupportApi.getGuidedConfig().catch(() => null),
        companySupportApi.getPreferences().catch(() => null),
        companySupportPortalApi.searchKnowledge('').catch(() => []),
        companySupportPortalApi.getPublicStatus().catch(() => null),
      ]);
      setDashboard(dash);
      setTickets(page?.content || dash?.recentTickets || []);
      setGuidedConfig(cfg);
      setPreferences(prefs);
      setArticles(kb);
      setServiceStatus(status);
    } catch (err) {
      const apiErr = err as CompanyApiError;
      setError({
        status: apiErr?.status || 500,
        message: apiErr?.message || 'Unable to load support workspace.',
        correlationId: apiErr?.correlationId,
      });
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    void loadAll(filters);
  }, [filters.status, filters.priority]);

  const openTicket = useCallback(async (ticket: SupportTicketSummary) => {
    setSelectedTicket(ticket);
    setDetailLoading(true);
    try {
      const [tl, msgs, atts, elig] = await Promise.all([
        companySupportApi.getTimeline(ticket.publicReference).catch(() => null),
        companySupportApi.getMessages(ticket.publicReference).catch(() => []),
        companySupportApi.getAttachments(ticket.publicReference).catch(() => []),
        companySupportApi.getFeedbackEligibility(ticket.publicReference).catch(() => null),
      ]);
      setTimeline(tl);
      setMessages(msgs);
      setAttachments(atts);
      setFeedbackEligibility(elig);
    } finally {
      setDetailLoading(false);
    }
  }, []);

  const closeTicket = useCallback(() => {
    setSelectedTicket(null);
    setTimeline(null);
    setMessages([]);
    setAttachments([]);
    setFeedbackEligibility(null);
  }, []);

  return {
    dashboard,
    tickets,
    guidedConfig,
    preferences,
    articles,
    serviceStatus,
    filters,
    setFilters,
    loading,
    error,
    selectedTicket,
    timeline,
    messages,
    attachments,
    feedbackEligibility,
    detailLoading,
    openTicket,
    closeTicket,
    reload: () => loadAll(filters),
    loadCustomFields: (catId?: number, subId?: number) => companySupportApi.getCustomFields(catId, subId),
    submitTicket: async (p: GuidedTicketPayload) => { await companySupportApi.submitGuidedTicket(p); await loadAll(filters); },
    postMessage: async (ref: string, content: string) => {
      await companySupportApi.postMessage(ref, content);
      setMessages(await companySupportApi.getMessages(ref));
    },
    uploadAttachment: async (ref: string, file: File) => {
      await companySupportApi.uploadAttachment(ref, file);
      setAttachments(await companySupportApi.getAttachments(ref));
    },
    submitFeedback: async (ref: string, rating: number, comment?: string) => {
      await companySupportApi.submitFeedback(ref, rating, comment);
      setFeedbackEligibility(await companySupportApi.getFeedbackEligibility(ref));
    },
    savePreferences: async (p: SupportPreferences) => { setPreferences(await companySupportApi.updatePreferences(p)); },
    searchArticles: async (q: string) => { setArticles(await companySupportPortalApi.searchKnowledge(q)); },
    loadArticleDetail: (id: number) => companySupportPortalApi.getArticleDetail(id),
  };
}
