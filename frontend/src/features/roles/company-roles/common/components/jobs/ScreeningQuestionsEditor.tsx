import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ScreeningFieldType, ScreeningFormDto, ScreeningQuestionField } from '../../api/company-job-forms.api';

const FIELD_TYPES: Array<{ value: ScreeningFieldType; label: string }> = [
  { value: 'SHORT_TEXT', label: 'Short Answer' },
  { value: 'LONG_TEXT', label: 'Paragraph' },
  { value: 'SINGLE_CHOICE', label: 'Single Choice' },
  { value: 'MULTIPLE_CHOICE', label: 'Multiple Choice' },
  { value: 'DROPDOWN', label: 'Dropdown' },
  { value: 'BOOLEAN', label: 'Yes / No' },
  { value: 'NUMBER', label: 'Number' },
  { value: 'DATE', label: 'Date' },
  { value: 'URL', label: 'Link / URL' },
  { value: 'FILE_UPLOAD', label: 'File Upload' },
];

const NEEDS_OPTIONS = new Set<ScreeningFieldType>(['SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'DROPDOWN']);

export interface ScreeningQuestionsEditorProps {
  questions: ScreeningQuestionField[];
  templates?: ScreeningFormDto[];
  onChange: (next: ScreeningQuestionField[]) => void;
  onSave?: () => Promise<void>;
  onPublish?: () => Promise<void>;
  saving?: boolean;
  hasFormId?: boolean;
}

export const ScreeningQuestionsEditor: React.FC<ScreeningQuestionsEditorProps> = ({
  questions, templates = [], onChange, onSave, onPublish, saving = false, hasFormId = false,
}) => {
  const addQuestion = () => {
    const idx = questions.length + 1;
    onChange([...questions, {
      fieldKey: `question_${Date.now()}_${idx}`,
      label: '',
      fieldType: 'SHORT_TEXT',
      required: true,
      displayOrder: idx,
      options: [],
      expectedAnswer: '',
      dealbreaker: false,
    }]);
  };

  const updateAt = (index: number, patch: Partial<ScreeningQuestionField>) => {
    onChange(questions.map((q, i) => (i === index ? { ...q, ...patch } : q)));
  };

  const removeAt = (index: number) => {
    onChange(questions.filter((_, i) => i !== index).map((q, i) => ({ ...q, displayOrder: i + 1 })));
  };

  const applyTemplate = (templateId: string) => {
    const tpl = templates.find((t) => String(t.id) === templateId);
    if (!tpl) return;
    onChange((tpl.fields || []).map((f, i) => ({ ...f, displayOrder: i + 1 })));
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          <button type="button" onClick={addQuestion} className={companyRoleStyles.secondaryBtn}>+ Add Question</button>
          {templates.length > 0 && (
            <select defaultValue="" onChange={(e) => { if (e.target.value) applyTemplate(e.target.value); e.target.value = ''; }} className={`${companyRoleStyles.input} w-auto h-9`}>
              <option value="">Load from template...</option>
              {templates.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
            </select>
          )}
        </div>
        {onSave && (
          <div className="flex gap-2">
            <button type="button" onClick={() => void onSave()} disabled={saving} className={companyRoleStyles.secondaryBtn}>
              {saving ? 'Saving...' : 'Save Questions'}
            </button>
            {onPublish && hasFormId && (
              <button type="button" onClick={() => void onPublish()} disabled={saving} className={companyRoleStyles.primaryBtn}>Publish Form</button>
            )}
          </div>
        )}
      </div>

      {questions.length === 0 ? (
        <p className="text-xs text-[#71717A] p-4 rounded-lg border border-dashed border-[#E4E4E7] dark:border-[#27272A]">
          No custom screening questions added yet. Click "+ Add Question" to screen and filter applicants.
        </p>
      ) : (
        <div className="space-y-3">
          {questions.map((q, idx) => (
            <div key={q.fieldKey} className="p-4 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs text-[#71717A]">Question {idx + 1}</span>
                <div className="flex items-center gap-4">
                  <label className="inline-flex items-center gap-1.5 text-xs text-[#52525B] dark:text-[#A1A1AA]">
                    <input type="checkbox" checked={Boolean(q.dealbreaker)} onChange={(e) => updateAt(idx, { dealbreaker: e.target.checked })} />
                    Must-have filter
                  </label>
                  <label className="inline-flex items-center gap-1.5 text-xs text-[#52525B] dark:text-[#A1A1AA]">
                    <input type="checkbox" checked={q.required} onChange={(e) => updateAt(idx, { required: e.target.checked })} />
                    Required
                  </label>
                  <button type="button" onClick={() => removeAt(idx)} className="text-xs text-[#DC2626] hover:underline">Remove</button>
                </div>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
                <input value={q.label} onChange={(e) => updateAt(idx, { label: e.target.value })} placeholder="Enter screening question..." className={`${companyRoleStyles.input} sm:col-span-2 h-9`} />
                <select value={q.fieldType} onChange={(e) => updateAt(idx, { fieldType: e.target.value as ScreeningFieldType })} className={`${companyRoleStyles.input} h-9`}>
                  {FIELD_TYPES.map((ft) => <option key={ft.value} value={ft.value}>{ft.label}</option>)}
                </select>
                {q.fieldType === 'BOOLEAN' ? (
                  <select value={q.expectedAnswer || ''} onChange={(e) => updateAt(idx, { expectedAnswer: e.target.value })} className={`${companyRoleStyles.input} h-9`}>
                    <option value="">Expected answer (any)</option>
                    <option value="Yes">Expected: Yes</option>
                    <option value="No">Expected: No</option>
                  </select>
                ) : (
                  <input value={q.expectedAnswer || ''} onChange={(e) => updateAt(idx, { expectedAnswer: e.target.value })} placeholder="Expected answer (for filter)" className={`${companyRoleStyles.input} h-9`} />
                )}
              </div>
              {NEEDS_OPTIONS.has(q.fieldType) && (
                <input
                  value={(q.options || []).join(', ')}
                  onChange={(e) => updateAt(idx, { options: e.target.value.split(',').map((s) => s.trim()).filter(Boolean) })}
                  placeholder="Comma-separated options (e.g. Yes, No, Needs Sponsorship)"
                  className={`${companyRoleStyles.input} h-9`}
                />
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
