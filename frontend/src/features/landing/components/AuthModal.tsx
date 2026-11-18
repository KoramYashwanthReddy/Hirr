import React, { useState, useEffect, useRef, FormEvent } from 'react';
import { X, Eye, EyeOff, Loader2, AlertCircle, CheckCircle2 } from 'lucide-react';
import { authApi } from '../../auth/api/auth.api';
import { ROLE_REDIRECT_MAP } from '../../auth/data/auth.data';

interface AuthModalProps {
  isOpen: boolean;
  onClose: () => void;
  initialMode?: 'login' | 'register';
}

export const AuthModal: React.FC<AuthModalProps> = ({
  isOpen,
  onClose,
  initialMode = 'login',
}) => {
  const [mode, setMode] = useState<'login' | 'register'>(initialMode);
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [rememberMe, setRememberMe] = useState(false);

  const modalRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setMode(initialMode);
    setErrorMessage(null);
    setSuccessMessage(null);
  }, [initialMode, isOpen]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const handleLoginSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);
    setLoading(true);

    try {
      const res = await authApi.login({ email, password, rememberMe });
      if (!res.success) {
        setErrorMessage(res.message || 'Login failed. Please verify your credentials.');
        return;
      }
      if (res.data?.requiresTwoFactor) {
        window.location.replace('/auth/2fa/');
        return;
      }
      const role = res.data?.user?.role || 'USER';
      window.location.replace(ROLE_REDIRECT_MAP[role] || '/app/user/');
    } catch {
      setErrorMessage('Network error during login. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleRegisterSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);
    setLoading(true);

    try {
      const res = await fetch('/api/auth/register', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ firstName, lastName, email, password }),
      });
      const data = await res.json().catch(() => ({ success: false }));

      if (!res.ok || !data.success) {
        setErrorMessage(data.message || 'Failed to create account. Please check your information.');
        return;
      }

      setMode('login');
      setSuccessMessage('Account created successfully! Please sign in with your credentials.');
    } catch {
      setErrorMessage('Network error creating account. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 backdrop-blur-xs p-4 animate-in fade-in duration-150"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-labelledby="auth-modal-title"
    >
      <div
        className="relative w-full max-w-md bg-white rounded-2xl shadow-xl border border-slate-subtle p-6 sm:p-8"
        ref={modalRef}
        onClick={(e) => e.stopPropagation()}
      >
        <button
          className="absolute top-4 right-4 text-ink-muted hover:text-ink-primary p-1 rounded-lg hover:bg-slate-100 transition-colors"
          onClick={onClose}
          aria-label="Close modal"
        >
          <X className="w-5 h-5" />
        </button>

        {/* Tab Buttons */}
        <div className="flex border-b border-slate-subtle mb-6">
          <button
            type="button"
            onClick={() => {
              setMode('login');
              setErrorMessage(null);
              setSuccessMessage(null);
            }}
            className={`flex-1 pb-3 text-sm font-semibold transition-colors border-b-2 ${
              mode === 'login'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-ink-muted hover:text-ink-primary'
            }`}
          >
            Sign In
          </button>
          <button
            type="button"
            onClick={() => {
              setMode('register');
              setErrorMessage(null);
              setSuccessMessage(null);
            }}
            className={`flex-1 pb-3 text-sm font-semibold transition-colors border-b-2 ${
              mode === 'register'
                ? 'border-blue-600 text-blue-600'
                : 'border-transparent text-ink-muted hover:text-ink-primary'
            }`}
          >
            Create Account
          </button>
        </div>

        {errorMessage && (
          <div
            role="alert"
            className="mb-4 p-3 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs flex items-start gap-2"
          >
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{errorMessage}</span>
          </div>
        )}

        {successMessage && (
          <div
            role="status"
            className="mb-4 p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-700 text-xs flex items-start gap-2"
          >
            <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{successMessage}</span>
          </div>
        )}

        {mode === 'login' ? (
          <form onSubmit={handleLoginSubmit} className="space-y-4">
            <div>
              <label className="block text-xs font-semibold text-ink-secondary mb-1" htmlFor="modal-email">
                Work Email Address
              </label>
              <input
                id="modal-email"
                type="email"
                className="w-full px-3.5 py-2.5 text-sm rounded-lg border border-slate-subtle focus:border-blue-600 focus:ring-2 focus:ring-blue-600/15 focus:outline-none"
                placeholder="name@company.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                autoComplete="email"
              />
            </div>

            <div>
              <div className="flex justify-between items-center mb-1">
                <label className="text-xs font-semibold text-ink-secondary" htmlFor="modal-password">
                  Password
                </label>
                <a href="/auth/forgot-password/" className="text-xs text-blue-600 hover:underline">
                  Forgot?
                </a>
              </div>
              <div className="relative">
                <input
                  id="modal-password"
                  type={showPassword ? 'text' : 'password'}
                  className="w-full px-3.5 py-2.5 pr-10 text-sm rounded-lg border border-slate-subtle focus:border-blue-600 focus:ring-2 focus:ring-blue-600/15 focus:outline-none"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  autoComplete="current-password"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-ink-muted hover:text-ink-primary"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <input
                type="checkbox"
                id="modal-remember"
                checked={rememberMe}
                onChange={(e) => setRememberMe(e.target.checked)}
                className="h-4 w-4 rounded border-slate-subtle text-blue-600 focus:ring-blue-500/20"
              />
              <label htmlFor="modal-remember" className="text-xs text-ink-muted cursor-pointer">
                Remember my email on this device
              </label>
            </div>

            <button
              type="submit"
              className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold bg-[#0F172A] hover:bg-[#1E293B] text-white flex items-center justify-center gap-2 transition-colors"
              disabled={loading}
            >
              {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : 'Sign In to Workspace'}
            </button>
          </form>
        ) : (
          <form onSubmit={handleRegisterSubmit} className="space-y-3.5">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-semibold text-ink-secondary mb-1" htmlFor="modal-first-name">
                  First Name
                </label>
                <input
                  id="modal-first-name"
                  type="text"
                  className="w-full px-3 py-2 text-sm rounded-lg border border-slate-subtle focus:border-blue-600 focus:ring-2 focus:ring-blue-600/15 focus:outline-none"
                  placeholder="Jane"
                  value={firstName}
                  onChange={(e) => setFirstName(e.target.value)}
                  required
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-ink-secondary mb-1" htmlFor="modal-last-name">
                  Last Name
                </label>
                <input
                  id="modal-last-name"
                  type="text"
                  className="w-full px-3 py-2 text-sm rounded-lg border border-slate-subtle focus:border-blue-600 focus:ring-2 focus:ring-blue-600/15 focus:outline-none"
                  placeholder="Doe"
                  value={lastName}
                  onChange={(e) => setLastName(e.target.value)}
                  required
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-semibold text-ink-secondary mb-1" htmlFor="modal-reg-email">
                Work Email
              </label>
              <input
                id="modal-reg-email"
                type="email"
                className="w-full px-3.5 py-2 text-sm rounded-lg border border-slate-subtle focus:border-blue-600 focus:ring-2 focus:ring-blue-600/15 focus:outline-none"
                placeholder="jane.doe@company.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-ink-secondary mb-1" htmlFor="modal-reg-password">
                Password
              </label>
              <div className="relative">
                <input
                  id="modal-reg-password"
                  type={showPassword ? 'text' : 'password'}
                  className="w-full px-3.5 py-2 pr-10 text-sm rounded-lg border border-slate-subtle focus:border-blue-600 focus:ring-2 focus:ring-blue-600/15 focus:outline-none"
                  placeholder="••••••••"
                  minLength={6}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-ink-muted hover:text-ink-primary"
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            <button
              type="submit"
              className="w-full py-2.5 px-4 rounded-xl text-sm font-semibold bg-[#0F172A] hover:bg-[#1E293B] text-white flex items-center justify-center gap-2 transition-colors mt-2"
              disabled={loading}
            >
              {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : 'Create Account'}
            </button>
          </form>
        )}

        <div className="mt-4 pt-3 border-t border-slate-subtle text-center text-xs text-ink-muted">
          Prefer full-screen?{' '}
          <a
            href={mode === 'login' ? '/login' : '/auth/register/'}
            className="text-blue-600 font-semibold hover:underline"
          >
            {mode === 'login' ? 'Open Full Login Page →' : 'Open Full Registration Page →'}
          </a>
        </div>
      </div>
    </div>
  );
};
