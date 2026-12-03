import React from 'react';
import { Layers, PackageCheck } from 'lucide-react';
import type { BundleOrTemplate, RoleConfiguration, RolePermissionOverview } from '../../../types/permissions-governance.types';

interface Props {
  overview: RolePermissionOverview | null;
  roleConfigs: RoleConfiguration[];
  bundles: BundleOrTemplate[];
  templates: BundleOrTemplate[];
}

const BundleTemplateCard: React.FC<{ title: string; items: BundleOrTemplate[]; iconColor: string }> = ({
  title, items, iconColor,
}) => (
  <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
    <div className="flex items-center gap-2 mb-3">
      <PackageCheck className={`w-4 h-4 ${iconColor}`} />
      <h3 className="font-semibold text-slate-900">{title} ({items.length})</h3>
    </div>
    <div className="space-y-2 text-xs">
      {items.map((item) => (
        <div key={item.identifier} className="rounded-xl border border-slate-100 bg-slate-50 p-3">
          <div className="flex items-center justify-between font-semibold text-slate-900">
            <span>{item.identifier} (v{item.version})</span>
            <span className="text-slate-600">{item.status}</span>
          </div>
          <p className="mt-1 font-mono text-[11px] text-slate-600">{item.permissionKeys.join(', ') || '—'}</p>
        </div>
      ))}
    </div>
  </section>
);

export const RolePermissionMatrixPanel: React.FC<Props> = ({
  overview, roleConfigs, bundles, templates,
}) => (
  <div className="space-y-5">
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2"><Layers className="w-4 h-4 text-blue-600" /><h2 className="font-semibold text-slate-900">Role-Permission Governance Matrix</h2></div>
        <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">{overview?.status ?? 'LOADING'}</span>
      </div>
      <div className="mt-3 grid gap-3 sm:grid-cols-3 text-xs">
        <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Discovered Roles</span><p className="text-lg font-bold text-slate-900 mt-0.5">{overview?.roles ?? roleConfigs.length}</p></div>
        <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Mapped Permissions</span><p className="text-lg font-bold text-slate-900 mt-0.5">{overview?.permissions ?? 0}</p></div>
        <div className="rounded-xl bg-slate-50 p-3"><span className="text-slate-500">Compatibility Entries</span><p className="text-lg font-bold text-slate-900 mt-0.5">{overview?.compatibilityEntries ?? 0}</p></div>
      </div>
      <div className="mt-4 overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500">
              <th className="py-2 pr-3">Role Code</th><th className="py-2 pr-3">Namespace / Scope</th><th className="py-2 pr-3">Permissions</th><th className="py-2">Status</th>
            </tr>
          </thead>
          <tbody>
            {roleConfigs.map((rc) => (
              <tr key={rc.canonicalRoleId} className="border-b border-slate-100 last:border-0 align-top">
                <td className="py-2 pr-3 font-semibold text-slate-900">{rc.roleCode}</td>
                <td className="py-2 pr-3 text-slate-600">{rc.namespace} · {rc.scope}</td>
                <td className="py-2 pr-3 font-mono text-slate-700">{rc.permissionKeys.join(', ') || 'No direct permission mappings'}</td>
                <td className="py-2 font-medium text-slate-700">{rc.status}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
    <div className="grid gap-5 lg:grid-cols-2">
      <BundleTemplateCard title="Permission Bundles" items={bundles} iconColor="text-emerald-600" />
      <BundleTemplateCard title="Role Templates" items={templates} iconColor="text-indigo-600" />
    </div>
  </div>
);
