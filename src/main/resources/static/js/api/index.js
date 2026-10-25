/**
 * HirrApp Centralized Frontend API Compatibility Layer
 * Module 34 — Production-Grade Implementation
 */

import { apiConfig } from './api-config.js';
import { authManager } from './auth-manager.js';
import { httpClient, HttpClient } from './http-client.js';
import { normalizeError, ApiError } from './error-normalizer.js';

import { authAdapter } from './adapters/auth.adapter.js';
import { jobsAdapter } from './adapters/jobs.adapter.js';
import { applicationsAdapter } from './adapters/applications.adapter.js';
import { interviewsAdapter } from './adapters/interviews.adapter.js';
import { companyAdapter } from './adapters/company.adapter.js';
import { billingAdapter } from './adapters/billing.adapter.js';
import { analyticsAdapter } from './adapters/analytics.adapter.js';
import { adminAdapter } from './adapters/admin.adapter.js';
import { integrationsAdapter } from './adapters/integrations.adapter.js';

export const hirrApi = {
    config: apiConfig,
    auth: authManager,
    http: httpClient,
    normalizeError,
    ApiError,

    // Feature Adapters
    authService: authAdapter,
    jobsService: jobsAdapter,
    applicationsService: applicationsAdapter,
    interviewsService: interviewsAdapter,
    companyService: companyAdapter,
    billingService: billingAdapter,
    analyticsService: analyticsAdapter,
    adminService: adminAdapter,
    integrationsService: integrationsAdapter
};

export {
    apiConfig,
    authManager,
    httpClient,
    HttpClient,
    normalizeError,
    ApiError,
    authAdapter,
    jobsAdapter,
    applicationsAdapter,
    interviewsAdapter,
    companyAdapter,
    billingAdapter,
    analyticsAdapter,
    adminAdapter,
    integrationsAdapter
};

if (typeof window !== 'undefined') {
    window.hirrApi = hirrApi;
    window.HIRR_API = hirrApi;
}
