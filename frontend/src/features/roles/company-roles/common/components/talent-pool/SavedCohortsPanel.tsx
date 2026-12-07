import React, { useEffect, useState } from 'react';
import { Archive, Play, Plus, UserPlus } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTalentPoolApi } from '../../api/company-talent-pool.api';
import {
  CandidateRediscoveryResult,
  CohortExecutionResult,
  SavedCohort,
  TalentPool,
} from '../../types/company-talent-pool.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStateBanner } from '../index';
import { CompanyModalDialog } from '../modals/CompanyModalDialog';

export interface SavedCohortsPanelProps {
  pools: TalentPool[];
  onMemberAdded: () => void;
}

export const SavedCohortsPanel: React.FC<SavedCohortsPanelProps> = ({ pools, onMemberAdded }) => {
  const [cohorts, setCohorts] = useState<SavedCohort[]>([]);
  const [execution, setExecution] = useState<CohortExecutionResult | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [cohortName, setCohortName] = useState('');
  const [cohortType, setCohortType] = useState<'DYNAMIC' | 'STATIC'>('DYNAMIC');
  const [keywords, setKeywords] = useState('');
  const [skillsText, setSkillsText] = useState('');
  const [sharingScope, setSharingScope] = useState<'TEAM' | 'PRIVATE'>('TEAM');
  const [targetPoolId, setTargetPoolId] = useState<number | undefined>(pools[0]?.id);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setCohorts(await companyTalentPoolApi.listCohorts());
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      const skills = skillsText.split(',').map((s) => s.trim()).filter(Boolean);
      await companyTalentPoolApi.createCohort({
        cohortName: cohortName.trim(),
        cohortType,
        sharingScope,
        criteria: {
          keywords: keywords.trim() || undefined,
          skills: skills.length ? skills : undefined,
        },
      });
      setCohortName('');
      setKeywords('');
      setSkillsText('');
      setShowCreate(false);
      setNotice('Saved cohort created.');
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleExecute = async (cohortId: number) => {
    setBusy(true);
    try {
      setExecution(await companyTalentPoolApi.executeCohort(cohortId));
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleArchive = async (cohortId: number) => {
    setBusy(true);
    try {
      await companyTalentPoolApi.archiveCohort(cohortId);
      setNotice('Cohort archived.');
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleAddToPool = async (candidateUserId: number, fullName: string) => {
    if (!targetPoolId) return;
    setBusy(true);
    try {
      await companyTalentPoolApi.addMember(targetPoolId, {
        candidateUserId,
        inclusionReason: `Matched cohort ${execution?.cohortName || ''}`,
        source: 'SAVED_COHORT',
      });
      setNotice(`${fullName} added to pool.`);
      onMemberAdded();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (loading) return <CompanyStateBanner variant="loading" title="Loading Saved Cohorts" />;

  return (
    <div className="space-y-5">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant="error" title="Cohort error" message={error.message} correlationId={error.correlationId} onRetry={load} />}

      <div className="flex items-center justify-between gap-3">
        <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Reusable dynamic search cohorts that can be executed on demand.</p>
        <button type="button" onClick={() => setShowCreate((s) => !s)} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> New Cohort</button>
      </div>

      <CompanyModalDialog open={showCreate} title="Create Saved Cohort" subtitle="Save reusable candidate search criteria." onClose={() => setShowCreate(false)}>
        <form onSubmit={handleCreate} className="space-y-3 text-xs">
          <div>
            <label htmlFor="cohort-name" className="block font-medium mb-1">Cohort Name *</label>
            <input id="cohort-name" required value={cohortName} onChange={(e) => setCohortName(e.target.value)} placeholder="Senior Java & Spring Cohort" className={companyRoleStyles.input} />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="cohort-kw" className="block font-medium mb-1">Keywords</label>
              <input id="cohort-kw" value={keywords} onChange={(e) => setKeywords(e.target.value)} placeholder="Microservices, Kafka" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="cohort-skills" className="block font-medium mb-1">Skills (comma-separated)</label>
              <input id="cohort-skills" value={skillsText} onChange={(e) => setSkillsText(e.target.value)} placeholder="Java, PostgreSQL" className={companyRoleStyles.input} />
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="cohort-type" className="block font-medium mb-1">Cohort Type</label>
              <select id="cohort-type" value={cohortType} onChange={(e) => setCohortType(e.target.value as 'DYNAMIC' | 'STATIC')} className={companyRoleStyles.input}>
                <option value="DYNAMIC">Dynamic</option>
                <option value="STATIC">Static</option>
              </select>
            </div>
            <div>
              <label htmlFor="cohort-scope" className="block font-medium mb-1">Visibility</label>
              <select id="cohort-scope" value={sharingScope} onChange={(e) => setSharingScope(e.target.value as 'TEAM' | 'PRIVATE')} className={companyRoleStyles.input}>
                <option value="TEAM">Team</option>
                <option value="PRIVATE">Private</option>
              </select>
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setShowCreate(false)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>Save Cohort</button>
          </div>
        </form>
      </CompanyModalDialog>

      <CompanyDataTable<SavedCohort>
        rows={cohorts}
        getRowKey={(c) => c.id}
        emptyTitle="No saved cohorts"
        emptyMessage="Save frequent candidate search criteria as reusable cohorts."
        columns={[
          { key: 'name', header: 'Cohort Name', render: (c) => <span className="font-medium">{c.cohortName}</span> },
          { key: 'type', header: 'Type', render: (c) => <span className={companyRoleStyles.badge}>{c.cohortType}</span> },
          { key: 'scope', header: 'Visibility', render: (c) => c.sharingScope },
          { key: 'criteria', header: 'Criteria', render: (c) => [c.criteria?.keywords, ...(c.criteria?.skills || [])].filter(Boolean).join(', ') || 'All' },
          {
            key: 'actions',
            header: 'Actions',
            render: (c) => (
              <div className="flex items-center gap-3">
                <button type="button" disabled={busy} onClick={() => handleExecute(c.id)} className="text-xs text-[#2563EB] hover:underline inline-flex items-center gap-1"><Play className="w-3.5 h-3.5" /> Execute</button>
                <button type="button" disabled={busy} onClick={() => handleArchive(c.id)} className="text-xs text-red-600 hover:underline inline-flex items-center gap-1"><Archive className="w-3.5 h-3.5" /> Archive</button>
              </div>
            ),
          },
        ]}
      />

      {execution && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h4 className="font-display text-sm font-semibold">Cohort Results: {execution.cohortName} ({execution.matchedCount} matched)</h4>
            {pools.length > 0 && (
              <select value={targetPoolId || ''} onChange={(e) => setTargetPoolId(Number(e.target.value))} className={`${companyRoleStyles.input} w-56`}>
                {pools.map((p) => <option key={p.id} value={p.id}>Add to: {p.name}</option>)}
              </select>
            )}
          </div>
          <CompanyDataTable<CandidateRediscoveryResult>
            rows={execution.candidates || []}
            getRowKey={(r) => r.candidateUserId}
            emptyTitle="No matches in cohort"
            emptyMessage="No candidates currently satisfy this cohort's criteria."
            columns={[
              { key: 'name', header: 'Candidate', render: (r) => <span className="font-medium">{r.fullName}</span> },
              { key: 'head', header: 'Headline', render: (r) => r.headline || '—' },
              { key: 'exp', header: 'Experience', render: (r) => r.yearsOfExperience != null ? `${r.yearsOfExperience} yrs` : '—' },
              {
                key: 'add',
                header: 'Action',
                render: (r) => (
                  <button type="button" disabled={busy || !targetPoolId} onClick={() => handleAddToPool(r.candidateUserId, r.fullName)} className="text-xs text-[#2563EB] hover:underline inline-flex items-center gap-1">
                    <UserPlus className="w-3.5 h-3.5" /> Add to Pool
                  </button>
                ),
              },
            ]}
          />
        </div>
      )}
    </div>
  );
};
