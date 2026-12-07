import React, { useState } from 'react';
import { Search, UserPlus } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTalentPoolApi } from '../../api/company-talent-pool.api';
import { CandidateRediscoveryResult, TalentPool } from '../../types/company-talent-pool.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStateBanner } from '../index';

export interface TalentRediscoveryPanelProps {
  pools: TalentPool[];
  onMemberAdded: () => void;
}

export const TalentRediscoveryPanel: React.FC<TalentRediscoveryPanelProps> = ({ pools, onMemberAdded }) => {
  const [keywords, setKeywords] = useState('');
  const [skillsText, setSkillsText] = useState('');
  const [location, setLocation] = useState('');
  const [minYears, setMinYears] = useState('');
  const [targetPoolId, setTargetPoolId] = useState<number | undefined>(pools[0]?.id);
  const [results, setResults] = useState<CandidateRediscoveryResult[]>([]);
  const [searched, setSearched] = useState(false);
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      const skills = skillsText.split(',').map((s) => s.trim()).filter(Boolean);
      const data = await companyTalentPoolApi.rediscoverCandidates({
        keywords: keywords.trim() || undefined,
        skills: skills.length ? skills : undefined,
        location: location.trim() || undefined,
        minYearsExperience: minYears ? Number(minYears) : undefined,
      });
      setResults(data);
      setSearched(true);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  const handleAddToPool = async (candidateUserId: number, fullName: string) => {
    if (!targetPoolId) {
      setError({ status: 400, message: 'Create or select a target Talent Pool first.' });
      return;
    }
    setBusyId(candidateUserId);
    try {
      await companyTalentPoolApi.addMember(targetPoolId, {
        candidateUserId,
        inclusionReason: 'Rediscovered from past applicant database',
        source: 'REDISCOVERY',
      });
      setNotice(`${fullName} added to selected talent pool.`);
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
      {error && <CompanyStateBanner variant="error" title="Rediscovery error" message={error.message} correlationId={error.correlationId} />}

      <form onSubmit={handleSearch} className={`${companyRoleStyles.card} grid grid-cols-1 sm:grid-cols-5 gap-3 items-end`}>
        <div>
          <label className="block text-xs font-medium mb-1">Keywords</label>
          <input value={keywords} onChange={(e) => setKeywords(e.target.value)} placeholder="Java, Distributed Systems..." className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Skills (comma-separated)</label>
          <input value={skillsText} onChange={(e) => setSkillsText(e.target.value)} placeholder="React, TypeScript, AWS" className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Location</label>
          <input value={location} onChange={(e) => setLocation(e.target.value)} placeholder="Remote, Bengaluru..." className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Min Experience (yrs)</label>
          <input type="number" min={0} value={minYears} onChange={(e) => setMinYears(e.target.value)} className={companyRoleStyles.input} />
        </div>
        <button type="submit" disabled={loading} className={companyRoleStyles.primaryBtn}>
          <Search className="w-4 h-4" /> {loading ? 'Searching...' : 'Rediscover'}
        </button>
      </form>

      {pools.length > 0 && (
        <div className="flex items-center justify-end gap-2 text-xs">
          <span className="text-[#71717A]">Target Pool for Quick Add:</span>
          <select value={targetPoolId || ''} onChange={(e) => setTargetPoolId(Number(e.target.value))} className={`${companyRoleStyles.input} w-60`}>
            {pools.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
        </div>
      )}

      {!searched ? (
        <CompanyStateBanner variant="empty" title="Search Past Applicants" message="Run a rediscovery query to surface past applicants matching new role criteria." />
      ) : (
        <CompanyDataTable<CandidateRediscoveryResult>
          rows={results}
          getRowKey={(r) => r.candidateUserId}
          emptyTitle="No matching candidates found"
          emptyMessage="Try broadening your skills, experience, or keyword filters."
          columns={[
            {
              key: 'name',
              header: 'Candidate',
              render: (r) => (
                <div>
                  <div className="font-medium">{r.fullName}</div>
                  <div className="text-xs text-[#71717A]">{r.headline || r.location || '—'}</div>
                </div>
              ),
            },
            { key: 'exp', header: 'Experience', render: (r) => r.yearsOfExperience != null ? `${r.yearsOfExperience} yrs` : '—' },
            { key: 'apps', header: 'Past Apps', render: (r) => `${r.pastApplicationsCount} (${r.lastApplicationStatus || '—'})` },
            { key: 'skills', header: 'Skills', render: (r) => (r.skills || []).slice(0, 4).join(', ') || '—' },
            {
              key: 'action',
              header: 'Action',
              render: (r) => (
                <button type="button" disabled={busyId === r.candidateUserId || !targetPoolId} onClick={() => handleAddToPool(r.candidateUserId, r.fullName)} className="text-xs text-[#2563EB] hover:underline inline-flex items-center gap-1">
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
