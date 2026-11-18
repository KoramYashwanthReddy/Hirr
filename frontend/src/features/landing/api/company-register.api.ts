import { landingApi } from './landing.api';
import type {
  CompanyRegistrationPayload,
  CompanyRegistrationResult,
  DomainCheckResult,
} from '../types/company-register.types';

export const companyRegisterApi = {
  async sendOtp(email: string): Promise<{ success: boolean; message: string }> {
    const res = await landingApi.post<{ success: boolean; message: string }>(
      '/api/company/register/send-otp',
      { email }
    );
    return res;
  },

  async verifyOtp(
    email: string,
    otpCode: string
  ): Promise<{
    success: boolean;
    data: { verificationSessionToken: string; message?: string };
  }> {
    const res = await landingApi.post<{
      success: boolean;
      data: { verificationSessionToken: string; message?: string };
    }>('/api/company/register/verify-otp', { email, otpCode });
    return res;
  },

  async checkDomain(
    email: string,
    website: string
  ): Promise<DomainCheckResult> {
    const params = new URLSearchParams({ email, website });
    const res = await landingApi.get<{
      success: boolean;
      data: DomainCheckResult;
    }>(`/api/company/register/check-domain?${params.toString()}`);
    return res.data;
  },

  async registerCompany(
    payload: CompanyRegistrationPayload
  ): Promise<CompanyRegistrationResult> {
    const idempotencyKey = `co-reg-${Date.now()}-${Math.random().toString(36).substring(2, 9)}`;
    const res = await landingApi.post<{
      success: boolean;
      data: CompanyRegistrationResult;
    }>('/api/company/register', payload, {
      'Idempotency-Key': idempotencyKey,
    });
    return res.data;
  },
};
