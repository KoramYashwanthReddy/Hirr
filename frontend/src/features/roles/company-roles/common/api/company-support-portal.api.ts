import { companyRequest } from './company-api.client';
import {
  KnowledgeArticleDetail,
  KnowledgeArticleSummary,
  PublicServiceStatusOverview,
} from '../types/company-support.types';

export const companySupportPortalApi = {
  async searchKnowledge(query: string): Promise<KnowledgeArticleSummary[]> {
    const params = new URLSearchParams({ page: '0', size: '12' });
    if (query.trim()) params.set('query', query.trim());
    const res = await companyRequest<{ content?: KnowledgeArticleSummary[] }>(
      `/api/v1/support/knowledge/help-search?${params.toString()}`
    );
    return res?.content || [];
  },

  async getArticleDetail(identifier: string | number): Promise<KnowledgeArticleDetail> {
    return companyRequest<KnowledgeArticleDetail>(
      `/api/v1/support/self-service-portal/articles/${encodeURIComponent(String(identifier))}`
    );
  },

  async getPublicStatus(): Promise<PublicServiceStatusOverview> {
    return companyRequest<PublicServiceStatusOverview>('/api/v1/public/status');
  },
};
