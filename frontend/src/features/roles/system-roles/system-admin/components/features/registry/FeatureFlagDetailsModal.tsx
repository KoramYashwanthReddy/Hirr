import React, { useState } from 'react';
import { X, Copy, Check, History, Pencil, Archive, Power } from 'lucide-react';
import type { FeatureFlagItem } from '../../../types/system-admin-features.types';

interface Props {
  flag: FeatureFlagItem | null;
  onClose: () => void;
  onToggle: (id: number) => Promise<boolean>;
  onEdit: (flag: FeatureFlagItem) => void;
  onHistory: (flag: FeatureFlagItem) => void;
  onArchive: (id: number, reason?: string) => Promise<boolean>;
}

export const FeatureFlagDetailsModal: React.FC<Props> = ({
  flag, onClose, onToggle, onEdit, onHistory, onArchive,
}) => {
  const [copied, setCopied] = useState(false);
  const [busy, setBusy] = useState(false);

  if (!flag) return null;

  const copyKey = () => {
    void navigator.clipboard?.writeText(flag.flagKey);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  const handleToggle = async () => {
    setBusy(true);
    try {
      await onToggle(flag.id);
      onClose();
    } finally {
      setBusy(false);
    }
  };

  const handleArchive = async () => {
    const reason = window.prompt(`Archive "${flag.flagKey}"? Enter optional reason:`);
    if (reason === null) return;
    setBusy(true);
    try {
      await onArchive(flag.id, reason || undefined);
      onClose();
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/40 backdrop-blur-[1px]">
      <div className="w-full max-w-lg bg-white h-full shadow-2xl border-l border-slate-200 flex flex-col">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-blue-600">Feature Flag Details</span>
            <h2 className="text-base font-bold text-slate-900 mt-0.5">{flag.name}</h2>
          </div>
          <button type="button" onClick={onClose} aria-label="Close details" className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-6 space-y-5 text-xs">
          <div className="flex items-center justify-between gap-2 p-3 rounded-xl bg-slate-50 border border-slate-200">
            <code className="font-mono font-bold text-slate-900 text-xs">{flag.flagKey}</code>
            <button type="button" onClick={copyKey} className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-slate-700 hover:bg-slate-100 cursor-pointer">
              {copied ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
              {copied ? 'Copied' : 'Copy Key'}
            </button>
          </div>

          <p className="text-slate-600 leading-relaxed">{flag.description || flag.desc || 'No description provided.'}</p>

          <dl className="grid grid-cols-2 gap-3 bg-slate-50/70 p-4 rounded-xl border border-slate-200/80">
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Status</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.status}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Category</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.category || '—'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Environment</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.environment || flag.env || '—'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Targeting Scope</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.targetingScope || flag.scope || '—'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Owner</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.owner || 'Unassigned'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Rollout</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.rolloutPercentage ?? (flag.enabled ? 100 : 0)}%</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Module</dt><dd className="font-semibold text-slate-900 mt-0.5">{flag.moduleName || '—'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Version</dt><dd className="font-mono text-slate-900 mt-0.5">v{flag.version ?? 1}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Created By</dt><dd className="text-slate-700 mt-0.5">{flag.createdBy || 'System'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-bold">Updated By</dt><dd className="text-slate-700 mt-0.5">{flag.updatedBy || 'System'}</dd></div>
          </dl>

          {flag.tags && (
            <div>
              <span className="text-[10px] uppercase text-slate-400 font-bold block mb-1.5">Tags</span>
              <div className="flex flex-wrap gap-1.5">
                {flag.tags.split(',').map((t) => t.trim()).filter(Boolean).map((tag) => (
                  <span key={tag} className="px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 text-[11px] font-medium">{tag}</span>
                ))}
              </div>
            </div>
          )}
        </div>

        <div className="px-6 py-4 border-t border-slate-100 bg-slate-50 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <button type="button" disabled={busy} onClick={handleToggle} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-100 text-slate-800 cursor-pointer">
              <Power className="w-3.5 h-3.5" /> {flag.enabled ? 'Disable' : 'Enable'}
            </button>
            <button type="button" onClick={() => { onClose(); onEdit(flag); }} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-100 text-slate-800 cursor-pointer">
              <Pencil className="w-3.5 h-3.5" /> Edit
            </button>
            <button type="button" onClick={() => { onClose(); onHistory(flag); }} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border border-slate-200 bg-white hover:bg-slate-100 text-slate-800 cursor-pointer">
              <History className="w-3.5 h-3.5" /> History
            </button>
          </div>
          {flag.status !== 'ARCHIVED' && (
            <button type="button" disabled={busy} onClick={handleArchive} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200 hover:bg-rose-100 cursor-pointer">
              <Archive className="w-3.5 h-3.5" /> Archive
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
