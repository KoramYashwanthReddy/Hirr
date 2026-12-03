import React, { useMemo } from 'react';
import { useAccessGovernance } from '../../hooks/useAccessGovernance';
import { usePermissionsGovernance } from '../../hooks/usePermissionsGovernance';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { AccessAssignmentsPanel } from '../../components/security/iam/AccessAssignmentsPanel';
import { EffectivePermissionEvaluatorPanel } from '../../components/security/iam/EffectivePermissionEvaluatorPanel';

export const AccessAssignmentsAndEffectiveSection: React.FC = () => {
  const { data } = usePermissionsGovernance();
  const {
    principalAccess, effectiveResolution, effectiveDecision, busy, error, feedback,
    permissionDenied, inspectPrincipal, assignRole, grantPermission, mutateAssignment, evaluateEffective,
  } = useAccessGovernance();
  const roleSuggestions = useMemo(() => (data?.roleConfigs ?? []).map((r) => r.canonicalRoleId), [data?.roleConfigs]);
  const permissionSuggestions = useMemo(() => (data?.definitions ?? []).map((d) => d.key), [data?.definitions]);
  const contractVersion = data?.policy.contractVersion ?? '';

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Access Assignments &amp; Effective Permission Evaluation</h1>
        <p className="mt-1 text-xs text-slate-500">Inspect scoped role assignments &amp; direct grants, execute governed lifecycle changes, and run effective/shadow evaluations.</p>
      </div>
      <IamGovernanceNavStrip />
      {permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">Access denied (403): Insufficient authority for this access governance action.</div>}
      {error && !permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{error}</div>}
      {feedback && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">{feedback}</div>}
      <AccessAssignmentsPanel
        principalAccess={principalAccess}
        roleSuggestions={roleSuggestions}
        permissionSuggestions={permissionSuggestions}
        busy={busy}
        onInspect={inspectPrincipal}
        onAssignRole={assignRole}
        onGrantPermission={grantPermission}
        onMutate={mutateAssignment}
      />
      <EffectivePermissionEvaluatorPanel
        contractVersion={contractVersion}
        permissionSuggestions={permissionSuggestions}
        resolution={effectiveResolution}
        decision={effectiveDecision}
        busy={busy}
        onEvaluate={evaluateEffective}
      />
    </div>
  );
};
