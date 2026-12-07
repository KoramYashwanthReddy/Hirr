import React, { useEffect, useState } from 'react';
import { CheckCircle2, Plus, Archive } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyReferralFundingApi } from '../../api/company-referral-funding.api';
import { companyReferralGovernanceApi } from '../../api/company-referral-governance.api';
import { BountyPolicy, ReferralCampaignSummary } from '../../types/company-referral-finance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStateBanner } from '../index';
import { CompanyModalDialog } from '../modals/CompanyModalDialog';
import { ReferralCampaignToolbar } from './ReferralCampaignToolbar';

export const BountyPoliciesPanel: React.FC = () => {
  const [campaigns, setCampaigns] = useState<ReferralCampaignSummary[]>([]);
  const [selectedId, setSelectedId] = useState<number | undefined>();
  const [policies, setPolicies] = useState<BountyPolicy[]>([]);
  const [showCreate, setShowCreate] = useState(false);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [fixedAmount, setFixedAmount] = useState('250');
  const [maxCap, setMaxCap] = useState('500');
  const [accumulationRule, setAccumulationRule] = useState('HIGHEST_QUALIFYING_TIER');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadPolicies = async (campaignId: number) => {
    setLoading(true);
    setError(null);
    try {
      setPolicies(await companyReferralGovernanceApi.listBountyPolicies(campaignId));
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    setLoading(true);
    void companyReferralFundingApi.listCampaigns()
      .then((list) => {
        setCampaigns(list);
        const first = list[0]?.id;
        if (first) {
          setSelectedId(first);
          return loadPolicies(first);
        }
        setLoading(false);
      })
      .catch((err) => { setError(err as CompanyApiError); setLoading(false); });
  }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedId) return;
    setBusy(true);
    setNotice(null);
    try {
      await companyReferralGovernanceApi.createBountyPolicy(selectedId, {
        name: name.trim(),
        description: description.trim() || undefined,
        bountyType: 'FIXED_AMOUNT',
        fixedBountyAmount: Number(fixedAmount),
        maxBountyCap: maxCap ? Number(maxCap) : undefined,
        accumulationRule,
      });
      setName('');
      setDescription('');
      setShowCreate(false);
      setNotice('Bounty policy created.');
      await loadPolicies(selectedId);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleTransition = async (policyId: number, action: 'activate' | 'retire') => {
    if (!selectedId) return;
    setBusy(true);
    try {
      if (action === 'activate') await companyReferralGovernanceApi.activateBountyPolicy(selectedId, policyId);
      else await companyReferralGovernanceApi.retireBountyPolicy(selectedId, policyId);
      setNotice(`Policy ${action === 'activate' ? 'activated' : 'retired'}.`);
      await loadPolicies(selectedId);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Bounty policy error" message={error.message} correlationId={error.correlationId} />}

      <ReferralCampaignToolbar
        title="Bounty Policies & Calculation Rules"
        subtitle="Configure versioned fixed and milestone bounty policies per campaign."
        campaigns={campaigns}
        selectedCampaignId={selectedId}
        onSelectCampaign={(id) => { setSelectedId(id); void loadPolicies(id); }}
        onRefresh={() => selectedId && void loadPolicies(selectedId)}
        loading={loading}
        actions={
          <button type="button" disabled={!selectedId} onClick={() => setShowCreate((s) => !s)} className={companyRoleStyles.primaryBtn}>
            <Plus className="w-4 h-4" /> New Policy
          </button>
        }
      />

      <CompanyModalDialog open={showCreate} title="Create Bounty Policy" subtitle="Define fixed and milestone referral payout rules." onClose={() => setShowCreate(false)}>
        <form onSubmit={handleCreate} className="space-y-3 text-xs">
          <div>
            <label htmlFor="bp-name" className="block font-medium mb-1">Policy Name *</label>
            <input id="bp-name" required value={name} onChange={(e) => setName(e.target.value)} placeholder="Standard Engineering Hire Bounty" className={companyRoleStyles.input} />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="bp-fixed" className="block font-medium mb-1">Fixed Bounty Amount *</label>
              <input id="bp-fixed" type="number" min={0} step="0.01" required value={fixedAmount} onChange={(e) => setFixedAmount(e.target.value)} className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="bp-cap" className="block font-medium mb-1">Max Bounty Cap</label>
              <input id="bp-cap" type="number" min={0} step="0.01" value={maxCap} onChange={(e) => setMaxCap(e.target.value)} className={companyRoleStyles.input} />
            </div>
          </div>
          <div>
            <label htmlFor="bp-rule" className="block font-medium mb-1">Accumulation Rule</label>
            <select id="bp-rule" value={accumulationRule} onChange={(e) => setAccumulationRule(e.target.value)} className={companyRoleStyles.input}>
              <option value="HIGHEST_QUALIFYING_TIER">Highest Qualifying Tier</option>
              <option value="INCREMENTAL_MILESTONES">Incremental Milestones</option>
            </select>
          </div>
          <div>
            <label htmlFor="bp-desc" className="block font-medium mb-1">Description</label>
            <input id="bp-desc" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Eligibility notes" className={companyRoleStyles.input} />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setShowCreate(false)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>Create Policy</button>
          </div>
        </form>
      </CompanyModalDialog>

      {loading ? (
        <CompanyStateBanner variant="loading" title="Loading Bounty Policies" />
      ) : (
        <CompanyDataTable<BountyPolicy>
          rows={policies}
          getRowKey={(r) => r.id}
          emptyTitle="No bounty policies configured"
          emptyMessage="Create a bounty policy for this campaign to define referral payout amounts."
          columns={[
            { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs">{r.policyCode}</span> },
            { key: 'name', header: 'Policy Name', render: (r) => <span className="font-medium">{r.name}</span> },
            { key: 'amount', header: 'Bounty / Cap', render: (r) => `${r.currency || ''} ${r.fixedBountyAmount ?? 0}${r.maxBountyCap ? ` (Cap ${r.maxBountyCap})` : ''}` },
            { key: 'ver', header: 'Version', render: (r) => `v${r.currentVersionNumber ?? 1}` },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
            {
              key: 'actions',
              header: 'Actions',
              render: (r) => (
                <div className="flex items-center gap-2">
                  {r.status !== 'ACTIVE' && (
                    <button type="button" disabled={busy} onClick={() => handleTransition(r.id, 'activate')} className="text-xs text-emerald-600 hover:underline inline-flex items-center gap-1">
                      <CheckCircle2 className="w-3.5 h-3.5" /> Activate
                    </button>
                  )}
                  {r.status === 'ACTIVE' && (
                    <button type="button" disabled={busy} onClick={() => handleTransition(r.id, 'retire')} className="text-xs text-amber-600 hover:underline inline-flex items-center gap-1">
                      <Archive className="w-3.5 h-3.5" /> Retire
                    </button>
                  )}
                </div>
              ),
            },
          ]}
        />
      )}
    </div>
  );
};
