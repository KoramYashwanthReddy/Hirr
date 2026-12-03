import { useState } from 'react';
import { companyRegisterApi } from '../api/company-register.api';
import { refreshBrowserSession } from '../../../core/auth/session';
import type {
  CompanyRegistrationPayload,
  CompanyRegistrationResult,
  DomainCheckResult,
  TeamInviteItem,
} from '../types/company-register.types';

export const useCompanyRegister = () => {
  const [step, setStep] = useState<number>(1);
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Step 1: Owner Account & OTP
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [workEmail, setWorkEmail] = useState('');
  const [password, setPassword] = useState('');
  const [phone, setPhone] = useState('');
  const [otpCode, setOtpCode] = useState(['', '', '', '', '', '']);
  const [otpSent, setOtpSent] = useState(false);
  const [sessionToken, setSessionToken] = useState<string | null>(null);

  // Step 2: Company Profile
  const [legalName, setLegalName] = useState('');
  const [website, setWebsite] = useState('');
  const [industry, setIndustry] = useState('Technology');
  const [companySize, setCompanySize] = useState('11-50');
  const [location, setLocation] = useState('');
  const [domainCheck, setDomainCheck] = useState<DomainCheckResult | null>(null);

  // Step 3: Details & Bio
  const [displayName, setDisplayName] = useState('');
  const [companyType, setCompanyType] = useState('Private Corporation');
  const [description, setDescription] = useState('');

  // Step 4: Verification
  const [taxId, setTaxId] = useState('');
  const [registrationNumber, setRegistrationNumber] = useState('');

  // Step 5: Team Invites
  const [teamInvites, setTeamInvites] = useState<TeamInviteItem[]>([]);
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<TeamInviteItem['role']>('RECRUITER');

  // Step 6: Review & Submit
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [registeredData, setRegisteredData] = useState<CompanyRegistrationResult | null>(null);

  const handleSendOtp = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!workEmail || !workEmail.includes('@')) {
      setErrorMessage('Please enter a valid work email address.');
      return;
    }
    setLoading(true);
    setErrorMessage(null);
    try {
      await companyRegisterApi.sendOtp(workEmail.trim());
      setOtpSent(true);
      setSuccessMessage(`A 6-digit verification code was sent to ${workEmail.trim()}.`);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Failed to dispatch verification code.');
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyOtp = async (codeOverride?: string) => {
    const code = codeOverride || otpCode.join('');
    if (code.length !== 6) {
      setErrorMessage('Please enter all 6 digits of your verification code.');
      return;
    }
    setLoading(true);
    setErrorMessage(null);
    try {
      const res = await companyRegisterApi.verifyOtp(workEmail.trim(), code);
      setSessionToken(res.data?.verificationSessionToken || 'verified-token');
      setSuccessMessage('Work email verified successfully!');
      setStep(2);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Invalid or expired verification code.');
    } finally {
      setLoading(false);
    }
  };

  const handleCheckDomain = async (inputWebsite: string) => {
    setWebsite(inputWebsite);
    if (inputWebsite.length > 3 && workEmail.includes('@')) {
      try {
        const result = await companyRegisterApi.checkDomain(workEmail, inputWebsite);
        setDomainCheck(result);
      } catch {
        setDomainCheck(null);
      }
    }
  };

  const handleAddInvite = () => {
    if (!inviteEmail || !inviteEmail.includes('@')) return;
    if (teamInvites.some((t) => t.email.toLowerCase() === inviteEmail.toLowerCase())) return;
    setTeamInvites([...teamInvites, { email: inviteEmail.trim(), role: inviteRole }]);
    setInviteEmail('');
  };

  const handleRemoveInvite = (emailToRemove: string) => {
    setTeamInvites(teamInvites.filter((t) => t.email !== emailToRemove));
  };

  const handleFinalSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!termsAccepted) {
      setErrorMessage('Please accept the enterprise service terms to continue.');
      return;
    }
    setLoading(true);
    setErrorMessage(null);
    try {
      const payload: CompanyRegistrationPayload = {
        firstName: firstName.trim() || 'Workspace',
        lastName: lastName.trim() || 'Administrator',
        workEmail: workEmail.trim(),
        password: password.trim() || undefined,
        phone: phone.trim() || undefined,
        verificationSessionToken: sessionToken || undefined,
        termsAccepted: true,
        legalName: legalName.trim(),
        displayName: displayName.trim() || legalName.trim(),
        website: website.trim().startsWith('http') ? website.trim() : `https://${website.trim()}`,
        industry,
        companySize,
        location: location.trim(),
        description: description.trim(),
        companyType,
        taxId: taxId.trim() || undefined,
        registrationNumber: registrationNumber.trim() || undefined,
        teamInvites,
      };
      const result = await companyRegisterApi.registerCompany(payload);
      const restoredToken = await refreshBrowserSession();
      if (!restoredToken) throw new Error('Registration completed, but your session could not be started. Please sign in.');
      const rawStatus = (result.verificationStatus || result.status || 'SUBMITTED').toUpperCase();
      localStorage.setItem('hyrr_company_status', rawStatus);
      localStorage.setItem('hyrr_company_name', result.companyName || legalName.trim());
      if (result.companyId) {
        localStorage.setItem('hyrr_company_id', String(result.companyId));
      }
      if (result.caseId || result.caseNumber) {
        localStorage.setItem('hyrr_case_id', String(result.caseId || result.caseNumber));
      }
      const fullName = `${firstName.trim()} ${lastName.trim()}`.trim() || 'Workspace Owner';
      const userObj = {
        name: fullName,
        fullName: fullName,
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        email: workEmail.trim(),
        role: 'COMPANY_OWNER',
        companyId: result.companyId,
      };
      localStorage.setItem('hyrr_user_data', JSON.stringify(userObj));
      localStorage.setItem('user', JSON.stringify(userObj));
      localStorage.setItem('hyrr_registration_dossier', JSON.stringify({ ...payload, caseId: result.caseId || result.caseNumber, submittedAt: new Date().toISOString() }));
      setRegisteredData(result);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Company registration failed. Please review your inputs.');
    } finally {
      setLoading(false);
    }
  };

  return {
    step, setStep, loading, errorMessage, setErrorMessage, successMessage,
    firstName, setFirstName, lastName, setLastName, workEmail, setWorkEmail,
    password, setPassword, phone, setPhone, otpCode, setOtpCode, otpSent,
    legalName, setLegalName, website, handleCheckDomain, domainCheck,
    industry, setIndustry, companySize, setCompanySize, location, setLocation,
    displayName, setDisplayName, companyType, setCompanyType, description, setDescription,
    taxId, setTaxId, registrationNumber, setRegistrationNumber,
    teamInvites, inviteEmail, setInviteEmail, inviteRole, setInviteRole,
    handleAddInvite, handleRemoveInvite, termsAccepted, setTermsAccepted,
    registeredData, handleSendOtp, handleVerifyOtp, handleFinalSubmit,
  };
};
