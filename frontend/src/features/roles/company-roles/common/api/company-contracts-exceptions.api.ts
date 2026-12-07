import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import { unwrapPage } from './company-referral-funding.api';
import {
  ContractDocument,
  ContractPricingBreakdown,
  ContractVersion,
  EffectiveSubscriptionAccess,
  EnterpriseContract,
  SubscriptionException,
} from '../types/company-referral-governance.types';

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw new Error('Active company context is required.');
  return encodeURIComponent(companyId);
}

export const companyContractsExceptionsApi = {
  async getOrganizationContract(): Promise<EnterpriseContract | null> {
    const cid = await requireCompanyId();
    try {
      const data = await companyRequest<EnterpriseContract | null>(
        `/api/v1/organizations/${cid}/enterprise-contract`,
      );
      return data && typeof data === 'object' && 'id' in data ? data : null;
    } catch (err) {
      if ((err as { status?: number })?.status === 204) return null;
      throw err;
    }
  },
  async getSubscriptionPricing(): Promise<ContractPricingBreakdown | null> {
    const cid = await requireCompanyId();
    try {
      return await companyRequest<ContractPricingBreakdown>(`/api/v1/organizations/${cid}/subscription-pricing`);
    } catch {
      return null;
    }
  },
  async getContractVersions(contractId: number): Promise<ContractVersion[]> {
    return unwrapPage(await companyRequest<ContractVersion[]>(`/api/v1/enterprise-contracts/${contractId}/versions`));
  },
  async getContractDocuments(contractId: number): Promise<ContractDocument[]> {
    return unwrapPage(await companyRequest<ContractDocument[]>(`/api/v1/enterprise-contracts/${contractId}/documents`));
  },
  async previewContractPricing(contractId: number, seatCount?: number): Promise<ContractPricingBreakdown> {
    return companyRequest<ContractPricingBreakdown>(`/api/v1/enterprise-contracts/${contractId}/pricing-preview`, {
      method: 'POST',
      body: JSON.stringify(seatCount ? { seatCount } : {}),
    });
  },
  async listExceptions(status?: string): Promise<SubscriptionException[]> {
    const cid = await requireCompanyId();
    const qs = status ? `?status=${encodeURIComponent(status)}` : '';
    return unwrapPage(await companyRequest<SubscriptionException[] | { content?: SubscriptionException[] }>(
      `/api/v1/organizations/${cid}/subscription-exceptions${qs}`,
    ));
  },
  async getEffectiveAccess(): Promise<EffectiveSubscriptionAccess | null> {
    const cid = await requireCompanyId();
    return companyRequest<EffectiveSubscriptionAccess>(`/api/v1/organizations/${cid}/subscription-exceptions/effective-access`);
  },
  async requestException(payload: {
    exceptionType: string;
    riskLevel: string;
    title: string;
    justification: string;
    requestedSeatLimit?: number;
    requestedQuotaLimit?: number;
    effectiveFrom: string;
    effectiveTo?: string;
  }): Promise<SubscriptionException> {
    const cid = await requireCompanyId();
    return companyRequest<SubscriptionException>(`/api/v1/organizations/${cid}/subscription-exceptions`, {
      method: 'POST',
      body: JSON.stringify({ ...payload, companyId: Number(decodeURIComponent(cid)) }),
    });
  },
  async cancelException(exceptionId: number): Promise<SubscriptionException> {
    const cid = await requireCompanyId();
    return companyRequest<SubscriptionException>(`/api/v1/organizations/${cid}/subscription-exceptions/${exceptionId}/cancel`, {
      method: 'POST',
    });
  },
};
