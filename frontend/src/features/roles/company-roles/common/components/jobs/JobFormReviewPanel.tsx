import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ScreeningQuestionField } from '../../api/company-job-forms.api';
import { GroupedJobStage, isJobFieldVisible } from '../../utils/job-form.utils';

export interface JobFormReviewPanelProps {
  stages: GroupedJobStage[];
  values: Record<string, unknown>;
  questions: ScreeningQuestionField[];
}

export const JobFormReviewPanel: React.FC<JobFormReviewPanelProps> = ({ stages, values, questions }) => (
  <div className="space-y-6">
    <div className="pb-3 border-b border-[#E4E4E7] dark:border-[#27272A]">
      <h3 className="text-base font-medium">Review & Submit</h3>
      <p className="text-xs text-[#71717A] mt-0.5">Verify all job details and screening criteria before submitting.</p>
    </div>

    <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
      {stages.map((stage) => {
        const items = stage.sections
          .flatMap((s) => s.fields)
          .filter((f) => isJobFieldVisible(f, values))
          .map((f) => ({ key: f.fieldKey, label: f.label, val: values[f.fieldKey] }))
          .filter((item) => item.val !== undefined && item.val !== null && String(item.val).trim() !== '');

        return (
          <section key={stage.key} className={`${companyRoleStyles.card} space-y-3`}>
            <h4 className="text-xs uppercase tracking-wider text-[#71717A] font-medium">{stage.title}</h4>
            {items.length === 0 ? (
              <p className="text-xs text-[#71717A]">No fields filled in this section.</p>
            ) : (
              <dl className="space-y-2 text-xs">
                {items.map((item) => (
                  <div key={item.key} className="flex justify-between gap-4 border-b border-[#F4F4F5] dark:border-[#27272A]/60 pb-1.5 last:border-0 last:pb-0">
                    <dt className="text-[#71717A] shrink-0">{item.label}</dt>
                    <dd className="text-right text-[#18181B] dark:text-[#F4F4F5] break-words">
                      {typeof item.val === 'boolean' ? (item.val ? 'Yes' : 'No') : String(item.val)}
                    </dd>
                  </div>
                ))}
              </dl>
            )}
          </section>
        );
      })}
    </div>

    <section className={`${companyRoleStyles.card} space-y-3`}>
      <h4 className="text-xs uppercase tracking-wider text-[#71717A] font-medium">Screening Questions ({questions.length})</h4>
      {questions.length === 0 ? (
        <p className="text-xs text-[#71717A]">No custom screening questions configured.</p>
      ) : (
        <ul className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
          {questions.map((q, idx) => (
            <li key={q.fieldKey} className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] space-y-1">
              <div className="font-medium text-[#18181B] dark:text-[#F4F4F5]">{idx + 1}. {q.label}{q.required ? ' *' : ''}</div>
              <div className="text-[#71717A]">
                Type: {q.fieldType}
                {q.expectedAnswer ? ` • Expected: ${q.expectedAnswer}` : ''}
                {q.dealbreaker ? ' • Must Match' : ''}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  </div>
);
