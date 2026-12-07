import React, { useEffect, useState } from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyReferralFundingApi } from '../../api/company-referral-funding.api';
import { companyReferralGovernanceApi } from '../../api/company-referral-governance.api';
import {
  EscrowAllocation,
  PendingPayable,
  ReferralCampaignSummary,
  RewardDistribution,
} from '../../types/company-referral-finance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';
import { ReferralCampaignToolbar } from './ReferralCampaignToolbar';

type DistributionTab = 'payables' | 'escrow' | 'distributions';

export const RewardDistributionPanel: React.FC = () => {
  const [tab, setTab] = useState<DistributionTab>('payables');
  const [campaigns, setCampaigns] = useState<ReferralCampaignSummary[]>([]);
  const [selectedId, setSelectedId] = useState<number | undefined>();
  const [payables, setPayables] = useState<PendingPayable[]>([]);
  const [allocations, setAllocations] = useState<EscrowAllocation[]>([]);
  const [distributions, setDistributions] = useState<RewardDistribution[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const loadData = async (campaignId?: number) => {
    setLoading(true);
    setError(null);
    try {
      const [payList, allocList, distList] = await Promise.all([
        companyReferralGovernanceApi.getPendingPayables(campaignId),
        companyReferralGovernanceApi.getEscrowAllocations(campaignId),
        campaignId ? companyReferralGovernanceApi.getRewardDistributions(campaignId) : Promise.resolve([]),
      ]);
      setPayables(payList);
      setAllocations(allocList);
      setDistributions(distList);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void companyReferralFundingApi.listCampaigns()
      .then((list) => {
        setCampaigns(list);
        const first = list[0]?.id;
        setSelectedId(first);
        return loadData(first);
      })
      .catch((err) => { setError(err as CompanyApiError); setLoading(false); });
  }, []);

  const cur = payables[0]?.currency || allocations[0]?.currency || distributions[0]?.currency || '';
  const sumPayable = payables.reduce((acc, p) => acc + Number(p.netPayableAmount || 0), 0);
  const sumEscrow = allocations.reduce((acc, a) => acc + Number(a.grossAmount || 0), 0);

  return (
    <div className="space-y-6">
      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Reward distribution error" message={error.message} correlationId={error.correlationId} />}

      <ReferralCampaignToolbar
        title="Reward Distribution & Escrow Payables"
        subtitle="Track escrow allocations, maturation retention holds, and commission splits."
        campaigns={campaigns}
        selectedCampaignId={selectedId}
        onSelectCampaign={(id) => { setSelectedId(id); void loadData(id); }}
        onRefresh={() => void loadData(selectedId)}
        loading={loading}
      />

      <CompanyStatGrid
        items={[
          { label: 'Pending Payables', value: payables.length, tone: 'blue' },
          { label: 'Net Payable Total', value: `${cur ? `${cur} ` : ''}${sumPayable.toLocaleString()}`, tone: 'green' },
          { label: 'Escrow Allocations', value: allocations.length },
          { label: 'Gross Escrow Held', value: `${cur ? `${cur} ` : ''}${sumEscrow.toLocaleString()}` },
        ]}
      />

      <div className="flex flex-wrap gap-2 border-b border-[#E4E4E7] dark:border-[#27272A] pb-2">
        {([
          ['payables', `Pending Payables (${payables.length})`],
          ['escrow', `Escrow Allocations (${allocations.length})`],
          ['distributions', `Commission Distributions (${distributions.length})`],
        ] as [DistributionTab, string][]).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={tab === key ? companyRoleStyles.primaryBtn : companyRoleStyles.secondaryBtn}
          >
            {label}
          </button>
        ))}
      </div>

      {loading ? (
        <CompanyStateBanner variant="loading" title="Loading Escrow & Distribution Records" />
      ) : tab === 'payables' ? (
        <CompanyDataTable<PendingPayable>
          rows={payables}
          getRowKey={(r) => r.payableReference || r.id}
          emptyTitle="No pending payables"
          emptyMessage="Maturing referrer payouts will appear here once escrow allocations are created."
          columns={[
            { key: 'ref', header: 'Payable Ref', render: (r) => <span className="font-mono text-xs">{r.payableReference}</span> },
            { key: 'gross', header: 'Gross', render: (r) => `${r.currency} ${Number(r.grossAmount).toLocaleString()}` },
            { key: 'tax', header: 'Tax Withheld', render: (r) => `${r.currency} ${Number(r.taxWithheldAmount).toLocaleString()}` },
            { key: 'net', header: 'Net Payable', render: (r) => <span className="font-medium">{r.currency} {Number(r.netPayableAmount).toLocaleString()}</span> },
            { key: 'due', header: 'Maturation Due', render: (r) => r.maturationDueDate || '—' },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
          ]}
        />
      ) : tab === 'escrow' ? (
        <CompanyDataTable<EscrowAllocation>
          rows={allocations}
          getRowKey={(r) => r.allocationReference || r.id}
          emptyTitle="No escrow allocations"
          emptyMessage="Approved referral rewards allocated into escrow will appear here."
          columns={[
            { key: 'ref', header: 'Allocation Ref', render: (r) => <span className="font-mono text-xs">{r.allocationReference}</span> },
            { key: 'type', header: 'Reward Type', render: (r) => r.rewardType },
            { key: 'gross', header: 'Gross', render: (r) => `${r.currency} ${Number(r.grossAmount).toLocaleString()}` },
            { key: 'fee', header: 'Platform Fee', render: (r) => `${r.currency} ${Number(r.platformFeeAmount).toLocaleString()}` },
            { key: 'net', header: 'Net Payable', render: (r) => `${r.currency} ${Number(r.netPayableAmount).toLocaleString()}` },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
          ]}
        />
      ) : (
        <CompanyDataTable<RewardDistribution>
          rows={distributions}
          getRowKey={(r) => r.distributionReference}
          emptyTitle="No commission distributions"
          emptyMessage="Calculated reward and platform commission splits for the selected campaign appear here."
          columns={[
            { key: 'ref', header: 'Distribution Ref', render: (r) => <span className="font-mono text-xs">{r.distributionReference}</span> },
            { key: 'gross', header: 'Gross Bounty', render: (r) => `${r.currency} ${Number(r.grossBountyAmount).toLocaleString()}` },
            { key: 'comm', header: 'Commission', render: (r) => `${r.currency} ${Number(r.platformCommissionAmount).toLocaleString()}` },
            { key: 'net', header: 'Net Referrer', render: (r) => `${r.currency} ${Number(r.netReferrerRewardAmount).toLocaleString()}` },
            { key: 'cost', header: 'Total Company Cost', render: (r) => <span className="font-medium">{r.currency} {Number(r.companyTotalCost).toLocaleString()}</span> },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.distributionStatus}</span> },
          ]}
        />
      )}
    </div>
  );
};
