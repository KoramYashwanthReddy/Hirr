import React from 'react';
import { Link } from 'react-router-dom';
import { FOOTER_COLUMNS } from '../data/navigation.data';
import { landingStyles } from '../styles/landing.styles';

export const Footer: React.FC = () => {
  return (
    <footer
      className="border-t border-[#27272A] bg-[#09090B] pt-16 pb-9 text-[#FAFAFA]"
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

          <div className="inline-flex items-center gap-2 font-mono text-[0.6875rem] font-bold tracking-[0.05em] text-[#34D399]">
            <span
              aria-hidden="true"
              className="inline-block h-1.75 w-1.75 animate-pulse rounded-full bg-[#34D399]"
            />
            <span>CANDIDATE WORKSPACE: 100% ONLINE</span>
          </div>
        </div>
      </div>
    </footer>
  );
};
