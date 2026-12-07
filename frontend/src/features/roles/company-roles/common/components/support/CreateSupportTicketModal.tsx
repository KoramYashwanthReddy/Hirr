import React, { useEffect, useState } from 'react';
import { Send, Tag, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  GuidedTicketConfig,
  GuidedTicketPayload,
  SupportCustomField,
} from '../../types/company-support.types';
import { SupportCustomFieldInput } from './SupportCustomFieldInput';

export interface CreateSupportTicketModalProps {
  open: boolean;
  config: GuidedTicketConfig | null;
  onLoadCustomFields: (categoryId?: number, subcategoryId?: number) => Promise<SupportCustomField[]>;
  onSubmit: (payload: GuidedTicketPayload) => Promise<void>;
  onClose: () => void;
}

function mergeDefaultCustomValues(
  fields: SupportCustomField[],
  prev: Record<string, unknown>,
): Record<string, unknown> {
  const next: Record<string, unknown> = { ...prev };
  for (const field of fields) {
    if (next[field.fieldKey] === undefined && field.defaultValue !== undefined && field.defaultValue !== '') {
      next[field.fieldKey] = field.fieldType === 'BOOLEAN' ? field.defaultValue === 'true' : field.defaultValue;
    }
  }
  return next;
}

export const CreateSupportTicketModal: React.FC<CreateSupportTicketModalProps> = ({
  open,
  config,
  onLoadCustomFields,
  onSubmit,
  onClose,
}) => {
  const [subject, setSubject] = useState('');
  const [description, setDescription] = useState('');
  const [categoryId, setCategoryId] = useState<number | undefined>();
  const [subcategoryId, setSubcategoryId] = useState<number | undefined>();
  const [urgency, setUrgency] = useState('');
  const [impact, setImpact] = useState('');
  const [selectedTags, setSelectedTags] = useState<string[]>([]);
  const [customFields, setCustomFields] = useState<SupportCustomField[]>([]);
  const [customValues, setCustomValues] = useState<Record<string, unknown>>({});
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open || !config) return;
    setUrgency(config.supportedUrgencies?.[0] || '');
    setImpact(config.supportedImpacts?.[0] || '');
    const initial = config.globalCustomFields || [];
    setCustomFields(initial);
    setCustomValues((prev) => mergeDefaultCustomValues(initial, prev));
    setError(null);
    setFieldErrors({});
  }, [open, config]);

  useEffect(() => {
    if (!open) return;
    void onLoadCustomFields(categoryId, subcategoryId)
      .then((fields) => {
        setCustomFields(fields);
        setCustomValues((prev) => mergeDefaultCustomValues(fields, prev));
      })
      .catch(() => setCustomFields(config?.globalCustomFields || []));
  }, [open, categoryId, subcategoryId]);

  if (!open) return null;

  const subcategories = categoryId ? config?.subcategoriesByCategory?.[String(categoryId)] || [] : [];

  const toggleTag = (tagName: string) => {
    setSelectedTags((prev) => (prev.includes(tagName) ? prev.filter((t) => t !== tagName) : [...prev, tagName]));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (subject.trim().length < 3) {
      setError('Subject must be at least 3 characters.');
      return;
    }
    if (description.trim().length < 10) {
      setError('Description must be at least 10 characters.');
      return;
    }
    setSubmitting(true);
    setError(null);
    setFieldErrors({});
    try {
      await onSubmit({
        subject: subject.trim(),
        description: description.trim(),
        categoryId,
        subcategoryId,
        tags: selectedTags.length ? selectedTags : undefined,
        customerReportedUrgency: urgency || undefined,
        customerReportedImpact: impact || undefined,
        customFields: Object.keys(customValues).length ? customValues : undefined,
      });
      setSubject('');
      setDescription('');
      setCategoryId(undefined);
      setSubcategoryId(undefined);
      setSelectedTags([]);
      setCustomValues({});
      onClose();
    } catch (err) {
      const apiErr = err as { message?: string; fieldErrors?: Record<string, string> };
      setError(apiErr?.message || 'Unable to submit support request.');
      if (apiErr?.fieldErrors) setFieldErrors(apiErr.fieldErrors);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="new-ticket-title" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-3xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h2 id="new-ticket-title" className="font-display text-lg font-semibold tracking-tight">New Support Request</h2>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Guided request routing with category-aware diagnostics.</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} aria-label="Close">
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {error && (
            <div role="alert" className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300 space-y-1">
              <div className="font-medium">{error}</div>
              {Object.entries(fieldErrors).map(([field, msg]) => (
                <div key={field} className="text-[11px] opacity-90">{field}: {msg}</div>
              ))}
            </div>
          )}

          <div>
            <label htmlFor="sup-subject" className="block text-xs font-medium mb-1">Subject <span className="text-red-500">*</span></label>
            <input id="sup-subject" required minLength={3} maxLength={255} value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="Brief summary of the issue or request" className={companyRoleStyles.input} />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="sup-cat" className="block text-xs font-medium mb-1">Category</label>
              <select
                id="sup-cat"
                value={categoryId || ''}
                onChange={(e) => {
                  setCategoryId(e.target.value ? Number(e.target.value) : undefined);
                  setSubcategoryId(undefined);
                }}
                className={companyRoleStyles.input}
              >
                <option value="">Select category...</option>
                {(config?.categories || []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="sup-subcat" className="block text-xs font-medium mb-1">Subcategory</label>
              <select id="sup-subcat" disabled={!subcategories.length} value={subcategoryId || ''} onChange={(e) => setSubcategoryId(e.target.value ? Number(e.target.value) : undefined)} className={companyRoleStyles.input}>
                <option value="">{subcategories.length ? 'Select subcategory...' : 'None'}</option>
                {subcategories.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </select>
            </div>
            {(config?.supportedUrgencies?.length || 0) > 0 && (
              <div>
                <label htmlFor="sup-urgency" className="block text-xs font-medium mb-1">Urgency</label>
                <select id="sup-urgency" value={urgency} onChange={(e) => setUrgency(e.target.value)} className={companyRoleStyles.input}>
                  {config!.supportedUrgencies.map((u) => <option key={u} value={u}>{u}</option>)}
                </select>
              </div>
            )}
            {(config?.supportedImpacts?.length || 0) > 0 && (
              <div>
                <label htmlFor="sup-impact" className="block text-xs font-medium mb-1">Business Impact</label>
                <select id="sup-impact" value={impact} onChange={(e) => setImpact(e.target.value)} className={companyRoleStyles.input}>
                  {config!.supportedImpacts.map((imp) => <option key={imp} value={imp}>{imp}</option>)}
                </select>
              </div>
            )}
          </div>

          {customFields.length > 0 && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 p-4 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B]">
              {customFields.map((f) => (
                <SupportCustomFieldInput
                  key={f.id}
                  field={f}
                  value={customValues[f.fieldKey]}
                  onChange={(val) => setCustomValues({ ...customValues, [f.fieldKey]: val })}
                />
              ))}
            </div>
          )}

          {(config?.popularTags?.length || 0) > 0 && (
            <div>
              <span className="flex items-center gap-1.5 text-xs font-medium mb-1.5"><Tag className="w-3.5 h-3.5 text-[#71717A]" /> Topic Tags</span>
              <div className="flex flex-wrap gap-1.5">
                {config!.popularTags.map((tag) => {
                  const active = selectedTags.includes(tag.name);
                  return (
                    <button key={tag.id} type="button" onClick={() => toggleTag(tag.name)} className={`px-2.5 py-1 rounded-full text-xs border transition-colors ${active ? 'bg-[#EFF6FF] dark:bg-[#1E3A8A]/30 border-[#2563EB] text-[#2563EB] dark:text-[#60A5FA] font-medium' : 'border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA] hover:border-[#A1A1AA]'}`}>
                      {tag.name}
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          <div>
            <label htmlFor="sup-desc" className="block text-xs font-medium mb-1">Detailed Description <span className="text-red-500">*</span></label>
            <textarea id="sup-desc" required minLength={10} maxLength={5000} rows={4} value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Describe what happened, expected behavior, and any relevant references..." className={companyRoleStyles.input} />
          </div>

          <div className="pt-4 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Close</button>
            <button type="submit" disabled={submitting} className={companyRoleStyles.primaryBtn}>
              <Send className="w-4 h-4" /> {submitting ? 'Submitting...' : 'Submit Ticket'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
