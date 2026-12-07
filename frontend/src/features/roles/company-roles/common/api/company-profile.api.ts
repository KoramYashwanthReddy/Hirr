import { authFetch } from '../../../../../core/auth/session';
import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CompanyChangeRequestItem,
  CompanyMediaItem,
  CompanyProfileData,
  CompanyVerificationSummary,
  UpdateCompanyProfilePayload,
} from '../types/company-profile.types';

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw new Error('Active company context is required.');
  return encodeURIComponent(companyId);
}

export const companyProfileApi = {
  async getProfile(): Promise<CompanyProfileData> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyProfileData>(`/api/company/${cid}/profile`);
  },
  async updateProfile(payload: UpdateCompanyProfilePayload): Promise<CompanyProfileData> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyProfileData>(`/api/company/${cid}/profile`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  async updateBranding(payload: Partial<UpdateCompanyProfilePayload> & { websiteUrl?: string }): Promise<CompanyProfileData> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyProfileData>(`/api/company/${cid}/branding`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  async uploadBrandingAsset(kind: 'logo' | 'banner', file: File): Promise<{ url?: string }> {
    const cid = await requireCompanyId();
    const formData = new FormData();
    formData.append('file', file);
    const res = await authFetch(`/api/company/${cid}/branding/${kind}`, {
      method: 'POST',
      body: formData,
    });
    const json = await res.json().catch(() => ({}));
    if (!res.ok) throw { status: res.status, message: json?.message || `Failed to upload ${kind}` };
    return json?.data ?? json;
  },
  async deleteBrandingAsset(kind: 'logo' | 'banner'): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/company/${cid}/branding/${kind}`, { method: 'DELETE' });
  },
  async getVerificationStatus(): Promise<CompanyVerificationSummary | null> {
    const cid = await requireCompanyId();
    try {
      return await companyRequest<CompanyVerificationSummary>(`/api/company/${cid}/verification`);
    } catch {
      return null;
    }
  },
  async getChangeRequests(): Promise<CompanyChangeRequestItem[]> {
    const cid = await requireCompanyId();
    try {
      return await companyRequest<CompanyChangeRequestItem[]>(`/api/company/${cid}/verification/change-requests`);
    } catch {
      return [];
    }
  },
  async getMedia(): Promise<CompanyMediaItem[]> {
    const cid = await requireCompanyId();
    try {
      return await companyRequest<CompanyMediaItem[]>(`/api/company/${cid}/media`);
    } catch {
      return [];
    }
  },
};
