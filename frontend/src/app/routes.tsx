import React from 'react';
import { Routes, Route } from 'react-router-dom';
import {
  LandingPage,
  PricingPage,
  AboutPage,
  OrganizationPage,
  CompanyRegisterPage,
  ContactPage,
  CareersPage,
  BlogPage,
  GuidesPage,
  HelpCenterPage,
  TemplatesPage,
  TrustCenterPage,
  SystemStatusPage,
  PrivacyPage,
  TermsPage,
  DataPolicyPage,
} from '../features/landing';
import {
  LoginPage,
  RegisterPage,
  ForgotPasswordPage,
  ResetPasswordPage,
  TwoFactorPage,
  DeviceTrustPage,
  OAuthCallbackPage,
} from '../features/auth';
import { WelcomePage } from '../features/welcome';
import { RoleActivationPage, CompanyVerificationPage } from '../features/onboarding';
import {
  SystemAdminDashboardPage,
  SystemAdminUsersPage,
  SystemAdminUserDetailsPage,
  SystemAdminCompaniesPage,
  SystemAdminCompanyDetailsPage,
  SystemAdminVerificationPage,
  SystemAdminVerificationDetailsPage,
  SystemAdminAuditLogsPage,
  SystemAdminAuditLogDetailsPage,
  SystemAdminJobsPage,
  SystemAdminJobDetailsPage,
  SystemAdminSubscriptionsPage,
  SystemAdminPlansPage,
  SystemAdminPlanBuilderPage,
  SystemAdminCatalogPage,
  SystemAdminCompanyOverridesPage,
  SystemAdminTenantQuotasPage,
  SystemAdminBillingOverviewPage,
  SystemAdminInvoicesPage,
  SystemAdminTransactionsPage,
  SystemAdminGatewaysPage,
  SystemAdminDunningPage,
  SystemAdminCouponsPage,
  SystemAdminBillingSettingsPage,
  SystemAdminBillingNotificationsPage,
  SystemAdminReconciliationPage,
  SystemAdminCachePage,
  SystemAdminDiagnosticsPage,
  SystemAdminMessagingPage,
  SystemAdminFeaturesPage,
  SystemAdminReferralCommandCenterPage,
  SystemAdminReferralAnalyticsPage,
  SystemAdminReferralPoliciesPage,
  SystemAdminReferralRiskPage,
  SystemAdminReferralKillSwitchPage,
  SystemAdminReferralFinancialPage,
  SystemAdminReferralDisputesPage,
  SystemAdminReferralAuditPage,
  SystemAdminDualControlPage,
  SystemAdminReferralOutboxPage,
  SystemAdminReferralWorkersPage,
  SystemAdminIntegrationsHubPage,
  SystemAdminIntegrationCatalogPage,
  SystemAdminIntegrationWebhooksPage,
  SystemAdminIntegrationHealthPage,
  SystemAdminIntegrationLogsPage,
  SystemAdminIntegrationGovernancePage,
  SystemAdminIntegrationEnvironmentsPage,
  SystemAdminIntegrationAlertsPage,
  SystemAdminIntegrationAnalyticsPage,
  SystemAdminIntegrationReadinessPage,
  SystemAdminIntegrationDocsPage,
  ClusterMetricsPage,
  JobQueuesPage,
  RunbooksPage,
  SecurityAdminDashboardPage,
  ComplianceAdminDashboardPage,
  AuditAdminDashboardPage,
  FinanceAdminDashboardPage,
  BillingAdminDashboardPage,
  BillingOperationsDashboardPage,
  RefundDisputesDashboardPage,
  RevenueTaxDashboardPage,
  CreditsEntitlementDashboardPage,
} from '../features/roles';
import {
  BadRequestPage,
  UnauthorizedPage,
  ForbiddenPage,
  NotFoundPage,
  RateLimitedPage,
  ServerErrorPage,
  ServiceUnavailablePage,
  GenericErrorPage,
} from '../features/errors';

interface AppRoutesProps {
  onOpenRegister?: () => void;
  onOpenLogin?: () => void;
}

const defaultFn = () => { };

export const AppRoutes: React.FC<AppRoutesProps> = ({
  onOpenRegister = defaultFn,
  onOpenLogin = defaultFn,
}) => {
  return (
    <Routes>
      {/* Root & Home routes */}
      <Route
        path="/"
        element={<LandingPage onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />}
      />
      <Route
        path="/landing/home"
        element={<LandingPage onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />}
      />
      <Route
        path="/landing/home/"
        element={<LandingPage onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />}
      />

      {/* Auth routes */}
      <Route path="/login" element={<LoginPage />} />
      <Route path="/login/" element={<LoginPage />} />
      <Route path="/login.html" element={<LoginPage />} />
      <Route path="/auth/login" element={<LoginPage />} />
      <Route path="/auth/login/" element={<LoginPage />} />
      <Route path="/auth/login/index.html" element={<LoginPage />} />
      <Route path="/admin/login" element={<LoginPage />} />
      <Route path="/admin/login/" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/register/" element={<RegisterPage />} />
      <Route path="/register.html" element={<RegisterPage />} />
      <Route path="/auth/register" element={<RegisterPage />} />
      <Route path="/auth/register/" element={<RegisterPage />} />
      <Route path="/auth/register/index.html" element={<RegisterPage />} />

      {/* Forgot Password routes */}
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/forgot-password/" element={<ForgotPasswordPage />} />
      <Route path="/forgot-password.html" element={<ForgotPasswordPage />} />
      <Route path="/auth/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/auth/forgot-password/" element={<ForgotPasswordPage />} />
      <Route path="/auth/forgot-password/index.html" element={<ForgotPasswordPage />} />

      {/* Reset Password routes */}
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route path="/reset-password/" element={<ResetPasswordPage />} />
      <Route path="/reset-password.html" element={<ResetPasswordPage />} />
      <Route path="/auth/reset-password" element={<ResetPasswordPage />} />
      <Route path="/auth/reset-password/" element={<ResetPasswordPage />} />
      <Route path="/auth/reset-password/index.html" element={<ResetPasswordPage />} />

      {/* Two-Factor Authentication routes */}
      <Route path="/2fa" element={<TwoFactorPage />} />
      <Route path="/2fa/" element={<TwoFactorPage />} />
      <Route path="/2fa.html" element={<TwoFactorPage />} />
      <Route path="/auth/2fa" element={<TwoFactorPage />} />
      <Route path="/auth/2fa/" element={<TwoFactorPage />} />
      <Route path="/auth/2fa.html" element={<TwoFactorPage />} />
      <Route path="/auth/2fa/index.html" element={<TwoFactorPage />} />

      {/* Device Trust routes */}
      <Route path="/device-trust" element={<DeviceTrustPage />} />
      <Route path="/device-trust/" element={<DeviceTrustPage />} />
      <Route path="/auth/device-trust" element={<DeviceTrustPage />} />
      <Route path="/auth/device-trust/" element={<DeviceTrustPage />} />
      <Route path="/auth/device-trust/index.html" element={<DeviceTrustPage />} />

      {/* OAuth Callback routes */}
      <Route path="/oauth-callback" element={<OAuthCallbackPage />} />
      <Route path="/oauth-callback/" element={<OAuthCallbackPage />} />
      <Route path="/oauth-callback.html" element={<OAuthCallbackPage />} />
      <Route path="/auth/oauth-callback" element={<OAuthCallbackPage />} />
      <Route path="/auth/oauth-callback/" element={<OAuthCallbackPage />} />
      <Route path="/auth/oauth-callback/index.html" element={<OAuthCallbackPage />} />

      {/* Invitation routes */}
      <Route path="/invitation" element={<RoleActivationPage />} />
      <Route path="/invitation/" element={<RoleActivationPage />} />
      <Route path="/auth/invitation" element={<RoleActivationPage />} />
      <Route path="/auth/invitation/" element={<RoleActivationPage />} />
      <Route path="/auth/invitation/index.html" element={<RoleActivationPage />} />

      {/* Welcome & First-Login Onboarding routes */}
      <Route path="/welcome" element={<WelcomePage />} />
      <Route path="/welcome/" element={<WelcomePage />} />
      <Route path="/app/welcome" element={<WelcomePage />} />
      <Route path="/onboarding" element={<WelcomePage />} />
      <Route path="/onboarding/" element={<WelcomePage />} />
      <Route path="/app/onboarding" element={<WelcomePage />} />
      <Route path="/app/onboarding/" element={<WelcomePage />} />
      <Route path="/onboarding/role-activation" element={<RoleActivationPage />} />
      <Route path="/onboarding/role-activation/" element={<RoleActivationPage />} />
      <Route path="/onboarding/verification" element={<CompanyVerificationPage />} />
      <Route path="/onboarding/verification/" element={<CompanyVerificationPage />} />

      {/* Pricing routes */}
      <Route path="/pricing" element={<PricingPage onOpenRegister={onOpenRegister} />} />
      <Route path="/landing/pricing" element={<PricingPage onOpenRegister={onOpenRegister} />} />
      <Route path="/landing/pricing/" element={<PricingPage onOpenRegister={onOpenRegister} />} />

      {/* About routes */}
      <Route path="/about" element={<AboutPage />} />
      <Route path="/landing/about" element={<AboutPage />} />
      <Route path="/landing/about/" element={<AboutPage />} />

      {/* Organization routes */}
      <Route path="/organization" element={<OrganizationPage />} />
      <Route path="/organization/" element={<OrganizationPage />} />
      <Route path="/organizations" element={<OrganizationPage />} />
      <Route path="/organizations/" element={<OrganizationPage />} />
      <Route path="/landing/organization" element={<OrganizationPage />} />
      <Route path="/landing/organization/" element={<OrganizationPage />} />
      <Route path="/landing/organizations" element={<OrganizationPage />} />
      <Route path="/landing/organizations/" element={<OrganizationPage />} />

      {/* Company Register routes */}
      <Route path="/company-register" element={<CompanyRegisterPage />} />
      <Route path="/landing/company-register" element={<CompanyRegisterPage />} />
      <Route path="/landing/company-register/" element={<CompanyRegisterPage />} />

      {/* Contact routes */}
      <Route path="/contact" element={<ContactPage />} />
      <Route path="/landing/contact" element={<ContactPage />} />
      <Route path="/landing/contact/" element={<ContactPage />} />

      {/* Careers routes */}
      <Route path="/careers" element={<CareersPage />} />
      <Route path="/landing/careers" element={<CareersPage />} />
      <Route path="/landing/careers/" element={<CareersPage />} />

      {/* Blog routes */}
      <Route path="/blog" element={<BlogPage />} />
      <Route path="/landing/blog" element={<BlogPage />} />
      <Route path="/landing/blog/" element={<BlogPage />} />

      {/* Guides routes */}
      <Route path="/guides" element={<GuidesPage />} />
      <Route path="/landing/guides" element={<GuidesPage />} />
      <Route path="/landing/guides/" element={<GuidesPage />} />

      {/* Help Center routes */}
      <Route path="/help-center" element={<HelpCenterPage />} />
      <Route path="/landing/help-center" element={<HelpCenterPage />} />
      <Route path="/landing/help-center/" element={<HelpCenterPage />} />

      {/* Templates routes */}
      <Route path="/templates" element={<TemplatesPage />} />
      <Route path="/landing/templates" element={<TemplatesPage />} />
      <Route path="/landing/templates/" element={<TemplatesPage />} />

      {/* Trust Center routes */}
      <Route path="/trust-center" element={<TrustCenterPage />} />
      <Route path="/landing/trust-center" element={<TrustCenterPage />} />
      <Route path="/landing/trust-center/" element={<TrustCenterPage />} />

      {/* System Status routes */}
      <Route path="/system-status" element={<SystemStatusPage />} />
      <Route path="/landing/system-status" element={<SystemStatusPage />} />
      <Route path="/landing/system-status/" element={<SystemStatusPage />} />

      {/* Privacy routes */}
      <Route path="/privacy" element={<PrivacyPage />} />
      <Route path="/landing/privacy" element={<PrivacyPage />} />
      <Route path="/landing/privacy/" element={<PrivacyPage />} />

      {/* Terms routes */}
      <Route path="/terms" element={<TermsPage />} />
      <Route path="/landing/terms" element={<TermsPage />} />
      <Route path="/landing/terms/" element={<TermsPage />} />

      {/* Data Policy routes */}
      <Route path="/data-policy" element={<DataPolicyPage />} />
      <Route path="/landing/data-policy" element={<DataPolicyPage />} />
      <Route path="/landing/data-policy/" element={<DataPolicyPage />} />

      {/* Specialized System & Administrative Roles Consoles */}
      <Route path="/system-admin" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/users" element={<SystemAdminUsersPage />} />
      <Route path="/system-admin/users/" element={<SystemAdminUsersPage />} />
      <Route path="/system-admin/users/:id" element={<SystemAdminUserDetailsPage />} />
      <Route path="/system-admin/users/:id/" element={<SystemAdminUserDetailsPage />} />
      <Route path="/system-admin/companies" element={<SystemAdminCompaniesPage />} />
      <Route path="/system-admin/companies/" element={<SystemAdminCompaniesPage />} />
      <Route path="/system-admin/companies/:id" element={<SystemAdminCompanyDetailsPage />} />
      <Route path="/system-admin/companies/:id/" element={<SystemAdminCompanyDetailsPage />} />
      <Route path="/system-admin/verification" element={<SystemAdminVerificationPage />} />
      <Route path="/system-admin/verification/" element={<SystemAdminVerificationPage />} />
      <Route path="/system-admin/verification/:companyId" element={<SystemAdminVerificationDetailsPage />} />
      <Route path="/system-admin/verification/:companyId/" element={<SystemAdminVerificationDetailsPage />} />
      <Route path="/system-admin/jobs" element={<SystemAdminJobsPage />} />
      <Route path="/system-admin/jobs/" element={<SystemAdminJobsPage />} />
      <Route path="/system-admin/jobs/:id" element={<SystemAdminJobDetailsPage />} />
      <Route path="/system-admin/jobs/:id/" element={<SystemAdminJobDetailsPage />} />
      <Route path="/system-admin/subscriptions" element={<SystemAdminSubscriptionsPage />} />
      <Route path="/system-admin/subscriptions/" element={<SystemAdminSubscriptionsPage />} />
      <Route path="/system-admin/subscriptions/plans" element={<SystemAdminPlansPage />} />
      <Route path="/system-admin/subscriptions/plans/" element={<SystemAdminPlansPage />} />
      <Route path="/system-admin/subscriptions/plan-builder" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/system-admin/subscriptions/plan-builder/" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/system-admin/subscriptions/plans/create" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/system-admin/subscriptions/plans/create/" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/system-admin/subscriptions/catalog" element={<SystemAdminCatalogPage />} />
      <Route path="/system-admin/subscriptions/catalog/" element={<SystemAdminCatalogPage />} />
      <Route path="/system-admin/subscriptions/overrides" element={<SystemAdminCompanyOverridesPage />} />
      <Route path="/system-admin/subscriptions/overrides/" element={<SystemAdminCompanyOverridesPage />} />
      <Route path="/system-admin/subscriptions/quotas" element={<SystemAdminTenantQuotasPage />} />
      <Route path="/system-admin/subscriptions/quotas/" element={<SystemAdminTenantQuotasPage />} />
      <Route path="/system-admin/billing" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/overview" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/overview/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/invoices" element={<SystemAdminInvoicesPage />} />
      <Route path="/system-admin/billing/invoices/" element={<SystemAdminInvoicesPage />} />
      <Route path="/system-admin/billing/transactions" element={<SystemAdminTransactionsPage />} />
      <Route path="/system-admin/billing/transactions/" element={<SystemAdminTransactionsPage />} />
      <Route path="/system-admin/billing/gateways" element={<SystemAdminGatewaysPage />} />
      <Route path="/system-admin/billing/gateways/" element={<SystemAdminGatewaysPage />} />
      <Route path="/system-admin/billing/dunning" element={<SystemAdminDunningPage />} />
      <Route path="/system-admin/billing/dunning/" element={<SystemAdminDunningPage />} />
      <Route path="/system-admin/billing/coupons" element={<SystemAdminCouponsPage />} />
      <Route path="/system-admin/billing/coupons/" element={<SystemAdminCouponsPage />} />
      <Route path="/system-admin/billing/settings" element={<SystemAdminBillingSettingsPage />} />
      <Route path="/system-admin/billing/settings/" element={<SystemAdminBillingSettingsPage />} />
      <Route path="/system-admin/billing/notifications" element={<SystemAdminBillingNotificationsPage />} />
      <Route path="/system-admin/billing/notifications/" element={<SystemAdminBillingNotificationsPage />} />
      <Route path="/system-admin/billing/reconciliation" element={<SystemAdminReconciliationPage />} />
      <Route path="/system-admin/billing/reconciliation/" element={<SystemAdminReconciliationPage />} />
      <Route path="/system-admin/billings" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billings/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/referrals" element={<SystemAdminReferralCommandCenterPage />} />
      <Route path="/system-admin/referrals/" element={<SystemAdminReferralCommandCenterPage />} />
      <Route path="/system-admin/referrals/analytics" element={<SystemAdminReferralAnalyticsPage />} />
      <Route path="/system-admin/referrals/analytics/" element={<SystemAdminReferralAnalyticsPage />} />
      <Route path="/system-admin/referrals/policies" element={<SystemAdminReferralPoliciesPage />} />
      <Route path="/system-admin/referrals/policies/" element={<SystemAdminReferralPoliciesPage />} />
      <Route path="/system-admin/referrals/investigations" element={<SystemAdminReferralRiskPage />} />
      <Route path="/system-admin/referrals/investigations/" element={<SystemAdminReferralRiskPage />} />
      <Route path="/system-admin/referrals/killswitch" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/system-admin/referrals/killswitch/" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/system-admin/referrals/kill-switch" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/system-admin/referrals/kill-switch/" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/system-admin/referrals/financial" element={<SystemAdminReferralFinancialPage />} />
      <Route path="/system-admin/referrals/financial/" element={<SystemAdminReferralFinancialPage />} />
      <Route path="/system-admin/referrals/disputes" element={<SystemAdminReferralDisputesPage />} />
      <Route path="/system-admin/referrals/disputes/" element={<SystemAdminReferralDisputesPage />} />
      <Route path="/system-admin/referrals/audit" element={<SystemAdminReferralAuditPage />} />
      <Route path="/system-admin/referrals/audit/" element={<SystemAdminReferralAuditPage />} />
      <Route path="/system-admin/referrals/dual-control" element={<SystemAdminDualControlPage />} />
      <Route path="/system-admin/referrals/dual-control/" element={<SystemAdminDualControlPage />} />
      <Route path="/system-admin/referrals/outbox" element={<SystemAdminReferralOutboxPage />} />
      <Route path="/system-admin/referrals/outbox/" element={<SystemAdminReferralOutboxPage />} />
      <Route path="/system-admin/referrals/workers" element={<SystemAdminReferralWorkersPage />} />
      <Route path="/system-admin/referrals/workers/" element={<SystemAdminReferralWorkersPage />} />
      {/* Integrations Module */}
      <Route path="/system-admin/integrations" element={<SystemAdminIntegrationsHubPage />} />
      <Route path="/system-admin/integrations/" element={<SystemAdminIntegrationsHubPage />} />
      <Route path="/system-admin/integrations/catalog" element={<SystemAdminIntegrationCatalogPage />} />
      <Route path="/system-admin/integrations/catalog/" element={<SystemAdminIntegrationCatalogPage />} />
      <Route path="/system-admin/integrations/webhooks" element={<SystemAdminIntegrationWebhooksPage />} />
      <Route path="/system-admin/integrations/webhooks/" element={<SystemAdminIntegrationWebhooksPage />} />
      <Route path="/system-admin/integrations/health" element={<SystemAdminIntegrationHealthPage />} />
      <Route path="/system-admin/integrations/health/" element={<SystemAdminIntegrationHealthPage />} />
      <Route path="/system-admin/integrations/logs" element={<SystemAdminIntegrationLogsPage />} />
      <Route path="/system-admin/integrations/logs/" element={<SystemAdminIntegrationLogsPage />} />
      <Route path="/system-admin/integrations/governance" element={<SystemAdminIntegrationGovernancePage />} />
      <Route path="/system-admin/integrations/governance/" element={<SystemAdminIntegrationGovernancePage />} />
      <Route path="/system-admin/integrations/environments" element={<SystemAdminIntegrationEnvironmentsPage />} />
      <Route path="/system-admin/integrations/environments/" element={<SystemAdminIntegrationEnvironmentsPage />} />
      <Route path="/system-admin/integrations/alerts" element={<SystemAdminIntegrationAlertsPage />} />
      <Route path="/system-admin/integrations/alerts/" element={<SystemAdminIntegrationAlertsPage />} />
      <Route path="/system-admin/integrations/analytics" element={<SystemAdminIntegrationAnalyticsPage />} />
      <Route path="/system-admin/integrations/analytics/" element={<SystemAdminIntegrationAnalyticsPage />} />
      <Route path="/system-admin/integrations/readiness" element={<SystemAdminIntegrationReadinessPage />} />
      <Route path="/system-admin/integrations/readiness/" element={<SystemAdminIntegrationReadinessPage />} />
      <Route path="/system-admin/integrations/docs" element={<SystemAdminIntegrationDocsPage />} />
      <Route path="/system-admin/integrations/docs/" element={<SystemAdminIntegrationDocsPage />} />
      <Route path="/system-admin/security" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/security/" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/compliance" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/compliance/" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/audit-logs" element={<SystemAdminAuditLogsPage />} />
      <Route path="/system-admin/audit-logs/" element={<SystemAdminAuditLogsPage />} />
      <Route path="/system-admin/audit-logs/:id" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/system-admin/audit-logs/:id/" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/system-admin/features" element={<SystemAdminFeaturesPage />} />
      <Route path="/system-admin/features/" element={<SystemAdminFeaturesPage />} />
      <Route path="/system-admin/diagnostics" element={<SystemAdminDiagnosticsPage />} />
      <Route path="/system-admin/diagnostics/" element={<SystemAdminDiagnosticsPage />} />
      <Route path="/system-admin/cache" element={<SystemAdminCachePage />} />
      <Route path="/system-admin/cache/" element={<SystemAdminCachePage />} />
      <Route path="/system-admin/messaging" element={<SystemAdminMessagingPage />} />
      <Route path="/system-admin/messaging/" element={<SystemAdminMessagingPage />} />
      <Route path="/system-admin/cluster" element={<ClusterMetricsPage />} />
      <Route path="/system-admin/cluster/" element={<ClusterMetricsPage />} />
      <Route path="/system-admin/queues" element={<JobQueuesPage />} />
      <Route path="/system-admin/queues/" element={<JobQueuesPage />} />
      <Route path="/system-admin/runbooks" element={<RunbooksPage />} />
      <Route path="/system-admin/runbooks/" element={<RunbooksPage />} />
      <Route path="/app/system-admin" element={<SystemAdminDashboardPage />} />
      <Route path="/app/system-admin/" element={<SystemAdminDashboardPage />} />
      <Route path="/app/system-admin/users" element={<SystemAdminUsersPage />} />
      <Route path="/app/system-admin/users/" element={<SystemAdminUsersPage />} />
      <Route path="/app/system-admin/users/:id" element={<SystemAdminUserDetailsPage />} />
      <Route path="/app/system-admin/users/:id/" element={<SystemAdminUserDetailsPage />} />
      <Route path="/app/system-admin/companies" element={<SystemAdminCompaniesPage />} />
      <Route path="/app/system-admin/companies/" element={<SystemAdminCompaniesPage />} />
      <Route path="/app/system-admin/companies/:id" element={<SystemAdminCompanyDetailsPage />} />
      <Route path="/app/system-admin/companies/:id/" element={<SystemAdminCompanyDetailsPage />} />
      <Route path="/app/system-admin/verification" element={<SystemAdminVerificationPage />} />
      <Route path="/app/system-admin/verification/" element={<SystemAdminVerificationPage />} />
      <Route path="/app/system-admin/verification/:companyId" element={<SystemAdminVerificationDetailsPage />} />
      <Route path="/app/system-admin/verification/:companyId/" element={<SystemAdminVerificationDetailsPage />} />
      <Route path="/app/system-admin/jobs" element={<SystemAdminJobsPage />} />
      <Route path="/app/system-admin/jobs/" element={<SystemAdminJobsPage />} />
      <Route path="/app/system-admin/jobs/:id" element={<SystemAdminJobDetailsPage />} />
      <Route path="/app/system-admin/jobs/:id/" element={<SystemAdminJobDetailsPage />} />
      <Route path="/app/system-admin/subscriptions" element={<SystemAdminSubscriptionsPage />} />
      <Route path="/app/system-admin/subscriptions/" element={<SystemAdminSubscriptionsPage />} />
      <Route path="/app/system-admin/subscriptions/plans" element={<SystemAdminPlansPage />} />
      <Route path="/app/system-admin/subscriptions/plans/" element={<SystemAdminPlansPage />} />
      <Route path="/app/system-admin/subscriptions/plan-builder" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/app/system-admin/subscriptions/plan-builder/" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/app/system-admin/subscriptions/plans/create" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/app/system-admin/subscriptions/plans/create/" element={<SystemAdminPlanBuilderPage />} />
      <Route path="/app/system-admin/subscriptions/catalog" element={<SystemAdminCatalogPage />} />
      <Route path="/app/system-admin/subscriptions/catalog/" element={<SystemAdminCatalogPage />} />
      <Route path="/app/system-admin/subscriptions/overrides" element={<SystemAdminCompanyOverridesPage />} />
      <Route path="/app/system-admin/subscriptions/overrides/" element={<SystemAdminCompanyOverridesPage />} />
      <Route path="/app/system-admin/subscriptions/quotas" element={<SystemAdminTenantQuotasPage />} />
      <Route path="/app/system-admin/subscriptions/quotas/" element={<SystemAdminTenantQuotasPage />} />
      <Route path="/app/system-admin/billing" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/overview" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/overview/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/invoices" element={<SystemAdminInvoicesPage />} />
      <Route path="/app/system-admin/billing/invoices/" element={<SystemAdminInvoicesPage />} />
      <Route path="/app/system-admin/billing/transactions" element={<SystemAdminTransactionsPage />} />
      <Route path="/app/system-admin/billing/transactions/" element={<SystemAdminTransactionsPage />} />
      <Route path="/app/system-admin/billing/gateways" element={<SystemAdminGatewaysPage />} />
      <Route path="/app/system-admin/billing/gateways/" element={<SystemAdminGatewaysPage />} />
      <Route path="/app/system-admin/billing/dunning" element={<SystemAdminDunningPage />} />
      <Route path="/app/system-admin/billing/dunning/" element={<SystemAdminDunningPage />} />
      <Route path="/app/system-admin/billing/coupons" element={<SystemAdminCouponsPage />} />
      <Route path="/app/system-admin/billing/coupons/" element={<SystemAdminCouponsPage />} />
      <Route path="/app/system-admin/billing/settings" element={<SystemAdminBillingSettingsPage />} />
      <Route path="/app/system-admin/billing/settings/" element={<SystemAdminBillingSettingsPage />} />
      <Route path="/app/system-admin/billing/notifications" element={<SystemAdminBillingNotificationsPage />} />
      <Route path="/app/system-admin/billing/notifications/" element={<SystemAdminBillingNotificationsPage />} />
      <Route path="/app/system-admin/billing/reconciliation" element={<SystemAdminReconciliationPage />} />
      <Route path="/app/system-admin/billing/reconciliation/" element={<SystemAdminReconciliationPage />} />
      <Route path="/app/system-admin/billings" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billings/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/referrals" element={<SystemAdminReferralCommandCenterPage />} />
      <Route path="/app/system-admin/referrals/" element={<SystemAdminReferralCommandCenterPage />} />
      <Route path="/app/system-admin/referrals/analytics" element={<SystemAdminReferralAnalyticsPage />} />
      <Route path="/app/system-admin/referrals/analytics/" element={<SystemAdminReferralAnalyticsPage />} />
      <Route path="/app/system-admin/referrals/policies" element={<SystemAdminReferralPoliciesPage />} />
      <Route path="/app/system-admin/referrals/policies/" element={<SystemAdminReferralPoliciesPage />} />
      <Route path="/app/system-admin/referrals/investigations" element={<SystemAdminReferralRiskPage />} />
      <Route path="/app/system-admin/referrals/investigations/" element={<SystemAdminReferralRiskPage />} />
      <Route path="/app/system-admin/referrals/killswitch" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/app/system-admin/referrals/killswitch/" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/app/system-admin/referrals/kill-switch" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/app/system-admin/referrals/kill-switch/" element={<SystemAdminReferralKillSwitchPage />} />
      <Route path="/app/system-admin/referrals/financial" element={<SystemAdminReferralFinancialPage />} />
      <Route path="/app/system-admin/referrals/financial/" element={<SystemAdminReferralFinancialPage />} />
      <Route path="/app/system-admin/referrals/disputes" element={<SystemAdminReferralDisputesPage />} />
      <Route path="/app/system-admin/referrals/disputes/" element={<SystemAdminReferralDisputesPage />} />
      <Route path="/app/system-admin/referrals/audit" element={<SystemAdminReferralAuditPage />} />
      <Route path="/app/system-admin/referrals/audit/" element={<SystemAdminReferralAuditPage />} />
      <Route path="/app/system-admin/referrals/dual-control" element={<SystemAdminDualControlPage />} />
      <Route path="/app/system-admin/referrals/dual-control/" element={<SystemAdminDualControlPage />} />
      <Route path="/app/system-admin/referrals/outbox" element={<SystemAdminReferralOutboxPage />} />
      <Route path="/app/system-admin/referrals/outbox/" element={<SystemAdminReferralOutboxPage />} />
      <Route path="/app/system-admin/referrals/workers" element={<SystemAdminReferralWorkersPage />} />
      <Route path="/app/system-admin/referrals/workers/" element={<SystemAdminReferralWorkersPage />} />
      {/* Integrations Module Aliases */}
      <Route path="/app/system-admin/integrations" element={<SystemAdminIntegrationsHubPage />} />
      <Route path="/app/system-admin/integrations/" element={<SystemAdminIntegrationsHubPage />} />
      <Route path="/app/system-admin/integrations/catalog" element={<SystemAdminIntegrationCatalogPage />} />
      <Route path="/app/system-admin/integrations/catalog/" element={<SystemAdminIntegrationCatalogPage />} />
      <Route path="/app/system-admin/integrations/webhooks" element={<SystemAdminIntegrationWebhooksPage />} />
      <Route path="/app/system-admin/integrations/webhooks/" element={<SystemAdminIntegrationWebhooksPage />} />
      <Route path="/app/system-admin/integrations/health" element={<SystemAdminIntegrationHealthPage />} />
      <Route path="/app/system-admin/integrations/health/" element={<SystemAdminIntegrationHealthPage />} />
      <Route path="/app/system-admin/integrations/logs" element={<SystemAdminIntegrationLogsPage />} />
      <Route path="/app/system-admin/integrations/logs/" element={<SystemAdminIntegrationLogsPage />} />
      <Route path="/app/system-admin/integrations/governance" element={<SystemAdminIntegrationGovernancePage />} />
      <Route path="/app/system-admin/integrations/governance/" element={<SystemAdminIntegrationGovernancePage />} />
      <Route path="/app/system-admin/integrations/environments" element={<SystemAdminIntegrationEnvironmentsPage />} />
      <Route path="/app/system-admin/integrations/environments/" element={<SystemAdminIntegrationEnvironmentsPage />} />
      <Route path="/app/system-admin/integrations/alerts" element={<SystemAdminIntegrationAlertsPage />} />
      <Route path="/app/system-admin/integrations/alerts/" element={<SystemAdminIntegrationAlertsPage />} />
      <Route path="/app/system-admin/integrations/analytics" element={<SystemAdminIntegrationAnalyticsPage />} />
      <Route path="/app/system-admin/integrations/analytics/" element={<SystemAdminIntegrationAnalyticsPage />} />
      <Route path="/app/system-admin/integrations/readiness" element={<SystemAdminIntegrationReadinessPage />} />
      <Route path="/app/system-admin/integrations/readiness/" element={<SystemAdminIntegrationReadinessPage />} />
      <Route path="/app/system-admin/integrations/docs" element={<SystemAdminIntegrationDocsPage />} />
      <Route path="/app/system-admin/integrations/docs/" element={<SystemAdminIntegrationDocsPage />} />
      <Route path="/app/system-admin/audit-logs" element={<SystemAdminAuditLogsPage />} />
      <Route path="/app/system-admin/audit-logs/" element={<SystemAdminAuditLogsPage />} />
      <Route path="/app/system-admin/audit-logs/:id" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/app/system-admin/audit-logs/:id/" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/app/system-admin/features" element={<SystemAdminFeaturesPage />} />
      <Route path="/app/system-admin/features/" element={<SystemAdminFeaturesPage />} />
      <Route path="/app/system-admin/diagnostics" element={<SystemAdminDiagnosticsPage />} />
      <Route path="/app/system-admin/diagnostics/" element={<SystemAdminDiagnosticsPage />} />
      <Route path="/app/system-admin/cache" element={<SystemAdminCachePage />} />
      <Route path="/app/system-admin/cache/" element={<SystemAdminCachePage />} />
      <Route path="/app/system-admin/messaging" element={<SystemAdminMessagingPage />} />
      <Route path="/app/system-admin/messaging/" element={<SystemAdminMessagingPage />} />
      <Route path="/app/system-admin/cluster" element={<ClusterMetricsPage />} />
      <Route path="/app/system-admin/cluster/" element={<ClusterMetricsPage />} />
      <Route path="/app/system-admin/queues" element={<JobQueuesPage />} />
      <Route path="/app/system-admin/queues/" element={<JobQueuesPage />} />
      <Route path="/app/system-admin/runbooks" element={<RunbooksPage />} />
      <Route path="/app/system-admin/runbooks/" element={<RunbooksPage />} />

      <Route path="/security-admin" element={<SecurityAdminDashboardPage />} />
      <Route path="/security-admin/" element={<SecurityAdminDashboardPage />} />
      <Route path="/app/security-admin" element={<SecurityAdminDashboardPage />} />
      <Route path="/app/security-admin/" element={<SecurityAdminDashboardPage />} />

      <Route path="/compliance-admin" element={<ComplianceAdminDashboardPage />} />
      <Route path="/compliance-admin/" element={<ComplianceAdminDashboardPage />} />
      <Route path="/app/compliance-admin" element={<ComplianceAdminDashboardPage />} />
      <Route path="/app/compliance-admin/" element={<ComplianceAdminDashboardPage />} />

      <Route path="/audit-admin" element={<AuditAdminDashboardPage />} />
      <Route path="/audit-admin/" element={<AuditAdminDashboardPage />} />
      <Route path="/app/audit-admin" element={<AuditAdminDashboardPage />} />
      <Route path="/app/audit-admin/" element={<AuditAdminDashboardPage />} />

      <Route path="/finance-admin" element={<FinanceAdminDashboardPage />} />
      <Route path="/finance-admin/" element={<FinanceAdminDashboardPage />} />
      <Route path="/app/finance-admin" element={<FinanceAdminDashboardPage />} />
      <Route path="/app/finance-admin/" element={<FinanceAdminDashboardPage />} />

      {/* Billing Specialization Consoles */}
      <Route path="/billing-admin" element={<BillingAdminDashboardPage />} />
      <Route path="/billing-admin/" element={<BillingAdminDashboardPage />} />
      <Route path="/app/billing-admin" element={<BillingAdminDashboardPage />} />
      <Route path="/app/billing-admin/" element={<BillingAdminDashboardPage />} />

      <Route path="/billing-operations" element={<BillingOperationsDashboardPage />} />
      <Route path="/billing-operations/" element={<BillingOperationsDashboardPage />} />
      <Route path="/app/billing-operations" element={<BillingOperationsDashboardPage />} />
      <Route path="/app/billing-operations/" element={<BillingOperationsDashboardPage />} />

      <Route path="/refund-disputes" element={<RefundDisputesDashboardPage />} />
      <Route path="/refund-disputes/" element={<RefundDisputesDashboardPage />} />
      <Route path="/app/refund-disputes" element={<RefundDisputesDashboardPage />} />
      <Route path="/app/refund-disputes/" element={<RefundDisputesDashboardPage />} />

      <Route path="/revenue-tax" element={<RevenueTaxDashboardPage />} />
      <Route path="/revenue-tax/" element={<RevenueTaxDashboardPage />} />
      <Route path="/app/revenue-tax" element={<RevenueTaxDashboardPage />} />
      <Route path="/app/revenue-tax/" element={<RevenueTaxDashboardPage />} />

      <Route path="/credits-entitlement" element={<CreditsEntitlementDashboardPage />} />
      <Route path="/credits-entitlement/" element={<CreditsEntitlementDashboardPage />} />
      <Route path="/app/credits-entitlement" element={<CreditsEntitlementDashboardPage />} />
      <Route path="/app/credits-entitlement/" element={<CreditsEntitlementDashboardPage />} />

      {/* Error routes */}
      <Route path="/400" element={<BadRequestPage />} />
      <Route path="/400/" element={<BadRequestPage />} />
      <Route path="/400.html" element={<BadRequestPage />} />
      <Route path="/error/400" element={<BadRequestPage />} />

      <Route path="/401" element={<UnauthorizedPage />} />
      <Route path="/401/" element={<UnauthorizedPage />} />
      <Route path="/401.html" element={<UnauthorizedPage />} />
      <Route path="/error/401" element={<UnauthorizedPage />} />
      <Route path="/unauthorized" element={<UnauthorizedPage />} />

      <Route path="/403" element={<ForbiddenPage />} />
      <Route path="/403/" element={<ForbiddenPage />} />
      <Route path="/403.html" element={<ForbiddenPage />} />
      <Route path="/error/403" element={<ForbiddenPage />} />
      <Route path="/forbidden" element={<ForbiddenPage />} />

      <Route path="/404" element={<NotFoundPage />} />
      <Route path="/404/" element={<NotFoundPage />} />
      <Route path="/404.html" element={<NotFoundPage />} />
      <Route path="/error/404" element={<NotFoundPage />} />

      <Route path="/429" element={<RateLimitedPage />} />
      <Route path="/429/" element={<RateLimitedPage />} />
      <Route path="/429.html" element={<RateLimitedPage />} />
      <Route path="/error/429" element={<RateLimitedPage />} />

      <Route path="/500" element={<ServerErrorPage />} />
      <Route path="/500/" element={<ServerErrorPage />} />
      <Route path="/500.html" element={<ServerErrorPage />} />
      <Route path="/error/500" element={<ServerErrorPage />} />

      <Route path="/503" element={<ServiceUnavailablePage />} />
      <Route path="/503/" element={<ServiceUnavailablePage />} />
      <Route path="/503.html" element={<ServiceUnavailablePage />} />
      <Route path="/error/503" element={<ServiceUnavailablePage />} />

      <Route path="/error" element={<GenericErrorPage />} />
      <Route path="/error/" element={<GenericErrorPage />} />

      {/* Fallback route */}
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
};
