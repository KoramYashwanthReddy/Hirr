import React, { useState } from 'react';
import { CheckCircle2, Play, Power, RefreshCw, Unplug, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import {
  IntegrationActivityLog,
  IntegrationInstance,
  SynchronizationRun,
} from '../../types/company-integrations.types';

export interface IntegrationDetailModalProps {
  instance: IntegrationInstance | null;
  syncRuns: SynchronizationRun[];
  activityLogs: IntegrationActivityLog[];
  loading: boolean;
  onClose: () => void;
  onValidate: (id: number) => Promise<{ valid?: boolean; message?: string }>;
  onToggle: (id: number, enable: boolean) => Promise<void>;
  onSync: (id: number) => Promise<void>;
  onDisconnect: (id: number) => Promise<void>;
}

export const IntegrationDetailModal: React.FC<IntegrationDetailModalProps> = ({
  instance,
  syncRuns,
  activityLogs,
  loading,
  onClose,
  onValidate,
  onToggle,
  onSync,
  onDisconnect,
}) => {
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!instance) return null;

  const run = async (fn: () => Promise<void>, okMsg?: string) => {
    setBusy(true);
    setError(null);
    setFeedback(null);
    try {
      await fn();
      if (okMsg) setFeedback(okMsg);
    } catch (err) {
      setError((err as { message?: string })?.message || 'Operation failed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-4xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <h2 className="font-display text-lg font-semibold">{instance.name}</h2>
              <span className={companyRoleStyles.badge}>{instance.status}</span>
              {instance.healthStatus && <span className={companyRoleStyles.badge}>{instance.healthStatus}</span>}
            </div>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] font-mono">{instance.providerName || instance.providerId}</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <div className="flex-1 overflow-y-auto px-6 py-5 space-y-5">
          {feedback && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{feedback}</div>}
          {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}

          <div className="flex flex-wrap gap-2">
            <button type="button" disabled={busy} onClick={() => run(async () => { const r = await onValidate(instance.id); setFeedback(r.message || (r.valid ? 'Connection valid.' : 'Validation completed.')); })} className={companyRoleStyles.secondaryBtn}>
              <CheckCircle2 className="w-4 h-4 text-[#2563EB]" /> Validate Connection
            </button>
            <button type="button" disabled={busy} onClick={() => run(() => onSync(instance.id), 'Manual synchronization queued.')} className={companyRoleStyles.primaryBtn}>
              <RefreshCw className="w-4 h-4" /> Trigger Sync
            </button>
            <button type="button" disabled={busy} onClick={() => run(() => onToggle(instance.id, !instance.enabled), instance.enabled ? 'Integration disabled.' : 'Integration enabled.')} className={companyRoleStyles.secondaryBtn}>
              {instance.enabled ? <Power className="w-4 h-4" /> : <Play className="w-4 h-4" />}
              {instance.enabled ? 'Disable' : 'Enable'}
            </button>
            <button type="button" disabled={busy} onClick={() => run(() => onDisconnect(instance.id))} className={`${companyRoleStyles.secondaryBtn} text-red-600`}>
              <Unplug className="w-4 h-4" /> Disconnect
            </button>
          </div>

          {loading ? (
            <CompanyStateBanner variant="loading" title="Loading Sync Runs & Activity" />
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div className={companyRoleStyles.card}>
                <h3 className={`${companyRoleStyles.sectionTitle} mb-3`}>Recent Sync Runs</h3>
                {syncRuns.length === 0 ? <p className="text-xs text-[#71717A]">No sync runs recorded yet.</p> : (
                  <ul className="space-y-2 text-xs">
                    {syncRuns.slice(0, 8).map((r) => (
                      <li key={r.id} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex justify-between">
                        <span><strong>{r.syncType || 'SYNC'}</strong> • {r.status}</span>
                        <span className="font-mono text-[#71717A]">{r.recordsProcessed ?? 0} records</span>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
              <div className={companyRoleStyles.card}>
                <h3 className={`${companyRoleStyles.sectionTitle} mb-3`}>Instance Activity</h3>
                {activityLogs.length === 0 ? <p className="text-xs text-[#71717A]">No activity logs recorded.</p> : (
                  <ul className="space-y-2 text-xs">
                    {activityLogs.slice(0, 8).map((a, i) => (
                      <li key={a.id ?? i} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A]">
                        <div className="font-medium">{a.action || 'EVENT'}</div>
                        <div className="text-[#71717A]">{a.description || '—'}</div>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
