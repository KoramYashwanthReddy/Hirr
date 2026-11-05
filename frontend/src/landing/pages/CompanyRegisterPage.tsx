import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { Building2, Check, ArrowRight, ArrowLeft, Mail, ShieldCheck, Upload, AlertCircle, Loader2 } from 'lucide-react';
import { landingApi } from '../../core/api/client';

export const CompanyRegisterPage: React.FC = () => {
  const [step, setStep] = useState<number>(1);
  const [loading, setLoading] = useState<boolean>(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Step 1: OTP Email & Verification
  const [email, setEmail] = useState('');
  const [otpSent, setOtpSent] = useState(false);
  const [otpCode, setOtpCode] = useState(['', '', '', '', '', '']);
  const [sessionToken, setSessionToken] = useState<string | null>(null);

  // Step 2: Company Info
  const [companyName, setCompanyName] = useState('');
  const [website, setWebsite] = useState('');
  const [industry, setIndustry] = useState('Technology');
  const [employeeCount, setEmployeeCount] = useState('11-50');
  const [location, setLocation] = useState('');

  // Step 3: Domain & Branding
  const [slug, setSlug] = useState('');
  const [description, setDescription] = useState('');

  // Step 4: Verification
  const [taxId, setTaxId] = useState('');

  // Step 5: Team Invites
  const [teamInviteEmail, setTeamInviteEmail] = useState('');
  const [teamInvites, setTeamInvites] = useState<string[]>([]);

  // Step 6: Confirmation
  const [agreedToTerms, setAgreedToTerms] = useState(false);

  const handleSendOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email || !email.includes('@')) {
      setErrorMessage('Please enter a valid work email address.');
      return;
    }
    setErrorMessage(null);
    setLoading(true);

    try {
      await landingApi.sendOtp(email);
      setOtpSent(true);
      setSuccessMessage(`A 6-digit verification code has been dispatched to ${email}.`);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Failed to dispatch verification code. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    const fullCode = otpCode.join('');
    if (fullCode.length !== 6) {
      setErrorMessage('Please enter all 6 digits of your verification code.');
      return;
    }
    setErrorMessage(null);
    setLoading(true);

    try {
      const res = await landingApi.verifyOtp(email, fullCode);
      setSessionToken(res.data?.sessionToken || 'verified-session');
      setSuccessMessage('Email verified successfully!');
      setStep(2);
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Invalid or expired verification code.');
    } finally {
      setLoading(false);
    }
  };

  const handleOtpChange = (index: number, val: string) => {
    if (val.length > 1) val = val[0];
    const newOtp = [...otpCode];
    newOtp[index] = val;
    setOtpCode(newOtp);

    // Auto-advance input focus
    if (val && index < 5) {
      const nextInput = document.getElementById(`otp-box-${index + 1}`);
      nextInput?.focus();
    }
  };

  const handleAddInvite = () => {
    if (teamInviteEmail && teamInviteEmail.includes('@') && !teamInvites.includes(teamInviteEmail)) {
      setTeamInvites([...teamInvites, teamInviteEmail]);
      setTeamInviteEmail('');
    }
  };

  const handleFinalSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!agreedToTerms) {
      setErrorMessage('Please accept the enterprise service terms to continue.');
      return;
    }
    setErrorMessage(null);
    setLoading(true);

    try {
      const res = await landingApi.registerCompany({
        workEmail: email,
        sessionToken,
        companyName,
        website,
        industry,
        employeeCount,
        location,
        slug: slug || companyName.toLowerCase().replace(/[^a-z0-9]/g, '-'),
        description,
        taxId,
        teamInvites,
      });

      if (res.data?.companyId) {
        window.location.replace('/app/onboarding/?status=company-created');
      } else {
        window.location.replace('/app/company-owner/dashboard/');
      }
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Registration failed. Please check your submission.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <main id="main-content" className="container" style={{ paddingTop: '40px', paddingBottom: '96px', maxWidth: '840px' }}>
      {/* Wizard Header */}
      <div style={{ textAlign: 'center', marginBottom: '36px' }}>
        <div style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', color: 'var(--color-primary)', fontWeight: 700, fontSize: '0.85rem', textTransform: 'uppercase', marginBottom: '8px' }}>
          <Building2 size={16} /> ORGANIZATION ONBOARDING WIZARD
        </div>
        <h1 style={{ fontSize: '2.25rem', fontWeight: 800, color: 'var(--color-text-primary)' }}>
          Register Your Company Workspace
        </h1>
        <p style={{ color: 'var(--color-text-secondary)', fontSize: '1.05rem', marginTop: '6px' }}>
          Set up verified company profile, team seats, and recruitment pipelines.
        </p>
      </div>

      {/* Step Indicators */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '40px', position: 'relative' }}>
        {[
          { num: 1, label: 'Email' },
          { num: 2, label: 'Profile' },
          { num: 3, label: 'Branding' },
          { num: 4, label: 'Verification' },
          { num: 5, label: 'Team' },
          { num: 6, label: 'Review' },
        ].map((s) => (
          <div key={s.num} style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', zIndex: 2 }}>
            <div
              style={{
                width: '36px',
                height: '36px',
                borderRadius: '50%',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontWeight: 700,
                fontSize: '0.9rem',
                backgroundColor: step >= s.num ? 'var(--color-primary)' : '#E2E8F0',
                color: step >= s.num ? '#FFFFFF' : 'var(--color-text-muted)',
                transition: 'all 0.2s ease',
              }}
            >
              {step > s.num ? <Check size={18} /> : s.num}
            </div>
            <span style={{ fontSize: '0.75rem', fontWeight: 600, marginTop: '6px', color: step >= s.num ? 'var(--color-text-primary)' : 'var(--color-text-muted)' }}>
              {s.label}
            </span>
          </div>
        ))}
        {/* Background track line */}
        <div style={{ position: 'absolute', top: '18px', left: '20px', right: '20px', height: '2px', background: '#E2E8F0', zIndex: 1 }} />
      </div>

      {/* Feedback Alerts */}
      {errorMessage && (
        <div role="alert" style={{ background: '#FEF2F2', border: '1px solid #FCA5A5', color: '#DC2626', padding: '14px 16px', borderRadius: 'var(--radius-md, 10px)', marginBottom: '24px', display: 'flex', alignItems: 'center', gap: '10px' }}>
          <AlertCircle size={18} />
          <span>{errorMessage}</span>
        </div>
      )}

      {successMessage && (
        <div role="status" style={{ background: '#ECFDF5', border: '1px solid #A7F3D0', color: '#059669', padding: '14px 16px', borderRadius: 'var(--radius-md, 10px)', marginBottom: '24px', display: 'flex', alignItems: 'center', gap: '10px' }}>
          <Check size={18} />
          <span>{successMessage}</span>
        </div>
      )}

      {/* Step Card Content */}
      <div className="card" style={{ padding: '40px', borderRadius: 'var(--radius-xl, 24px)' }}>
        {step === 1 && (
          <div>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 700, marginBottom: '8px' }}>
              Verify Work Email
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '24px' }}>
              We require a verified work domain email to create an authenticated organization workspace.
            </p>

            {!otpSent ? (
              <form onSubmit={handleSendOtp}>
                <div className="form-group" style={{ marginBottom: '24px' }}>
                  <label className="form-label" htmlFor="work-email">Corporate Work Email</label>
                  <input
                    id="work-email"
                    type="email"
                    className="form-input"
                    placeholder="recruiter@yourcompany.com"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    required
                  />
                  <small style={{ color: 'var(--color-text-muted)', fontSize: '0.8rem', marginTop: '6px', display: 'block' }}>
                    Personal emails (@gmail.com, @yahoo.com) will be subject to manual verification.
                  </small>
                </div>

                <button type="submit" className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={loading}>
                  {loading ? <Loader2 size={18} className="spin" style={{ animation: 'spin 1s linear infinite' }} /> : 'Send 6-Digit Verification Code'}
                </button>
              </form>
            ) : (
              <form onSubmit={handleVerifyOtp}>
                <div style={{ marginBottom: '24px' }}>
                  <label className="form-label" style={{ display: 'block', textAlign: 'center', marginBottom: '16px' }}>
                    Enter 6-digit code sent to <strong>{email}</strong>
                  </label>
                  <div style={{ display: 'flex', justifyContent: 'center', gap: '10px' }}>
                    {otpCode.map((digit, idx) => (
                      <input
                        key={idx}
                        id={`otp-box-${idx}`}
                        type="text"
                        maxLength={1}
                        className="form-input"
                        style={{ width: '48px', height: '56px', textAlign: 'center', fontSize: '1.5rem', fontWeight: 800 }}
                        value={digit}
                        onChange={(e) => handleOtpChange(idx, e.target.value)}
                        onKeyDown={(e) => {
                          if (e.key === 'Backspace' && !digit && idx > 0) {
                            document.getElementById(`otp-box-${idx - 1}`)?.focus();
                          }
                        }}
                      />
                    ))}
                  </div>
                </div>

                <div style={{ display: 'flex', gap: '12px' }}>
                  <button type="button" className="btn btn-secondary" onClick={() => setOtpSent(false)}>
                    Back
                  </button>
                  <button type="submit" className="btn btn-primary" style={{ flex: 1 }} disabled={loading}>
                    {loading ? <Loader2 size={18} className="spin" style={{ animation: 'spin 1s linear infinite' }} /> : 'Verify Code & Proceed'}
                  </button>
                </div>
              </form>
            )}
          </div>
        )}

        {step === 2 && (
          <div>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 700, marginBottom: '8px' }}>
              Organization Details
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '24px' }}>
              Basic demographic information to establish your company portal.
            </p>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
              <div className="form-group">
                <label className="form-label">Official Company Name</label>
                <input
                  type="text"
                  className="form-input"
                  placeholder="Acme Corporation"
                  value={companyName}
                  onChange={(e) => setCompanyName(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label">Company Website URL</label>
                <input
                  type="url"
                  className="form-input"
                  placeholder="https://acme.com"
                  value={website}
                  onChange={(e) => setWebsite(e.target.value)}
                  required
                />
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
                <div className="form-group">
                  <label className="form-label">Industry</label>
                  <select className="form-input" value={industry} onChange={(e) => setIndustry(e.target.value)}>
                    <option value="Technology">Technology & Software</option>
                    <option value="Healthcare">Healthcare & Life Sciences</option>
                    <option value="Finance">Fintech & Banking</option>
                    <option value="Retail">E-commerce & Retail</option>
                    <option value="Manufacturing">Manufacturing & Hardware</option>
                    <option value="Other">Other</option>
                  </select>
                </div>

                <div className="form-group">
                  <label className="form-label">Company Size</label>
                  <select className="form-input" value={employeeCount} onChange={(e) => setEmployeeCount(e.target.value)}>
                    <option value="1-10">1-10 Employees</option>
                    <option value="11-50">11-50 Employees</option>
                    <option value="51-200">51-200 Employees</option>
                    <option value="201-500">201-500 Employees</option>
                    <option value="500+">500+ Employees</option>
                  </select>
                </div>
              </div>

              <div className="form-group">
                <label className="form-label">Headquarters Location</label>
                <input
                  type="text"
                  className="form-input"
                  placeholder="San Francisco, CA or Remote"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                />
              </div>

              <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '16px' }}>
                <button type="button" className="btn btn-secondary" onClick={() => setStep(1)}>
                  <ArrowLeft size={16} /> Previous
                </button>
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => {
                    if (!companyName) {
                      setErrorMessage('Company Name is required.');
                      return;
                    }
                    setErrorMessage(null);
                    setStep(3);
                  }}
                >
                  Continue to Branding <ArrowRight size={16} />
                </button>
              </div>
            </div>
          </div>
        )}

        {step === 3 && (
          <div>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 700, marginBottom: '8px' }}>
              Workspace URL & Branding
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '24px' }}>
              Configure your public recruitment portal and subpath.
            </p>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
              <div className="form-group">
                <label className="form-label">Custom Workspace Slug</label>
                <div style={{ display: 'flex', alignItems: 'center' }}>
                  <span style={{ padding: '10px 14px', background: 'var(--color-bg-alt)', border: '1px solid var(--color-border)', borderRight: 'none', borderRadius: 'var(--radius-sm) 0 0 var(--radius-sm)', color: 'var(--color-text-muted)', fontSize: '0.9rem' }}>
                    hyrrapp.com/c/
                  </span>
                  <input
                    type="text"
                    className="form-input"
                    style={{ borderRadius: '0 var(--radius-sm) var(--radius-sm) 0' }}
                    placeholder="acme"
                    value={slug}
                    onChange={(e) => setSlug(e.target.value.toLowerCase().replace(/[^a-z0-9-]/g, ''))}
                  />
                </div>
              </div>

              <div className="form-group">
                <label className="form-label">Company Bio / Tagline</label>
                <textarea
                  className="form-input"
                  rows={3}
                  placeholder="A brief overview of your company's mission and hiring culture..."
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                />
              </div>

              <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '16px' }}>
                <button type="button" className="btn btn-secondary" onClick={() => setStep(2)}>
                  <ArrowLeft size={16} /> Previous
                </button>
                <button type="button" className="btn btn-primary" onClick={() => setStep(4)}>
                  Continue to Verification <ArrowRight size={16} />
                </button>
              </div>
            </div>
          </div>
        )}

        {step === 4 && (
          <div>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 700, marginBottom: '8px' }}>
              Corporate Verification
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '24px' }}>
              Help us maintain a scam-free ecosystem by providing official business registration details.
            </p>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
              <div className="form-group">
                <label className="form-label">Tax ID / Business Registration Number (Optional for initial trial)</label>
                <input
                  type="text"
                  className="form-input"
                  placeholder="EIN, VAT, or Commercial Registry Number"
                  value={taxId}
                  onChange={(e) => setTaxId(e.target.value)}
                />
              </div>

              <div style={{ border: '2px dashed var(--color-border)', borderRadius: 'var(--radius-lg)', padding: '32px', textAlign: 'center', backgroundColor: 'var(--color-bg-alt)' }}>
                <Upload size={32} style={{ color: 'var(--color-text-muted)', marginBottom: '8px' }} />
                <div style={{ fontWeight: 600, fontSize: '0.95rem', marginBottom: '4px' }}>
                  Upload Business Certificate or Utility Bill (Optional)
                </div>
                <div style={{ color: 'var(--color-text-muted)', fontSize: '0.8rem' }}>
                  PDF, PNG, or JPG up to 10MB
                </div>
              </div>

              <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '16px' }}>
                <button type="button" className="btn btn-secondary" onClick={() => setStep(3)}>
                  <ArrowLeft size={16} /> Previous
                </button>
                <button type="button" className="btn btn-primary" onClick={() => setStep(5)}>
                  Continue to Team Invites <ArrowRight size={16} />
                </button>
              </div>
            </div>
          </div>
        )}

        {step === 5 && (
          <div>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 700, marginBottom: '8px' }}>
              Invite Recruitment Team
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '24px' }}>
              Add colleagues, recruiters, or hiring managers who should collaborate in your workspace.
            </p>

            <div style={{ display: 'flex', gap: '10px', marginBottom: '20px' }}>
              <input
                type="email"
                className="form-input"
                placeholder="colleague@yourcompany.com"
                value={teamInviteEmail}
                onChange={(e) => setTeamInviteEmail(e.target.value)}
              />
              <button type="button" className="btn btn-secondary" onClick={handleAddInvite}>
                Add Invite
              </button>
            </div>

            {teamInvites.length > 0 && (
              <div style={{ marginBottom: '24px' }}>
                <div style={{ fontSize: '0.85rem', fontWeight: 700, marginBottom: '8px', color: 'var(--color-text-secondary)' }}>
                  Invited Team Members ({teamInvites.length})
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
                  {teamInvites.map((inv, idx) => (
                    <span key={idx} className="badge-pill" style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}>
                      <Mail size={12} /> {inv}
                    </span>
                  ))}
                </div>
              </div>
            )}

            <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '16px' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setStep(4)}>
                <ArrowLeft size={16} /> Previous
              </button>
              <button type="button" className="btn btn-primary" onClick={() => setStep(6)}>
                Continue to Review <ArrowRight size={16} />
              </button>
            </div>
          </div>
        )}

        {step === 6 && (
          <form onSubmit={handleFinalSubmit}>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 700, marginBottom: '8px' }}>
              Review & Activate Workspace
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '24px' }}>
              Please review your organization setup details before provisioning your workspace.
            </p>

            <div style={{ background: 'var(--color-bg-alt)', borderRadius: 'var(--radius-md)', padding: '20px', marginBottom: '24px' }}>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '14px', fontSize: '0.9rem' }}>
                <div><strong>Company:</strong> {companyName || 'Not specified'}</div>
                <div><strong>Admin Email:</strong> {email}</div>
                <div><strong>Website:</strong> {website || 'None'}</div>
                <div><strong>Industry:</strong> {industry}</div>
                <div><strong>Team Size:</strong> {employeeCount}</div>
                <div><strong>Team Invites:</strong> {teamInvites.length} pending</div>
              </div>
            </div>

            <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px', marginBottom: '24px' }}>
              <input
                type="checkbox"
                id="terms-check"
                checked={agreedToTerms}
                onChange={(e) => setAgreedToTerms(e.target.checked)}
                style={{ marginTop: '4px' }}
                required
              />
              <label htmlFor="terms-check" style={{ fontSize: '0.875rem', color: 'var(--color-text-secondary)', cursor: 'pointer' }}>
                I agree to the <Link to="/terms" target="_blank" style={{ color: 'var(--color-primary)' }}>Terms of Service</Link> and <Link to="/privacy" target="_blank" style={{ color: 'var(--color-primary)' }}>Privacy Policy</Link>, and certify that I am an authorized representative of this organization.
              </label>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setStep(5)}>
                <ArrowLeft size={16} /> Previous
              </button>
              <button type="submit" className="btn btn-primary btn-lg" disabled={loading || !agreedToTerms}>
                {loading ? <Loader2 size={18} className="spin" style={{ animation: 'spin 1s linear infinite' }} /> : 'Activate Workspace & Launch'}
              </button>
            </div>
          </form>
        )}
      </div>
    </main>
  );
};

