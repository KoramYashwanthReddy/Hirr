import React, { useState } from 'react';
import { X, Save, Sparkles, Mail, CheckCircle2, AlertCircle } from 'lucide-react';
import { NotificationTemplateItem, UpdateTemplatePayload } from '../../types/system-admin-notifications.types';

export interface EditNotificationTemplateModalProps {
  template: NotificationTemplateItem;
  isOpen: boolean;
  onClose: () => void;
  onSave: (id: string, payload: UpdateTemplatePayload) => Promise<boolean>;
}

export const EditNotificationTemplateModal: React.FC<EditNotificationTemplateModalProps> = ({
  template, isOpen, onClose, onSave,
}) => {
  const [name, setName] = useState(template.name);
  const [subject, setSubject] = useState(template.subject);
  const [body, setBody] = useState(template.body || '');
  const [category, setCategory] = useState(template.category);
  const [active, setActive] = useState(template.active);
  const [variables, setVariables] = useState<string[]>(template.variables);
  const [newVar, setNewVar] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  if (!isOpen) return null;

  const insertVariable = (v: string) => {
    const token = `{{${v}}}`;
    setBody((prev) => prev ? `${prev} ${token}` : token);
  };

  const handleAddVariable = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = newVar.trim().replace(/[{}]/g, '');
    if (clean && !variables.includes(clean)) {
      setVariables([...variables, clean]);
      setNewVar('');
    }
  };

  const handleRemoveVariable = (v: string) => {
    setVariables(variables.filter((item) => item !== v));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !subject.trim()) {
      setErrorMsg('Template name and subject line are required.');
      return;
    }
    setIsSaving(true);
    setErrorMsg(null);
    try {
      const ok = await onSave(template.id, {
        name: name.trim(), subject: subject.trim(), body: body.trim(),
        category, channel: template.channel, active, variables,
      });
      if (ok) onClose();
      else setErrorMsg('Failed to save template. Please review input.');
    } catch {
      setErrorMsg('An unexpected error occurred while saving.');
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto animate-in fade-in duration-150">
      <div className="relative w-full max-w-2xl bg-white rounded-3xl border border-slate-200 shadow-2xl overflow-hidden my-8">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between bg-slate-50/70">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200">
              <Mail className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-sm font-bold text-slate-900 font-display">Edit Notification Template</h3>
              <p className="text-[11px] font-mono text-slate-500">ID: {template.id} • Channel: {template.channel}</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100 transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          {errorMsg && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-semibold flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Template Name</label>
              <input
                type="text" value={name} onChange={(e) => setName(e.target.value)} required
                className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Category</label>
              <select
                value={category} onChange={(e) => setCategory(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              >
                <option value="SECURITY">SECURITY</option>
                <option value="COMPLIANCE">COMPLIANCE</option>
                <option value="BILLING">BILLING</option>
                <option value="OPERATIONS">OPERATIONS</option>
                <option value="GENERAL">GENERAL</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Email Subject Line</label>
            <input
              type="text" value={subject} onChange={(e) => setSubject(e.target.value)} required
              placeholder="e.g. [ALERT] Incident Detected on {{node_id}}"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
            />
          </div>

          <div>
            <div className="flex items-center justify-between mb-1">
              <label className="text-xs font-semibold text-slate-700">Email Body & Markup Template</label>
              <span className="text-[10px] text-slate-400">Click a variable below to insert</span>
            </div>
            <textarea
              rows={5} value={body} onChange={(e) => setBody(e.target.value)}
              placeholder="Enter email content with dynamic {{variables}}..."
              className="w-full p-3 rounded-xl border border-slate-200 text-xs font-mono leading-relaxed focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
            />
          </div>

          <div>
            <label className="block text-[11px] font-mono uppercase text-slate-500 font-semibold mb-1.5">
              Interpolation Variables
            </label>
            <div className="flex flex-wrap items-center gap-1.5">
              {variables.map((v) => (
                <button
                  key={v} type="button" onClick={() => insertVariable(v)} title="Click to insert into body"
                  className="group px-2.5 py-1 rounded-lg bg-blue-50 hover:bg-blue-100 text-blue-700 border border-blue-200 text-[10px] font-mono flex items-center gap-1 transition-colors"
                >
                  <Sparkles className="w-2.5 h-2.5 text-blue-500" />
                  {`{{${v}}}`}
                  <span onClick={(e) => { e.stopPropagation(); handleRemoveVariable(v); }} className="ml-1 text-blue-400 hover:text-rose-600">×</span>
                </button>
              ))}
            </div>
            <div className="mt-2 flex items-center gap-2">
              <input
                type="text" value={newVar} onChange={(e) => setNewVar(e.target.value)}
                placeholder="Add variable (e.g. company_name)"
                className="px-2.5 py-1 text-xs border border-slate-200 rounded-lg font-mono focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              />
              <button type="button" onClick={handleAddVariable} className="px-2.5 py-1 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg text-xs font-medium transition-colors">
                + Add
              </button>
            </div>
          </div>

          <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 flex items-center justify-between">
            <span className="text-xs font-medium text-slate-700">Template Status</span>
            <label className="inline-flex items-center gap-2 cursor-pointer">
              <input
                type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)}
                className="w-4 h-4 text-blue-600 rounded border-slate-300 focus:ring-blue-500"
              />
              <span className={`text-xs font-semibold ${active ? 'text-emerald-700' : 'text-slate-500'}`}>
                {active ? 'Active & Dispatched' : 'Inactive / Draft'}
              </span>
            </label>
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button
              type="button" onClick={onClose} disabled={isSaving}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-100 transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit" disabled={isSaving}
              className="px-5 py-2 rounded-xl text-xs font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-50 transition-colors inline-flex items-center gap-1.5 shadow-xs"
            >
              <Save className="w-3.5 h-3.5" />
              {isSaving ? 'Saving Template...' : 'Save Changes'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
