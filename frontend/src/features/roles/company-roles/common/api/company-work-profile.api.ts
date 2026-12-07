import { companyRequest, resolveActiveCompanyId } from './company-api.client';

export interface CompanyWorkProfile {
  membershipId?: number;
  userId?: number;
  companyId?: number;
  companyName?: string;
  role?: string;
  status?: string;
  personalName?: string;
  personalEmail?: string;
  title?: string;
  department?: string;
  workEmail?: string;
  workPhone?: string;
  location?: string;
  timeZone?: string;
  about?: string;
  employmentType?: string;
  linkedinUrl?: string;
  twitterUrl?: string;
  githubUrl?: string;
  websiteUrl?: string;
  experience?: string;
  skills?: string[];
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  emergencyContactRelation?: string;
  joinedAtFormatted?: string;
  lastActiveFormatted?: string;
}

export interface UpdateWorkProfilePayload {
  title?: string;
  department?: string;
  workEmail?: string;
  workPhone?: string;
  location?: string;
  timeZone?: string;
  about?: string;
  employmentType?: string;
  linkedinUrl?: string;
  twitterUrl?: string;
  githubUrl?: string;
  websiteUrl?: string;
  experience?: string;
  skills?: string[];
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  emergencyContactRelation?: string;
}

export const companyWorkProfileApi = {
  async getMyWorkProfile(): Promise<CompanyWorkProfile> {
    const cid = await resolveActiveCompanyId();
    if (!cid) throw { status: 400, message: 'No active company selected.' };
    return companyRequest<CompanyWorkProfile>(`/api/company/${encodeURIComponent(cid)}/work-profile/me`);
  },

  async updateMyWorkProfile(payload: UpdateWorkProfilePayload): Promise<CompanyWorkProfile> {
    const cid = await resolveActiveCompanyId();
    if (!cid) throw { status: 400, message: 'No active company selected.' };
    return companyRequest<CompanyWorkProfile>(`/api/company/${encodeURIComponent(cid)}/work-profile/me`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  async getDepartments(): Promise<string[]> {
    try {
      const res = await companyRequest<Array<{ name?: string }> | { content?: Array<{ name?: string }> }>('/api/company/departments');
      const list = Array.isArray(res) ? res : res?.content || [];
      return list.map((d) => d.name || '').filter(Boolean);
    } catch {
      return [];
    }
  },
};
