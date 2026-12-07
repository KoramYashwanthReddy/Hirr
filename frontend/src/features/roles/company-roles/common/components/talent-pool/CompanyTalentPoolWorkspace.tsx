import React, { useEffect, useState } from 'react';
import { Bookmark, Layers, Plus, RefreshCw, Search, Sparkles } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTalentPoolApi } from '../../api/company-talent-pool.api';
import { TalentPool, TalentPoolTab } from '../../types/company-talent-pool.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyStatGrid, CompanyStateBanner } from '../index';
import { CompanyModalDialog } from '../modals/CompanyModalDialog';
import { TalentPoolsPanel } from './TalentPoolsPanel';
import { TalentRediscoveryPanel } from './TalentRediscoveryPanel';
import { SavedCohortsPanel } from './SavedCohortsPanel';
import { AiTalentPoolsPanel } from './AiTalentPoolsPanel';

export const CompanyTalentPoolWorkspace: React.FC = () => {
  const [tab, setTab] = useState<TalentPoolTab>('pools');
  const [pools, setPools] = useState<TalentPool[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);
  const [name, setName] = useState('');
  const [category, setCategory] = useState('');
  const [description, setDescription] = useState('');
  const [sharingScope, setSharingScope] = useState<'COMPANY_WIDE' | 'TEAM' | 'PRIVATE'>('COMPANY_WIDE');
  const [creating, setCreating] = useState(false);

  const loadPools = async () => {
    setLoading(true);
    setError(null);
    try {
      setPools(await companyTalentPoolApi.listPools());
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void loadPools(); }, []);

  const handleCreatePool = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim() || creating) return;
    setCreating(true);
    setModalError(null);
    try {
      await companyTalentPoolApi.createPool({
        name: name.trim(),
        category: category.trim() || undefined,
        description: description.trim() || undefined,
        sharingScope,
      });
      setName('');
      setCategory('');
      setDescription('');
      setShowCreate(false);
      await loadPools();
    } catch (err) {
      const apiErr = err as CompanyApiError;
      setModalError(apiErr?.message || 'Unable to create talent pool.');
    } finally {
      setCreating(false);
    }
  };

  const activePools = pools.filter((p) => p.status === 'ACTIVE').length;
  const totalMembers = pools.reduce((acc, p) => acc + Number(p.memberCount || 0), 0);

  return (
    <div className="space-y-6">
      <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className="font-display text-base font-semibold tracking-tight">Enterprise Talent Pool & Candidate Rediscovery</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Curated pipelines, candidate notes & tags, saved cohorts, and AI talent archetypes.</p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={() => { setModalError(null); setShowCreate(true); }} className={companyRoleStyles.primaryBtn}>
            <Plus className="w-4 h-4" /> Create Talent Pool
          </button>
          <button type="button" onClick={loadPools} disabled={loading} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Talent Pool error" message={error.message} correlationId={error.correlationId} onRetry={loadPools} />}

      <CompanyStatGrid
        items={[
          { label: 'Total Talent Pools', value: pools.length, tone: 'blue' },
          { label: 'Active Pools', value: activePools, tone: 'green' },
          { label: 'Pooled Candidates', value: totalMembers },
          { label: 'Company-Wide Pools', value: pools.filter((p) => p.sharingScope === 'COMPANY_WIDE').length },
        ]}
      />

      <CompanyModalDialog
        open={showCreate}
        title="Create Talent Pool"
        subtitle="Organize high-potential candidates into a curated pipeline."
        onClose={() => setShowCreate(false)}
      >
        {modalError && <div role="alert" className="rounded-lg bg-red-50 border border-red-200 p-3 text-xs text-red-700">{modalError}</div>}
        <form onSubmit={handleCreatePool} className="space-y-3 text-xs">
          <div>
            <label htmlFor="tp-name" className="block font-medium mb-1">Pool Name *</label>
            <input id="tp-name" required maxLength={150} value={name} onChange={(e) => setName(e.target.value)} placeholder="Staff Backend Engineers" className={companyRoleStyles.input} />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="tp-cat" className="block font-medium mb-1">Category</label>
              <input id="tp-cat" maxLength={50} value={category} onChange={(e) => setCategory(e.target.value)} placeholder="Engineering" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="tp-scope" className="block font-medium mb-1">Sharing Scope</label>
              <select id="tp-scope" value={sharingScope} onChange={(e) => setSharingScope(e.target.value as 'COMPANY_WIDE' | 'TEAM' | 'PRIVATE')} className={companyRoleStyles.input}>
                <option value="COMPANY_WIDE">Company Wide</option>
                <option value="TEAM">Team</option>
                <option value="PRIVATE">Private</option>
              </select>
            </div>
          </div>
          <div>
            <label htmlFor="tp-desc" className="block font-medium mb-1">Description</label>
            <textarea id="tp-desc" rows={2} value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Optional pipeline description..." className={companyRoleStyles.input} />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setShowCreate(false)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={creating} className={companyRoleStyles.primaryBtn}>{creating ? 'Saving...' : 'Save Pool'}</button>
          </div>
        </form>
      </CompanyModalDialog>

      <div className="flex flex-wrap gap-2 border-b border-[#E4E4E7] dark:border-[#27272A] pb-2">
        {([
          ['pools', 'Curated Pools', Layers],
          ['rediscovery', 'Rediscovery Search', Search],
          ['cohorts', 'Saved Cohorts', Bookmark],
          ['ai-pools', 'AI Talent Archetypes', Sparkles],
        ] as [TalentPoolTab, string, React.FC<{ className?: string }>][]).map(([key, label, Icon]) => (
          <button key={key} type="button" onClick={() => setTab(key)} className={tab === key ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}>
            <Icon className="w-4 h-4" /> {label}
          </button>
        ))}
      </div>

      {loading && pools.length === 0 ? (
        <CompanyStateBanner variant="loading" title="Loading Talent Pools" />
      ) : tab === 'pools' ? (
        <TalentPoolsPanel pools={pools} onPoolsChanged={loadPools} />
      ) : tab === 'rediscovery' ? (
        <TalentRediscoveryPanel pools={pools} onMemberAdded={loadPools} />
      ) : tab === 'cohorts' ? (
        <SavedCohortsPanel pools={pools} onMemberAdded={loadPools} />
      ) : (
        <AiTalentPoolsPanel pools={pools} onMemberAdded={loadPools} />
      )}
    </div>
  );
};
