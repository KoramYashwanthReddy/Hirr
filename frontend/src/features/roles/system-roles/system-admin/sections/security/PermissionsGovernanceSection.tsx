import React from 'react';
import { RefreshCw } from 'lucide-react';
import { usePermissionsGovernance } from '../../hooks/usePermissionsGovernance';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { PermissionsRegistryPanel } from '../../components/security/iam/PermissionsRegistryPanel';
import { PermissionConstraintsPanel } from '../../components/security/iam/PermissionConstraintsPanel';

export const PermissionsGovernanceSection: React.FC = () => {
  const { query, setQuery, data, loading, error, permissionDenied, refresh } = usePermissionsGovernance();

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Canonical Permissions &amp; Constraints Governance</h1>
          <p className="mt-1 text-xs text-slate-500">Permission registry, lifecycle states, dependency/conflict constraints, and legacy compatibility verification.</p>
        </div>
        <button type="button" onClick={() => void refresh()} disabled={loading} className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
          <RefreshCw size={14} className={loading ? 'animate-spin' : ''} />Refresh
        </button>
      </div>
      <IamGovernanceNavStrip />
      {permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">Access denied (403): Insufficient authority to inspect permission governance registries.</div>}
      {error && !permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{error}</div>}
      <PermissionsRegistryPanel
        query={query}
        onQueryChange={setQuery}
        policy={data?.policy ?? null}
        definitions={data?.definitions ?? []}
        registryReadiness={data?.registryReadiness ?? null}
        lifecycleReadiness={data?.lifecycleReadiness ?? null}
        constraintReadiness={data?.constraintReadiness ?? null}
        compatibilityReadiness={data?.compatibilityReadiness ?? null}
        loading={loading}
      />
      <PermissionConstraintsPanel
        lifecycle={data?.lifecycle ?? []}
        constraints={data?.constraints ?? null}
        compatibility={data?.compatibility ?? []}
      />
    </div>
  );
};
