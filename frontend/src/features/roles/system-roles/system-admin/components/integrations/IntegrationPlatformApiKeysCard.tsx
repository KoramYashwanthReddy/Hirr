import React, { useCallback, useEffect, useState } from 'react';
import { Key, Plus, RotateCcw, Ban, AlertTriangle } from 'lucide-react';
import { PlatformApiKeyItem } from '../../types/system-admin-integrations.types';
import { systemAdminIntegrationsConnectorsApi } from '../../api/system-admin-integrations-connectors.api';

export const IntegrationPlatformApiKeysCard: React.FC = () => {
  const [keys, setKeys] = useState<PlatformApiKeyItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [newName, setNewName] = useState('');
  const [creating, setCreating] = useState(false);
  const [createdKey, setCreatedKey] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setKeys(await systemAdminIntegrationsConnectorsApi.getApiKeys());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load platform API keys');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim() || creating) return;
    setCreating(true);
    setError(null);
    try {
      const created = await systemAdminIntegrationsConnectorsApi.createApiKey({ name: newName.trim() });
      setCreatedKey(created.rawKey || null);
      setNewName('');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create API key');
    } finally {
      setCreating(false);
    }
  };

  const handleRotate = async (id: string | number) => {
    setError(null);
    try {
      const rotated = await systemAdminIntegrationsConnectorsApi.rotateApiKey(id);
      if (rotated.rawKey) setCreatedKey(rotated.rawKey);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to rotate API key');
    }
  };

  const handleRevoke = async (id: string | number) => {
    setError(null);
    try {
      await systemAdminIntegrationsConnectorsApi.revokeApiKey(id);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to revoke API key');
    }
  };

  return (
    <section className="rounded-xl border border-slate-200 bg-white p-5 space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h3 className="text-sm font-semibold text-slate-900 flex items-center gap-2">
            <Key className="w-4 h-4 text-blue-600" />
            <span>Platform API Keys</span>
          </h3>
          <p className="text-xs text-slate-500">Issue, rotate, and revoke platform-scoped API keys.</p>
        </div>
        <form onSubmit={handleCreate} className="flex items-center gap-2">
          <input
            type="text"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            placeholder="Key label..."
            className="px-3 py-1.5 text-xs rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
          />
          <button
            type="submit"
            disabled={creating || !newName.trim()}
            className="px-3 py-1.5 text-xs font-semibold rounded-lg bg-blue-600 hover:bg-blue-700 text-white inline-flex items-center gap-1 disabled:opacity-50 cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Issue Key</span>
          </button>
        </form>
      </div>

      {createdKey && (
        <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-xs text-emerald-900 flex items-center justify-between gap-2">
          <span><strong>New Secret Key (copy now):</strong> <code className="font-mono">{createdKey}</code></span>
          <button type="button" onClick={() => setCreatedKey(null)} className="text-[11px] font-semibold underline cursor-pointer">Dismiss</button>
        </div>
      )}

      {error && (
        <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="overflow-x-auto rounded-lg border border-slate-100">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
            <tr>
              <th className="py-2 px-3">Name</th>
              <th className="py-2 px-3">Prefix</th>
              <th className="py-2 px-3">Status</th>
              <th className="py-2 px-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {loading ? (
              <tr><td colSpan={4} className="py-5 text-center text-slate-500">Loading API keys...</td></tr>
            ) : keys.length === 0 ? (
              <tr><td colSpan={4} className="py-5 text-center text-slate-500">No platform API keys issued.</td></tr>
            ) : (
              keys.map((k) => (
                <tr key={String(k.id)}>
                  <td className="py-2.5 px-3 font-medium text-slate-900">{k.name}</td>
                  <td className="py-2.5 px-3 font-mono text-slate-500">{k.keyPrefix || '—'}</td>
                  <td className="py-2.5 px-3">{k.status || 'ACTIVE'}</td>
                  <td className="py-2.5 px-3 text-right space-x-1.5">
                    <button type="button" onClick={() => void handleRotate(k.id)} className="px-2 py-1 text-[11px] rounded border border-slate-200 hover:bg-slate-50 inline-flex items-center gap-1 cursor-pointer">
                      <RotateCcw className="w-3 h-3" /> Rotate
                    </button>
                    <button type="button" onClick={() => void handleRevoke(k.id)} className="px-2 py-1 text-[11px] rounded border border-rose-200 text-rose-700 hover:bg-rose-50 inline-flex items-center gap-1 cursor-pointer">
                      <Ban className="w-3 h-3" /> Revoke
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
