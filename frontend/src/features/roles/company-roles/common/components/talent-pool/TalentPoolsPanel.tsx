import React, { useEffect, useState } from 'react';
import { Archive, MessageSquare, Plus, Trash2, UserPlus } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTalentPoolApi } from '../../api/company-talent-pool.api';
import { TalentPool, TalentPoolDetail, TalentPoolMember } from '../../types/company-talent-pool.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStateBanner } from '../index';
import { CompanyModalDialog } from '../modals/CompanyModalDialog';
import { TalentPoolNotesModal } from './TalentPoolNotesModal';
import { TalentPoolMemberTags } from './TalentPoolMemberTags';

export interface TalentPoolsPanelProps {
  pools: TalentPool[];
  onPoolsChanged: () => void;
}

export const TalentPoolsPanel: React.FC<TalentPoolsPanelProps> = ({ pools, onPoolsChanged }) => {
  const [selectedId, setSelectedId] = useState<number | undefined>(pools[0]?.id);
  const [detail, setDetail] = useState<TalentPoolDetail | null>(null);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [showAddMember, setShowAddMember] = useState(false);
  const [candidateIdInput, setCandidateIdInput] = useState('');
  const [reasonInput, setReasonInput] = useState('');
  const [notesTarget, setNotesTarget] = useState<{ id: number; name: string } | null>(null);

  const loadDetail = async (poolId: number) => {
    setLoading(true);
    setError(null);
    try {
      setDetail(await companyTalentPoolApi.getPoolDetail(poolId));
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const activeId = selectedId && pools.some((p) => p.id === selectedId) ? selectedId : pools[0]?.id;
    setSelectedId(activeId);
    if (activeId) void loadDetail(activeId);
    else setDetail(null);
  }, [pools]);

  const handleSelect = (id: number) => {
    setSelectedId(id);
    void loadDetail(id);
  };

  const handleArchivePool = async (poolId: number) => {
    setBusy(true);
    try {
      await companyTalentPoolApi.archivePool(poolId);
      setNotice('Talent pool archived.');
      onPoolsChanged();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleAddMember = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedId || !candidateIdInput.trim()) return;
    setBusy(true);
    setNotice(null);
    try {
      await companyTalentPoolApi.addMember(selectedId, {
        candidateUserId: Number(candidateIdInput),
        inclusionReason: reasonInput.trim() || undefined,
        source: 'MANUAL',
      });
      setCandidateIdInput('');
      setReasonInput('');
      setShowAddMember(false);
      setNotice('Candidate added to pool.');
      await loadDetail(selectedId);
      onPoolsChanged();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleRemoveMember = async (candidateUserId: number) => {
    if (!selectedId) return;
    setBusy(true);
    try {
      await companyTalentPoolApi.removeMember(selectedId, candidateUserId);
      setNotice('Member removed from pool.');
      await loadDetail(selectedId);
      onPoolsChanged();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleTagAction = async (memberId: number, tag: string, mode: 'add' | 'remove') => {
    if (!selectedId || !tag.trim()) return;
    setBusy(true);
    try {
      if (mode === 'add') await companyTalentPoolApi.addTag(selectedId, memberId, tag.trim());
      else await companyTalentPoolApi.removeTag(selectedId, memberId, tag.trim());
      await loadDetail(selectedId);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (pools.length === 0) {
    return <CompanyStateBanner variant="empty" title="No Talent Pools Yet" message="Create your first curated talent pool to organize and track high-potential candidates." />;
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      <div className="lg:col-span-4 space-y-2">
        {pools.map((p) => {
          const active = p.id === selectedId;
          return (
            <button
              key={p.id}
              type="button"
              onClick={() => handleSelect(p.id)}
              className={`w-full text-left p-4 rounded-xl border transition-colors ${active ? 'bg-[#EFF6FF] dark:bg-[#1E3A8A]/20 border-[#2563EB]' : 'bg-[#FFFFFF] dark:bg-[#121215] border-[#E4E4E7] dark:border-[#27272A] hover:border-[#A1A1AA]'}`}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="font-display font-semibold text-sm truncate">{p.name}</span>
                <span className={companyRoleStyles.badge}>{p.memberCount}</span>
              </div>
              <div className="mt-1 flex items-center gap-2 text-[11px] text-[#71717A]">
                <span>{p.category || 'General'}</span>
                <span>·</span>
                <span>{p.sharingScope}</span>
                <span>·</span>
                <span>{p.status}</span>
              </div>
            </button>
          );
        })}
      </div>

      <div className="lg:col-span-8 space-y-5">
        {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
        {error && <CompanyStateBanner variant="error" title="Pool error" message={error.message} correlationId={error.correlationId} />}

        {loading && !detail ? (
          <CompanyStateBanner variant="loading" title="Loading Pool Members" />
        ) : detail ? (
          <>
            <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-3`}>
              <div>
                <h3 className="font-display text-base font-semibold">{detail.pool.name}</h3>
                <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{detail.pool.description || 'Curated candidate pipeline.'}</p>
              </div>
              <div className="flex items-center gap-2">
                <button type="button" onClick={() => setShowAddMember((s) => !s)} className={companyRoleStyles.primaryBtn}><UserPlus className="w-4 h-4" /> Add Member</button>
                {detail.pool.status === 'ACTIVE' && (
                  <button type="button" disabled={busy} onClick={() => handleArchivePool(detail.pool.id)} className={companyRoleStyles.secondaryBtn}><Archive className="w-4 h-4" /> Archive</button>
                )}
              </div>
            </div>

            <CompanyModalDialog open={showAddMember} title="Add Candidate to Pool" subtitle={detail.pool.name} onClose={() => setShowAddMember(false)}>
              <form onSubmit={handleAddMember} className="space-y-3 text-xs">
                <div>
                  <label htmlFor="tp-add-cand" className="block font-medium mb-1">Candidate User ID *</label>
                  <input id="tp-add-cand" type="number" min={1} required value={candidateIdInput} onChange={(e) => setCandidateIdInput(e.target.value)} placeholder="e.g. 42" className={companyRoleStyles.input} />
                </div>
                <div>
                  <label htmlFor="tp-add-reason" className="block font-medium mb-1">Inclusion Reason</label>
                  <input id="tp-add-reason" value={reasonInput} onChange={(e) => setReasonInput(e.target.value)} placeholder="Strong backend architecture fit" className={companyRoleStyles.input} />
                </div>
                <div className="flex justify-end gap-2 pt-2">
                  <button type="button" onClick={() => setShowAddMember(false)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
                  <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> Add Member</button>
                </div>
              </form>
            </CompanyModalDialog>

            <CompanyDataTable<TalentPoolMember>
              rows={detail.members}
              getRowKey={(m) => m.id}
              emptyTitle="No members in this pool"
              emptyMessage="Add candidates manually, from Rediscovery Search, Saved Cohorts, or AI Talent Archetypes."
              columns={[
                {
                  key: 'candidate',
                  header: 'Candidate',
                  render: (m) => (
                    <div>
                      <div className="font-medium">{m.candidateName}</div>
                      <div className="text-xs text-[#71717A]">{m.candidateHeadline || m.email || `ID #${m.candidateUserId}`}</div>
                    </div>
                  ),
                },
                {
                  key: 'tags',
                  header: 'Tags',
                  render: (m) => (
                    <TalentPoolMemberTags tags={m.tags || []} onAdd={(t) => handleTagAction(m.id, t, 'add')} onRemove={(t) => handleTagAction(m.id, t, 'remove')} />
                  ),
                },
                { key: 'source', header: 'Source', render: (m) => <span className={companyRoleStyles.badge}>{m.source || 'MANUAL'}</span> },
                {
                  key: 'actions',
                  header: 'Actions',
                  render: (m) => (
                    <div className="flex items-center gap-3">
                      <button type="button" onClick={() => setNotesTarget({ id: m.candidateUserId, name: m.candidateName })} className="text-xs text-[#2563EB] hover:underline inline-flex items-center gap-1">
                        <MessageSquare className="w-3.5 h-3.5" /> Notes ({m.notesCount})
                      </button>
                      <button type="button" disabled={busy} onClick={() => handleRemoveMember(m.candidateUserId)} className="text-xs text-red-600 hover:underline inline-flex items-center gap-1">
                        <Trash2 className="w-3.5 h-3.5" /> Remove
                      </button>
                    </div>
                  ),
                },
              ]}
            />

            {detail.recentActivity?.length > 0 && (
              <div className={companyRoleStyles.card}>
                <h4 className="font-display text-xs font-semibold uppercase tracking-wider text-[#71717A] mb-2">Recent Pool Activity</h4>
                <div className="space-y-1.5 text-xs">
                  {detail.recentActivity.slice(0, 6).map((a) => (
                    <div key={a.id} className="flex items-center justify-between gap-2 text-[#52525B] dark:text-[#A1A1AA]">
                      <span><strong className="text-[#09090B] dark:text-[#FAFAFA]">{a.actorName || 'System'}</strong> · {a.details || a.activityType}</span>
                      <span className="text-[11px]">{a.createdAt || ''}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </>
        ) : null}
      </div>

      {notesTarget && <TalentPoolNotesModal open={Boolean(notesTarget)} candidateUserId={notesTarget.id} candidateName={notesTarget.name} poolId={selectedId} onClose={() => setNotesTarget(null)} onChanged={() => selectedId && void loadDetail(selectedId)} />}
    </div>
  );
};
