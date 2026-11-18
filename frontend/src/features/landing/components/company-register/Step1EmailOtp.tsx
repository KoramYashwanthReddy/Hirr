import React, { useState, useEffect } from 'react';
import { Eye, EyeOff, ArrowRight, Loader2, ShieldCheck, User, Mail, Lock, Phone } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';
import { SixDigitOtpInput } from '../../../auth/components/SixDigitOtpInput';

interface Step1Props {
  firstName: string; setFirstName: (val: string) => void;
  lastName: string; setLastName: (val: string) => void;
  workEmail: string; setWorkEmail: (val: string) => void;
  password: string; setPassword: (val: string) => void;
  phone: string; setPhone: (val: string) => void;
  otpCode: string[]; setOtpCode: (val: string[]) => void;
  otpSent: boolean; loading: boolean;
  onSendOtp: (e: React.FormEvent) => void;
  onVerifyOtp: (override?: string) => void;
}

export const Step1EmailOtp: React.FC<Step1Props> = ({
  firstName, setFirstName, lastName, setLastName,
  workEmail, setWorkEmail, password, setPassword,
  phone, setPhone, otpCode, setOtpCode, otpSent,
  loading, onSendOtp, onVerifyOtp,
}) => {
  const [showPassword, setShowPassword] = useState(false);
  const [resendCountdown, setResendCountdown] = useState(60);

  useEffect(() => {
    if (!otpSent || resendCountdown <= 0) return;
    const timer = setInterval(() => setResendCountdown((c) => c - 1), 1000);
    return () => clearInterval(timer);
  }, [otpSent, resendCountdown]);

  const otpString = otpCode.join('');

  const handleOtpChange = (newVal: string) => {
    const arr = Array.from({ length: 6 }, (_, i) => newVal[i] || '');
    setOtpCode(arr);
  };

  return (
    <div>
      <div className="mb-6 sm:mb-8">
        <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-blue-50 border border-blue-100 text-[11px] font-semibold text-blue-700 tracking-wide mb-2.5 uppercase">
          <ShieldCheck size={12} className="text-blue-600" />
          <span>Step 1 of 6 &bull; Primary Admin</span>
        </div>
        <h1 className="text-xl sm:text-2xl font-bold font-display tracking-tight text-slate-900">
          Verify Work Email &amp; Set Admin Credentials
        </h1>
        <p className="mt-1.5 text-xs sm:text-sm text-slate-500 leading-relaxed">
          Create the foundational primary administrator account for your company workspace.
        </p>
      </div>

      {!otpSent ? (
        <form onSubmit={onSendOtp} className="space-y-4 sm:space-y-5" noValidate>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className={authStyles.fieldGroup}>
              <label htmlFor="reg-co-fname" className={authStyles.label}>
                First Name <span className="text-blue-600">*</span>
              </label>
              <div className="relative rounded-xl shadow-2xs group">
                <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-slate-400 group-focus-within:text-blue-600 transition-colors">
                  <User size={15} />
                </div>
                <input
                  id="reg-co-fname" type="text" required placeholder="Alex"
                  value={firstName} onChange={(e) => setFirstName(e.target.value)}
                  disabled={loading} className={authStyles.inputWithLeftIcon}
                />
              </div>
            </div>

            <div className={authStyles.fieldGroup}>
              <label htmlFor="reg-co-lname" className={authStyles.label}>
                Last Name <span className="text-blue-600">*</span>
              </label>
              <div className="relative rounded-xl shadow-2xs group">
                <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-slate-400 group-focus-within:text-blue-600 transition-colors">
                  <User size={15} />
                </div>
                <input
                  id="reg-co-lname" type="text" required placeholder="Taylor"
                  value={lastName} onChange={(e) => setLastName(e.target.value)}
                  disabled={loading} className={authStyles.inputWithLeftIcon}
                />
              </div>
            </div>
          </div>

          <div className={authStyles.fieldGroup}>
            <label htmlFor="reg-co-email" className={authStyles.label}>
              Corporate Work Email <span className="text-blue-600">*</span>
            </label>
            <div className="relative rounded-xl shadow-2xs group">
              <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-slate-400 group-focus-within:text-blue-600 transition-colors">
                <Mail size={15} />
              </div>
              <input
                id="reg-co-email" type="email" required placeholder="recruiter@yourcompany.com"
                value={workEmail} onChange={(e) => setWorkEmail(e.target.value)}
                disabled={loading} autoComplete="email" className={authStyles.inputWithLeftIcon}
              />
            </div>
            <p className="flex items-start gap-1.5 text-[11px] text-slate-500 mt-1.5 leading-normal">
              <span className="inline-block w-1.5 h-1.5 rounded-full bg-blue-500 mt-1 shrink-0" aria-hidden="true" />
              <span>Corporate domains receive instant automated validation. Personal email providers require manual review.</span>
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className={authStyles.fieldGroup}>
              <label htmlFor="reg-co-pass" className={authStyles.label}>
                Admin Password <span className="text-blue-600">*</span>{' '}
                <span className="font-normal text-slate-400 text-[10px] sm:text-[11px]">(min 8 chars)</span>
              </label>
              <div className="relative rounded-xl shadow-2xs group">
                <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-slate-400 group-focus-within:text-blue-600 transition-colors">
                  <Lock size={15} />
                </div>
                <input
                  id="reg-co-pass" type={showPassword ? 'text' : 'password'} required minLength={8}
                  placeholder="••••••••••••" value={password} onChange={(e) => setPassword(e.target.value)}
                  disabled={loading} autoComplete="new-password" className={authStyles.inputWithBothIcons}
                />
                <button
                  type="button" onClick={() => setShowPassword(!showPassword)}
                  className="absolute inset-y-0 right-0 flex items-center pr-3.5 text-slate-400 hover:text-slate-700 transition-colors cursor-pointer"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                </button>
              </div>
            </div>

            <div className={authStyles.fieldGroup}>
              <label htmlFor="reg-co-phone" className={authStyles.label}>
                Phone Number <span className="font-normal text-slate-400 text-[10px] sm:text-[11px]">(Optional)</span>
              </label>
              <div className="relative rounded-xl shadow-2xs group">
                <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-slate-400 group-focus-within:text-blue-600 transition-colors">
                  <Phone size={15} />
                </div>
                <input
                  id="reg-co-phone" type="tel" placeholder="+1 (555) 000-0000"
                  value={phone} onChange={(e) => setPhone(e.target.value)}
                  disabled={loading} className={authStyles.inputWithLeftIcon}
                />
              </div>
            </div>
          </div>

          <button
            type="submit"
            disabled={loading || !workEmail || !firstName || !lastName || !password}
            className="w-full flex items-center justify-center gap-2 py-3 px-6 rounded-xl text-sm font-semibold transition-all duration-150 min-h-[46px] cursor-pointer shadow-xs hover:shadow-sm active:scale-[0.99] disabled:scale-100 disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400 disabled:border disabled:border-slate-200 disabled:shadow-none bg-slate-900 hover:bg-slate-800 text-white group mt-2"
          >
            {loading ? (
              <span className="flex items-center gap-2">
                <Loader2 size={16} className="animate-spin" /> Dispatching Code...
              </span>
            ) : (
              <span className="flex items-center gap-2">
                Send 6-Digit Verification Code <ArrowRight size={16} className="transition-transform group-hover:translate-x-0.5 group-disabled:translate-x-0" />
              </span>
            )}
          </button>

          <div className="flex items-center justify-center gap-1.5 pt-1 text-[11px] text-slate-400">
            <ShieldCheck size={13} className="text-emerald-600 shrink-0" />
            <span>Enterprise 256-bit TLS encryption &bull; SOC 2 Type II compliant</span>
          </div>
        </form>
      ) : (
        <div className="flex flex-col items-center text-center py-2 animate-in fade-in duration-200">
          <div className="mb-3.5 flex h-13 w-13 items-center justify-center rounded-full bg-blue-50 text-blue-600 ring-8 ring-blue-50/50">
            <ShieldCheck size={24} />
          </div>

          <h2 className="text-xl font-bold font-display text-slate-900">
            Verify Email Code
          </h2>
          <p className="mt-2 max-w-sm text-xs sm:text-sm text-slate-500 leading-relaxed">
            Enter the 6-digit confirmation code sent to{' '}
            <strong className="text-slate-900 break-all">{workEmail}</strong>
          </p>

          <div className="my-6 w-full flex justify-center">
            <SixDigitOtpInput
              value={otpString}
              onChange={handleOtpChange}
              onComplete={(fullCode) => onVerifyOtp(fullCode)}
              disabled={loading}
            />
          </div>

          <div className="flex flex-col items-center gap-3 w-full">
            <button
              type="button"
              onClick={() => onVerifyOtp()}
              disabled={loading || otpString.length < 6}
              className="w-full flex items-center justify-center gap-2 py-3 px-6 rounded-xl text-sm font-semibold transition-all duration-150 min-h-[46px] cursor-pointer shadow-xs hover:shadow-sm active:scale-[0.99] disabled:scale-100 disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400 disabled:border disabled:border-slate-200 disabled:shadow-none bg-slate-900 hover:bg-slate-800 text-white group"
            >
              {loading ? (
                <span className="flex items-center gap-2">
                  <Loader2 size={16} className="animate-spin" /> Verifying Code...
                </span>
              ) : (
                <span className="flex items-center gap-2">
                  Verify &amp; Continue <ArrowRight size={16} className="transition-transform group-hover:translate-x-0.5" />
                </span>
              )}
            </button>

            <div className="flex items-center justify-between w-full text-xs text-slate-500 pt-2 px-1">
              <span>Didn&apos;t receive the code?</span>
              <button
                type="button"
                onClick={onSendOtp}
                disabled={loading || resendCountdown > 0}
                className="font-semibold text-blue-600 hover:text-blue-700 hover:underline disabled:text-slate-400 disabled:no-underline transition-colors cursor-pointer disabled:cursor-not-allowed"
              >
                {resendCountdown > 0 ? `Resend code (${resendCountdown}s)` : 'Resend code'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
