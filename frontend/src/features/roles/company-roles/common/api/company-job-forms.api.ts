import { companyRequest, resolveActiveCompanyId } from './company-api.client';

export type ScreeningFieldType =
  | 'SHORT_TEXT'
  | 'LONG_TEXT'
  | 'EMAIL'
  | 'PHONE'
  | 'NUMBER'
  | 'SINGLE_CHOICE'
  | 'MULTIPLE_CHOICE'
  | 'DROPDOWN'
  | 'BOOLEAN'
  | 'DATE'
  | 'URL'
  | 'FILE_UPLOAD';

export interface ScreeningQuestionField {
  fieldKey: string;
  label: string;
  fieldType: ScreeningFieldType;
  required: boolean;
  helpText?: string;
  placeholder?: string;
  displayOrder: number;
  options?: string[];
  expectedAnswer?: string;
  dealbreaker?: boolean;
}

export interface ScreeningFormDto {
  id?: number;
  companyId?: number;
  jobId?: number;
  name: string;
  description?: string;
  currentDraftVersion?: number;
  publishedVersion?: number;
  fields: ScreeningQuestionField[];
}

async function requireCompanyId(): Promise<string> {
  const cid = await resolveActiveCompanyId();
  if (!cid) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(cid);
}

export const companyJobFormsApi = {
  async getTemplates(): Promise<ScreeningFormDto[]> {
    const cid = await requireCompanyId();
    const res = await companyRequest<ScreeningFormDto[]>(`/api/company/${cid}/forms/templates`);
    return Array.isArray(res) ? res : [];
  },
  async createForm(jobId: number | undefined, dto: ScreeningFormDto): Promise<ScreeningFormDto> {
    const cid = await requireCompanyId();
    const qs = jobId != null ? `?jobId=${jobId}` : '';
    return companyRequest<ScreeningFormDto>(`/api/company/${cid}/forms${qs}`, {
      method: 'POST',
      body: JSON.stringify(dto),
    });
  },
  async updateDraft(formId: number, fields: ScreeningQuestionField[]): Promise<ScreeningFormDto> {
    const cid = await requireCompanyId();
    return companyRequest<ScreeningFormDto>(`/api/company/${cid}/forms/${formId}`, {
      method: 'PUT',
      body: JSON.stringify(fields),
    });
  },
  async publish(formId: number): Promise<Record<string, unknown>> {
    const cid = await requireCompanyId();
    return companyRequest<Record<string, unknown>>(`/api/company/${cid}/forms/${formId}/publish`, {
      method: 'POST',
    });
  },
};
