import React, { useEffect } from 'react';
import { X, Flag, CheckCircle2, AlertCircle } from 'lucide-react';
import type {
  CreateFeatureFlagPayload,
  EnvironmentItem,
  FeatureFlagItem,
} from '../../../types/system-admin-features.types';
import { useCreateFeatureFlagForm } from '../../../hooks/useCreateFeatureFlagForm';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (payload: CreateFeatureFlagPayload) => Promise<unknown>;
  environments?: EnvironmentItem[];
  features?: FeatureFlagItem[];
}

const inputCls =
  'w-full border border-slate-200/90 rounded-xl px-3 py-2 bg-slate-50/60 text-slate-800 placeholder:text-slate-400 focus:bg-white focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/15 transition-colors';
const labelCls = 'block text-xs font-medium text-slate-600 mb-1.5';

export const CreateFeatureFlagDrawer: React.FC<Props> = ({
  isOpen, onClose, onSubmit, environments = [], features = [],
}) => {
  const form = useCreateFeatureFlagForm(isOpen, features, environments, onSubmit, onClose);

  useEffect(() => {
    if (!isOpen) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => {
      document.body.style.overflow = prevOverflow;
      window.removeEventListener('keydown', onKey);
    };
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  return (
    <div
      className="fixed inset-0 z-[100] flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4"
      onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}
      role="dialog"
      aria-modal="true"
      aria-labelledby="create-flag-modal-title"
    >
      <div className="w-full max-w-3xl bg-white rounded-2xl border border-slate-200 shadow-2xl flex flex-col max-h-[90vh] overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between bg-slate-50/50">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-blue-50 text-blue-600 rounded-xl border border-blue-100"><Flag className="w-4 h-4" /></div>
            <div>
              <h2 id="create-flag-modal-title" className="font-semibold text-base text-slate-900 font-space-grotesk">Create Feature Flag</h2>
              <p className="text-xs text-slate-500">Select a discovered platform capability or register a validated runtime toggle</p>
            </div>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={(e) => { e.preventDefault(); void form.submit(); }} className="flex-1 overflow-y-auto p-6 space-y-4 text-xs">
          {form.formError && (
            <div role="alert" className="p-3 rounded-xl border border-rose-200 bg-rose-50 text-rose-800 flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" /><span>{form.formError}</span>
            </div>
          )}

          <div className="p-4 rounded-xl bg-slate-50/80 border border-slate-200/80 space-y-2">
            <div className="flex items-center justify-between gap-2">
              <label className="text-xs font-medium text-slate-700">Implemented Platform Feature</label>
              <label className="inline-flex items-center gap-1.5 text-[11px] font-medium text-slate-500 cursor-pointer">
                <input type="checkbox" checked={form.customMode} onChange={(e) => form.setCustomMode(e.target.checked)} className="accent-blue-600" />
                Custom / Uncatalogued Key
              </label>
            </div>
            {!form.customMode && (
              <>
                <select
                  value={form.selectedCatalogKey}
                  onChange={(e) => form.selectImplementedFeature(e.target.value)}
                  className="w-full border border-slate-200 rounded-xl px-3 py-2 bg-white text-slate-800 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/15"
                >
                  <option value="">Select an implemented platform feature...</option>
                  <optgroup label="Available to Register">
                    {form.implementedFeatures.filter((i) => !i.alreadyRegistered).map((item) => (
                      <option key={item.flagKey} value={item.flagKey}>
                        {item.name} ({item.flagKey})
                      </option>
                    ))}
                  </optgroup>
                  <optgroup label="Already Registered in Registry">
                    {form.implementedFeatures.filter((i) => i.alreadyRegistered).map((item) => (
                      <option key={item.flagKey} value={item.flagKey}>
                        {item.name} ({item.flagKey}) — Registered
                      </option>
                    ))}
                  </optgroup>
                </select>
                {form.alreadyRegisteredNotice && (
                  <p className="text-[11px] text-amber-700 bg-amber-50 border border-amber-200 rounded-lg px-2.5 py-1.5">
                    {form.alreadyRegisteredNotice}
                  </p>
                )}
              </>
            )}
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 items-start">
            <div>
              <label className={labelCls}>Feature Name <span className="text-rose-500">*</span></label>
              <input type="text" required maxLength={100} value={form.name} onChange={(e) => form.handleNameChange(e.target.value)} placeholder="Select above or enter display name" className={inputCls} />
            </div>
            <div>
              <div className="flex items-center justify-between mb-1.5">
                <label className="text-xs font-medium text-slate-600">Unique Flag Key <span className="text-rose-500">*</span></label>
                {form.flagKey && (
                  <span className={`text-[10px] font-medium inline-flex items-center gap-1 ${form.isKeyValid ? 'text-emerald-600' : 'text-amber-600'}`}>
                    {form.isKeyValid ? <CheckCircle2 className="w-3 h-3" /> : null}
                    {form.isKeyValid ? 'Valid key format' : 'A-Z, 0-9, _ (3-100)'}
                  </span>
                )}
              </div>
              <input type="text" required maxLength={100} readOnly={!form.customMode && !!form.selectedCatalogKey} value={form.flagKey} onChange={(e) => form.handleFlagKeyChange(e.target.value)} placeholder="UPPERCASE_FLAG_KEY" className={`${inputCls} font-mono read-only:text-slate-500`} />
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 items-start">
            <div>
              <label className={labelCls}>Category <span className="text-rose-500">*</span></label>
              <input type="text" required maxLength={50} list="ff-create-categories" value={form.category} onChange={(e) => form.setCategory(e.target.value)} placeholder="Select or enter category" className={inputCls} />
              <datalist id="ff-create-categories">{form.suggestions.categories.map((c) => <option key={c} value={c} />)}</datalist>
            </div>
            <div>
              <label className={labelCls}>Module Name</label>
              <input type="text" maxLength={100} list="ff-create-modules" value={form.moduleName} onChange={(e) => form.setModuleName(e.target.value)} placeholder="Domain or service module" className={inputCls} />
              <datalist id="ff-create-modules">{form.suggestions.modules.map((m) => <option key={m} value={m} />)}</datalist>
            </div>
            <div>
              <label className={labelCls}>Owner</label>
              <input type="text" maxLength={100} list="ff-create-owners" value={form.owner} onChange={(e) => form.setOwner(e.target.value)} placeholder="Defaults to current admin" className={inputCls} />
              <datalist id="ff-create-owners">{form.suggestions.owners.map((o) => <option key={o} value={o} />)}</datalist>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 items-start">
            <div>
              <label className={labelCls}>Target Environment</label>
              <select value={form.environment} onChange={(e) => form.setEnvironment(e.target.value)} className={inputCls}>
                <option value="">Backend Default</option>
                {environments.map((env) => <option key={env.id} value={env.key}>{env.name} ({env.key})</option>)}
              </select>
            </div>
            <div>
              <label className={labelCls}>Targeting Scope</label>
              <input type="text" maxLength={50} list="ff-create-scopes" value={form.targetingScope} onChange={(e) => form.setTargetingScope(e.target.value)} placeholder="Defaults to backend scope" className={inputCls} />
              <datalist id="ff-create-scopes">{form.suggestions.scopes.map((s) => <option key={s} value={s} />)}</datalist>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 items-center p-4 rounded-xl bg-slate-50/70 border border-slate-200/80">
            <div>
              <div className="flex items-center justify-between mb-1.5">
                <label className="text-xs font-medium text-slate-600">Initial Rollout Percentage</label>
                <span className="font-mono text-xs font-medium text-blue-600">{form.rolloutPercentage}%</span>
              </div>
              <input type="range" min={0} max={100} value={form.rolloutPercentage} onChange={(e) => form.setRolloutPercentage(Number(e.target.value))} className="w-full accent-blue-600" />
            </div>
            <div className="flex items-center justify-between p-3 rounded-xl bg-white border border-slate-200/80">
              <div>
                <div className="text-xs font-medium text-slate-700">Initial State</div>
                <div className="text-[11px] text-slate-500">{form.enabled ? 'Active immediately on creation' : 'Created disabled / staged'}</div>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={form.enabled}
                onClick={() => form.setEnabled(!form.enabled)}
                className={`relative inline-flex h-5 w-9 shrink-0 items-center rounded-full transition-colors cursor-pointer ${form.enabled ? 'bg-blue-600' : 'bg-slate-300'}`}
              >
                <span className={`inline-block h-3.5 w-3.5 transform rounded-full bg-white transition-transform ${form.enabled ? 'translate-x-4.5' : 'translate-x-1'}`} />
              </button>
            </div>
          </div>

          <div>
            <label className={labelCls}>Tags (comma-separated)</label>
            <input type="text" maxLength={255} value={form.tags} onChange={(e) => form.setTags(e.target.value)} placeholder="Comma-separated metadata tags" className={inputCls} />
          </div>

          <div>
            <div className="flex justify-between mb-1.5">
              <label className="text-xs font-medium text-slate-600">Description</label>
              <span className="text-[10px] text-slate-400">{form.description.length}/500</span>
            </div>
            <textarea rows={3} maxLength={500} value={form.description} onChange={(e) => form.setDescription(e.target.value)} placeholder="Describe the runtime capability gated by this flag" className={inputCls} />
          </div>

          <div className="pt-4 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button type="button" onClick={onClose} className="px-4 py-2 text-xs font-medium rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">Cancel</button>
            <button type="submit" disabled={form.submitting || !!form.alreadyRegisteredNotice || !form.name.trim() || !form.isKeyValid || !form.category.trim()} className="px-5 py-2 text-xs font-medium rounded-xl bg-blue-600 text-white hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              {form.submitting ? 'Creating Flag...' : 'Create Feature Flag'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
