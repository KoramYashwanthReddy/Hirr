import React, { useState, useEffect } from 'react';
import { BrowserRouter, useLocation } from 'react-router-dom';
import { Navbar, Footer, AuthModal } from '../features/landing';
import { ErrorBoundary } from '../features/errors';
import { AppRoutes } from './routes';

const ScrollToTopOnRouteChange: React.FC = () => {
  const { pathname, hash } = useLocation();

  useEffect(() => {
    if (hash) {
      const el = document.querySelector(hash);
      if (el) {
        el.scrollIntoView({ behavior: 'smooth' });
        return;
      }
    }
    window.scrollTo(0, 0);
  }, [pathname, hash]);

  return null;
};

export const AppContent: React.FC = () => {
  const { pathname } = useLocation();
  const [authModalOpen, setAuthModalOpen] = useState(false);
  const [authModalMode, setAuthModalMode] = useState<'login' | 'register'>('login');

  const isCompanyRegisterRoute =
    pathname.startsWith('/company-register') ||
    pathname.startsWith('/landing/company-register');

  const isLandingRoute =
    !isCompanyRegisterRoute &&
    (pathname === '/' ||
      pathname.startsWith('/landing') ||
      pathname.startsWith('/pricing') ||
      pathname.startsWith('/about') ||
      pathname.startsWith('/organization') ||
      pathname.startsWith('/contact') ||
      pathname.startsWith('/careers') ||
      pathname.startsWith('/blog') ||
      pathname.startsWith('/guides') ||
      pathname.startsWith('/help-center') ||
      pathname.startsWith('/templates') ||
      pathname.startsWith('/trust-center') ||
      pathname.startsWith('/system-status') ||
      pathname.startsWith('/privacy') ||
      pathname.startsWith('/terms') ||
      pathname.startsWith('/data-policy'));

  const openLogin = () => {
    setAuthModalMode('login');
    setAuthModalOpen(true);
  };

  const openRegister = () => {
    setAuthModalMode('register');
    setAuthModalOpen(true);
  };

  return (
    <div className="flex min-h-screen flex-col">
      <a href="#main-content" className="skip-link">
        Skip to main content
      </a>

      {isLandingRoute && <Navbar onOpenLogin={openLogin} onOpenRegister={openRegister} />}

      <ScrollToTopOnRouteChange />

      <div className="flex-1">
        <AppRoutes onOpenRegister={openRegister} onOpenLogin={openLogin} />
      </div>

      {isLandingRoute && <Footer />}

      <AuthModal
        isOpen={authModalOpen}
        onClose={() => setAuthModalOpen(false)}
        initialMode={authModalMode}
      />
    </div>
  );
};

export const App: React.FC = () => {
  return (
    <BrowserRouter>
      <ErrorBoundary>
        <AppContent />
      </ErrorBoundary>
    </BrowserRouter>
  );
};
