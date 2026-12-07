import React, { useMemo } from 'react';
import { Link } from 'react-router-dom';
import '../styles/support-portal.css';
import { SupportNavKey } from '../types/support-common.types';
import { SUPPORT_NAV_ROUTES } from '../data/support-nav.data';
import { performSupportLogout } from '../api/support-http';
import { getCurrentUserRole, hasRememberedBrowserSession } from '../../../../../../core/auth/session';

interface SupportShellProps {
  activeNav: SupportNavKey;
  roleCode: string;
  badgeText: string;
  badgeBg?: string;
  badgeColor?: string;
  title: string;
  subtitle: string;
  subtitleColor?: string;
  pillText: string;
  pillBg?: string;
  pillColor?: string;
  requiredRoles?: string[];
  headerActions?: React.ReactNode;
  children: React.ReactNode;
}

export const SupportShell: React.FC<SupportShellProps> = ({
  activeNav,
  badgeText,
  badgeBg = 'linear-gradient(135deg, #0284c7, #38bdf8)',
  badgeColor = '#ffffff',
  title,
  subtitle,
  subtitleColor = '#38bdf8',
  pillText,
  pillBg = 'rgba(56, 189, 248, 0.2)',
  pillColor = '#38bdf8',
  requiredRoles = [],
  headerActions,
  children,
}) => {
  const currentRole = useMemo(() => (getCurrentUserRole() || 'SUPPORT_ADMIN').toUpperCase(), []);
  const hasSession = useMemo(() => hasRememberedBrowserSession(), []);

  const isAuthorized = useMemo(() => {
    if (!hasSession || requiredRoles.length === 0) return true;
    return requiredRoles.includes(currentRole) || ['ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'].includes(currentRole);
  }, [hasSession, requiredRoles, currentRole]);

  const visibleNav = useMemo(
    () => SUPPORT_NAV_ROUTES.filter((r) => !hasSession || r.roles.includes(currentRole)),
    [hasSession, currentRole],
  );

  return (
    <div className="ticket-portal-body">
      <a href="#main-content" className="support-skip-link">
        Skip to main content
      </a>

      <nav className="support-nav-bar" aria-label="Support Role Navigation">
        <div className="support-nav-tabs" role="tablist">
          {visibleNav.map((item) => (
            <Link
              key={item.key}
              to={item.href}
              className={`support-nav-tab-link${activeNav === item.key ? ' active' : ''}`}
            >
              {item.title}
            </Link>
          ))}
        </div>
        <span style={{ fontSize: 11, color: '#64748b', fontFamily: 'monospace' }}>
          Role: {hasSession ? currentRole : 'SESSION_PREVIEW'}
        </span>
      </nav>

      <header className="ticket-portal-header">
        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <div
            style={{
              width: 38,
              height: 38,
              borderRadius: 10,
              background: badgeBg,
              color: badgeColor,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontWeight: 800,
              fontSize: 13,
              flexShrink: 0,
            }}
          >
            {badgeText}
          </div>
          <div>
            <h1 style={{ fontSize: 18, fontWeight: 700, color: '#f8fafc', margin: 0 }}>{title}</h1>
            <span style={{ fontSize: 12, color: subtitleColor, fontWeight: 600 }}>{subtitle}</span>
          </div>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
          <span className="ticket-badge-pill" style={{ background: pillBg, color: pillColor, borderColor: pillBg }}>
            {pillText}
          </span>
          {headerActions}
          <button
            type="button"
            className="ticket-btn ticket-btn-secondary"
            onClick={() => void performSupportLogout()}
          >
            Logout
          </button>
        </div>
      </header>

      <main id="main-content" tabIndex={-1} className="ticket-portal-content">
        {!isAuthorized ? (
          <div className="support-access-denied-container" role="alert">
            <h2 style={{ color: '#f87171', fontSize: 20, margin: '0 0 8px 0' }}>
              Access Restricted &bull; 403 Forbidden
            </h2>
            <p style={{ color: '#cbd5e1', fontSize: 13, marginBottom: 18 }}>
              Your current role ({currentRole}) is not authorized for {title}.
            </p>
            <Link to="/support-agent" className="ticket-btn ticket-btn-primary">
              Return to Agent Workspace
            </Link>
          </div>
        ) : (
          children
        )}
      </main>
    </div>
  );
};
