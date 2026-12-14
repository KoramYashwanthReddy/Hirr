import React, { useState, useEffect } from 'react';
import { X, Save } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type {
  CompanyOverrideItem, CreateCompanyOverridePayload, FeatureFlagItem, EnvironmentItem,
} from '../../../types/system-admin-features.types';

interface Props {
  isOpen: boolean;
  editing: CompanyOverrideItem | null;
  onClose: () => void;
  onCreate: (payload: CreateCompanyOverridePayload) => Promise<CompanyOverrideItem | null>;
  onUpdate: (id: number, payload: Partial<CreateCompanyOverridePayload>) => Promise<CompanyOverrideItem | null>;
}

export const OverrideFormModal: React.FC<Props> = ({ isOpen, editing, onClose, onCreate, onUpdate }) => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [companyId, setCompanyId] = useState('');
  const [featureFlagId, setFeatureFlagId] = useState<number>(0);
  const [environmentId, setEnvironmentId] = useState<string>('');
  const [overrideType, setOverrideType] = useState<CreateCompanyOverridePayload['overrideType']>('ENABLE');
  const [rolloutPercentage, setRolloutPercentage] = useState(50);
  const [startsAt, setStartsAt] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    if (editing) {
      setCompanyId(String(editing.companyId));
      setFeatureFlagId(editing.featureFlagId);
      setEnvironmentId(editing.environmentId ? String(editing.environmentId) : '');
      setOverrideType(editing.overrideType);
      setRolloutPercentage(editing.rolloutPercentage ?? 50);
      setStartsAt(editing.startsAt ? editing.startsAt.slice(0, 16) : '');
      setExpiresAt(editing.expiresAt ? editing.expiresAt.slice(0, 16) : '');
      setReason(editing.reason || '');
    } else {
      setCompanyId('');
      setEnvironmentId('');
      setOverrideType('ENABLE');
      setRolloutPercentage(50);
      setStartsAt('');
      setExpiresAt('');
      setReason('');
    }
    Promise.all([
      systemAdminFeaturesApi.getFeatures({ size: 100 }),
      systemAdminFeaturesApi.getEnvironments(),
    ]).then(([fRes, envRes]) => {
      setFeatures(fRes.content);
      setEnvironments(envRes);
      if (!editing && fRes.content.length > 0) setFeatureFlagId(fRes.content[0].id);
    }).catch(() => {});
  }, [isOpen, editing]);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload: CreateCompanyOverridePayload = {
        companyId: Number(companyId),
        featureFlagId,
        environmentId: environmentId ? Number(environmentId) : undefined,
        overrideType,
        rolloutPercentage: overrideType === 'ROLLOUT_PERCENTAGE' ? rolloutPercentage : undefined,
        startsAt: startsAt ? new Date(startsAt).toISOString() : undefined,
        expiresAt: expiresAt ? new Date(expiresAt).toISOString() : undefined,
        reason: reason.trim(),
      };
      const res = editing ? await onUpdate(editing.id, payload) : await onCreate(payload);
      if (res) onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h2 className="text-sm font-bold text-slate-900">{editing ? 'Edit Company Override' : 'Create Company Override'}</h2>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-3.5 text-xs">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Company ID</label>
              <input required type="number" disabled={!!editing} value={companyId} onChange={(e) => setCompanyId(e.target.value)} placeholder="e.g., 42" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono disabled:bg-slate-50" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Feature Flag</label>
              <select required disabled={!!editing} value={featureFlagId} onChange={(e) => setFeatureFlagId(Number(e.target.value))} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white disabled:bg-slate-50">
                {features.map((f) => <option key={f.id} value={f.id}>{f.name} ({f.flagKey})</option>)}
              </select>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Environment Scope</label>
              <select value={environmentId} onChange={(e) => setEnvironmentId(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="">Global (All Environments)</option>
                {environments.map((env) => <option key={env.id} value={env.id}>{env.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Override Directive</label>
              <select value={overrideType} onChange={(e) => setOverrideType(e.target.value as CreateCompanyOverridePayload['overrideType'])} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="ENABLE">ENABLE (Force On)</option>
                <option value="DISABLE">DISABLE (Force Off)</option>
                <option value="ROLLOUT_PERCENTAGE">ROLLOUT_PERCENTAGE</option>
              </select>
            </div>
          </div>
          {overrideType === 'ROLLOUT_PERCENTAGE' && (
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Custom Rollout ({rolloutPercentage}%)</label>
              <input type="range" min={0} max={100} value={rolloutPercentage} onChange={(e) => setRolloutPercentage(Number(e.target.value))} className="w-full accent-blue-600" />
            </div>
          )}
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Starts At (optional)</label>
              <input type="datetime-local" value={startsAt} onChange={(e) => setStartsAt(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Expires At (optional)</label>
              <input type="datetime-local" value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
            </div>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Business Justification</label>
            <textarea required rows={2} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Enterprise contract SLA or beta opt-in ticket..." className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : editing ? 'Save Override' : 'Create Override'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
