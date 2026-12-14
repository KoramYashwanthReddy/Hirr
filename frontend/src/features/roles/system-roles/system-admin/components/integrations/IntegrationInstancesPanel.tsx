import React, { useState } from 'react';
import { Plus, Power, PowerOff, Trash2 } from 'lucide-react';
import { CatalogProvider } from '../../types/system-admin-integrations.types';

export interface IntegrationInstanceItem {
  id: number;
  name: string;
  providerId: string;
  status: string;
  enabled: boolean;
  scope?: string;
}

interface Props {
  instances: IntegrationInstanceItem[];
  providers: CatalogProvider[];
  loading: boolean;
  onCreateInstance: (payload: { providerId: string; name: string; scope: string }) => Promise<unknown>;
  onToggleInstance: (id: number, action: 'enable' | 'disable' | 'decommission') => Promise<unknown>;
}

export const IntegrationInstancesPanel: React.FC<Props> = ({
  instances, providers, loading, onCreateInstance, onToggleInstance,
}) => {
  const [providerId, setProviderId] = useState('');
  const [name, setName] = useState('');
  const [scope, setScope] = useState('PLATFORM');
  const [creating, setCreating] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!providerId || !name.trim() || creating) return;
    setCreating(true);
    try {
      await onCreateInstance({ providerId, name: name.trim(), scope });
      setName('');
    } finally {
      setCreating(false);
    }
  };

  return (
    <section className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div>
          <h3 className="text-sm font-semibold text-slate-900">Active Platform Integration Instances</h3>
          <p className="text-xs text-slate-500">Provision, enable, disable, or decommission platform/system connector instances.</p>
        </div>
        <form onSubmit={handleSubmit} className="flex flex-wrap items-center gap-2">
          <select
            value={providerId}
            onChange={(e) => setProviderId(e.target.value)}
            className="px-3 py-1.5 text-xs rounded-lg border border-slate-200 bg-white"
            aria-label="Select provider"
          >
            <option value="">Select provider...</option>
            {providers.map((p) => (
              <option key={p.providerId || p.providerKey} value={p.providerId || p.providerKey}>
                {p.name}
              </option>
            ))}
          </select>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Instance name..."
            className="px-3 py-1.5 text-xs rounded-lg border border-slate-200"
          />
          <select value={scope} onChange={(e) => setScope(e.target.value)} className="px-2.5 py-1.5 text-xs rounded-lg border border-slate-200 bg-white">
            <option value="PLATFORM">PLATFORM</option>
            <option value="SYSTEM">SYSTEM</option>
          </select>
          <button
            type="submit"
            disabled={creating || !providerId || !name.trim()}
            className="px-3 py-1.5 text-xs font-semibold rounded-lg bg-blue-600 hover:bg-blue-700 text-white inline-flex items-center gap-1 disabled:opacity-50 cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
            Provision
          </button>
        </form>
      </div>

      <div className="overflow-x-auto rounded-lg border border-slate-100">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
            <tr>
              <th className="py-2 px-3">Instance</th>
              <th className="py-2 px-3">Provider</th>
              <th className="py-2 px-3">Scope</th>
              <th className="py-2 px-3">Status</th>
              <th className="py-2 px-3 text-right">Lifecycle</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {loading ? (
              <tr><td colSpan={5} className="py-5 text-center text-slate-500">Loading instances...</td></tr>
            ) : instances.length === 0 ? (
              <tr><td colSpan={5} className="py-5 text-center text-slate-500">No integration instances provisioned yet.</td></tr>
            ) : (
              instances.map((inst) => (
                <tr key={inst.id}>
                  <td className="py-2.5 px-3 font-medium text-slate-900">{inst.name}</td>
                  <td className="py-2.5 px-3 font-mono text-slate-600">{inst.providerId}</td>
                  <td className="py-2.5 px-3 text-slate-500">{inst.scope || 'PLATFORM'}</td>
                  <td className="py-2.5 px-3">{inst.status}</td>
                  <td className="py-2.5 px-3 text-right space-x-1.5">
                    {inst.enabled ? (
                      <button type="button" onClick={() => void onToggleInstance(inst.id, 'disable')} className="px-2 py-1 text-[11px] rounded border border-slate-200 hover:bg-slate-50 inline-flex items-center gap-1 cursor-pointer">
                        <PowerOff className="w-3 h-3" /> Disable
                      </button>
                    ) : (
                      <button type="button" onClick={() => void onToggleInstance(inst.id, 'enable')} className="px-2 py-1 text-[11px] rounded border border-emerald-200 text-emerald-700 hover:bg-emerald-50 inline-flex items-center gap-1 cursor-pointer">
                        <Power className="w-3 h-3" /> Enable
                      </button>
                    )}
                    <button type="button" onClick={() => void onToggleInstance(inst.id, 'decommission')} className="px-2 py-1 text-[11px] rounded border border-rose-200 text-rose-700 hover:bg-rose-50 inline-flex items-center gap-1 cursor-pointer">
                      <Trash2 className="w-3 h-3" /> Decommission
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </section>
  );
};
