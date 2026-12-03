import React from 'react';
import { GitCompareArrows, Lock } from 'lucide-react';
import type {
  PermissionCompatibilityEntry,
  PermissionConstraintInventory,
  PermissionLifecycleEntry,
} from '../../../types/permissions-governance.types';

interface Props {
  lifecycle: PermissionLifecycleEntry[];
  constraints: PermissionConstraintInventory | null;
  compatibility: PermissionCompatibilityEntry[];
}

const ConstraintList: React.FC<{ title: string; items: Array<[string, string[]]>; tone: string; emptyText: string }> = ({
  title, items, tone, emptyText,
}) => (
  <div>
    <p className="font-semibold text-slate-700">{title} ({items.length})</p>
    {items.length === 0 ? <p className="text-slate-500 mt-1">{emptyText}</p> : (
      <ul className="mt-1 space-y-1">
        {items.map(([k, vals]) => <li key={k} className={`font-mono ${tone}`}>{k} -&gt; [{vals.join(', ')}]</li>)}
      </ul>
    )}
  </div>
);

const LifecycleTable: React.FC<{ entries: PermissionLifecycleEntry[] }> = ({ entries }) => (
  <div className="max-h-48 overflow-y-auto">
    <table className="w-full text-left text-xs">
      <thead>
        <tr className="border-b text-slate-500">
          <th className="py-1.5 pr-2">Permission</th><th className="py-1.5 pr-2">State</th><th className="py-1.5">Grants Auth</th>
        </tr>
      </thead>
      <tbody>
        {entries.map((entry) => (
          <tr key={entry.canonicalId} className="border-b border-slate-100 last:border-0">
            <td className="py-1.5 pr-2 font-mono text-slate-800">{entry.key}</td>
            <td className="py-1.5 pr-2">{entry.state}</td>
            <td className="py-1.5">{entry.grantsAuthorization ? 'Yes' : 'No'}</td>
          </tr>
        ))}
      </tbody>
    </table>
  </div>
);

export const PermissionConstraintsPanel: React.FC<Props> = ({ lifecycle, constraints, compatibility }) => {
  const depEntries = Object.entries(constraints?.dependencies ?? {});
  const conflictEntries = Object.entries(constraints?.conflicts ?? {});
  const explicitDenials = constraints?.explicitDenials ?? [];

  return (
    <div className="grid gap-5 lg:grid-cols-2">
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
        <div className="flex items-center gap-2">
          <Lock className="w-4 h-4 text-indigo-600" />
          <h2 className="font-semibold text-sm text-slate-900">Dependencies, Conflicts &amp; Explicit Denials</h2>
        </div>
        <ConstraintList title="Dependencies" items={depEntries} tone="text-slate-700" emptyText="No persisted permission dependencies active." />
        <ConstraintList title="Conflicts" items={conflictEntries} tone="text-red-700" emptyText="No separation-of-duty permission conflicts registered." />
        <div>
          <p className="font-semibold text-slate-700">Explicit Denials ({explicitDenials.length})</p>
          {explicitDenials.length === 0 ? <p className="text-slate-500 mt-1">No global explicit-deny rules configured.</p> : (
            <ul className="mt-1 space-y-1">{explicitDenials.map((d) => <li key={d} className="font-mono text-red-800">{d}</li>)}</ul>
          )}
        </div>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
        <div className="flex items-center gap-2">
          <GitCompareArrows className="w-4 h-4 text-blue-600" />
          <h2 className="font-semibold text-slate-900">Lifecycle &amp; Compatibility Catalog</h2>
        </div>
        <LifecycleTable entries={lifecycle} />
        <div className="max-h-48 overflow-y-auto border-t border-slate-100 pt-3">
          <p className="text-xs font-semibold text-slate-700 mb-2">Legacy Compatibility Entries ({compatibility.length})</p>
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b text-slate-500"><th className="py-1.5 pr-2">Source</th><th className="py-1.5 pr-2">Proposed Key</th><th className="py-1.5">Classification</th></tr>
            </thead>
            <tbody>
              {compatibility.map((c) => (
                <tr key={`${c.sourceCatalog}-${c.sourceIdentifier}`} className="border-b border-slate-100 last:border-0">
                  <td className="py-1.5 pr-2 font-mono text-slate-700">{c.sourceIdentifier}</td>
                  <td className="py-1.5 pr-2 font-mono text-slate-700">{c.proposedCanonicalKey || '—'}</td>
                  <td className="py-1.5 text-slate-600">{c.classification}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
};
