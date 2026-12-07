import { CompanyJobDto, JobFormConfigDto, JobFormFieldConfigDto, JobFormSectionConfigDto } from '../types/company-jobs.types';

export interface GroupedJobStage {
  key: string;
  title: string;
  description: string;
  sections: JobFormSectionConfigDto[];
}

const STAGE_GROUPS: Array<{ key: string; title: string; description: string; match: (sectionKey: string, order: number) => boolean }> = [
  { key: 'role', title: 'Role & Location', description: 'Title, department, work mode, and location', match: (k, o) => k.includes('overview') || k.includes('location') || o === 1 || o === 3 },
  { key: 'details', title: 'Description & Skills', description: 'Summary, responsibilities, experience, and qualifications', match: (k, o) => k.includes('description') || k.includes('experience') || k.includes('qualif') || o === 2 || o === 5 },
  { key: 'compensation', title: 'Compensation & Settings', description: 'Salary range, application rules, and review', match: () => true },
];

export function groupJobFormStages(sections: JobFormSectionConfigDto[]): GroupedJobStage[] {
  const sorted = [...sections].sort((a, b) => a.displayOrder - b.displayOrder);
  const buckets: Record<string, JobFormSectionConfigDto[]> = { role: [], details: [], compensation: [] };
  for (const sec of sorted) {
    const keyLower = (sec.sectionKey || sec.title || '').toLowerCase();
    const target = STAGE_GROUPS.find((g) => g.match(keyLower, sec.displayOrder)) || STAGE_GROUPS[2];
    buckets[target.key].push(sec);
  }
  return STAGE_GROUPS.filter((g) => buckets[g.key].length > 0).map((g) => ({
    key: g.key,
    title: g.title,
    description: g.description,
    sections: buckets[g.key],
  }));
}

export function isJobFieldVisible(field: JobFormFieldConfigDto, values: Record<string, unknown>): boolean {
  const rule = field.conditionalRule;
  if (!rule?.dependsOnFieldKey) return true;
  const actual = values[rule.dependsOnFieldKey];
  if (rule.operator === 'NOT_EQUALS') return actual !== rule.expectedValue;
  return actual === rule.expectedValue;
}

export function validateJobSections(sections: JobFormSectionConfigDto[], values: Record<string, unknown>): string | null {
  for (const section of sections) {
    for (const field of section.fields) {
      if (!isJobFieldVisible(field, values)) continue;
      const val = values[field.fieldKey];
      const str = val == null ? '' : String(val).trim();
      if (field.required && !str && field.fieldType !== 'CHECKBOX') return `${field.label} is required.`;
      const rules = field.validationRules || {};
      if (str && typeof rules.minLength === 'number' && str.length < rules.minLength) return `${field.label} must be at least ${rules.minLength} characters.`;
      if (str && typeof rules.maxLength === 'number' && str.length > rules.maxLength) return `${field.label} must be at most ${rules.maxLength} characters.`;
      if (str && field.fieldType === 'NUMBER') {
        const num = Number(val);
        if (typeof rules.minValue === 'number' && num < rules.minValue) return `${field.label} must be at least ${rules.minValue}.`;
        if (typeof rules.maxValue === 'number' && num > rules.maxValue) return `${field.label} must be at most ${rules.maxValue}.`;
      }
    }
  }
  return null;
}

export function buildInitialJobValues(
  formConfig: JobFormConfigDto | null,
  initialJob: CompanyJobDto | null
): Record<string, unknown> {
  const seed: Record<string, unknown> = {};
  for (const section of formConfig?.sections || []) {
    for (const field of section.fields) {
      const existing = initialJob ? initialJob[field.fieldKey] : undefined;
      seed[field.fieldKey] = existing !== undefined && existing !== null ? existing : (field.defaultValue ?? '');
    }
  }
  if (initialJob?.requirements && !seed.skills) seed.skills = initialJob.requirements;
  return seed;
}
