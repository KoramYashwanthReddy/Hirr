import React from 'react';
import { AlertCircle, CheckCircle2 } from 'lucide-react';
import { authStyles } from '../../auth/styles/auth.styles';
import { useCompanyRegister } from '../hooks/useCompanyRegister';
import { CompanyRegisterHeader } from '../components/company-register/CompanyRegisterHeader';
import { CompanyRegisterFooter } from '../components/company-register/CompanyRegisterFooter';
import { CompanyRegisterStepIndicator } from '../components/company-register/CompanyRegisterStepIndicator';
import { Step1EmailOtp } from '../components/company-register/Step1EmailOtp';
import { Step2CompanyProfile } from '../components/company-register/Step2CompanyProfile';
import { Step3Details } from '../components/company-register/Step3Details';
import { Step4Verification } from '../components/company-register/Step4Verification';
import { Step5TeamInvites } from '../components/company-register/Step5TeamInvites';
import { Step6ReviewSubmit } from '../components/company-register/Step6ReviewSubmit';
import { CompanyRegisterSuccessModal } from '../components/company-register/CompanyRegisterSuccessModal';

export const CompanyRegisterPage: React.FC = () => {
  const form = useCompanyRegister();

  return (
    <div className={authStyles.pageWrapper}>
      <CompanyRegisterHeader />

      <main id="main-content" className="flex-1 w-full flex flex-col items-center justify-center px-4 sm:px-6 lg:px-8 py-8 sm:py-12">
        {!form.registeredData && (
          <CompanyRegisterStepIndicator currentStep={form.step} />
        )}

        <div className="w-full max-w-2xl bg-white rounded-2xl border border-slate-200/90 shadow-[0_4px_24px_-4px_rgba(0,0,0,0.06),0_12px_40px_-6px_rgba(0,0,0,0.08)] p-6 xs:p-8 sm:p-10 transition-all duration-300 mx-auto">
          {form.errorMessage && (
            <div
              role="alert"
              className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2.5 animate-in fade-in duration-200`}
            >
              <AlertCircle size={15} className="mt-0.5 shrink-0 text-red-600" />
              <span className="flex-1 leading-snug">{form.errorMessage}</span>
            </div>
          )}

          {form.successMessage && !form.registeredData && (
            <div
              role="status"
              className={`${authStyles.alertBanner} ${authStyles.alertBannerSuccess} flex items-start gap-2.5 animate-in fade-in duration-200`}
            >
              <CheckCircle2 size={15} className="mt-0.5 shrink-0 text-emerald-600" />
              <span className="flex-1 leading-snug">{form.successMessage}</span>
            </div>
          )}

          {/* Active Step Content */}
          {form.registeredData ? (
            <CompanyRegisterSuccessModal data={form.registeredData} />
          ) : form.step === 1 ? (
            <Step1EmailOtp
              firstName={form.firstName}
              setFirstName={form.setFirstName}
              lastName={form.lastName}
              setLastName={form.setLastName}
              workEmail={form.workEmail}
              setWorkEmail={form.setWorkEmail}
              password={form.password}
              setPassword={form.setPassword}
              phone={form.phone}
              setPhone={form.setPhone}
              otpCode={form.otpCode}
              setOtpCode={form.setOtpCode}
              otpSent={form.otpSent}
              loading={form.loading}
              onSendOtp={form.handleSendOtp}
              onVerifyOtp={form.handleVerifyOtp}
            />
          ) : form.step === 2 ? (
            <Step2CompanyProfile
              legalName={form.legalName}
              setLegalName={form.setLegalName}
              website={form.website}
              onCheckDomain={form.handleCheckDomain}
              domainCheck={form.domainCheck}
              industry={form.industry}
              setIndustry={form.setIndustry}
              companySize={form.companySize}
              setCompanySize={form.setCompanySize}
              location={form.location}
              setLocation={form.setLocation}
              onNext={() => form.setStep(3)}
              onBack={() => form.setStep(1)}
            />
          ) : form.step === 3 ? (
            <Step3Details
              displayName={form.displayName}
              setDisplayName={form.setDisplayName}
              companyType={form.companyType}
              setCompanyType={form.setCompanyType}
              description={form.description}
              setDescription={form.setDescription}
              onNext={() => form.setStep(4)}
              onBack={() => form.setStep(2)}
            />
          ) : form.step === 4 ? (
            <Step4Verification
              taxId={form.taxId}
              setTaxId={form.setTaxId}
              registrationNumber={form.registrationNumber}
              setRegistrationNumber={form.setRegistrationNumber}
              onNext={() => form.setStep(5)}
              onBack={() => form.setStep(3)}
            />
          ) : form.step === 5 ? (
            <Step5TeamInvites
              teamInvites={form.teamInvites}
              inviteEmail={form.inviteEmail}
              setInviteEmail={form.setInviteEmail}
              inviteRole={form.inviteRole}
              setInviteRole={form.setInviteRole}
              onAddInvite={form.handleAddInvite}
              onRemoveInvite={form.handleRemoveInvite}
              onNext={() => form.setStep(6)}
              onBack={() => form.setStep(4)}
            />
          ) : (
            <Step6ReviewSubmit
              firstName={form.firstName}
              lastName={form.lastName}
              workEmail={form.workEmail}
              legalName={form.legalName}
              website={form.website}
              industry={form.industry}
              companySize={form.companySize}
              location={form.location}
              displayName={form.displayName}
              companyType={form.companyType}
              taxId={form.taxId}
              teamInvites={form.teamInvites}
              termsAccepted={form.termsAccepted}
              setTermsAccepted={form.setTermsAccepted}
              loading={form.loading}
              onSubmit={form.handleFinalSubmit}
              onBack={() => form.setStep(5)}
            />
          )}
        </div>
      </main>

      <CompanyRegisterFooter />
    </div>
  );
};

export default CompanyRegisterPage;
