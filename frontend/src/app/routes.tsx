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
  SecurityAdminDashboardPage,
  ComplianceAdminDashboardPage,
  AuditAdminDashboardPage,
  FinanceAdminDashboardPage,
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
      <Route path="/app/system-admin" element={<SystemAdminDashboardPage />} />
      <Route path="/app/system-admin/" element={<SystemAdminDashboardPage />} />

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
