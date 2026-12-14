import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowUpRight, ShieldCheck } from 'lucide-react';
import { FOOTER_COLUMNS } from '../data/navigation.data';
import { landingStyles } from '../styles/landing.styles';

export const Footer: React.FC = () => {
  return (
    <footer
      className="relative overflow-hidden border-t border-[#27272A] bg-[#09090B] pt-16 text-[#FAFAFA]"
      role="contentinfo"
    >
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-x-0 top-0 h-48 bg-[radial-gradient(60%_100%_at_50%_0%,rgba(37,99,235,0.09),transparent)]"
      />

      <div className={`${landingStyles.container} relative`}>
        <div className="grid grid-cols-1 gap-12 pb-14 lg:grid-cols-12 lg:gap-10">
          {/* Brand Identity & Live Status Column */}
          <div className="flex flex-col justify-between gap-6 lg:col-span-4">
            <div>
              <Link
                to="/"
                className="inline-flex items-baseline font-display text-2xl font-extrabold tracking-tight text-[#FAFAFA] no-underline focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:ring-offset-2 focus-visible:ring-offset-[#09090B] focus-visible:outline-none"
              >
                Hirr<span className="text-[#3B82F6]">.</span>
              </Link>
              <p className="mt-3 max-w-xs text-sm leading-relaxed text-[#A1A1AA]">
                High-integrity career tracking and collaborative recruitment
                infrastructure built for modern engineering teams.
              </p>

              <div className="mt-5 flex flex-wrap items-center gap-3">
                <Link
                  to="/system-status"
                  className="inline-flex items-center gap-2 rounded-full border border-[#27272A] bg-[#121215] px-3 py-1.5 text-xs font-medium text-[#E4E4E7] no-underline transition-colors hover:border-[#3F3F46] hover:bg-[#18181B] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
                >
                  <span
                    className="h-2 w-2 rounded-full bg-[#10B981] shadow-[0_0_8px_rgba(16,185,129,0.7)]"
                    aria-hidden="true"
                  />
                  <span>All Systems Operational</span>
                  <ArrowUpRight size={12} className="text-[#71717A]" />
                </Link>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 text-[11px] font-mono text-[#71717A]">
              <span className="inline-flex items-center gap-1.5 rounded-md border border-[#27272A] bg-[#121215] px-2.5 py-1 text-[#A1A1AA]">
                <ShieldCheck size={12} className="text-[#3B82F6]" />
                Enterprise Trust
              </span>
              <span className="rounded-md border border-[#27272A] bg-[#121215] px-2.5 py-1">
                99.9% SLA
              </span>
              <span className="rounded-md border border-[#27272A] bg-[#121215] px-2.5 py-1">
                Zero Data Resale
              </span>
            </div>
          </div>

          {/* Structured 4-Column Navigation */}
          <nav
            aria-label="Footer navigation"
            className="grid grid-cols-2 gap-8 sm:grid-cols-4 lg:col-span-8"
          >
            {FOOTER_COLUMNS.map((column) => (
              <div key={column.heading}>
                <h2 className="mb-4 font-mono text-[11px] font-semibold tracking-[0.08em] text-[#71717A] uppercase">
                  {column.heading}
                </h2>

                <ul className="m-0 flex list-none flex-col gap-2.5 p-0">
                  {column.links.map((link) => (
                    <li key={link.label}>
                      {link.isRoute ? (
                        <Link
                          to={link.href}
                          className="inline-block rounded-xs text-[0.8125rem] text-[#A1A1AA] no-underline transition-all duration-150 hover:translate-x-0.5 hover:text-[#FAFAFA] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
                        >
                          {link.label}
                        </Link>
                      ) : (
                        <a
                          href={link.href}
                          className="inline-block rounded-xs text-[0.8125rem] text-[#A1A1AA] no-underline transition-all duration-150 hover:translate-x-0.5 hover:text-[#FAFAFA] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
                        >
                          {link.label}
                        </a>
                      )}
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </nav>
        </div>

        {/* Legal & Utility Bar */}
        <div className="flex flex-col items-start justify-between gap-4 border-t border-[#27272A] py-6 text-xs text-[#71717A] sm:flex-row sm:items-center">
          <div>&copy; 2026 Hirr Technologies Inc. All rights reserved.</div>

          <div className="flex flex-wrap items-center gap-6">
            <Link
              to="/privacy"
              className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
            >
              Privacy
            </Link>
            <Link
              to="/terms"
              className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
            >
              Terms
            </Link>
            <Link
              to="/trust-center"
              className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
            >
              Security
            </Link>
            <Link
              to="/system-status"
              className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA] focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
            >
              System Status
            </Link>
          </div>
        </div>

        {/* Monolithic Brand Wordmark (Antigravity Style) */}
        <div className="mt-4 w-full select-none overflow-hidden pt-4 text-center">
          <Link
            to="/"
            className="group inline-block font-display leading-[0.82] font-black tracking-[-0.04em] no-underline select-none transition-all duration-300 focus-visible:ring-2 focus-visible:ring-[#3B82F6] focus-visible:outline-none"
            aria-label="Hirr home"
          >
            <span className="bg-gradient-to-b from-[#3F3F46] via-[#27272A] to-[#09090B] bg-clip-text text-[clamp(4.5rem,20vw,15.5rem)] text-transparent transition-all duration-300 group-hover:from-[#52525B] group-hover:via-[#27272A]">
              Hirr
            </span>
            <span className="text-[clamp(4.5rem,20vw,15.5rem)] text-[#2563EB]/70 transition-colors duration-300 group-hover:text-[#3B82F6]">
              .
            </span>
          </Link>
        </div>
      </div>
    </footer>
  );
};
