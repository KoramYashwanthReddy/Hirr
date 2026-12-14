import React, { useState, useEffect } from 'react';
import { X, Save } from 'lucide-react';
import type { TargetingRuleItem } from '../../../types/system-admin-features.types';
import type { CreateTargetingRulePayload } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  editing: TargetingRuleItem | null;
  onClose: () => void;
  onCreate: (payload: CreateTargetingRulePayload) => Promise<TargetingRuleItem | null>;
  onUpdate: (ruleId: number, payload: Partial<CreateTargetingRulePayload>) => Promise<TargetingRuleItem | null>;
}

export const TargetingRuleFormModal: React.FC<Props> = ({ isOpen, editing, onClose, onCreate, onUpdate }) => {
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [subjectType, setSubjectType] = useState<CreateTargetingRulePayload['subjectType']>('COMPANY');
  const [subjectReference, setSubjectReference] = useState('');
  const [effect, setEffect] = useState<'INCLUDE' | 'EXCLUDE'>('INCLUDE');
  const [priority, setPriority] = useState(10);
  const [conditionsJson, setConditionsJson] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    if (editing) {
      setName(editing.name);
      setDescription(editing.description || '');
      setSubjectType((editing.subjectType as CreateTargetingRulePayload['subjectType']) || 'COMPANY');
      setSubjectReference(editing.subjectReference || '');
      setEffect(editing.effect === 'EXCLUDE' || editing.effect === 'DENY' ? 'EXCLUDE' : 'INCLUDE');
      setPriority(editing.priority ?? 10);
      setConditionsJson(editing.conditionsJson || '');
      return;
    }
    setName('');
    setDescription('');
    setSubjectType('COMPANY');
    setSubjectReference('');
    setEffect('INCLUDE');
    setPriority(10);
    setConditionsJson('');
  }, [isOpen, editing]);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload: CreateTargetingRulePayload = {
        name: name.trim(),
        description: description.trim() || undefined,
        subjectType,
        subjectReference: subjectType === 'ALL_ELIGIBLE_USERS' ? undefined : subjectReference.trim() || undefined,
        effect,
        priority,
        conditionsJson: conditionsJson.trim() || undefined,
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
          <h2 className="text-sm font-bold text-slate-900">{editing ? 'Edit Targeting Rule' : 'Create Targeting Rule'}</h2>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2">
              <label className="block font-semibold text-slate-700 mb-1">Rule Name</label>
              <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g., Enterprise Beta Tenants" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Priority Rank</label>
              <input type="number" min={1} max={1000} value={priority} onChange={(e) => setPriority(Number(e.target.value))} className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Subject Type</label>
              <select value={subjectType} onChange={(e) => setSubjectType(e.target.value as CreateTargetingRulePayload['subjectType'])} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="COMPANY">COMPANY</option>
                <option value="USER">USER</option>
                <option value="ROLE">ROLE</option>
                <option value="ALL_ELIGIBLE_USERS">ALL_ELIGIBLE_USERS</option>
              </select>
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Effect</label>
              <select value={effect} onChange={(e) => setEffect(e.target.value as 'INCLUDE' | 'EXCLUDE')} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="INCLUDE">INCLUDE (Allow)</option>
                <option value="EXCLUDE">EXCLUDE (Deny)</option>
              </select>
            </div>
          </div>
          {subjectType !== 'ALL_ELIGIBLE_USERS' && (
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Subject Reference ({subjectType})</label>
              <input required value={subjectReference} onChange={(e) => setSubjectReference(e.target.value)} placeholder="Company ID, User ID, or Role name" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
            </div>
          )}
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Conditions JSON (optional)</label>
            <textarea rows={2} value={conditionsJson} onChange={(e) => setConditionsJson(e.target.value)} placeholder='{"planTier":"PRO"}' className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Description</label>
            <input value={description} onChange={(e) => setDescription(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : editing ? 'Update Rule' : 'Create Rule'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
