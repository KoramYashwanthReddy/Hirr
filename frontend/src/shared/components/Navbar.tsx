import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Menu, X } from 'lucide-react';
import { BrandLogo } from './BrandLogo';

interface NavbarProps {
  onOpenLogin?: () => void;
  onOpenRegister?: () => void;
}

export const Navbar: React.FC<NavbarProps> = ({ onOpenLogin, onOpenRegister }) => {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const location = useLocation();

  const isCurrent = (path: string) => location.pathname === path;

  return (
    <header className="navbar" role="banner" style={{ background: '#FFFFFF', borderBottom: '1px solid #E5E7EB', padding: '14px 0' }}>
      <div className="container" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        {/* Clean Logo */}
        <Link to="/" style={{ textDecoration: 'none' }} aria-label="Hirr home">
          <BrandLogo size={26} />
        </Link>

        {/* Desktop Navigation Links */}
        <nav className="nav-links" aria-label="Main Navigation" style={{ display: 'flex', alignItems: 'center', gap: '28px' }}>
          <a href="#features" className="nav-link" style={{ color: '#4B5563', fontSize: '0.9rem', fontWeight: 500, textDecoration: 'none' }}>
            Features
          </a>
          <a href="#how-it-works" className="nav-link" style={{ color: '#4B5563', fontSize: '0.9rem', fontWeight: 500, textDecoration: 'none' }}>
            How It Works
          </a>
          <a href="#why-hirr" className="nav-link" style={{ color: '#4B5563', fontSize: '0.9rem', fontWeight: 500, textDecoration: 'none' }}>
            Why Hirr
          </a>
          <Link to="/pricing" className={`nav-link ${isCurrent('/pricing') ? 'active-route' : ''}`} style={{ color: '#4B5563', fontSize: '0.9rem', fontWeight: 500, textDecoration: 'none' }}>
            Pricing
          </Link>
          <a href="#faq" className="nav-link" style={{ color: '#4B5563', fontSize: '0.9rem', fontWeight: 500, textDecoration: 'none' }}>
            FAQ
          </a>
        </nav>

        {/* Desktop Actions */}
        <div className="nav-actions" style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
          <a
            href="/auth/login/"
            className="btn btn-ghost btn-sm"
            style={{ color: '#4B5563', fontSize: '0.875rem', fontWeight: 600, background: 'none', border: 'none', cursor: 'pointer', padding: '8px 14px', textDecoration: 'none', display: 'inline-flex', alignItems: 'center' }}
          >
            Sign in
          </a>
          <a
            href="/auth/register/"
            className="btn btn-primary btn-sm"
            style={{
              background: '#0F172A',
              color: '#FFFFFF',
              border: 'none',
              borderRadius: '8px',
              padding: '9px 18px',
              fontSize: '0.875rem',
              fontWeight: 600,
              cursor: 'pointer',
              textDecoration: 'none',
              display: 'inline-flex',
              alignItems: 'center',
            }}
          >
            Get started
          </a>
        </div>

        {/* Mobile Menu Trigger */}
        <button
          className="mobile-toggle"
          aria-label={mobileMenuOpen ? 'Close menu' : 'Open menu'}
          aria-expanded={mobileMenuOpen}
          onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
          style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#0F172A' }}
        >
          {mobileMenuOpen ? <X size={22} /> : <Menu size={22} />}
        </button>
      </div>

      {/* Mobile Drawer Menu */}
      {mobileMenuOpen && (
        <div className="mobile-nav-drawer react-fade-in" style={{ display: 'block', background: '#FFFFFF', borderTop: '1px solid #E5E7EB', padding: '16px 24px' }}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: '14px', marginBottom: '18px' }}>
            <a href="#features" className="mobile-nav-link" onClick={() => setMobileMenuOpen(false)} style={{ color: '#0F172A', textDecoration: 'none', fontSize: '0.95rem', fontWeight: 500 }}>
              Features
            </a>
            <a href="#how-it-works" className="mobile-nav-link" onClick={() => setMobileMenuOpen(false)} style={{ color: '#0F172A', textDecoration: 'none', fontSize: '0.95rem', fontWeight: 500 }}>
              How It Works
            </a>
            <a href="#why-hirr" className="mobile-nav-link" onClick={() => setMobileMenuOpen(false)} style={{ color: '#0F172A', textDecoration: 'none', fontSize: '0.95rem', fontWeight: 500 }}>
              Why Hirr
            </a>
            <Link to="/pricing" className="mobile-nav-link" onClick={() => setMobileMenuOpen(false)} style={{ color: '#0F172A', textDecoration: 'none', fontSize: '0.95rem', fontWeight: 500 }}>
              Pricing
            </Link>
            <a href="#faq" className="mobile-nav-link" onClick={() => setMobileMenuOpen(false)} style={{ color: '#0F172A', textDecoration: 'none', fontSize: '0.95rem', fontWeight: 500 }}>
              FAQ
            </a>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
            <a
              href="/auth/login/"
              className="btn btn-secondary"
              style={{ width: '100%', padding: '10px', fontSize: '0.9rem', textAlign: 'center', textDecoration: 'none' }}
              onClick={() => setMobileMenuOpen(false)}
            >
              Sign in
            </a>
            <a
              href="/auth/register/"
              className="btn btn-primary"
              style={{ width: '100%', padding: '10px', fontSize: '0.9rem', textAlign: 'center', textDecoration: 'none', background: '#0F172A', color: '#FFFFFF', borderRadius: '8px' }}
              onClick={() => setMobileMenuOpen(false)}
            >
              Get started
            </a>
          </div>
        </div>
      )}
    </header>
  );
};
