import React, { useMemo, useState } from 'react';
import { ArrowRightLeft, LayoutGrid, Shield, ShieldAlert, SlidersHorizontal, Table2, Users } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  OwnershipTransferInfo,
  RolePermissionConfig,
  TeamMember,
  UpdateRolePermissionsPayload,
} from '../../types/company-team.types';
import { formatPermissionLabel, RolePermissionMatrix } from './RolePermissionMatrix';
import { RolePolicyEditModal } from './RolePolicyEditModal';

export interface RolePermissionsPanelProps {
  roleConfigs: RolePermissionConfig[];
  members: TeamMember[];
  activeTransfer: OwnershipTransferInfo | null;
  onUpdateRole: (role: string, payload: UpdateRolePermissionsPayload) => Promise<void>;
  onInitiateTransfer: (proposedOwnerUserId: number) => Promise<void>;
  onCancelTransfer: () => Promise<void>;
}

export const RolePermissionsPanel: React.FC<RolePermissionsPanelProps> = ({
  roleConfigs,
  members,
  activeTransfer,
  onUpdateRole,
  onInitiateTransfer,
  onCancelTransfer,
}) => {
  const [viewMode, setViewMode] = useState<'cards' | 'matrix'>('cards');
  const [editingConfig, setEditingConfig] = useState<RolePermissionConfig | null>(null);
  const [targetUserId, setTargetUserId] = useState('');
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const allKnownPermissions = useMemo(
    () => Array.from(new Set(roleConfigs.flatMap((r) => r.permissions || []))).sort(),
    [roleConfigs],
  );

  const handleSaveRole = async (role: string, payload: UpdateRolePermissionsPayload) => {
    setFeedback(null);
    setError(null);
    await onUpdateRole(role, payload);
    setFeedback(`Updated permission policy for ${role.replace(/_/g, ' ').toLowerCase()}.`);
  };

  const handleTransfer = async () => {
    if (!targetUserId || busy) return;
    setBusy(true);
    setError(null);
    setFeedback(null);
    try {
      await onInitiateTransfer(Number(targetUserId));
      setTargetUserId('');
      setFeedback('Ownership transfer request initiated.');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to initiate ownership transfer.');
    } finally {
      setBusy(false);
    }
  };

  const eligibleCandidates = members.filter((m) => m.status === 'ACTIVE' && m.role !== 'COMPANY_OWNER' && m.userId);

  return (
    <div className="space-y-6">
      {feedback && (
        <div role="status" className="p-3 rounded-xl border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">
          {feedback}
        </div>
      )}
      {error && (
        <div role="alert" className="p-3 rounded-xl border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300">
          {error}
        </div>
      )}

      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
          {roleConfigs.length} configured company roles · {allKnownPermissions.length} governed capabilities
        </p>
        <div className="inline-flex rounded-lg border border-[#E4E4E7] dark:border-[#27272A] bg-white dark:bg-[#18181B] p-0.5 self-start">
          <button
            type="button"
            onClick={() => setViewMode('cards')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md text-xs font-medium cursor-pointer ${
              viewMode === 'cards' ? 'bg-[#2563EB] text-white' : 'text-[#52525B] dark:text-[#A1A1AA]'
            }`}
          >
            <LayoutGrid className="w-3.5 h-3.5" /> Role Cards
          </button>
          <button
            type="button"
            onClick={() => setViewMode('matrix')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md text-xs font-medium cursor-pointer ${
              viewMode === 'matrix' ? 'bg-[#2563EB] text-white' : 'text-[#52525B] dark:text-[#A1A1AA]'
            }`}
          >
            <Table2 className="w-3.5 h-3.5" /> Permission Matrix
          </button>
        </div>
      </div>

      {viewMode === 'matrix' ? (
        <RolePermissionMatrix roleConfigs={roleConfigs} onConfigure={setEditingConfig} />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {roleConfigs.map((cfg) => {
            const visiblePerms = cfg.permissions.slice(0, 6);
            const remaining = cfg.permissions.length - visiblePerms.length;
            return (
              <article
                key={cfg.role}
                className={`${companyRoleStyles.card} flex flex-col justify-between gap-4 hover:border-[#2563EB]/40 transition-colors`}
              >
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex items-start gap-3">
                      <div className="w-9 h-9 rounded-lg bg-[#2563EB]/10 text-[#2563EB] flex items-center justify-center shrink-0 border border-[#2563EB]/20">
                        <Shield className="w-4 h-4" />
                      </div>
                      <div>
                        <div className="flex items-center gap-2 flex-wrap">
                          <h3 className="font-display text-sm font-semibold text-[#09090B] dark:text-[#FAFAFA]">
                            {cfg.roleNameFormatted}
                          </h3>
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-medium bg-[#F4F4F5] dark:bg-[#18181B] text-[#52525B] dark:text-[#A1A1AA] border border-[#E4E4E7] dark:border-[#27272A]">
                            <Users className="w-3 h-3" /> {cfg.assignedMembersCount} members
                          </span>
                        </div>
                        <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-1">{cfg.accessScope}</p>
                      </div>
                    </div>
                    <button type="button" onClick={() => setEditingConfig(cfg)} className={companyRoleStyles.secondaryBtn}>
                      <SlidersHorizontal className="w-3.5 h-3.5" /> Configure
                    </button>
                  </div>

                  <div className="flex flex-wrap gap-1.5">
                    {visiblePerms.map((perm) => (
                      <span
                        key={perm}
                        title={perm}
                        className="px-2.5 py-1 rounded-md text-[11px] font-medium bg-[#FAFAFA] dark:bg-[#18181B] text-[#09090B] dark:text-[#FAFAFA] border border-[#E4E4E7] dark:border-[#27272A]"
                      >
                        {formatPermissionLabel(perm)}
                      </span>
                    ))}
                    {remaining > 0 && (
                      <button
                        type="button"
                        onClick={() => setEditingConfig(cfg)}
                        className="px-2.5 py-1 rounded-md text-[11px] font-medium text-[#2563EB] bg-blue-50/70 dark:bg-blue-950/30 border border-blue-200 dark:border-blue-900 cursor-pointer"
                      >
                        +{remaining} more
                      </button>
                    )}
                  </div>
                </div>

                <div className="pt-2.5 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between text-[11px] text-[#71717A]">
                  <span>{cfg.permissions.length} capabilities enabled</span>
                  <span>Status: {cfg.status || 'ACTIVE'}</span>
                </div>
              </article>
            );
          })}
        </div>
      )}

      <section aria-labelledby="ownership-transfer-title" className={`${companyRoleStyles.card} space-y-4`}>
        <div className="flex items-start gap-3">
          <div className="w-9 h-9 rounded-lg bg-amber-50 text-amber-600 border border-amber-200 flex items-center justify-center shrink-0">
            <ArrowRightLeft className="w-4 h-4" />
          </div>
          <div>
            <h3 id="ownership-transfer-title" className={companyRoleStyles.sectionTitle}>Company Ownership Transfer</h3>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-0.5">
              Transferring primary Company Owner authority delegates billing, governance, and administrative control to an active member.
            </p>
          </div>
        </div>

        {activeTransfer && activeTransfer.status === 'PENDING' ? (
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-3.5 rounded-xl border border-amber-200 bg-amber-50/70 dark:bg-amber-950/20 text-xs">
            <div className="flex items-center gap-2.5">
              <ShieldAlert className="w-4 h-4 text-amber-600 shrink-0" />
              <div>
                <div className="font-semibold">Pending transfer to {activeTransfer.proposedOwnerName || activeTransfer.proposedOwnerEmail}</div>
                <div className="text-[#52525B] dark:text-[#A1A1AA]">Status: {activeTransfer.status}</div>
              </div>
            </div>
            <button type="button" disabled={busy} onClick={onCancelTransfer} className={companyRoleStyles.secondaryBtn}>
              Cancel Transfer
            </button>
          </div>
        ) : (
          <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-end">
            <div className="flex-1 max-w-md">
              <label htmlFor="transfer-owner-select" className="block text-xs font-medium mb-1">Select Eligible Active Member</label>
              <select
                id="transfer-owner-select"
                value={targetUserId}
                onChange={(e) => setTargetUserId(e.target.value)}
                className={companyRoleStyles.input}
              >
                <option value="">Choose new company owner...</option>
                {eligibleCandidates.map((m) => (
                  <option key={m.id} value={m.userId}>{m.name || m.email} ({m.role})</option>
                ))}
              </select>
            </div>
            <button type="button" disabled={busy || !targetUserId} onClick={handleTransfer} className={companyRoleStyles.primaryBtn}>
              Initiate Ownership Transfer
            </button>
          </div>
        )}
      </section>

      {editingConfig && (
        <RolePolicyEditModal
          config={editingConfig}
          allKnownPermissions={allKnownPermissions}
          onClose={() => setEditingConfig(null)}
          onSave={handleSaveRole}
        />
      )}
    </div>
  );
};
