import React from 'react';
import { User, Briefcase, FileText, Phone, MapPin, Sparkles, ArrowRight, Loader2, AlertCircle } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

interface RegisterProfileStepProps {
  firstName: string; setFirstName: (val: string) => void;
  lastName: string; setLastName: (val: string) => void;
  headline: string; setHeadline: (val: string) => void;
  bio: string; setBio: (val: string) => void;
  phone: string; setPhone: (val: string) => void;
  country: string; setCountry: (val: string) => void;
  city: string; setCity: (val: string) => void;
  currentStatus: string; setCurrentStatus: (val: string) => void;
  isLoading: boolean; errorMessage: string | null;
  onSubmit: (e: React.FormEvent) => void; onSkip: () => void;
}

export const RegisterProfileStep: React.FC<RegisterProfileStepProps> = ({
  firstName, setFirstName, lastName, setLastName, headline, setHeadline,
  bio, setBio, phone, setPhone, country, setCountry, city, setCity,
  currentStatus, setCurrentStatus, isLoading, errorMessage, onSubmit, onSkip,
}) => {
  const completionPercent = React.useMemo(() => {
    let score = 10;
    if (firstName.trim() && lastName.trim()) score += 10;
    if (headline.trim()) score += 10;
    if (bio.trim()) score += 10;
    return Math.min(score, 40);
  }, [firstName, lastName, headline, bio]);

  return (
    <form onSubmit={onSubmit} className="space-y-4" noValidate>
      <div className="text-center space-y-2 pb-2">
        <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 text-blue-700 border border-blue-200 text-xs font-semibold">
          <Sparkles size={13} className="text-blue-600 shrink-0" />
          <span>Initial Profile Setup ({completionPercent}% Complete)</span>
        </div>
        <h1 className={authStyles.title}>Tell us about yourself</h1>
        <p className={authStyles.subtitle}>
          Set up your core credentials to unlock 35%–40% profile completion across HirrApp talent network.
        </p>
        <div className="pt-2 max-w-xs mx-auto space-y-1">
          <div className="h-1.5 w-full bg-slate-100 rounded-full overflow-hidden">
            <div className="h-full bg-blue-600 transition-all duration-300 rounded-full" style={{ width: `${completionPercent}%` }} />
          </div>
          <span className="text-[10px] font-mono text-slate-400 block text-right font-medium">Target: 40% Profile Complete</span>
        </div>
      </div>

      {errorMessage && (
        <div role="alert" className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2.5`}>
          <AlertCircle className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          <span className="flex-1">{errorMessage}</span>
        </div>
      )}

      {/* First & Last Name */}
      <div className="grid grid-cols-2 gap-3">
        <div className={authStyles.fieldGroup}>
          <label htmlFor="reg-first-name" className={authStyles.label}>First name *</label>
          <div className="relative">
            <User className="w-4 h-4 text-slate-400 absolute left-3 top-3 pointer-events-none" />
            <input
              id="reg-first-name"
              type="text"
              required
              value={firstName}
              onChange={(e) => setFirstName(e.target.value)}
              placeholder="e.g. Alexandra"
              className={authStyles.inputWithLeftIcon}
              disabled={isLoading}
            />
          </div>
        </div>

        <div className={authStyles.fieldGroup}>
          <label htmlFor="reg-last-name" className={authStyles.label}>Last name *</label>
          <div className="relative">
            <User className="w-4 h-4 text-slate-400 absolute left-3 top-3 pointer-events-none" />
            <input
              id="reg-last-name"
              type="text"
              required
              value={lastName}
              onChange={(e) => setLastName(e.target.value)}
              placeholder="e.g. Vance"
              className={authStyles.inputWithLeftIcon}
              disabled={isLoading}
            />
          </div>
        </div>
      </div>

      {/* Professional Headline */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="reg-headline" className={authStyles.label}>Professional headline *</label>
        <div className="relative">
          <Briefcase className="w-4 h-4 text-slate-400 absolute left-3 top-3 pointer-events-none" />
          <input
            id="reg-headline"
            type="text"
            required
            value={headline}
            onChange={(e) => setHeadline(e.target.value)}
            placeholder="e.g. Full Stack Engineer | React & Spring Boot"
            className={authStyles.inputWithLeftIcon}
            disabled={isLoading}
          />
        </div>
      </div>

      {/* Bio / About Summary */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="reg-bio" className={authStyles.label}>Short bio / Career summary *</label>
        <div className="relative">
          <FileText className="w-4 h-4 text-slate-400 absolute left-3 top-3 pointer-events-none" />
          <textarea
            id="reg-bio"
            rows={2}
            required
            value={bio}
            onChange={(e) => setBio(e.target.value)}
            placeholder="Brief overview of your background, technical passions, and what drives you..."
            className="w-full pl-10 pr-3.5 py-2.5 text-xs bg-white border border-slate-200 rounded-xl text-slate-900 placeholder:text-slate-400 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 hover:border-slate-300 transition-all shadow-2xs resize-none"
            disabled={isLoading}
          />
        </div>
      </div>

      {/* Location (Country & City) */}
      <div className="grid grid-cols-2 gap-3">
        <div className={authStyles.fieldGroup}>
          <label htmlFor="reg-country" className={authStyles.label}>Country</label>
          <div className="relative">
            <MapPin className="w-4 h-4 text-slate-400 absolute left-3 top-3 pointer-events-none" />
            <input
              id="reg-country"
              type="text"
              value={country}
              onChange={(e) => setCountry(e.target.value)}
              placeholder="e.g. India"
              className={authStyles.inputWithLeftIcon}
              disabled={isLoading}
            />
          </div>
        </div>

        <div className={authStyles.fieldGroup}>
          <label htmlFor="reg-city" className={authStyles.label}>City</label>
          <input
            id="reg-city"
            type="text"
            value={city}
            onChange={(e) => setCity(e.target.value)}
            placeholder="e.g. Hyderabad"
            className={authStyles.input}
            disabled={isLoading}
          />
        </div>
      </div>

      {/* Phone Number & Status */}
      <div className="grid grid-cols-2 gap-3">
        <div className={authStyles.fieldGroup}>
          <label htmlFor="reg-phone" className={authStyles.label}>Phone (Optional)</label>
          <div className="relative">
            <Phone className="w-4 h-4 text-slate-400 absolute left-3 top-3 pointer-events-none" />
            <input
              id="reg-phone"
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="+1 (555) 019-2834"
              className={authStyles.inputWithLeftIcon}
              disabled={isLoading}
            />
          </div>
        </div>

        <div className={authStyles.fieldGroup}>
          <label htmlFor="reg-status" className={authStyles.label}>Career status</label>
          <select
            id="reg-status"
            value={currentStatus}
            onChange={(e) => setCurrentStatus(e.target.value)}
            className="w-full px-3 py-2.5 text-xs bg-white border border-slate-200 rounded-xl text-slate-800 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 min-h-[42px] cursor-pointer"
            disabled={isLoading}
          >
            <option value="WORKING_PROFESSIONAL">Working Professional</option>
            <option value="LOOKING_FOR_JOB">Open to Offers / Actively Looking</option>
            <option value="FRESHER">Recent Graduate / Fresher</option>
            <option value="STUDENT">Student</option>
            <option value="CAREER_SWITCHER">Career Switcher</option>
          </select>
        </div>
      </div>

      <div className="pt-2 space-y-2">
        <button
          type="submit"
          disabled={isLoading}
          className={`${authStyles.submitButton} cursor-pointer`}
        >
          {isLoading ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin text-white" />
              <span>Saving Profile...</span>
            </>
          ) : (
            <>
              <span>Save &amp; Continue to Workspace</span>
              <ArrowRight className="w-4 h-4 transition-transform group-hover:translate-x-1" />
            </>
          )}
        </button>

        <button
          type="button"
          disabled={isLoading}
          onClick={onSkip}
          className="w-full text-center text-xs text-slate-500 hover:text-slate-800 font-medium py-1 transition-colors cursor-pointer"
        >
          Skip for now and finish later
        </button>
      </div>
    </form>
  );
};
