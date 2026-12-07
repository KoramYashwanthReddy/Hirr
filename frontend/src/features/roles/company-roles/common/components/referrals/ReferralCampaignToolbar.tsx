import React from 'react';
import { RefreshCw } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ReferralCampaignSummary } from '../../types/company-referral-finance.types';

export interface ReferralCampaignToolbarProps {
  title: string;
  subtitle: string;
  campaigns: ReferralCampaignSummary[];
  selectedCampaignId?: number;
  onSelectCampaign: (id: number) => void;
  onRefresh: () => void;
  loading?: boolean;
  actions?: React.ReactNode;
}

export const ReferralCampaignToolbar: React.FC<ReferralCampaignToolbarProps> = ({
  title,
  subtitle,
  campaigns,
  selectedCampaignId,
  onSelectCampaign,
  onRefresh,
  loading,
  actions,
}) => (
  <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
    <div>
      <h2 className="font-display text-base font-semibold tracking-tight">{title}</h2>
      <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{subtitle}</p>
    </div>
    <div className="flex flex-wrap items-center gap-2.5">
      <select
        aria-label="Select referral campaign"
        value={selectedCampaignId || ''}
        onChange={(e) => e.target.value && onSelectCampaign(Number(e.target.value))}
        className={`${companyRoleStyles.input} w-64`}
      >
        {campaigns.length === 0 && <option value="">No referral campaigns found</option>}
        {campaigns.map((c) => (
          <option key={c.id} value={c.id}>
            {c.name} ({c.status})
          </option>
        ))}
      </select>
      {actions}
      <button type="button" onClick={onRefresh} disabled={loading} className={companyRoleStyles.secondaryBtn}>
        <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
      </button>
    </div>
  </div>
);
