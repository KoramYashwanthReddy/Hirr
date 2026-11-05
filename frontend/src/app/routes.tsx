import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { HomePage } from '../landing/pages/HomePage';
import { PricingPage } from '../landing/pages/PricingPage';
import { AboutPage } from '../landing/pages/AboutPage';
import { OrganizationPage } from '../landing/pages/OrganizationPage';
import { CompanyRegisterPage } from '../landing/pages/CompanyRegisterPage';
import { ContactPage } from '../landing/pages/ContactPage';
import { CareersPage } from '../landing/pages/CareersPage';
import { BlogPage } from '../landing/pages/BlogPage';
import { GuidesPage } from '../landing/pages/GuidesPage';
import { HelpCenterPage } from '../landing/pages/HelpCenterPage';
import { TemplatesPage } from '../landing/pages/TemplatesPage';
import { TrustCenterPage } from '../landing/pages/TrustCenterPage';
import { SystemStatusPage } from '../landing/pages/SystemStatusPage';
import { PrivacyPage } from '../landing/pages/PrivacyPage';
import { TermsPage } from '../landing/pages/TermsPage';
import { DataPolicyPage } from '../landing/pages/DataPolicyPage';

interface AppRoutesProps {
  onOpenRegister?: () => void;
  onOpenLogin?: () => void;
}

const DirectRedirect: React.FC<{ to: string }> = ({ to }) => {
  React.useEffect(() => {
    window.location.replace(to);
  }, [to]);
  return null;
};

const defaultFn = () => {};

export const AppRoutes: React.FC<AppRoutesProps> = ({ onOpenRegister = defaultFn, onOpenLogin = defaultFn }) => {
  return (
    <Routes>
      {/* Root & Home routes */}
      <Route path="/" element={<HomePage onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />} />
      <Route path="/landing/home" element={<HomePage onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />} />
      <Route path="/landing/home/" element={<HomePage onOpenRegister={onOpenRegister} onOpenLogin={onOpenLogin} />} />

      {/* Auth trigger routes */}
      <Route path="/login" element={<DirectRedirect to="/auth/login/" />} />
      <Route path="/login/" element={<DirectRedirect to="/auth/login/" />} />
      <Route path="/auth/login" element={<DirectRedirect to="/auth/login/" />} />
      <Route path="/auth/login/" element={<DirectRedirect to="/auth/login/" />} />
      <Route path="/register" element={<DirectRedirect to="/auth/register/" />} />
      <Route path="/register/" element={<DirectRedirect to="/auth/register/" />} />
      <Route path="/auth/register" element={<DirectRedirect to="/auth/register/" />} />
      <Route path="/auth/register/" element={<DirectRedirect to="/auth/register/" />} />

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
      <Route path="/landing/organization" element={<OrganizationPage />} />
      <Route path="/landing/organization/" element={<OrganizationPage />} />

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

      {/* Fallback route */}
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
};
