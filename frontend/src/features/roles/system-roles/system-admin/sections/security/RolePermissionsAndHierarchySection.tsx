import React, { useMemo } from 'react';
import { RefreshCw } from 'lucide-react';
import { usePermissionsGovernance } from '../../hooks/usePermissionsGovernance';
import { useAccessGovernance } from '../../hooks/useAccessGovernance';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { RolePermissionMatrixPanel } from '../../components/security/iam/RolePermissionMatrixPanel';
import { RoleHierarchyPanel } from '../../components/security/iam/RoleHierarchyPanel';

export const RolePermissionsAndHierarchySection: React.FC = () => {
  const { data, loading, error: permError, refresh } = usePermissionsGovernance();
  const {
    hierarchyDef, hierarchyValidation, hierarchyResolution, busy, error: hierError, feedback,
    resolveHierarchy, createHierarchy, addHierarchyEdge, validateHierarchy, publishHierarchy,
  } = useAccessGovernance();
  const roleSuggestions = useMemo(
    () => (data?.roleConfigs ?? []).map((rc) => rc.roleCode),
    [data?.roleConfigs],
  );

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Role-Permission Governance &amp; Hierarchy</h1>
          <p className="mt-1 text-xs text-slate-500">Canonical role-permission matrices, bundles, templates, and tenant role inheritance graphs.</p>
        </div>
        <button type="button" onClick={() => void refresh()} disabled={loading} className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
          <RefreshCw size={14} className={loading ? 'animate-spin' : ''} />Refresh
        </button>
      </div>
      <IamGovernanceNavStrip />
      {(permError || hierError) && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{permError || hierError}</div>}
      {feedback && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">{feedback}</div>}
      <RolePermissionMatrixPanel
        overview={data?.rpOverview ?? null}
        roleConfigs={data?.roleConfigs ?? []}
        bundles={data?.bundles ?? []}
        templates={data?.templates ?? []}
      />
      <RoleHierarchyPanel
        definition={hierarchyDef}
        validation={hierarchyValidation}
        resolution={hierarchyResolution}
        roleSuggestions={roleSuggestions}
        busy={busy}
        onResolve={resolveHierarchy}
        onCreateDraft={createHierarchy}
        onAddEdge={addHierarchyEdge}
        onValidate={validateHierarchy}
        onPublish={publishHierarchy}
      />
    </div>
  );
};
