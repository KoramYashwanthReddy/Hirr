import React from 'react';
import { Link } from 'react-router-dom';
import { FOOTER_COLUMNS } from '../data/navigation.data';
import { landingStyles } from '../styles/landing.styles';

export const Footer: React.FC = () => {
  return (
    <footer
      className="border-t border-[#27272A] bg-[#09090B] pt-16 pb-8 text-[#FAFAFA]"
      role="contentinfo"
    >
      <div className={landingStyles.container}>
        <div className="grid grid-cols-1 gap-8 border-b border-[#27272A] pb-12 sm:grid-cols-2 lg:grid-cols-4">
          {FOOTER_COLUMNS.map((column) => (
            <div key={column.heading}>
              <div className="mb-4 font-display text-[0.8125rem] font-bold tracking-[-0.01em] text-[#FAFAFA]">
                {column.heading}
              </div>

              <ul className="m-0 flex list-none flex-col gap-2.5 p-0">
                {column.links.map((link) => (
                  <li key={link.label}>
                    {link.isRoute ? (
                      <Link
                        to={link.href}
                        className="inline-block text-[0.8125rem] text-[#A1A1AA] no-underline transition-all duration-150 hover:translate-x-0.5 hover:text-[#FAFAFA]"
                      >
                        {link.label}
                      </Link>
                    ) : (
                      <a
                        href={link.href}
                        className="inline-block text-[0.8125rem] text-[#A1A1AA] no-underline transition-all duration-150 hover:translate-x-0.5 hover:text-[#FAFAFA]"
                      >
                        {link.label}
                      </a>
                    )}
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-7 text-xs text-[#71717A]">
          <div>&copy; 2026 Hirr Technologies Inc. All rights reserved.</div>

          <div className="flex items-center gap-6">
            <Link to="/privacy" className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA]">
              Privacy
            </Link>
            <Link to="/terms" className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA]">
              Terms
            </Link>
            <Link to="/system-status" className="text-[0.8125rem] text-[#A1A1AA] no-underline transition-colors hover:text-[#FAFAFA]">
              System Status
            </Link>
          </div>
        </div>

        {/* Monolithic Brand Wordmark (Google Antigravity Style) */}
        <div className="mt-14 w-full select-none overflow-hidden pt-8 text-center sm:mt-20">
          <Link
            to="/"
            className="group inline-block font-display font-black tracking-tighter leading-none select-none no-underline transition-all duration-300"
            aria-label="Hirr home"
          >
            <span className="bg-gradient-to-b from-[#2E2E33] via-[#1E1E22] to-[#121214] bg-clip-text text-transparent text-[clamp(4.5rem,20vw,16rem)] transition-all duration-300 group-hover:from-[#3F3F46] group-hover:via-[#27272A]">
              Hirr
            </span>
            <span className="text-[#2563EB]/60 text-[clamp(4.5rem,20vw,16rem)] transition-colors duration-300 group-hover:text-[#3B82F6]">
              .
            </span>
          </Link>
        </div>
      </div>
    </footer>
  );
};
