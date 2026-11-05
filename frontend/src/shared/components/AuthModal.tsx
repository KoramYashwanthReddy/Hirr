import React, { useState, useEffect, useRef } from 'react';
import { X, Eye, EyeOff, Loader2 } from 'lucide-react';
import { landingApi } from '../../core/api/client';

interface AuthModalProps {
  isOpen: boolean;
  onClose: () => void;
  initialMode?: 'login' | 'register';
}

export const AuthModal: React.FC<AuthModalProps> = ({ isOpen, onClose, initialMode = 'login' }) => {
  const [mode, setMode] = useState<'login' | 'register'>(initialMode);
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Form states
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

  const getRoleRedirectUrl = (role?: string) => {
    switch (role) {
      case 'SUPER_ADMIN':
        return '/app/superadmin/';
      case 'ADMIN':
        return '/app/admin/';
      case 'COMPANY_OWNER':
        return '/app/company-owner/dashboard/dashboard.html';
      case 'COMPANY_ADMIN':
        return '/app/company-admin/';
      case 'RECRUITER':
        return '/app/recruiter/';
      case 'HIRING_MANAGER':
        return '/app/hiring-manager/';
      case 'INTERVIEWER':
        return '/app/interviewer/';
      case 'USER':
      case 'CANDIDATE':
      default:
        return '/app/user/';
    }
  };

  const handleLoginSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);
    setLoading(true);

    try {
      const res = await landingApi.post<{
        success: boolean;
        message?: string;
        data?: {
          accessToken?: string;
          refreshToken?: string;
          user?: { email: string; role: string };
          requiresTwoFactor?: boolean;
          tempToken?: string;
          twoFactorEmail?: string;
        };
      }>('/api/auth/login', { email, password });

      if (res.data?.requiresTwoFactor) {
        sessionStorage.setItem('hyrr_2fa_temp_token', res.data.tempToken || '');
        sessionStorage.setItem('hyrr_2fa_email', res.data.twoFactorEmail || email);
        window.location.replace('/auth/2fa/');
        return;
      }

      if (res.data?.accessToken) {
        localStorage.setItem('hyrr_access_token', res.data.accessToken);
        localStorage.setItem('token', res.data.accessToken);
        if (res.data.refreshToken) {
          localStorage.setItem('hyrr_refresh_token', res.data.refreshToken);
        }
        if (res.data.user) {
          localStorage.setItem('hyrr_user_data', JSON.stringify(res.data.user));
          localStorage.setItem('user', JSON.stringify(res.data.user));
        }

        if (rememberMe) {
          localStorage.setItem('hyrr_remembered_email', email);
        }

        const isTrusted = localStorage.getItem('hyrr_trusted_device_choice') === 'TRUST';
        if (isTrusted) {
          const target = getRoleRedirectUrl(res.data.user?.role);
          window.location.replace(target);
        } else {
          // Direct straight to role dashboard for seamless UX
          const target = getRoleRedirectUrl(res.data.user?.role);
          window.location.replace(target);
        }
      }
    } catch (err: unknown) {
      const error = err as Error;
      let msg = error.message || 'Login failed. Please verify your credentials.';
      if (msg.toLowerCase().includes('bad credentials')) {
        msg = 'Incorrect email or password. Please verify your registered email and try again.';
      }
      setErrorMessage(msg);
    } finally {
      setLoading(false);
    }
  };

  const handleRegisterSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);
    setLoading(true);

    try {
      await landingApi.post<{
        success: boolean;
        message?: string;
        data?: {
          id?: number;
          accessToken?: string;
          refreshToken?: string;
          user?: { email: string; role: string };
        };
      }>('/api/auth/register', {
        firstName,
        lastName,
        email,
        password,
      });

      // Seamlessly auto-login the registered user
      try {
        const loginRes = await landingApi.post<{
          success: boolean;
          message?: string;
          data?: {
            accessToken?: string;
            refreshToken?: string;
            user?: { email: string; role: string };
          };
        }>('/api/auth/login', { email, password });

        if (loginRes.data?.accessToken) {
          localStorage.setItem('hyrr_access_token', loginRes.data.accessToken);
          localStorage.setItem('token', loginRes.data.accessToken);
          if (loginRes.data.refreshToken) {
            localStorage.setItem('hyrr_refresh_token', loginRes.data.refreshToken);
          }
          if (loginRes.data.user) {
            localStorage.setItem('hyrr_user_data', JSON.stringify(loginRes.data.user));
            localStorage.setItem('user', JSON.stringify(loginRes.data.user));
          }
          const target = getRoleRedirectUrl(loginRes.data.user?.role);
          window.location.replace(target);
          return;
        }
      } catch {
        // If auto-login requires explicit password submission
        setMode('login');
        setSuccessMessage('Account created successfully! Please sign in with your password.');
        return;
      }

      setMode('login');
      setSuccessMessage('Account created successfully! Please sign in with your credentials.');
    } catch (err: unknown) {
      const error = err as Error;
      setErrorMessage(error.message || 'Failed to create account. Please check your information.');
    } finally {
      setLoading(false);
    }
  };

  const handleOAuth = (provider: 'google' | 'microsoft') => {
    window.location.href = `/api/auth/oauth/${provider}`;
  };

  return (
    <div className="modal-overlay" onClick={onClose} role="dialog" aria-modal="true" aria-labelledby="auth-modal-title">
      <div className="modal-content react-fade-in" ref={modalRef} onClick={(e) => e.stopPropagation()}>
        <button className="modal-close-btn" onClick={onClose} aria-label="Close modal">
          <X size={20} />
        </button>

        {/* Tab Buttons */}
        <div style={{ display: 'flex', borderBottom: '1px solid var(--color-border)', marginBottom: '24px' }}>
          <button
            type="button"
            onClick={() => {
              setMode('login');
              setErrorMessage(null);
              setSuccessMessage(null);
            }}
            style={{
              flex: 1,
              padding: '12px 16px',
              border: 'none',
              background: 'none',
              fontWeight: mode === 'login' ? 700 : 500,
              color: mode === 'login' ? 'var(--color-primary)' : 'var(--color-text-muted)',
              borderBottom: mode === 'login' ? '2px solid var(--color-primary)' : '2px solid transparent',
              cursor: 'pointer',
              fontSize: '1rem',
            }}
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
            style={{
              flex: 1,
              padding: '12px 16px',
              border: 'none',
              background: 'none',
              fontWeight: mode === 'register' ? 700 : 500,
              color: mode === 'register' ? 'var(--color-primary)' : 'var(--color-text-muted)',
              borderBottom: mode === 'register' ? '2px solid var(--color-primary)' : '2px solid transparent',
              cursor: 'pointer',
              fontSize: '1rem',
            }}
          >
            Create Account
          </button>
        </div>

        {errorMessage && (
          <div
            role="alert"
            style={{
              backgroundColor: '#FEF2F2',
              color: '#DC2626',
              padding: '12px 16px',
              borderRadius: 'var(--radius-sm, 6px)',
              fontSize: '0.875rem',
              marginBottom: '16px',
              border: '1px solid #FCA5A5',
            }}
          >
            {errorMessage}
          </div>
        )}

        {successMessage && (
          <div
            role="status"
            style={{
              backgroundColor: '#ECFDF5',
              color: '#059669',
              padding: '12px 16px',
              borderRadius: 'var(--radius-sm, 6px)',
              fontSize: '0.875rem',
              marginBottom: '16px',
              border: '1px solid #A7F3D0',
            }}
          >
            {successMessage}
          </div>
        )}

        {/* Social SSO Group */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginBottom: '20px' }}>
          <button
            type="button"
            onClick={() => handleOAuth('google')}
            className="btn btn-secondary"
            style={{ width: '100%', display: 'flex', alignItems: 'center', justifyContent: 'center', gap: '10px' }}
          >
            <svg width="18" height="18" viewBox="0 0 24 24">
              <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" />
              <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
              <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z" />
              <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z" />
            </svg>
            Continue with Google
          </button>
          <button
            type="button"
            onClick={() => handleOAuth('microsoft')}
            className="btn btn-secondary"
            style={{ width: '100%', display: 'flex', alignItems: 'center', justifyContent: 'center', gap: '10px' }}
          >
            <svg width="18" height="18" viewBox="0 0 23 23">
              <path fill="#f35325" d="M1 1h10v10H1z" />
              <path fill="#81bc06" d="M12 1h10v10H12z" />
              <path fill="#05a6f0" d="M1 12h10v10H1z" />
              <path fill="#ffba08" d="M12 12h10v10H12z" />
            </svg>
            Continue with Microsoft
          </button>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', margin: '20px 0', color: 'var(--color-text-muted)' }}>
          <div style={{ flex: 1, height: '1px', backgroundColor: 'var(--color-border)' }}></div>
          <span style={{ padding: '0 12px', fontSize: '0.8rem', textTransform: 'uppercase' }}>or with email</span>
          <div style={{ flex: 1, height: '1px', backgroundColor: 'var(--color-border)' }}></div>
        </div>

        {mode === 'login' ? (
          <form onSubmit={handleLoginSubmit}>
            <div className="form-group" style={{ marginBottom: '16px' }}>
              <label className="form-label" htmlFor="modal-email">Work Email Address</label>
              <input
                id="modal-email"
                type="email"
                className="form-input"
                placeholder="name@company.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                autoComplete="email"
              />
            </div>

            <div className="form-group" style={{ marginBottom: '16px', position: 'relative' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <label className="form-label" htmlFor="modal-password">Password</label>
                <a href="/auth/forgot-password/" style={{ fontSize: '0.85rem', color: 'var(--color-primary)' }}>
                  Forgot?
                </a>
              </div>
              <div style={{ position: 'relative' }}>
                <input
                  id="modal-password"
                  type={showPassword ? 'text' : 'password'}
                  className="form-input"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  autoComplete="current-password"
                  style={{ paddingRight: '40px' }}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  style={{
                    position: 'absolute',
                    right: '12px',
                    top: '50%',
                    transform: 'translateY(-50%)',
                    background: 'none',
                    border: 'none',
                    cursor: 'pointer',
                    color: 'var(--color-text-muted)',
                  }}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '20px' }}>
              <input
                type="checkbox"
                id="modal-remember"
                checked={rememberMe}
                onChange={(e) => setRememberMe(e.target.checked)}
              />
              <label htmlFor="modal-remember" style={{ fontSize: '0.875rem', color: 'var(--color-text-secondary)', cursor: 'pointer' }}>
                Remember my email on this device
              </label>
            </div>

            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={loading}>
              {loading ? <Loader2 size={18} className="spin" style={{ animation: 'spin 1s linear infinite' }} /> : 'Sign In to Workspace'}
            </button>
          </form>
        ) : (
          <form onSubmit={handleRegisterSubmit}>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '12px', marginBottom: '16px' }}>
              <div className="form-group">
                <label className="form-label" htmlFor="modal-first-name">First Name</label>
                <input
                  id="modal-first-name"
                  type="text"
                  className="form-input"
                  placeholder="Jane"
                  value={firstName}
                  onChange={(e) => setFirstName(e.target.value)}
                  required
                />
              </div>
              <div className="form-group">
                <label className="form-label" htmlFor="modal-last-name">Last Name</label>
                <input
                  id="modal-last-name"
                  type="text"
                  className="form-input"
                  placeholder="Doe"
                  value={lastName}
                  onChange={(e) => setLastName(e.target.value)}
                  required
                />
              </div>
            </div>

            <div className="form-group" style={{ marginBottom: '16px' }}>
              <label className="form-label" htmlFor="modal-reg-email">Work Email</label>
              <input
                id="modal-reg-email"
                type="email"
                className="form-input"
                placeholder="jane.doe@company.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </div>

            <div className="form-group" style={{ marginBottom: '20px', position: 'relative' }}>
              <label className="form-label" htmlFor="modal-reg-password">Password (Minimum 6 characters)</label>
              <div style={{ position: 'relative' }}>
                <input
                  id="modal-reg-password"
                  type={showPassword ? 'text' : 'password'}
                  className="form-input"
                  placeholder="••••••••"
                  minLength={6}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  style={{ paddingRight: '40px' }}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  style={{
                    position: 'absolute',
                    right: '12px',
                    top: '50%',
                    transform: 'translateY(-50%)',
                    background: 'none',
                    border: 'none',
                    cursor: 'pointer',
                    color: 'var(--color-text-muted)',
                  }}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </div>

            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={loading}>
              {loading ? <Loader2 size={18} className="spin" style={{ animation: 'spin 1s linear infinite' }} /> : 'Create Account'}
            </button>
          </form>
        )}

        {/* Dedicated Full Page Option */}
        <div style={{ marginTop: '20px', textAlign: 'center', fontSize: '0.8125rem', color: 'var(--color-text-muted)' }}>
          Prefer the full-screen view?{' '}
          <a
            href={mode === 'login' ? '/auth/login/' : '/auth/register/'}
            style={{ color: 'var(--color-primary)', fontWeight: 600, textDecoration: 'none' }}
          >
            {mode === 'login' ? 'Open Dedicated Sign-in Page →' : 'Open Dedicated Registration Page →'}
          </a>
        </div>
      </div>
    </div>
  );
};
