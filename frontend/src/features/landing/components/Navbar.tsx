import React from 'react';
import { Link } from 'react-router-dom';
import { Menu, X } from 'lucide-react';
import { LANDING_NAV_ITEMS } from '../data/navigation.data';
import { useLandingNavigation } from '../hooks/useLandingNavigation';
import { landingStyles } from '../styles/landing.styles';
import type { LandingActionProps } from '../types/landing.types';

export const Navbar: React.FC<LandingActionProps> = () => {
  const { mobileMenuOpen, toggleMobileMenu, closeMobileMenu, isActiveRoute } =
    useLandingNavigation();

  return (
    <header
      className="sticky top-0 z-50 border-b border-border-default bg-surface/95 backdrop-blur-md transition-colors duration-200"
      role="banner"
    >
      <div className="mx-auto grid h-16 max-w-6xl grid-cols-[1fr_auto_1fr] items-center gap-6 px-6">
        {/* Left: Brand Logo */}
        <Link
          to="/"
          className="group inline-flex items-baseline justify-self-start font-display text-[1.35rem] leading-none font-bold tracking-[-0.025em] text-ink-primary no-underline transition-transform duration-200 hover:scale-[1.02]"
          aria-label="Hirr home"
        >
          <span>Hirr</span>
          <span className="text-tier-pro transition-transform duration-200 group-hover:scale-125">
            .
          </span>
        </Link>

        {/* Center: Clean Single-Row Navigation Links with Animated Underline */}
        <nav
          className="hidden items-center justify-center gap-7 whitespace-nowrap lg:flex"
          aria-label="Main Navigation"
        >
          {LANDING_NAV_ITEMS.map((item) => {
            const active = isActiveRoute(item.href);
            return (
              <Link
                key={item.label}
                to={item.href}
                className={`relative py-1 font-sans text-[0.84375rem] whitespace-nowrap no-underline transition-colors duration-200 after:absolute after:bottom-0 after:left-0 after:h-[2px] after:rounded-full after:bg-tier-pro after:transition-all after:duration-200 ${
                  active
                    ? 'font-bold text-ink-primary after:w-full'
                    : 'font-medium text-ink-secondary hover:text-ink-primary after:w-0 hover:after:w-full'
                }`}
              >
                {item.label}
              </Link>
            );
          })}
        </nav>

        {/* Right: Sign In + Get Started Free */}
        <div className="hidden items-center justify-self-end gap-3 whitespace-nowrap lg:flex">
          <a
            href="/auth/login/"
            className="rounded-lg px-3 py-1.5 font-sans text-[0.84375rem] font-medium whitespace-nowrap text-ink-primary no-underline transition-all duration-200 hover:bg-subtle hover:text-tier-pro active:scale-[0.98]"
          >
            Sign In
          </a>

          <a href="/auth/register/" className={landingStyles.btnPillObsidian}>
            <span>Get Started Free</span>
          </a>
        </div>

        {/* Mobile Hamburger Toggle */}
        <button
          type="button"
          className="col-start-3 inline-flex justify-self-end rounded-lg border border-border-default bg-transparent p-1.5 text-ink-primary transition-colors duration-150 hover:bg-subtle active:scale-95 lg:hidden"
          aria-label={
            mobileMenuOpen ? 'Close navigation menu' : 'Open navigation menu'
          }
          aria-expanded={mobileMenuOpen}
          onClick={toggleMobileMenu}
        >
          {mobileMenuOpen ? <X size={20} /> : <Menu size={20} />}
        </button>
      </div>

      {/* Mobile Navigation Drawer */}
      {mobileMenuOpen && (
        <div className="hirr-animate-slide-down border-t border-border-default bg-surface px-6 pt-4 pb-5 lg:hidden">
          <div className="mb-4 flex flex-col gap-2.5">
            {LANDING_NAV_ITEMS.map((item) => (
              <Link
                key={item.label}
                to={item.href}
                className="rounded-md px-2 py-1.5 font-sans text-[0.925rem] font-medium text-ink-primary no-underline transition-colors hover:bg-subtle"
                onClick={closeMobileMenu}
              >
                {item.label}
              </Link>
            ))}
          </div>

          <div className="flex flex-col gap-2.5">
            <a
              href="/auth/login/"
              className={landingStyles.btnOutlineSurface}
            >
              Sign In
            </a>
            <a
              href="/auth/register/"
              className={landingStyles.btnPrimaryObsidian}
            >
              Get Started Free
            </a>
          </div>
        </div>
      )}
    </header>
  );
};
