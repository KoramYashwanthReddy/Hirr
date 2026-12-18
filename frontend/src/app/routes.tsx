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
  AuthenticatorManagementPanel,
  DeviceTrustPage,
  OAuthCallbackPage,
  InvitationAcceptancePage,
  InvitationExpiredPage,
} from '../features/auth';
import { WelcomePage } from '../features/welcome';
import { RoleActivationPage, CompanyVerificationPage } from '../features/onboarding';
import {
  SystemAdminDashboardPage,
  SystemAdminProfilePage,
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
  SystemAdminEnterpriseContractsPage,
  SystemAdminSubscriptionExceptionsPage,
  SystemAdminPlanPublishingPage,
  SystemAdminBillingOverviewPage,
  SystemAdminRevenueAnalyticsPage,
  SystemAdminBillingOperationsPage,
  SystemAdminInvoicesPage,
  SystemAdminTransactionsPage,
  SystemAdminGatewaysPage,
  SystemAdminDunningPage,
  SystemAdminCouponsPage,
  SystemAdminTaxEnginePage,
  SystemAdminFinancialLedgerPage,
  SystemAdminBillingSettingsPage,
  SystemAdminBillingNotificationsPage,
  SystemAdminReconciliationPage,
  SystemAdminCachePage,
  SystemAdminDiagnosticsPage,
  SystemAdminMessagingPage,
  SystemAdminFeaturesPage,
  SystemAdminFeaturesRegistryPage,
  SystemAdminFeatureRolloutsPage,
  SystemAdminFeatureTargetingPage,
  SystemAdminFeatureOverridesPage,
  SystemAdminFeatureEnvironmentsPage,
  SystemAdminFeatureSchedulesPage,
  SystemAdminFeatureDependenciesPage,
  SystemAdminFeatureEvaluatorPage,
  SystemAdminFeatureAuditPage,
  SystemAdminFeatureAnalyticsPage,
  SystemAdminAutomationsDirectoryPage,
  SystemAdminAutomationBuilderPage,
  SystemAdminAutomationExecutionsPage,
  SystemAdminAutomationSandboxPage,
  SystemAdminAutomationEmergencyPage,
  SystemAdminAutomationCatalogPage,
  SystemAdminAutomationInvestigationsPage,
  SystemAdminAutomationAuditPage,
  SystemAdminSecurityPosturePage,
  SystemAdminSecurityIamPage,
  SystemAdminIamFoundationPage,
  SystemAdminIamInventoryPage,
  SystemAdminVerificationFoundationPage,
  SystemAdminIamContractsPage,
  SystemAdminSecurityReadinessPage,
  SystemAdminCanonicalIdentityPage,
  SystemAdminJwtGovernancePage,
  SystemAdminSessionGovernancePage,
  SystemAdminMachineIdentityGovernancePage,
  SystemAdminIdentityLifecycleGovernancePage,
  SystemAdminRoleRegistryPage,
  SystemAdminAdministrativeRolesPage,
  SystemAdminTenantRolesPage,
  SystemAdminDomainRolesPage,
  SystemAdminCustomRolesPage,
  SystemAdminDistributedEnforcementPage,
  SystemAdminPermissionsRegistryPage,
  SystemAdminRolePermissionsPage,
  SystemAdminAccessAssignmentsPage,
  SystemAdminTemporalAccessPage,
  SystemAdminPrivilegedAccessPage,
  SystemAdminSodGovernancePage,
  SystemAdminJmlLifecyclePage,
  SystemAdminCertificationPage,
  SystemAdminAccessRiskPage,
  SystemAdminCompliancePage,
  SystemAdminRemediationPage,
  SystemAdminIamCommandCenterPage,
  SystemAdminRoleManagementPage,
  SystemAdminPermissionCatalogPage,
  SystemAdminRoleHierarchyPage,
  SystemAdminRolePermissionMatrixPage,
  SystemAdminIdentityExplorerPage,
  SystemAdminEffectivePermissionsPage,
  SystemAdminAccessAssignmentsM53Page,
  SystemAdminPolicyGovernancePage,
  SystemAdminApprovalInboxPage,
  SystemAdminSecurityIncidentsPage,
  SystemAdminSecurityProtectionPage,
  SystemAdminSecurityTenantPage,
  SystemAdminSecuritySupplyChainPage,
  SystemAdminSecurityAuditPage,
  SystemAdminSecurityPrivacyPage,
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
  SystemAdminNotificationsPage,
  SystemAdminAlertsPage,
  SystemAdminDeliveriesPage,
  SystemAdminBroadcastPage,
  SystemAdminTemplatesPage,
  SystemAdminChannelsPage,
  SystemAdminNotificationAnalyticsPage,
  SystemAdminSupportPage,
  SystemAdminSupportCommandCenterPage,
  SystemAdminSupportTicketsPage,
  SystemAdminSupportTriagePage,
  SystemAdminSupportEscalationsPage,
  SystemAdminSupportSlaPage,
  SystemAdminSupportTeamsPage,
  SystemAdminSupportKnowledgePage,
  SystemAdminSupportCopilotPage,
  SystemAdminSupportAuditPage,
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
  SupportAgentWorkspacePage,
  SupportTeamLeadDashboardPage,
  SupportManagerDashboardPage,
  SupportAdminDashboardPage,
  TechnicalSupportDashboardPage,
  BillingSupportDashboardPage,
  TrustSafetyDashboardPage,
  EscalationManagerDashboardPage,
  CustomerSuccessDashboardPage,
  SupportQualityAuditorDashboardPage,
  SupportSpecialistDashboardPage,
  SupportLeadDashboardPage,
  SupportAuditorDashboardPage,
  SupportModulePage,
  SupportModulesDirectoryPage,
  SUPPORT_MODULES_LIST,
} from '../features/roles';
import { CompanyAccessGovernancePage } from '../features/roles/company-roles/common/pages/CompanyAccessGovernancePage';
import { CompanyCustomRolesPage } from '../features/roles/company-roles/common/pages/CompanyCustomRolesPage';
import { CompanyOrgGovernancePage } from '../features/roles/company-roles/common/pages/CompanyOrgGovernancePage';
import { CompanyNotificationsPage } from '../features/roles/company-roles/common/pages/CompanyNotificationsPage';
import {
  OwnerDashboardPage,
  OwnerAnalyticsPage,
  OwnerRecruitmentPage,
  OwnerOrganizationPage,
  OwnerOrgProfilePage,
  OwnerSupportPage,
  OwnerBillingPage,
  OwnerReferralFinancePage,
} from '../features/roles/company-roles/company-owner';
import { SystemAdminEnterprisePipelinePage } from '../features/roles/system-roles/common/pages/pipeline/SystemAdminEnterprisePipelinePage';
import { UserEnterprisePipelinePage } from '../features/roles/users/candidate/pages/UserEnterprisePipelinePage';
import { CompanyAdminWorkspacePage, CompanyAdminView } from '../features/roles/company-roles/company-admin';
import { HiringManagerWorkspacePage, HiringManagerView } from '../features/roles/company-roles/hiring-manager';
import { InterviewerWorkspacePage, InterviewerView } from '../features/roles/company-roles/interviewer';
import { RecruiterWorkspacePage, RecruiterView } from '../features/roles/company-roles/recruiter';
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
      <Route path="/auth/authenticators" element={<main className="mx-auto max-w-xl p-6"><AuthenticatorManagementPanel /></main>} />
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
      <Route path="/invitation" element={<InvitationAcceptancePage />} />
      <Route path="/invitation/" element={<InvitationAcceptancePage />} />
      <Route path="/invitation.html" element={<InvitationAcceptancePage />} />
      <Route path="/auth/invitation" element={<InvitationAcceptancePage />} />
      <Route path="/auth/invitation/" element={<InvitationAcceptancePage />} />
      <Route path="/auth/invitation.html" element={<InvitationAcceptancePage />} />
      <Route path="/auth/invitation/index.html" element={<InvitationAcceptancePage />} />
      <Route path="/auth/invitation-expired" element={<InvitationExpiredPage />} />
      <Route path="/auth/invitation-expired/" element={<InvitationExpiredPage />} />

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
      <Route path="/app/onboarding/role-activation" element={<RoleActivationPage />} />
      <Route path="/app/onboarding/role-activation.html" element={<RoleActivationPage />} />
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
      <Route path="/system-admin/profile" element={<SystemAdminProfilePage />} />
      <Route path="/system-admin/profile/" element={<SystemAdminProfilePage />} />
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
      <Route path="/system-admin/subscriptions/contracts" element={<SystemAdminEnterpriseContractsPage />} />
      <Route path="/system-admin/subscriptions/contracts/" element={<SystemAdminEnterpriseContractsPage />} />
      <Route path="/system-admin/subscriptions/exceptions" element={<SystemAdminSubscriptionExceptionsPage />} />
      <Route path="/system-admin/subscriptions/exceptions/" element={<SystemAdminSubscriptionExceptionsPage />} />
      <Route path="/system-admin/subscriptions/publishing" element={<SystemAdminPlanPublishingPage />} />
      <Route path="/system-admin/subscriptions/publishing/" element={<SystemAdminPlanPublishingPage />} />
      <Route path="/system-admin/billing" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/overview" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/overview/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/system-admin/billing/revenue-analytics" element={<SystemAdminRevenueAnalyticsPage />} />
      <Route path="/system-admin/billing/revenue-analytics/" element={<SystemAdminRevenueAnalyticsPage />} />
      <Route path="/system-admin/billing/operations" element={<SystemAdminBillingOperationsPage />} />
      <Route path="/system-admin/billing/operations/" element={<SystemAdminBillingOperationsPage />} />
      <Route path="/system-admin/billing/tax" element={<SystemAdminTaxEnginePage />} />
      <Route path="/system-admin/billing/tax/" element={<SystemAdminTaxEnginePage />} />
      <Route path="/system-admin/billing/ledger" element={<SystemAdminFinancialLedgerPage />} />
      <Route path="/system-admin/billing/ledger/" element={<SystemAdminFinancialLedgerPage />} />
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
      {/* Super Admin Integrations Suite */}
      <Route path="/super-admin/integrations" element={<SystemAdminIntegrationsHubPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/" element={<SystemAdminIntegrationsHubPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/catalog" element={<SystemAdminIntegrationCatalogPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/catalog/" element={<SystemAdminIntegrationCatalogPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/webhooks" element={<SystemAdminIntegrationWebhooksPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/webhooks/" element={<SystemAdminIntegrationWebhooksPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/health" element={<SystemAdminIntegrationHealthPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/health/" element={<SystemAdminIntegrationHealthPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/logs" element={<SystemAdminIntegrationLogsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/logs/" element={<SystemAdminIntegrationLogsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/governance" element={<SystemAdminIntegrationGovernancePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/governance/" element={<SystemAdminIntegrationGovernancePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/environments" element={<SystemAdminIntegrationEnvironmentsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/environments/" element={<SystemAdminIntegrationEnvironmentsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/alerts" element={<SystemAdminIntegrationAlertsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/alerts/" element={<SystemAdminIntegrationAlertsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/analytics" element={<SystemAdminIntegrationAnalyticsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/analytics/" element={<SystemAdminIntegrationAnalyticsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/readiness" element={<SystemAdminIntegrationReadinessPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/readiness/" element={<SystemAdminIntegrationReadinessPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/docs" element={<SystemAdminIntegrationDocsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/integrations/docs/" element={<SystemAdminIntegrationDocsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/system-admin/security" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/system-admin/security/" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/system-admin/security/posture" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/system-admin/security/posture/" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/system-admin/security/iam" element={<SystemAdminSecurityIamPage />} />
      <Route path="/system-admin/security/iam/" element={<SystemAdminSecurityIamPage />} />
      <Route path="/system-admin/security/iam-foundation" element={<SystemAdminIamFoundationPage />} />
      <Route path="/system-admin/security/iam-foundation/" element={<SystemAdminIamFoundationPage />} />
      <Route path="/system-admin/security/iam-inventory" element={<SystemAdminIamInventoryPage />} />
      <Route path="/system-admin/security/iam-inventory/" element={<SystemAdminIamInventoryPage />} />
      <Route path="/system-admin/security/verification-foundation" element={<SystemAdminVerificationFoundationPage />} />
      <Route path="/system-admin/security/verification-foundation/" element={<SystemAdminVerificationFoundationPage />} />
      <Route path="/system-admin/security/iam-contracts" element={<SystemAdminIamContractsPage />} />
      <Route path="/system-admin/security/iam-contracts/" element={<SystemAdminIamContractsPage />} />
      <Route path="/system-admin/security/readiness" element={<SystemAdminSecurityReadinessPage />} />
      <Route path="/system-admin/security/readiness/" element={<SystemAdminSecurityReadinessPage />} />
      <Route path="/system-admin/security/canonical-identity" element={<SystemAdminCanonicalIdentityPage />} />
      <Route path="/system-admin/security/canonical-identity/" element={<SystemAdminCanonicalIdentityPage />} />
      <Route path="/system-admin/security/jwt-governance" element={<SystemAdminJwtGovernancePage />} />
      <Route path="/system-admin/security/jwt-governance/" element={<SystemAdminJwtGovernancePage />} />
      <Route path="/system-admin/security/session-governance" element={<SystemAdminSessionGovernancePage />} />
      <Route path="/system-admin/security/session-governance/" element={<SystemAdminSessionGovernancePage />} />
      <Route path="/system-admin/security/machine-identity-governance" element={<SystemAdminMachineIdentityGovernancePage />} />
      <Route path="/system-admin/security/machine-identity-governance/" element={<SystemAdminMachineIdentityGovernancePage />} />
      <Route path="/system-admin/security/identity-lifecycle-governance" element={<SystemAdminIdentityLifecycleGovernancePage />} />
      <Route path="/system-admin/security/identity-lifecycle-governance/" element={<SystemAdminIdentityLifecycleGovernancePage />} />
      <Route path="/system-admin/security/role-registry" element={<SystemAdminRoleRegistryPage />} />
      <Route path="/system-admin/security/role-registry/" element={<SystemAdminRoleRegistryPage />} />
      <Route path="/system-admin/security/administrative-roles" element={<SystemAdminAdministrativeRolesPage />} />
      <Route path="/system-admin/security/administrative-roles/" element={<SystemAdminAdministrativeRolesPage />} />
      <Route path="/system-admin/security/tenant-roles" element={<SystemAdminTenantRolesPage />} />
      <Route path="/system-admin/security/tenant-roles/" element={<SystemAdminTenantRolesPage />} />
      <Route path="/system-admin/security/domain-roles" element={<SystemAdminDomainRolesPage />} />
      <Route path="/system-admin/security/domain-roles/" element={<SystemAdminDomainRolesPage />} />
      <Route path="/system-admin/security/custom-roles" element={<SystemAdminCustomRolesPage />} />
      <Route path="/system-admin/security/custom-roles/" element={<SystemAdminCustomRolesPage />} />
      <Route path="/system-admin/security/permissions" element={<SystemAdminPermissionsRegistryPage />} />
      <Route path="/system-admin/security/permissions/" element={<SystemAdminPermissionsRegistryPage />} />
      <Route path="/system-admin/security/role-permissions" element={<SystemAdminRolePermissionsPage />} />
      <Route path="/system-admin/security/role-permissions/" element={<SystemAdminRolePermissionsPage />} />
      <Route path="/system-admin/security/access-assignments" element={<SystemAdminAccessAssignmentsPage />} />
      <Route path="/system-admin/security/access-assignments/" element={<SystemAdminAccessAssignmentsPage />} />
      <Route path="/system-admin/security/temporal-access" element={<SystemAdminTemporalAccessPage />} />
      <Route path="/system-admin/security/temporal-access/" element={<SystemAdminTemporalAccessPage />} />
      <Route path="/security-admin/temporal-access" element={<SystemAdminTemporalAccessPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/temporal-access" element={<SystemAdminTemporalAccessPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/temporal-access" element={<SystemAdminTemporalAccessPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/privileged-access" element={<SystemAdminPrivilegedAccessPage />} />
      <Route path="/system-admin/security/privileged-access/" element={<SystemAdminPrivilegedAccessPage />} />
      <Route path="/security-admin/privileged-access" element={<SystemAdminPrivilegedAccessPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/privileged-access" element={<SystemAdminPrivilegedAccessPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/privileged-access" element={<SystemAdminPrivilegedAccessPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/sod-governance" element={<SystemAdminSodGovernancePage />} />
      <Route path="/system-admin/security/sod-governance/" element={<SystemAdminSodGovernancePage />} />
      <Route path="/security-admin/sod-governance" element={<SystemAdminSodGovernancePage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/sod-governance" element={<SystemAdminSodGovernancePage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/sod-governance" element={<SystemAdminSodGovernancePage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/jml-lifecycle" element={<SystemAdminJmlLifecyclePage />} />
      <Route path="/system-admin/security/jml-lifecycle/" element={<SystemAdminJmlLifecyclePage />} />
      <Route path="/security-admin/jml-lifecycle" element={<SystemAdminJmlLifecyclePage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/jml-lifecycle" element={<SystemAdminJmlLifecyclePage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/jml-lifecycle" element={<SystemAdminJmlLifecyclePage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/access-certification" element={<SystemAdminCertificationPage />} />
      <Route path="/system-admin/security/access-certification/" element={<SystemAdminCertificationPage />} />
      <Route path="/security-admin/access-certification" element={<SystemAdminCertificationPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/access-certification" element={<SystemAdminCertificationPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/access-certification" element={<SystemAdminCertificationPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/access-risk" element={<SystemAdminAccessRiskPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/security-admin/access-risk" element={<SystemAdminAccessRiskPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/access-risk" element={<SystemAdminAccessRiskPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/access-risk" element={<SystemAdminAccessRiskPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/compliance-governance" element={<SystemAdminCompliancePage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/security-admin/compliance-governance" element={<SystemAdminCompliancePage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/compliance-governance" element={<SystemAdminCompliancePage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/compliance-governance" element={<SystemAdminCompliancePage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/remediation-governance" element={<SystemAdminRemediationPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/security-admin/remediation-governance" element={<SystemAdminRemediationPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/remediation-governance" element={<SystemAdminRemediationPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/remediation-governance" element={<SystemAdminRemediationPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/iam-command-center" element={<SystemAdminIamCommandCenterPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin" element={<SystemAdminDashboardPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/" element={<SystemAdminDashboardPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing" element={<SystemAdminBillingOverviewPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/revenue-analytics" element={<SystemAdminRevenueAnalyticsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/operations" element={<SystemAdminBillingOperationsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/invoices" element={<SystemAdminInvoicesPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/transactions" element={<SystemAdminTransactionsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/dunning" element={<SystemAdminDunningPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/gateways" element={<SystemAdminGatewaysPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/coupons" element={<SystemAdminCouponsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/tax" element={<SystemAdminTaxEnginePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/ledger" element={<SystemAdminFinancialLedgerPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/reconciliation" element={<SystemAdminReconciliationPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/billing/settings" element={<SystemAdminBillingSettingsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions" element={<SystemAdminSubscriptionsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/plans" element={<SystemAdminPlansPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/plan-builder" element={<SystemAdminPlanBuilderPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/catalog" element={<SystemAdminCatalogPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/quotas" element={<SystemAdminTenantQuotasPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/overrides" element={<SystemAdminCompanyOverridesPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/contracts" element={<SystemAdminEnterpriseContractsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/exceptions" element={<SystemAdminSubscriptionExceptionsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/subscriptions/publishing" element={<SystemAdminPlanPublishingPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/iam-command-center" element={<SystemAdminIamCommandCenterPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/iam-command-center" element={<SystemAdminIamCommandCenterPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/iam-command-center" element={<SystemAdminIamCommandCenterPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/iam-command-center" element={<SystemAdminIamCommandCenterPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/role-management" element={<SystemAdminRoleManagementPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/role-management" element={<SystemAdminRoleManagementPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/role-management" element={<SystemAdminRoleManagementPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/role-management" element={<SystemAdminRoleManagementPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/role-management" element={<SystemAdminRoleManagementPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/permission-catalog" element={<SystemAdminPermissionCatalogPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/permission-catalog" element={<SystemAdminPermissionCatalogPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/permission-catalog" element={<SystemAdminPermissionCatalogPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/permission-catalog" element={<SystemAdminPermissionCatalogPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/permission-catalog" element={<SystemAdminPermissionCatalogPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/role-hierarchy" element={<SystemAdminRoleHierarchyPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/role-hierarchy" element={<SystemAdminRoleHierarchyPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/role-hierarchy" element={<SystemAdminRoleHierarchyPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/role-hierarchy" element={<SystemAdminRoleHierarchyPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/role-hierarchy" element={<SystemAdminRoleHierarchyPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/role-permission-matrix" element={<SystemAdminRolePermissionMatrixPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/role-permission-matrix" element={<SystemAdminRolePermissionMatrixPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/role-permission-matrix" element={<SystemAdminRolePermissionMatrixPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/role-permission-matrix" element={<SystemAdminRolePermissionMatrixPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/role-permission-matrix" element={<SystemAdminRolePermissionMatrixPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/identity-explorer" element={<SystemAdminIdentityExplorerPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/identity-explorer" element={<SystemAdminIdentityExplorerPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/identity-explorer" element={<SystemAdminIdentityExplorerPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/identity-explorer" element={<SystemAdminIdentityExplorerPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/identity-explorer" element={<SystemAdminIdentityExplorerPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/effective-permissions" element={<SystemAdminEffectivePermissionsPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/effective-permissions" element={<SystemAdminEffectivePermissionsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/effective-permissions" element={<SystemAdminEffectivePermissionsPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/effective-permissions" element={<SystemAdminEffectivePermissionsPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/effective-permissions" element={<SystemAdminEffectivePermissionsPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/access-governance" element={<SystemAdminAccessAssignmentsM53Page activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/access-governance" element={<SystemAdminAccessAssignmentsM53Page activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/access-governance" element={<SystemAdminAccessAssignmentsM53Page activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/access-governance" element={<SystemAdminAccessAssignmentsM53Page activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/access-governance" element={<SystemAdminAccessAssignmentsM53Page activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/company-owner/access-governance" element={<CompanyAccessGovernancePage activeRole="COMPANY_OWNER" />} />
      <Route path="/company-owner/custom-roles" element={<CompanyCustomRolesPage activeRole="COMPANY_OWNER" />} />
      <Route path="/company-owner/org-governance" element={<CompanyOrgGovernancePage activeRole="COMPANY_OWNER" />} />

      {/* Company Owner React Workspace Routes */}
      {['/company', '/app/company', '/company-owner', '/app/company-owner', '/company-owner/dashboard', '/app/company-owner/dashboard', '/app/company-owner/dashboard/dashboard.html'].map((p) => (
        <Route key={p} path={p} element={<OwnerDashboardPage />} />
      ))}
      {['/company-owner/analytics', '/app/company-owner/analytics'].map((p) => (
        <Route key={p} path={p} element={<OwnerAnalyticsPage mode="analytics" />} />
      ))}
      {['/company-owner/intelligence', '/app/company-owner/intelligence'].map((p) => (
        <Route key={p} path={p} element={<OwnerAnalyticsPage mode="intelligence" />} />
      ))}
      {['/company-owner/recruitment/jobs', '/app/company-owner/recruitment/jobs', '/app/company-owner/jobs'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="jobs" />} />
      ))}
      {['/company-owner/recruitment/applications', '/app/company-owner/recruitment/applications', '/app/company-owner/applications'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="applications" />} />
      ))}
      {['/company-owner/recruitment/pipeline', '/app/company-owner/recruitment/pipeline', '/app/company-owner/pipeline'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="pipeline" />} />
      ))}
      {['/company-owner/recruitment/interviews', '/app/company-owner/recruitment/interviews', '/app/company-owner/interviews'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="interviews" />} />
      ))}
      {['/company-owner/calendar', '/app/company-owner/calendar'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="calendar" />} />
      ))}
      {['/company-owner/recruitment/candidates', '/app/company-owner/recruitment/candidates', '/app/company-owner/candidates'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="candidates" />} />
      ))}
      {['/company-owner/recruitment/talent-pool', '/app/company-owner/recruitment/talent-pool', '/app/company-owner/talent-pool'].map((p) => (
        <Route key={p} path={p} element={<OwnerRecruitmentPage view="talent-pool" />} />
      ))}
      {['/company-owner/organization/team-invitations', '/app/company-owner/organization/team-invitations', '/app/company-owner/organization/team-invitations/team-invitations.html', '/app/company-owner/team-invitations'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrganizationPage view="team" />} />
      ))}
      {['/company-owner/organization/departments', '/app/company-owner/organization/departments', '/app/company-owner/departments'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrganizationPage view="departments" />} />
      ))}
      {['/company-owner/organization/roles-permissions', '/app/company-owner/organization/roles-permissions', '/app/company-owner/roles-permissions'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrganizationPage view="roles" />} />
      ))}
      {['/company-owner/organization/company-profile', '/app/company-owner/organization/company-profile', '/app/company-owner/company-profile'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrgProfilePage view="company-profile" />} />
      ))}
      {['/company-owner/profile', '/app/company-owner/profile'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrgProfilePage view="profile" />} />
      ))}
      {['/company-owner/settings', '/app/company-owner/settings'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrgProfilePage view="settings" />} />
      ))}
      {['/company-owner/security', '/app/company-owner/security'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrgProfilePage view="security" />} />
      ))}
      {['/company-owner/audit-logs', '/app/company-owner/audit-logs'].map((p) => (
        <Route key={p} path={p} element={<OwnerOrgProfilePage view="audit-logs" />} />
      ))}
      {['/company-owner/tickets', '/app/company-owner/tickets'].map((p) => (
        <Route key={p} path={p} element={<OwnerSupportPage view="tickets" />} />
      ))}
      {['/company-owner/integrations', '/app/company-owner/integrations'].map((p) => (
        <Route key={p} path={p} element={<OwnerSupportPage view="integrations" />} />
      ))}
      {['/company-owner/notifications', '/app/company-owner/notifications', '/company-admin/notifications', '/app/company-admin/notifications'].map((p) => (
        <Route key={p} path={p} element={<CompanyNotificationsPage />} />
      ))}
      {['/company-owner/business/subscription-billing', '/app/company-owner/business/subscription-billing', '/app/company-owner/subscription-billing'].map((p) => (
        <Route key={p} path={p} element={<OwnerBillingPage view="subscription-billing" />} />
      ))}
      {['/company-owner/business/usage-limits', '/app/company-owner/business/usage-limits', '/app/company-owner/usage-limits'].map((p) => (
        <Route key={p} path={p} element={<OwnerBillingPage view="usage-limits" />} />
      ))}
      {['/company-owner/business/invoices', '/app/company-owner/business/invoices', '/app/company-owner/invoices'].map((p) => (
        <Route key={p} path={p} element={<OwnerBillingPage view="invoices" />} />
      ))}
      {['/company-owner/business/tax-compliance', '/app/company-owner/business/tax-compliance', '/app/company-owner/tax-compliance'].map((p) => (
        <Route key={p} path={p} element={<OwnerBillingPage view="tax-compliance" />} />
      ))}
      {['/company-owner/business/ledger', '/app/company-owner/business/ledger', '/app/company-owner/ledger'].map((p) => (
        <Route key={p} path={p} element={<OwnerBillingPage view="ledger" />} />
      ))}
      {['/company-owner/business/bounty-policies', '/app/company-owner/business/bounty-policies', '/app/company-owner/bounty-policies'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="bounty-policies" />} />
      ))}
      {['/company-owner/business/campaign-budget', '/app/company-owner/business/campaign-budget', '/app/company-owner/campaign-budget'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="campaign-budget" />} />
      ))}
      {['/company-owner/business/budget-reconciliation', '/app/company-owner/business/budget-reconciliation', '/app/company-owner/budget-reconciliation'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="budget-reconciliation" />} />
      ))}
      {['/company-owner/business/campaign-recovery', '/app/company-owner/business/campaign-recovery', '/app/company-owner/campaign-recovery'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="campaign-recovery" />} />
      ))}
      {['/company-owner/business/contracts', '/app/company-owner/business/contracts', '/app/company-owner/contracts'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="contracts" />} />
      ))}
      {['/company-owner/business/exceptions', '/app/company-owner/business/exceptions', '/app/company-owner/exceptions'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="exceptions" />} />
      ))}
      {['/company-owner/business/referral-funding', '/app/company-owner/business/referral-funding', '/app/company-owner/referral-funding'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="referral-funding" />} />
      ))}
      {['/company-owner/business/reward-distribution', '/app/company-owner/business/reward-distribution', '/app/company-owner/reward-distribution'].map((p) => (
        <Route key={p} path={p} element={<OwnerReferralFinancePage view="reward-distribution" />} />
      ))}
      <Route path="/company-admin/access-governance" element={<CompanyAccessGovernancePage activeRole="COMPANY_ADMIN" />} />
      <Route path="/app/company-admin/access-governance" element={<CompanyAccessGovernancePage activeRole="COMPANY_ADMIN" />} />
      <Route path="/company-admin/custom-roles" element={<CompanyCustomRolesPage activeRole="COMPANY_ADMIN" />} />
      <Route path="/app/company-admin/custom-roles" element={<CompanyCustomRolesPage activeRole="COMPANY_ADMIN" />} />
      <Route path="/company-admin/org-governance" element={<CompanyOrgGovernancePage activeRole="COMPANY_ADMIN" />} />
      <Route path="/app/company-admin/org-governance" element={<CompanyOrgGovernancePage activeRole="COMPANY_ADMIN" />} />
      {(['dashboard', 'jobs', 'applications', 'pipeline', 'interviews', 'calendar', 'team', 'audit', 'intelligence', 'reports', 'profile', 'settings'] as CompanyAdminView[]).flatMap((v) => [
        <Route key={`ca-${v}`} path={`/company-admin/${v}`} element={<CompanyAdminWorkspacePage view={v} />} />,
        <Route key={`ca-app-${v}`} path={`/app/company-admin/${v}`} element={<CompanyAdminWorkspacePage view={v} />} />,
        <Route key={`ca-app-idx-${v}`} path={`/app/company-admin/${v}/index.html`} element={<CompanyAdminWorkspacePage view={v} />} />,
      ])}
      <Route path="/app/company-admin" element={<CompanyAdminWorkspacePage view="dashboard" />} />
      <Route path="/app/company-admin/index.html" element={<CompanyAdminWorkspacePage view="dashboard" />} />

      {(['dashboard', 'jobs', 'pipeline', 'candidates', 'decisions', 'interviews', 'calendar', 'reports', 'notifications', 'support', 'profile', 'settings'] as HiringManagerView[]).flatMap((v) => [
        <Route key={`hm-${v}`} path={`/hiring-manager/${v}`} element={<HiringManagerWorkspacePage view={v} />} />,
        <Route key={`hm-app-${v}`} path={`/app/hiring-manager/${v}`} element={<HiringManagerWorkspacePage view={v} />} />,
        <Route key={`hm-app-idx-${v}`} path={`/app/hiring-manager/${v}/index.html`} element={<HiringManagerWorkspacePage view={v} />} />,
      ])}
      <Route path="/app/hiring-manager" element={<HiringManagerWorkspacePage view="dashboard" />} />

      {(['dashboard', 'interviews', 'interview-details', 'calendar', 'pipeline', 'evaluations', 'evaluation-form', 'candidates', 'candidate-profile', 'notifications', 'profile', 'settings'] as InterviewerView[]).flatMap((v) => [
        <Route key={`iv-${v}`} path={`/interviewer/${v}`} element={<InterviewerWorkspacePage view={v} />} />,
        <Route key={`iv-app-${v}`} path={`/app/interviewer/${v}`} element={<InterviewerWorkspacePage view={v} />} />,
        <Route key={`iv-app-idx-${v}`} path={`/app/interviewer/${v}/index.html`} element={<InterviewerWorkspacePage view={v} />} />,
      ])}
      <Route path="/app/interviewer" element={<InterviewerWorkspacePage view="dashboard" />} />

      {(['dashboard', 'jobs', 'job-details', 'applications', 'application-details', 'pipeline', 'candidates', 'candidate-profile', 'talent-pools', 'screening', 'interviews', 'interview-details', 'interview-scheduling', 'calendar', 'feedback', 'decisions', 'offers', 'offer-details', 'calibration', 'communications', 'referrals', 'tasks', 'workflows', 'analytics', 'notifications', 'profile', 'settings'] as RecruiterView[]).flatMap((v) => [
        <Route key={`rc-${v}`} path={`/recruiter/${v}`} element={<RecruiterWorkspacePage view={v} />} />,
        <Route key={`rc-app-${v}`} path={`/app/recruiter/${v}`} element={<RecruiterWorkspacePage view={v} />} />,
        <Route key={`rc-app-idx-${v}`} path={`/app/recruiter/${v}/index.html`} element={<RecruiterWorkspacePage view={v} />} />,
      ])}
      <Route path="/app/recruiter" element={<RecruiterWorkspacePage view="dashboard" />} />
      <Route path="/system-admin/security/company-governance" element={<CompanyAccessGovernancePage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/company-governance" element={<CompanyAccessGovernancePage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/company-governance" element={<CompanyAccessGovernancePage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/company-governance" element={<CompanyAccessGovernancePage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/company-governance" element={<CompanyAccessGovernancePage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/policy-governance" element={<SystemAdminPolicyGovernancePage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/policy-governance" element={<SystemAdminPolicyGovernancePage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/policy-governance" element={<SystemAdminPolicyGovernancePage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/policy-governance" element={<SystemAdminPolicyGovernancePage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/policy-governance" element={<SystemAdminPolicyGovernancePage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/approval-inbox" element={<SystemAdminApprovalInboxPage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/approval-inbox" element={<SystemAdminApprovalInboxPage activeRole="SUPER_ADMIN" />} />
      <Route path="/security-admin/approval-inbox" element={<SystemAdminApprovalInboxPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/approval-inbox" element={<SystemAdminApprovalInboxPage activeRole="AUDIT_ADMIN" />} />
      <Route path="/compliance-admin/approval-inbox" element={<SystemAdminApprovalInboxPage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/system-admin/security/distributed-enforcement" element={<SystemAdminDistributedEnforcementPage />} />
      <Route path="/system-admin/security/distributed-enforcement/" element={<SystemAdminDistributedEnforcementPage />} />
      <Route path="/system-admin/security/domain-adapters" element={<SystemAdminDistributedEnforcementPage initialTab="adapters" />} />
      <Route path="/system-admin/security/policy-distribution" element={<SystemAdminDistributedEnforcementPage initialTab="distribution" />} />
      <Route path="/system-admin/security/decision-parity" element={<SystemAdminDistributedEnforcementPage initialTab="parity" />} />
      <Route path="/system-admin/security/discrepancies" element={<SystemAdminDistributedEnforcementPage initialTab="discrepancies" />} />
      <Route path="/system-admin/security/phase-08-readiness" element={<SystemAdminDistributedEnforcementPage initialTab="readiness" />} />
      <Route path="/security-admin/enforcement" element={<SystemAdminDistributedEnforcementPage activeRole="SECURITY_ADMIN" />} />
      <Route path="/audit-admin/enforcement" element={<SystemAdminDistributedEnforcementPage activeRole="AUDIT_ADMIN" initialTab="parity" />} />
      <Route path="/compliance-admin/enforcement" element={<SystemAdminDistributedEnforcementPage activeRole="COMPLIANCE_ADMIN" initialTab="readiness" />} />
      <Route path="/system-admin/security/incidents" element={<SystemAdminSecurityIncidentsPage />} />
      <Route path="/system-admin/security/incidents/" element={<SystemAdminSecurityIncidentsPage />} />
      <Route path="/system-admin/security/encryption" element={<SystemAdminSecurityProtectionPage />} />
      <Route path="/system-admin/security/encryption/" element={<SystemAdminSecurityProtectionPage />} />
      <Route path="/system-admin/security/tenant-isolation" element={<SystemAdminSecurityTenantPage />} />
      <Route path="/system-admin/security/tenant-isolation/" element={<SystemAdminSecurityTenantPage />} />
      <Route path="/system-admin/security/supply-chain" element={<SystemAdminSecuritySupplyChainPage />} />
      <Route path="/system-admin/security/supply-chain/" element={<SystemAdminSecuritySupplyChainPage />} />
      <Route path="/system-admin/security/audit" element={<SystemAdminSecurityAuditPage />} />
      <Route path="/system-admin/security/audit/" element={<SystemAdminSecurityAuditPage />} />
      <Route path="/system-admin/security/privacy" element={<SystemAdminSecurityPrivacyPage />} />
      <Route path="/system-admin/security/privacy/" element={<SystemAdminSecurityPrivacyPage />} />
      <Route path="/system-admin/compliance" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/compliance/" element={<SystemAdminDashboardPage />} />
      <Route path="/system-admin/audit-logs" element={<SystemAdminAuditLogsPage />} />
      <Route path="/system-admin/audit-logs/" element={<SystemAdminAuditLogsPage />} />
      <Route path="/system-admin/audit-logs/:id" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/system-admin/audit-logs/:id/" element={<SystemAdminAuditLogDetailsPage />} />
      {/* System Admin Notifications Suite */}
      <Route path="/system-admin/notifications" element={<SystemAdminNotificationsPage />} />
      <Route path="/system-admin/notifications/" element={<SystemAdminNotificationsPage />} />
      <Route path="/system-admin/notifications/alerts" element={<SystemAdminAlertsPage />} />
      <Route path="/system-admin/notifications/alerts/" element={<SystemAdminAlertsPage />} />
      <Route path="/system-admin/notifications/deliveries" element={<SystemAdminDeliveriesPage />} />
      <Route path="/system-admin/notifications/deliveries/" element={<SystemAdminDeliveriesPage />} />
      <Route path="/system-admin/notifications/broadcast" element={<SystemAdminBroadcastPage />} />
      <Route path="/system-admin/notifications/broadcast/" element={<SystemAdminBroadcastPage />} />
      <Route path="/system-admin/notifications/templates" element={<SystemAdminTemplatesPage />} />
      <Route path="/system-admin/notifications/templates/" element={<SystemAdminTemplatesPage />} />
      <Route path="/system-admin/notifications/channels" element={<SystemAdminChannelsPage />} />
      <Route path="/system-admin/notifications/channels/" element={<SystemAdminChannelsPage />} />
      <Route path="/system-admin/notifications/analytics" element={<SystemAdminNotificationAnalyticsPage />} />
      <Route path="/system-admin/notifications/analytics/" element={<SystemAdminNotificationAnalyticsPage />} />
      {/* Enterprise System Admin Support Suite (MNC Grade) */}
      <Route path="/system-admin/support" element={<SystemAdminSupportPage />} />
      <Route path="/system-admin/support/" element={<SystemAdminSupportPage />} />
      <Route path="/system-admin/support/command-center" element={<SystemAdminSupportCommandCenterPage />} />
      <Route path="/system-admin/support/command-center/" element={<SystemAdminSupportCommandCenterPage />} />
      <Route path="/system-admin/support/tickets" element={<SystemAdminSupportTicketsPage />} />
      <Route path="/system-admin/support/tickets/" element={<SystemAdminSupportTicketsPage />} />
      <Route path="/system-admin/support/triage" element={<SystemAdminSupportTriagePage />} />
      <Route path="/system-admin/support/triage/" element={<SystemAdminSupportTriagePage />} />
      <Route path="/system-admin/support/escalations" element={<SystemAdminSupportEscalationsPage />} />
      <Route path="/system-admin/support/escalations/" element={<SystemAdminSupportEscalationsPage />} />
      <Route path="/system-admin/support/sla" element={<SystemAdminSupportSlaPage />} />
      <Route path="/system-admin/support/sla/" element={<SystemAdminSupportSlaPage />} />
      <Route path="/system-admin/support/teams" element={<SystemAdminSupportTeamsPage />} />
      <Route path="/system-admin/support/teams/" element={<SystemAdminSupportTeamsPage />} />
      <Route path="/system-admin/support/knowledge" element={<SystemAdminSupportKnowledgePage />} />
      <Route path="/system-admin/support/knowledge/" element={<SystemAdminSupportKnowledgePage />} />
      <Route path="/system-admin/support/copilot" element={<SystemAdminSupportCopilotPage />} />
      <Route path="/system-admin/support/copilot/" element={<SystemAdminSupportCopilotPage />} />
      <Route path="/system-admin/support/audit" element={<SystemAdminSupportAuditPage />} />
      <Route path="/system-admin/support/audit/" element={<SystemAdminSupportAuditPage />} />
      {/* Super Admin Support Suite */}
      <Route path="/super-admin/support" element={<SystemAdminSupportPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/" element={<SystemAdminSupportPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/command-center" element={<SystemAdminSupportCommandCenterPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/command-center/" element={<SystemAdminSupportCommandCenterPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/tickets" element={<SystemAdminSupportTicketsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/tickets/" element={<SystemAdminSupportTicketsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/triage" element={<SystemAdminSupportTriagePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/triage/" element={<SystemAdminSupportTriagePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/escalations" element={<SystemAdminSupportEscalationsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/escalations/" element={<SystemAdminSupportEscalationsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/sla" element={<SystemAdminSupportSlaPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/sla/" element={<SystemAdminSupportSlaPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/teams" element={<SystemAdminSupportTeamsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/teams/" element={<SystemAdminSupportTeamsPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/knowledge" element={<SystemAdminSupportKnowledgePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/knowledge/" element={<SystemAdminSupportKnowledgePage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/copilot" element={<SystemAdminSupportCopilotPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/copilot/" element={<SystemAdminSupportCopilotPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/audit" element={<SystemAdminSupportAuditPage activeRole="SUPER_ADMIN" />} />
      <Route path="/super-admin/support/audit/" element={<SystemAdminSupportAuditPage activeRole="SUPER_ADMIN" />} />
      <Route path="/system-admin/features" element={<SystemAdminFeaturesRegistryPage />} />
      <Route path="/system-admin/features/" element={<SystemAdminFeaturesRegistryPage />} />
      <Route path="/system-admin/features/rollouts" element={<SystemAdminFeatureRolloutsPage />} />
      <Route path="/system-admin/features/rollouts/" element={<SystemAdminFeatureRolloutsPage />} />
      <Route path="/system-admin/features/targeting" element={<SystemAdminFeatureTargetingPage />} />
      <Route path="/system-admin/features/targeting/" element={<SystemAdminFeatureTargetingPage />} />
      <Route path="/system-admin/features/overrides" element={<SystemAdminFeatureOverridesPage />} />
      <Route path="/system-admin/features/overrides/" element={<SystemAdminFeatureOverridesPage />} />
      <Route path="/system-admin/features/environments" element={<SystemAdminFeatureEnvironmentsPage />} />
      <Route path="/system-admin/features/environments/" element={<SystemAdminFeatureEnvironmentsPage />} />
      <Route path="/system-admin/features/schedules" element={<SystemAdminFeatureSchedulesPage />} />
      <Route path="/system-admin/features/schedules/" element={<SystemAdminFeatureSchedulesPage />} />
      <Route path="/system-admin/features/dependencies" element={<SystemAdminFeatureDependenciesPage />} />
      <Route path="/system-admin/features/dependencies/" element={<SystemAdminFeatureDependenciesPage />} />
      <Route path="/system-admin/features/evaluator" element={<SystemAdminFeatureEvaluatorPage />} />
      <Route path="/system-admin/features/evaluator/" element={<SystemAdminFeatureEvaluatorPage />} />
      <Route path="/system-admin/features/audit" element={<SystemAdminFeatureAuditPage />} />
      <Route path="/system-admin/features/audit/" element={<SystemAdminFeatureAuditPage />} />
      <Route path="/system-admin/features/analytics" element={<SystemAdminFeatureAnalyticsPage />} />
      <Route path="/system-admin/features/analytics/" element={<SystemAdminFeatureAnalyticsPage />} />
      <Route path="/system-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/app/system-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/super-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="SUPER_ADMIN" />} />
      <Route path="/compliance-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="COMPLIANCE_ADMIN" />} />
      <Route path="/audit-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="AUDIT_ADMIN" />} />
      <Route path="/security-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="SECURITY_ADMIN" />} />
      <Route path="/support-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="SUPPORT_ADMIN" />} />
      <Route path="/support-agent/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="SUPPORT_AGENT" />} />
      <Route path="/billing-admin/pipeline" element={<SystemAdminEnterprisePipelinePage activeRole="BILLING_ADMIN" />} />
      <Route path="/pipeline" element={<UserEnterprisePipelinePage />} />
      <Route path="/app/pipeline" element={<UserEnterprisePipelinePage />} />
      <Route path="/user/pipeline" element={<UserEnterprisePipelinePage />} />
      <Route path="/app/user/pipeline" element={<UserEnterprisePipelinePage />} />
      <Route path="/candidate/pipeline" element={<UserEnterprisePipelinePage />} />
      <Route path="/app/candidate/pipeline" element={<UserEnterprisePipelinePage />} />
      <Route path="/system-admin/automations" element={<SystemAdminAutomationsDirectoryPage />} />
      <Route path="/system-admin/automations/" element={<SystemAdminAutomationsDirectoryPage />} />
      <Route path="/system-admin/automations/builder" element={<SystemAdminAutomationBuilderPage />} />
      <Route path="/system-admin/automations/builder/" element={<SystemAdminAutomationBuilderPage />} />
      <Route path="/system-admin/automations/executions" element={<SystemAdminAutomationExecutionsPage />} />
      <Route path="/system-admin/automations/executions/" element={<SystemAdminAutomationExecutionsPage />} />
      <Route path="/system-admin/automations/sandbox" element={<SystemAdminAutomationSandboxPage />} />
      <Route path="/system-admin/automations/sandbox/" element={<SystemAdminAutomationSandboxPage />} />
      <Route path="/system-admin/automations/emergency" element={<SystemAdminAutomationEmergencyPage />} />
      <Route path="/system-admin/automations/emergency/" element={<SystemAdminAutomationEmergencyPage />} />
      <Route path="/system-admin/automations/catalog" element={<SystemAdminAutomationCatalogPage />} />
      <Route path="/system-admin/automations/catalog/" element={<SystemAdminAutomationCatalogPage />} />
      <Route path="/system-admin/automations/investigations" element={<SystemAdminAutomationInvestigationsPage />} />
      <Route path="/system-admin/automations/investigations/" element={<SystemAdminAutomationInvestigationsPage />} />
      <Route path="/system-admin/automations/audit" element={<SystemAdminAutomationAuditPage />} />
      <Route path="/system-admin/automations/audit/" element={<SystemAdminAutomationAuditPage />} />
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
      <Route path="/app/system-admin/profile" element={<SystemAdminProfilePage />} />
      <Route path="/app/system-admin/profile/" element={<SystemAdminProfilePage />} />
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
      <Route path="/app/system-admin/subscriptions/contracts" element={<SystemAdminEnterpriseContractsPage />} />
      <Route path="/app/system-admin/subscriptions/contracts/" element={<SystemAdminEnterpriseContractsPage />} />
      <Route path="/app/system-admin/subscriptions/exceptions" element={<SystemAdminSubscriptionExceptionsPage />} />
      <Route path="/app/system-admin/subscriptions/exceptions/" element={<SystemAdminSubscriptionExceptionsPage />} />
      <Route path="/app/system-admin/subscriptions/publishing" element={<SystemAdminPlanPublishingPage />} />
      <Route path="/app/system-admin/subscriptions/publishing/" element={<SystemAdminPlanPublishingPage />} />
      <Route path="/app/system-admin/billing" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/overview" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/overview/" element={<SystemAdminBillingOverviewPage />} />
      <Route path="/app/system-admin/billing/revenue-analytics" element={<SystemAdminRevenueAnalyticsPage />} />
      <Route path="/app/system-admin/billing/revenue-analytics/" element={<SystemAdminRevenueAnalyticsPage />} />
      <Route path="/app/system-admin/billing/operations" element={<SystemAdminBillingOperationsPage />} />
      <Route path="/app/system-admin/billing/operations/" element={<SystemAdminBillingOperationsPage />} />
      <Route path="/app/system-admin/billing/tax" element={<SystemAdminTaxEnginePage />} />
      <Route path="/app/system-admin/billing/tax/" element={<SystemAdminTaxEnginePage />} />
      <Route path="/app/system-admin/billing/ledger" element={<SystemAdminFinancialLedgerPage />} />
      <Route path="/app/system-admin/billing/ledger/" element={<SystemAdminFinancialLedgerPage />} />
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
      <Route path="/app/system-admin/security" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/app/system-admin/security/" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/app/system-admin/security/posture" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/app/system-admin/security/posture/" element={<SystemAdminSecurityPosturePage />} />
      <Route path="/app/system-admin/security/iam" element={<SystemAdminSecurityIamPage />} />
      <Route path="/app/system-admin/security/iam/" element={<SystemAdminSecurityIamPage />} />
      <Route path="/app/system-admin/security/permissions" element={<SystemAdminPermissionsRegistryPage />} />
      <Route path="/app/system-admin/security/role-permissions" element={<SystemAdminRolePermissionsPage />} />
      <Route path="/app/system-admin/security/access-assignments" element={<SystemAdminAccessAssignmentsPage />} />
      <Route path="/app/system-admin/security/temporal-access" element={<SystemAdminTemporalAccessPage />} />
      <Route path="/app/system-admin/security/privileged-access" element={<SystemAdminPrivilegedAccessPage />} />
      <Route path="/app/system-admin/security/sod-governance" element={<SystemAdminSodGovernancePage />} />
      <Route path="/app/system-admin/security/jml-lifecycle" element={<SystemAdminJmlLifecyclePage />} />
      <Route path="/app/system-admin/security/access-certification" element={<SystemAdminCertificationPage />} />
      <Route path="/app/system-admin/security/access-risk" element={<SystemAdminAccessRiskPage />} />
      <Route path="/app/system-admin/security/compliance-governance" element={<SystemAdminCompliancePage />} />
      <Route path="/app/system-admin/security/remediation-governance" element={<SystemAdminRemediationPage />} />
      <Route path="/app/system-admin/security/iam-command-center" element={<SystemAdminIamCommandCenterPage />} />
      <Route path="/app/system-admin/security/role-management" element={<SystemAdminRoleManagementPage />} />
      <Route path="/app/system-admin/security/permission-catalog" element={<SystemAdminPermissionCatalogPage />} />
      <Route path="/app/system-admin/security/role-hierarchy" element={<SystemAdminRoleHierarchyPage />} />
      <Route path="/app/system-admin/security/role-permission-matrix" element={<SystemAdminRolePermissionMatrixPage />} />
      <Route path="/app/system-admin/security/identity-explorer" element={<SystemAdminIdentityExplorerPage />} />
      <Route path="/app/system-admin/security/effective-permissions" element={<SystemAdminEffectivePermissionsPage />} />
      <Route path="/app/system-admin/security/access-governance" element={<SystemAdminAccessAssignmentsM53Page />} />
      <Route path="/app/system-admin/security/company-governance" element={<CompanyAccessGovernancePage activeRole="SYSTEM_ADMIN" />} />
      <Route path="/app/system-admin/security/policy-governance" element={<SystemAdminPolicyGovernancePage />} />
      <Route path="/app/system-admin/security/approval-inbox" element={<SystemAdminApprovalInboxPage />} />
      <Route path="/app/system-admin/security/role-registry" element={<SystemAdminRoleRegistryPage />} />
      <Route path="/app/system-admin/security/administrative-roles" element={<SystemAdminAdministrativeRolesPage />} />
      <Route path="/app/system-admin/security/tenant-roles" element={<SystemAdminTenantRolesPage />} />
      <Route path="/app/system-admin/security/domain-roles" element={<SystemAdminDomainRolesPage />} />
      <Route path="/app/system-admin/security/custom-roles" element={<SystemAdminCustomRolesPage />} />
      <Route path="/app/system-admin/security/distributed-enforcement" element={<SystemAdminDistributedEnforcementPage />} />
      <Route path="/app/system-admin/security/incidents" element={<SystemAdminSecurityIncidentsPage />} />
      <Route path="/app/system-admin/security/incidents/" element={<SystemAdminSecurityIncidentsPage />} />
      <Route path="/app/system-admin/security/encryption" element={<SystemAdminSecurityProtectionPage />} />
      <Route path="/app/system-admin/security/encryption/" element={<SystemAdminSecurityProtectionPage />} />
      <Route path="/app/system-admin/security/tenant-isolation" element={<SystemAdminSecurityTenantPage />} />
      <Route path="/app/system-admin/security/tenant-isolation/" element={<SystemAdminSecurityTenantPage />} />
      <Route path="/app/system-admin/security/supply-chain" element={<SystemAdminSecuritySupplyChainPage />} />
      <Route path="/app/system-admin/security/supply-chain/" element={<SystemAdminSecuritySupplyChainPage />} />
      <Route path="/app/system-admin/security/audit" element={<SystemAdminSecurityAuditPage />} />
      <Route path="/app/system-admin/security/audit/" element={<SystemAdminSecurityAuditPage />} />
      <Route path="/app/system-admin/security/privacy" element={<SystemAdminSecurityPrivacyPage />} />
      <Route path="/app/system-admin/security/privacy/" element={<SystemAdminSecurityPrivacyPage />} />
      <Route path="/app/system-admin/audit-logs" element={<SystemAdminAuditLogsPage />} />
      <Route path="/app/system-admin/audit-logs/" element={<SystemAdminAuditLogsPage />} />
      <Route path="/app/system-admin/audit-logs/:id" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/app/system-admin/audit-logs/:id/" element={<SystemAdminAuditLogDetailsPage />} />
      <Route path="/app/system-admin/features" element={<SystemAdminFeaturesRegistryPage />} />
      <Route path="/app/system-admin/features/" element={<SystemAdminFeaturesRegistryPage />} />
      <Route path="/app/system-admin/features/rollouts" element={<SystemAdminFeatureRolloutsPage />} />
      <Route path="/app/system-admin/features/rollouts/" element={<SystemAdminFeatureRolloutsPage />} />
      <Route path="/app/system-admin/features/targeting" element={<SystemAdminFeatureTargetingPage />} />
      <Route path="/app/system-admin/features/targeting/" element={<SystemAdminFeatureTargetingPage />} />
      <Route path="/app/system-admin/features/overrides" element={<SystemAdminFeatureOverridesPage />} />
      <Route path="/app/system-admin/features/overrides/" element={<SystemAdminFeatureOverridesPage />} />
      <Route path="/app/system-admin/features/environments" element={<SystemAdminFeatureEnvironmentsPage />} />
      <Route path="/app/system-admin/features/environments/" element={<SystemAdminFeatureEnvironmentsPage />} />
      <Route path="/app/system-admin/features/schedules" element={<SystemAdminFeatureSchedulesPage />} />
      <Route path="/app/system-admin/features/schedules/" element={<SystemAdminFeatureSchedulesPage />} />
      <Route path="/app/system-admin/features/dependencies" element={<SystemAdminFeatureDependenciesPage />} />
      <Route path="/app/system-admin/features/dependencies/" element={<SystemAdminFeatureDependenciesPage />} />
      <Route path="/app/system-admin/features/evaluator" element={<SystemAdminFeatureEvaluatorPage />} />
      <Route path="/app/system-admin/features/evaluator/" element={<SystemAdminFeatureEvaluatorPage />} />
      <Route path="/app/system-admin/features/audit" element={<SystemAdminFeatureAuditPage />} />
      <Route path="/app/system-admin/features/audit/" element={<SystemAdminFeatureAuditPage />} />
      <Route path="/app/system-admin/features/analytics" element={<SystemAdminFeatureAnalyticsPage />} />
      <Route path="/app/system-admin/features/analytics/" element={<SystemAdminFeatureAnalyticsPage />} />
      <Route path="/app/system-admin/automations" element={<SystemAdminAutomationsDirectoryPage />} />
      <Route path="/app/system-admin/automations/" element={<SystemAdminAutomationsDirectoryPage />} />
      <Route path="/app/system-admin/automations/builder" element={<SystemAdminAutomationBuilderPage />} />
      <Route path="/app/system-admin/automations/builder/" element={<SystemAdminAutomationBuilderPage />} />
      <Route path="/app/system-admin/automations/executions" element={<SystemAdminAutomationExecutionsPage />} />
      <Route path="/app/system-admin/automations/executions/" element={<SystemAdminAutomationExecutionsPage />} />
      <Route path="/app/system-admin/automations/sandbox" element={<SystemAdminAutomationSandboxPage />} />
      <Route path="/app/system-admin/automations/sandbox/" element={<SystemAdminAutomationSandboxPage />} />
      <Route path="/app/system-admin/automations/emergency" element={<SystemAdminAutomationEmergencyPage />} />
      <Route path="/app/system-admin/automations/emergency/" element={<SystemAdminAutomationEmergencyPage />} />
      <Route path="/app/system-admin/automations/catalog" element={<SystemAdminAutomationCatalogPage />} />
      <Route path="/app/system-admin/automations/catalog/" element={<SystemAdminAutomationCatalogPage />} />
      <Route path="/app/system-admin/automations/investigations" element={<SystemAdminAutomationInvestigationsPage />} />
      <Route path="/app/system-admin/automations/investigations/" element={<SystemAdminAutomationInvestigationsPage />} />
      <Route path="/app/system-admin/automations/audit" element={<SystemAdminAutomationAuditPage />} />
      <Route path="/app/system-admin/automations/audit/" element={<SystemAdminAutomationAuditPage />} />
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
      {/* App Aliases for System Admin Notifications Suite */}
      <Route path="/app/system-admin/notifications" element={<SystemAdminNotificationsPage />} />
      <Route path="/app/system-admin/notifications/" element={<SystemAdminNotificationsPage />} />
      <Route path="/app/system-admin/notifications/alerts" element={<SystemAdminAlertsPage />} />
      <Route path="/app/system-admin/notifications/alerts/" element={<SystemAdminAlertsPage />} />
      <Route path="/app/system-admin/notifications/deliveries" element={<SystemAdminDeliveriesPage />} />
      <Route path="/app/system-admin/notifications/deliveries/" element={<SystemAdminDeliveriesPage />} />
      <Route path="/app/system-admin/notifications/broadcast" element={<SystemAdminBroadcastPage />} />
      <Route path="/app/system-admin/notifications/broadcast/" element={<SystemAdminBroadcastPage />} />
      <Route path="/app/system-admin/notifications/templates" element={<SystemAdminTemplatesPage />} />
      <Route path="/app/system-admin/notifications/templates/" element={<SystemAdminTemplatesPage />} />
      <Route path="/app/system-admin/notifications/channels" element={<SystemAdminChannelsPage />} />
      <Route path="/app/system-admin/notifications/channels/" element={<SystemAdminChannelsPage />} />
      <Route path="/app/system-admin/notifications/analytics" element={<SystemAdminNotificationAnalyticsPage />} />
      <Route path="/app/system-admin/notifications/analytics/" element={<SystemAdminNotificationAnalyticsPage />} />
      {/* App Aliases for Enterprise System Admin Support Suite */}
      <Route path="/app/system-admin/support" element={<SystemAdminSupportPage />} />
      <Route path="/app/system-admin/support/" element={<SystemAdminSupportPage />} />
      <Route path="/app/system-admin/support/command-center" element={<SystemAdminSupportCommandCenterPage />} />
      <Route path="/app/system-admin/support/command-center/" element={<SystemAdminSupportCommandCenterPage />} />
      <Route path="/app/system-admin/support/tickets" element={<SystemAdminSupportTicketsPage />} />
      <Route path="/app/system-admin/support/tickets/" element={<SystemAdminSupportTicketsPage />} />
      <Route path="/app/system-admin/support/triage" element={<SystemAdminSupportTriagePage />} />
      <Route path="/app/system-admin/support/triage/" element={<SystemAdminSupportTriagePage />} />
      <Route path="/app/system-admin/support/escalations" element={<SystemAdminSupportEscalationsPage />} />
      <Route path="/app/system-admin/support/escalations/" element={<SystemAdminSupportEscalationsPage />} />
      <Route path="/app/system-admin/support/sla" element={<SystemAdminSupportSlaPage />} />
      <Route path="/app/system-admin/support/sla/" element={<SystemAdminSupportSlaPage />} />
      <Route path="/app/system-admin/support/teams" element={<SystemAdminSupportTeamsPage />} />
      <Route path="/app/system-admin/support/teams/" element={<SystemAdminSupportTeamsPage />} />
      <Route path="/app/system-admin/support/knowledge" element={<SystemAdminSupportKnowledgePage />} />
      <Route path="/app/system-admin/support/knowledge/" element={<SystemAdminSupportKnowledgePage />} />
      <Route path="/app/system-admin/support/copilot" element={<SystemAdminSupportCopilotPage />} />
      <Route path="/app/system-admin/support/copilot/" element={<SystemAdminSupportCopilotPage />} />
      <Route path="/app/system-admin/support/audit" element={<SystemAdminSupportAuditPage />} />
      <Route path="/app/system-admin/support/audit/" element={<SystemAdminSupportAuditPage />} />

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

      {/* Enterprise Support Role Consoles */}
      <Route path="/support-agent" element={<SupportAgentWorkspacePage />} />
      <Route path="/support-agent/" element={<SupportAgentWorkspacePage />} />
      <Route path="/app/support-agent" element={<SupportAgentWorkspacePage />} />
      <Route path="/app/support-agent/" element={<SupportAgentWorkspacePage />} />

      <Route path="/support-team-lead" element={<SupportTeamLeadDashboardPage />} />
      <Route path="/support-team-lead/" element={<SupportTeamLeadDashboardPage />} />
      <Route path="/app/support-team-lead" element={<SupportTeamLeadDashboardPage />} />
      <Route path="/app/support-team-lead/" element={<SupportTeamLeadDashboardPage />} />

      <Route path="/support-manager" element={<SupportManagerDashboardPage />} />
      <Route path="/support-manager/" element={<SupportManagerDashboardPage />} />
      <Route path="/app/support-manager" element={<SupportManagerDashboardPage />} />
      <Route path="/app/support-manager/" element={<SupportManagerDashboardPage />} />

      <Route path="/support-admin" element={<SupportAdminDashboardPage />} />
      <Route path="/support-admin/" element={<SupportAdminDashboardPage />} />
      <Route path="/app/support-admin" element={<SupportAdminDashboardPage />} />
      <Route path="/app/support-admin/" element={<SupportAdminDashboardPage />} />

      <Route path="/technical-support-specialist" element={<TechnicalSupportDashboardPage />} />
      <Route path="/technical-support-specialist/" element={<TechnicalSupportDashboardPage />} />
      <Route path="/app/technical-support-specialist" element={<TechnicalSupportDashboardPage />} />
      <Route path="/app/technical-support-specialist/" element={<TechnicalSupportDashboardPage />} />

      <Route path="/billing-support-specialist" element={<BillingSupportDashboardPage />} />
      <Route path="/billing-support-specialist/" element={<BillingSupportDashboardPage />} />
      <Route path="/app/billing-support-specialist" element={<BillingSupportDashboardPage />} />
      <Route path="/app/billing-support-specialist/" element={<BillingSupportDashboardPage />} />

      <Route path="/trust-safety-specialist" element={<TrustSafetyDashboardPage />} />
      <Route path="/trust-safety-specialist/" element={<TrustSafetyDashboardPage />} />
      <Route path="/app/trust-safety-specialist" element={<TrustSafetyDashboardPage />} />
      <Route path="/app/trust-safety-specialist/" element={<TrustSafetyDashboardPage />} />

      <Route path="/escalation-manager" element={<EscalationManagerDashboardPage />} />
      <Route path="/escalation-manager/" element={<EscalationManagerDashboardPage />} />
      <Route path="/app/escalation-manager" element={<EscalationManagerDashboardPage />} />
      <Route path="/app/escalation-manager/" element={<EscalationManagerDashboardPage />} />

      <Route path="/customer-success-manager" element={<CustomerSuccessDashboardPage />} />
      <Route path="/customer-success-manager/" element={<CustomerSuccessDashboardPage />} />
      <Route path="/app/customer-success-manager" element={<CustomerSuccessDashboardPage />} />
      <Route path="/app/customer-success-manager/" element={<CustomerSuccessDashboardPage />} />

      <Route path="/support-quality-auditor" element={<SupportQualityAuditorDashboardPage />} />
      <Route path="/support-quality-auditor/" element={<SupportQualityAuditorDashboardPage />} />
      <Route path="/app/support-quality-auditor" element={<SupportQualityAuditorDashboardPage />} />
      <Route path="/app/support-quality-auditor/" element={<SupportQualityAuditorDashboardPage />} />

      <Route path="/support-specialist" element={<SupportSpecialistDashboardPage />} />
      <Route path="/support-specialist/" element={<SupportSpecialistDashboardPage />} />
      <Route path="/app/support-specialist" element={<SupportSpecialistDashboardPage />} />
      <Route path="/app/support-specialist/" element={<SupportSpecialistDashboardPage />} />

      <Route path="/support-lead" element={<SupportLeadDashboardPage />} />
      <Route path="/support-lead/" element={<SupportLeadDashboardPage />} />
      <Route path="/app/support-lead" element={<SupportLeadDashboardPage />} />
      <Route path="/app/support-lead/" element={<SupportLeadDashboardPage />} />

      <Route path="/support-auditor" element={<SupportAuditorDashboardPage />} />
      <Route path="/support-auditor/" element={<SupportAuditorDashboardPage />} />
      <Route path="/app/support-auditor" element={<SupportAuditorDashboardPage />} />
      <Route path="/app/support-auditor/" element={<SupportAuditorDashboardPage />} />

      {/* Enterprise Support Module Consoles (All 59 Support Sub-Domains) */}
      <Route path="/support-modules" element={<SupportModulesDirectoryPage />} />
      <Route path="/support-modules/" element={<SupportModulesDirectoryPage />} />
      {SUPPORT_MODULES_LIST.flatMap((mod) => [
        <Route key={`${mod.slug}-root`} path={`/${mod.slug}`} element={<SupportModulePage slug={mod.slug} />} />,
        <Route key={`${mod.slug}-root-slash`} path={`/${mod.slug}/`} element={<SupportModulePage slug={mod.slug} />} />,
        <Route key={`${mod.slug}-app`} path={`/app/${mod.slug}`} element={<SupportModulePage slug={mod.slug} />} />,
        <Route key={`${mod.slug}-app-slash`} path={`/app/${mod.slug}/`} element={<SupportModulePage slug={mod.slug} />} />,
        <Route key={`${mod.slug}-app-html`} path={`/app/${mod.slug}.html`} element={<SupportModulePage slug={mod.slug} />} />,
      ])}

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
