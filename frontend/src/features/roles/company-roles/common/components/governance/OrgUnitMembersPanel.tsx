import React, { useState } from 'react';
import { ArrowRightLeft, Users } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyMemberItem, OrgUnitItem, OrgUnitMemberItem } from '../../types/iam-company.types';

export interface OrgUnitMembersPanelProps {
  orgUnits: OrgUnitItem[];
  companyMembers: CompanyMemberItem[];
  selectedUnitId: number | null;
  unitMembers: OrgUnitMemberItem[];
  loadingMembers: boolean;
  readOnly: boolean;
  submitting: boolean;
  onSelectUnit: (unitId: number) => void;
  onAssignMember: (unitId: number, principalId: number, orgRole: string) => void;
  onTransferMember: (sourceUnitId: number, targetUnitId: number, principalId: number, orgRole: string) => void;
}

export const OrgUnitMembersPanel: React.FC<OrgUnitMembersPanelProps> = ({
  orgUnits, companyMembers, selectedUnitId, unitMembers, loadingMembers, readOnly, submitting,
  onSelectUnit, onAssignMember, onTransferMember,
}) => {
  const [assignPrincipalId, setAssignPrincipalId] = useState('');
  const [assignRole, setAssignRole] = useState('MEMBER');
  const [transferTargetId, setTransferTargetId] = useState('');

  return (
    <section aria-labelledby="org-unit-members-title" className={`${companyRoleStyles.card} space-y-4`}>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <h2 id="org-unit-members-title" className={`${companyRoleStyles.sectionTitle} inline-flex items-center gap-2`}>
          <Users className="w-4 h-4 text-[#2563EB]" /> Unit Membership &amp; Transfers
        </h2>
        <select
          value={selectedUnitId ?? ''}
          onChange={(e) => { if (e.target.value) onSelectUnit(Number(e.target.value)); }}
          aria-label="Inspect organizational unit members"
          className={`${companyRoleStyles.input} !w-auto`}
        >
          <option value="">Select unit to inspect...</option>
          {orgUnits.map((u) => <option key={u.id} value={u.id}>{u.unitCode} — {u.name} ({u.memberCount})</option>)}
        </select>
      </div>

      {selectedUnitId && (
        loadingMembers ? (
          <p className="text-xs text-[#71717A]" aria-busy="true">Loading unit members...</p>
        ) : unitMembers.length === 0 ? (
          <p className="text-xs text-[#71717A]">No members assigned to this unit yet.</p>
        ) : (
          <ul className="divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
            {unitMembers.map((m) => (
              <li key={m.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-xs">
                <div>
                  <span className="font-medium">{m.displayName || `Principal #${m.principalId}`}</span>
                  <span className="ml-2 text-[#71717A]">{m.orgRole} · {m.status}</span>
                </div>
                {!readOnly && orgUnits.length > 1 && (
                  <div className="flex items-center gap-2">
                    <select value={transferTargetId} onChange={(e) => setTransferTargetId(e.target.value)} aria-label="Target unit for transfer" className={`${companyRoleStyles.input} !w-auto !py-1`}>
                      <option value="">Transfer to...</option>
                      {orgUnits.filter((u) => u.id !== selectedUnitId).map((u) => <option key={u.id} value={u.id}>{u.unitCode}</option>)}
                    </select>
                    <button
                      type="button"
                      disabled={submitting || !transferTargetId}
                      onClick={() => onTransferMember(selectedUnitId, Number(transferTargetId), m.principalId, m.orgRole)}
                      className={companyRoleStyles.secondaryBtn}
                    >
                      <ArrowRightLeft className="w-3.5 h-3.5" /> Transfer
                    </button>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )
      )}

      {!readOnly && selectedUnitId && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!assignPrincipalId) return;
            onAssignMember(selectedUnitId, Number(assignPrincipalId), assignRole);
            setAssignPrincipalId('');
          }}
          className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]"
        >
          <select required value={assignPrincipalId} onChange={(e) => setAssignPrincipalId(e.target.value)} aria-label="Select member to assign" className={companyRoleStyles.input}>
            <option value="">Assign company member...</option>
            {companyMembers.map((m) => <option key={m.principalId} value={m.principalId}>{m.displayName} ({m.companyRole})</option>)}
          </select>
          <input required value={assignRole} onChange={(e) => setAssignRole(e.target.value.toUpperCase())} placeholder="Org role (e.g. LEAD, MEMBER)" aria-label="Unit role" className={companyRoleStyles.input} />
          <button type="submit" disabled={submitting || !assignPrincipalId} className={companyRoleStyles.primaryBtn}>Assign to Unit</button>
        </form>
      )}
    </section>
  );
};
