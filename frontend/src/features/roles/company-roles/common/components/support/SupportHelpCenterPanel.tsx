import React, { useState } from 'react';
import { Activity, BookOpen, Search, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  KnowledgeArticleDetail,
  KnowledgeArticleSummary,
  PublicServiceStatusOverview,
} from '../../types/company-support.types';

export interface SupportHelpCenterPanelProps {
  articles: KnowledgeArticleSummary[];
  serviceStatus: PublicServiceStatusOverview | null;
  onSearch: (query: string) => Promise<void>;
  onLoadArticle: (id: number) => Promise<KnowledgeArticleDetail>;
}

export const SupportHelpCenterPanel: React.FC<SupportHelpCenterPanelProps> = ({
  articles,
  serviceStatus,
  onSearch,
  onLoadArticle,
}) => {
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState<KnowledgeArticleDetail | null>(null);
  const [loadingArticle, setLoadingArticle] = useState(false);

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    await onSearch(query);
  };

  const openArticle = async (id: number) => {
    setLoadingArticle(true);
    try {
      setSelected(await onLoadArticle(id));
    } finally {
      setLoadingArticle(false);
    }
  };

  return (
    <div className="space-y-5">
      {serviceStatus && (
        <div className={`${companyRoleStyles.card} flex flex-col sm:flex-row sm:items-center justify-between gap-3`}>
          <div className="flex items-center gap-3">
            <Activity className="w-5 h-5 text-[#2563EB]" />
            <div>
              <div className="text-sm font-semibold">Platform Status: {serviceStatus.overallSystemStatus}</div>
              <div className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{serviceStatus.overallStatusMessage || 'All core services monitored.'}</div>
            </div>
          </div>
          <span className={companyRoleStyles.badge}>{serviceStatus.services?.length || 0} services monitored</span>
        </div>
      )}

      <form onSubmit={handleSearch} className="flex gap-2">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search help articles, billing guides, and troubleshooting..."
            className={`${companyRoleStyles.input} pl-9`}
          />
        </div>
        <button type="submit" className={companyRoleStyles.primaryBtn}>Search</button>
      </form>

      {selected && (
        <div className={`${companyRoleStyles.card} space-y-3`}>
          <div className="flex items-start justify-between gap-3">
            <div>
              <span className={companyRoleStyles.badge}>{selected.categoryName || 'Knowledge Base'}</span>
              <h3 className="font-display text-base font-semibold mt-1">{selected.title}</h3>
            </div>
            <button type="button" onClick={() => setSelected(null)} className={companyRoleStyles.secondaryBtn}>
              <X className="w-3.5 h-3.5" /> Close
            </button>
          </div>
          <div className="text-xs whitespace-pre-wrap text-[#09090B] dark:text-[#FAFAFA] leading-relaxed">
            {selected.content || selected.body || selected.summary || 'No content available.'}
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {articles.length === 0 ? (
          <div className={`${companyRoleStyles.card} md:col-span-2 lg:col-span-3 text-xs text-[#71717A]`}>
            No knowledge articles matched your search.
          </div>
        ) : (
          articles.map((art) => (
            <button
              key={art.id}
              type="button"
              disabled={loadingArticle}
              onClick={() => openArticle(art.id)}
              className={`${companyRoleStyles.card} text-left hover:border-[#2563EB] transition-colors cursor-pointer`}
            >
              <div className="flex items-center gap-1.5 text-xs text-[#2563EB] mb-1.5">
                <BookOpen className="w-3.5 h-3.5" />
                <span>{art.categoryName || 'Guide'}</span>
              </div>
              <div className="font-display text-sm font-semibold">{art.title}</div>
              {art.summary && <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-1 line-clamp-2">{art.summary}</p>}
            </button>
          ))
        )}
      </div>
    </div>
  );
};
