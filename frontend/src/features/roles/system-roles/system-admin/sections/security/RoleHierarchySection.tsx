import React, { useState } from 'react';
import { GitBranch, RefreshCw } from 'lucide-react';
import { useRoleHierarchyExplorer } from '../../hooks/useRoleHierarchyExplorer';

interface Props {
  activeRole: string;
}

export const RoleHierarchySection: React.FC<Props> = ({ activeRole }) => {
  const {
    graph,
    comparison,
    rootRole,
    setRootRole,
    maxDepth,
    setMaxDepth,
    loading,
    submitting,
    error,
    message,
    refresh,
    compare,
    submitHierarchyChange,
  } = useRoleHierarchyExplorer();

  const [expanded, setExpanded] = useState<Record<string, boolean>>({});
  const [leftRole, setLeftRole] = useState('CORE_SYSTEM:SYSTEM_ADMIN');
  const [rightRole, setRightRole] = useState('CORE_SYSTEM:SECURITY_ADMIN');
  const [inheritingRole, setInheritingRole] = useState('');
  const [inheritedRole, setInheritedRole] = useState('');
  const [justification, setJustification] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  return (
    <section aria-labelledby="role-hierarchy-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="role-hierarchy-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Interactive Role Hierarchy Explorer
          </h1>
          <p className="mt-1 text-slate-500">
            Parent-child inheritance graph, multiple inheritance visibility, cycle detection, and governed hierarchy requests
          </p>
        </div>
        <button
          type="button"
          onClick={() => void refresh()}
          disabled={loading}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <input
          value={rootRole}
          onChange={(e) => setRootRole(e.target.value)}
          placeholder="Optional root role (e.g. CORE_SYSTEM:ADMIN)"
          aria-label="Filter root role"
          className="min-w-[240px] flex-1 rounded-xl border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
        />
        <select
          value={maxDepth}
          onChange={(e) => setMaxDepth(Number(e.target.value))}
          aria-label="Traversal depth"
          className="rounded-xl border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
        >
          {[2, 4, 8, 12, 16].map((d) => (
            <option key={d} value={d}>
              Max Depth: {d}
            </option>
          ))}
        </select>
      </div>

      {graph && (
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="inline-flex items-center gap-1.5 text-sm font-semibold">
              <GitBranch className="h-4 w-4 text-blue-600" />
              Role Nodes ({graph.nodes.length}) · Edges ({graph.edges.length})
            </h2>
            {graph.circularDependencyDetected && (
              <span className="rounded-full bg-rose-100 px-2.5 py-0.5 font-bold text-rose-800">CYCLE DETECTED</span>
            )}
          </div>
          <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {graph.nodes.map((node) => {
              const isOpen = !!expanded[node.canonicalRoleId];
              return (
                <div key={node.canonicalRoleId} className="rounded-xl border border-slate-200 p-3 dark:border-slate-800">
                  <button
                    type="button"
                    aria-expanded={isOpen}
                    onClick={() => setExpanded((prev) => ({ ...prev, [node.canonicalRoleId]: !isOpen }))}
                    className="flex w-full items-center justify-between text-left font-mono font-semibold"
                  >
                    <span>{node.canonicalRoleId}</span>
                    <span className="text-[11px] text-slate-500">{isOpen ? 'Collapse' : 'Expand'}</span>
                  </button>
                  <div className="mt-1 flex flex-wrap gap-1 text-[10px]">
                    {node.protectedRole && <span className="rounded bg-rose-100 px-1.5 py-0.5 font-bold text-rose-800">PROTECTED</span>}
                    {node.multipleInheritance && <span className="rounded bg-amber-100 px-1.5 py-0.5 font-bold text-amber-800">MULTI-INHERIT</span>}
                    <span className="rounded bg-slate-100 px-1.5 py-0.5 dark:bg-slate-800">
                      Direct: {node.directPermissionCount} · Inherited: {node.inheritedPermissionCount}
                    </span>
                  </div>
                  {isOpen && (
                    <div className="mt-2 space-y-1 border-t border-slate-100 pt-2 text-[11px] dark:border-slate-800">
                      <div>Parents: {node.parentRoles.length ? node.parentRoles.join(', ') : 'None'}</div>
                      <div>Children: {node.childRoles.length ? node.childRoles.join(', ') : 'None'}</div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 space-y-3">
          <h2 className="text-sm font-semibold">Compare Role Hierarchies</h2>
          <div className="flex flex-wrap gap-2">
            <input value={leftRole} onChange={(e) => setLeftRole(e.target.value)} className="flex-1 rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <input value={rightRole} onChange={(e) => setRightRole(e.target.value)} className="flex-1 rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <button type="button" onClick={() => void compare(leftRole, rightRole)} className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600">
              Compare
            </button>
          </div>
          {comparison && (
            <div className="rounded-xl bg-slate-50 p-3 space-y-1 dark:bg-slate-800/60">
              <div>Shared ancestors: {comparison.sharedAncestors.length ? comparison.sharedAncestors.join(', ') : 'None'}</div>
              <div>Left ancestors: {comparison.leftAncestors.length} · Right ancestors: {comparison.rightAncestors.length}</div>
            </div>
          )}
        </div>

        {!readOnly && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void submitHierarchyChange({
                inheritingRole,
                inheritedRole,
                relationshipType: 'PERMISSION_INHERITANCE',
                justification,
              });
            }}
            className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 space-y-2.5"
          >
            <h2 className="text-sm font-semibold">Propose Governed Hierarchy Edge</h2>
            <div className="grid grid-cols-2 gap-2">
              <input required value={inheritingRole} onChange={(e) => setInheritingRole(e.target.value)} placeholder="Inheriting role" className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
              <input required value={inheritedRole} onChange={(e) => setInheritedRole(e.target.value)} placeholder="Inherited role" className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            </div>
            <input required value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Justification..." className="w-full rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <button type="submit" disabled={submitting} className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50">
              {submitting ? 'Submitting...' : 'Submit Hierarchy Request'}
            </button>
          </form>
        )}
      </div>
    </section>
  );
};
