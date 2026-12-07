import React, { useState } from 'react';
import { Copy, KeyRound, Plus, RotateCw, ShieldOff } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { ApiKeyMetadata, CreateApiKeyPayload, CreateApiKeyResult } from '../../types/company-integrations.types';

export interface IntegrationApiKeysPanelProps {
  apiKeys: ApiKeyMetadata[];
  onCreate: (payload: CreateApiKeyPayload) => Promise<CreateApiKeyResult>;
  onRotate: (id: number) => Promise<CreateApiKeyResult>;
  onRevoke: (id: number) => Promise<void>;
}

export const IntegrationApiKeysPanel: React.FC<IntegrationApiKeysPanelProps> = ({
  apiKeys,
  onCreate,
  onRotate,
  onRevoke,
}) => {
  const [name, setName] = useState('');
  const [scopeInput, setScopeInput] = useState('READ_JOBS');
  const [revealed, setRevealed] = useState<CreateApiKeyResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    setBusy(true);
    setError(null);
    try {
      const scopes = scopeInput.split(',').map((s) => s.trim()).filter(Boolean);
      const res = await onCreate({ name: name.trim(), scopes });
      setRevealed(res);
      setName('');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to create API key.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      {revealed && (
        <div className="p-4 rounded-xl border border-amber-300 dark:border-amber-800 bg-amber-50/70 dark:bg-amber-950/30 space-y-2 text-xs">
          <div className="font-semibold text-amber-800 dark:text-amber-300">
            Save this API key now — it will not be shown again
          </div>
          <div className="flex items-center gap-2">
            <code className="flex-1 p-2 rounded bg-white dark:bg-zinc-900 border border-[#E4E4E7] dark:border-[#27272A] font-mono break-all">
              {revealed.rawApiKey}
            </code>
            <button type="button" onClick={() => navigator.clipboard.writeText(revealed.rawApiKey)} className={companyRoleStyles.secondaryBtn}>
              <Copy className="w-3.5 h-3.5" /> Copy
            </button>
          </div>
        </div>
      )}

      {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}

      <form onSubmit={handleCreate} className={`${companyRoleStyles.card} grid grid-cols-1 sm:grid-cols-4 gap-3 items-end`}>
        <div>
          <label className="block text-xs font-medium mb-1">Key Name *</label>
          <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. ATS Sync Production" className={companyRoleStyles.input} />
        </div>
        <div className="sm:col-span-2">
          <label className="block text-xs font-medium mb-1">Scopes (comma-separated)</label>
          <input required value={scopeInput} onChange={(e) => setScopeInput(e.target.value)} placeholder="READ_JOBS, READ_APPLICATIONS" className={`${companyRoleStyles.input} font-mono`} />
        </div>
        <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>
          <Plus className="w-4 h-4" /> Create API Key
        </button>
      </form>

      <CompanyDataTable<ApiKeyMetadata>
        rows={apiKeys}
        getRowKey={(r) => r.id}
        emptyTitle="No API keys created"
        emptyMessage="Create a scoped company API key for external ATS or webhook integrations."
        columns={[
          {
            key: 'name',
            header: 'Key',
            render: (r) => (
              <div>
                <div className="font-medium flex items-center gap-1.5"><KeyRound className="w-3.5 h-3.5 text-[#2563EB]" /> {r.name}</div>
                <div className="font-mono text-xs text-[#71717A]">{r.keyPrefix || r.keyIdentifier || '—'}...</div>
              </div>
            ),
          },
          { key: 'scopes', header: 'Scopes', render: (r) => <span className="font-mono text-xs">{(r.scopes || []).join(', ') || '—'}</span> },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
          { key: 'used', header: 'Last Used', render: (r) => <span className="text-xs text-[#71717A]">{r.lastUsedAt ? new Date(r.lastUsedAt).toLocaleDateString() : 'Never'}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) => r.status === 'ACTIVE' ? (
              <div className="flex gap-2">
                <button type="button" disabled={busy} onClick={async () => setRevealed(await onRotate(r.id))} className={companyRoleStyles.secondaryBtn} title="Rotate key">
                  <RotateCw className="w-3.5 h-3.5" /> Rotate
                </button>
                <button type="button" disabled={busy} onClick={() => onRevoke(r.id)} className={`${companyRoleStyles.secondaryBtn} text-red-600`} title="Revoke key">
                  <ShieldOff className="w-3.5 h-3.5" /> Revoke
                </button>
              </div>
            ) : '—',
          },
        ]}
      />
    </div>
  );
};
