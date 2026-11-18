import React from 'react';
import { Link } from 'react-router-dom';

interface WelcomeHeaderProps {
  roleBadge?: string;
}

export const WelcomeHeader: React.FC<WelcomeHeaderProps> = ({ roleBadge }) => {
  return (
    <header className="w-full border-b border-slate-100 bg-white/80 backdrop-blur-xs">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-6 sm:px-8">
        <Link
          to="/"
          className="group inline-flex items-baseline font-display text-2xl font-extrabold tracking-[-0.03em] text-slate-900 no-underline transition-transform duration-200 hover:scale-[1.02]"
          aria-label="Hirr home"
        >
          <span>Hirr</span>
          <span className="text-blue-600 transition-transform duration-200 group-hover:scale-125">.</span>
        </Link>

        {roleBadge && (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200/60">
            <span className="w-1.5 h-1.5 rounded-full bg-blue-600 animate-pulse" />
            {roleBadge}
          </span>
        )}
      </div>
    </header>
  );
};
