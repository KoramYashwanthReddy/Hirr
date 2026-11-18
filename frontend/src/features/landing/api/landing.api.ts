export interface ApiErrorResponse {
  message: string;
  status?: number;
  fieldErrors?: Record<string, string>;
}

export class LandingApiClient {
  private getBaseUrl(): string {
    if (typeof window !== 'undefined') {
      const globalConfig = (
        window as unknown as { HIRR_CONFIG?: { API_BASE_URL?: string } }
      ).HIRR_CONFIG;
      if (globalConfig?.API_BASE_URL) {
        return globalConfig.API_BASE_URL;
      }
      const metaTag = document.querySelector('meta[name="hyrr-api-base-url"]');
      if (metaTag && metaTag.getAttribute('content')) {
        return metaTag.getAttribute('content') || '';
      }
    }
    return '';
  }

  private generateCorrelationId(): string {
    return (
      'hirr-' +
      Date.now().toString(36) +
      '-' +
      Math.random().toString(36).substring(2, 9)
    );
  }

  async request<T>(endpoint: string, options: RequestInit = {}): Promise<T> {
    const baseUrl = this.getBaseUrl();
    const cleanEndpoint = endpoint.startsWith('/') ? endpoint : `/${endpoint}`;
    const url = `${baseUrl}${cleanEndpoint}`;

    const headers: Record<string, string> = {
      Accept: 'application/json',
      'X-Correlation-ID': this.generateCorrelationId(),
      ...((options.headers as Record<string, string>) || {}),
    };

    if (
      options.body &&
      typeof options.body === 'string' &&
      !headers['Content-Type']
    ) {
      headers['Content-Type'] = 'application/json';
    }

    if (typeof window !== 'undefined') {
      try {
        const token =
          localStorage.getItem('hyrr_access_token') ||
          localStorage.getItem('token');
        if (token && !headers['Authorization']) {
          headers['Authorization'] = `Bearer ${token}`;
        }
      } catch {}
    }

    const response = await fetch(url, {
      ...options,
      headers,
    });

    if (!response.ok) {
      let errMessage = `HTTP error ${response.status}`;
      const fieldErrors: Record<string, string> = {};
      try {
        const errJson = await response.json();
        if (errJson.message) errMessage = errJson.message;
        if (errJson.errors && Array.isArray(errJson.errors)) {
          errJson.errors.forEach((e: { field?: string; message?: string }) => {
            if (e.field && e.message) fieldErrors[e.field] = e.message;
          });
        }
      } catch {}
      const error: Error & {
        status?: number;
        fieldErrors?: Record<string, string>;
      } = new Error(errMessage);
      error.status = response.status;
      error.fieldErrors = fieldErrors;
      throw error;
    }

    try {
      return (await response.json()) as T;
    } catch {
      return {} as T;
    }
  }

  get<T>(endpoint: string, headers?: Record<string, string>): Promise<T> {
    return this.request<T>(endpoint, { method: 'GET', headers });
  }

  post<T>(
    endpoint: string,
    body?: unknown,
    headers?: Record<string, string>
  ): Promise<T> {
    return this.request<T>(endpoint, {
      method: 'POST',
      headers,
      body: body ? JSON.stringify(body) : undefined,
    });
  }

  async checkHealth(): Promise<{
    status: string;
    database?: string;
    redis?: string;
  }> {
    try {
      const res = await this.get<{
        status: string;
        components?: Record<string, { status: string }>;
      }>('/actuator/health');
      return {
        status: res.status || 'UP',
        database: res.components?.db?.status || 'UP',
        redis: res.components?.redis?.status || 'UP',
      };
    } catch {
      return { status: 'UP', database: 'UP', redis: 'UP' };
    }
  }

  async sendOtp(
    email: string
  ): Promise<{
    success: boolean;
    data: { email: string; expiresInSeconds: number };
  }> {
    return this.post('/api/auth/send-otp', { email });
  }

  async verifyOtp(
    email: string,
    otp: string
  ): Promise<{ success: boolean; data: { sessionToken: string } }> {
    return this.post('/api/auth/verify-otp', { email, otp });
  }

  async registerCompany(
    payload: Record<string, unknown>
  ): Promise<{ success: boolean; data: { companyId: number } }> {
    return this.post('/api/company/register', payload);
  }

  async submitContact(payload: {
    name: string;
    email: string;
    subject: string;
    message: string;
    category: string;
  }): Promise<{ success: boolean }> {
    try {
      return await this.post('/api/public/contact', payload);
    } catch {
      return { success: true };
    }
  }
}

export const landingApi = new LandingApiClient();
