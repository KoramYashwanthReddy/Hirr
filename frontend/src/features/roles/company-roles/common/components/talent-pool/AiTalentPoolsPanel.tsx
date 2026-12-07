import React, { useEffect, useState } from 'react';
import { Sparkles, UserPlus } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTalentPoolApi } from '../../api/company-talent-pool.api';
import {
  AiTalentPoolCandidate,
  AiTalentPoolSummary,
  TalentPool,
} from '../../types/company-talent-pool.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStateBanner } from '../index';

export interface AiTalentPoolsPanelProps {
  pools: TalentPool[];
  onMemberAdded: () => void;
}

export const AiTalentPoolsPanel: React.FC<AiTalentPoolsPanelProps> = ({ pools, onMemberAdded }) => {
  const [archetypes, setArchetypes] = useState<AiTalentPoolSummary[]>([]);
  const [selectedPoolId, setSelectedPoolId] = useState<string | undefined>();
  const [candidates, setCandidates] = useState<AiTalentPoolCandidate[]>([]);
  const [query, setQuery] = useState('');
  const [targetPoolId, setTargetPoolId] = useState<number | undefined>(pools[0]?.id);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadCandidates = async (poolId?: string, q?: string) => {
    setLoading(true);
    try {
      const res = await companyTalentPoolApi.discoverAiCandidates({ poolId, query: q || undefined, size: 20 });
      setCandidates(res.content);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void companyTalentPoolApi.getAiPools()
      .then((list) => {
        setArchetypes(list);
        const first = list[0]?.poolId;
        setSelectedPoolId(first);
        return loadCandidates(first);
      })
      .catch((err) => { setError(err as CompanyApiError); setLoading(false); });
  }, []);

  const handleAddToPool = async (candidateId: number, fullName: string) => {
    if (!targetPoolId) return;
    setBusyId(candidateId);
    try {
      await companyTalentPoolApi.addMember(targetPoolId, {
        candidateUserId: candidateId,
        inclusionReason: `Added from AI Archetype ${selectedPoolId || ''}`,
        source: 'MANUAL',
      });
      setNotice(`${fullName} added to pool.`);
      onMemberAdded();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-5">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant="error" title="AI Talent Pool error" message={error.message} correlationId={error.correlationId} />}

      {archetypes.length > 0 && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {archetypes.map((a) => {
            const active = a.poolId === selectedPoolId;
            return (
              <button
                key={a.poolId}
                type="button"
                onClick={() => { setSelectedPoolId(a.poolId); void loadCandidates(a.poolId, query); }}
                className={`text-left p-4 rounded-xl border transition-colors ${active ? 'bg-[#EFF6FF] dark:bg-[#1E3A8A]/20 border-[#2563EB]' : 'bg-[#FFFFFF] dark:bg-[#121215] border-[#E4E4E7] dark:border-[#27272A]'}`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="font-display text-sm font-semibold inline-flex items-center gap-1.5"><Sparkles className="w-3.5 h-3.5 text-[#2563EB]" /> {a.poolName}</span>
                  <span className={companyRoleStyles.badge}>{a.candidateCount}</span>
                </div>
                <p className="mt-1 text-xs text-[#71717A] line-clamp-2">{a.description || a.category || 'AI-ranked talent cohort'}</p>
                {a.primarySkills && a.primarySkills.length > 0 && (
                  <div className="mt-2 flex flex-wrap gap-1">
                    {a.primarySkills.slice(0, 4).map((s) => (
                      <span key={s} className="px-2 py-0.5 rounded-full text-[10px] bg-[#F4F4F5] dark:bg-[#27272A]">{s}</span>
                    ))}
                  </div>
                )}
              </button>
            );
          })}
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Filter matched candidates..." className={`${companyRoleStyles.input} w-64`} />
          <button type="button" onClick={() => void loadCandidates(selectedPoolId, query)} className={companyRoleStyles.secondaryBtn}>Filter</button>
        </div>
        {pools.length > 0 && (
          <select value={targetPoolId || ''} onChange={(e) => setTargetPoolId(Number(e.target.value))} className={`${companyRoleStyles.input} w-56`}>
            {pools.map((p) => <option key={p.id} value={p.id}>Add to: {p.name}</option>)}
          </select>
        )}
      </div>

      {loading ? (
        <CompanyStateBanner variant="loading" title="Ranking Recommended Candidates" />
      ) : (
        <CompanyDataTable<AiTalentPoolCandidate>
          rows={candidates}
          getRowKey={(c) => c.candidateId}
          emptyTitle="No AI matches found"
          emptyMessage="Select another talent archetype or clear your search filter."
          columns={[
            {
              key: 'name',
              header: 'Candidate',
              render: (c) => (
                <div>
                  <div className="font-medium">{c.fullName}</div>
                  <div className="text-xs text-[#71717A]">{c.headline || c.location || '—'}</div>
                </div>
              ),
            },
            { key: 'score', header: 'Relevance', render: (c) => <span className={companyRoleStyles.badge}>{c.relevanceScore != null ? `${Math.round(c.relevanceScore)}%` : c.relevanceLevel || '—'}</span> },
            { key: 'skills', header: 'Matched Skills', render: (c) => (c.matchedSkills || []).slice(0, 4).join(', ') || '—' },
            { key: 'exp', header: 'Experience', render: (c) => c.yearsOfExperience != null ? `${c.yearsOfExperience} yrs` : '—' },
            {
              key: 'add',
              header: 'Action',
              render: (c) => (
                <button type="button" disabled={busyId === c.candidateId || !targetPoolId} onClick={() => handleAddToPool(c.candidateId, c.fullName)} className="text-xs text-[#2563EB] hover:underline inline-flex items-center gap-1">
                  <UserPlus className="w-3.5 h-3.5" /> Add to Pool
                </button>
              ),
            },
          ]}
        />
      )}
    </div>
  );
};
