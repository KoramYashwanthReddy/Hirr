import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { SupportCustomField } from '../../types/company-support.types';

export interface SupportCustomFieldInputProps {
  field: SupportCustomField;
  value: unknown;
  onChange: (value: unknown) => void;
}

export const SupportCustomFieldInput: React.FC<SupportCustomFieldInputProps> = ({ field, value, onChange }) => (
  <div className={field.fieldType === 'LONG_TEXT' ? 'sm:col-span-2' : ''}>
    {field.fieldType === 'BOOLEAN' ? (
      <label className="flex items-center gap-2 text-xs font-medium pt-1 cursor-pointer">
        <input
          type="checkbox"
          checked={Boolean(value)}
          onChange={(e) => onChange(e.target.checked)}
          className="rounded border-[#D4D4D8] text-[#2563EB]"
        />
        <span>{field.label}{field.isRequired && ' *'}</span>
      </label>
    ) : (
      <>
        <label className="block text-xs font-medium mb-1">{field.label}{field.isRequired && ' *'}</label>
        {field.fieldType === 'SINGLE_SELECT' ? (
          <select required={field.isRequired} value={String(value ?? '')} onChange={(e) => onChange(e.target.value)} className={companyRoleStyles.input}>
            <option value="">Select...</option>
            {(field.options || []).map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
        ) : field.fieldType === 'LONG_TEXT' ? (
          <textarea
            rows={3}
            required={field.isRequired}
            minLength={field.minLength}
            maxLength={field.maxLength}
            value={String(value ?? '')}
            onChange={(e) => onChange(e.target.value)}
            placeholder={field.helpText || ''}
            className={companyRoleStyles.input}
          />
        ) : (
          <input
            type={field.fieldType === 'NUMBER' ? 'number' : field.fieldType === 'DATE' ? 'date' : 'text'}
            required={field.isRequired}
            minLength={field.fieldType === 'TEXT' ? field.minLength : undefined}
            maxLength={field.fieldType === 'TEXT' ? field.maxLength : undefined}
            min={field.fieldType === 'NUMBER' ? field.minValue : undefined}
            max={field.fieldType === 'NUMBER' ? field.maxValue : undefined}
            value={String(value ?? '')}
            onChange={(e) => onChange(field.fieldType === 'NUMBER' && e.target.value !== '' ? Number(e.target.value) : e.target.value)}
            placeholder={field.helpText || ''}
            className={companyRoleStyles.input}
          />
        )}
      </>
    )}
    {field.helpText && <p className="mt-1 text-[11px] text-[#71717A] dark:text-[#A1A1AA]">{field.helpText}</p>}
  </div>
);
