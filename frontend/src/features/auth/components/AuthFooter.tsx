import React from 'react';
import { Link } from 'react-router-dom';

export const AuthFooter: React.FC = () => {
  return (
    <footer className="w-full border-t border-slate-100 py-6 px-4 text-center text-xs text-slate-500 bg-white/60">
      <div className="mx-auto max-w-7xl flex flex-wrap items-center justify-center gap-x-4 gap-y-1.5 font-medium">
        <span>&copy; {new Date().getFullYear()} Hirr Technologies, Inc.</span>
        <span className="text-slate-300" aria-hidden="true">
          &bull;
        </span>
        <Link
          to="/landing/privacy"
          className="hover:text-slate-900 hover:underline transition-colors"
        >
          Privacy
        </Link>
        <span className="text-slate-300" aria-hidden="true">
          &bull;
        </span>
        <Link
          to="/landing/terms"
          className="hover:text-slate-900 hover:underline transition-colors"
        >
          Terms
        </Link>
      </div>
    </footer>
  );
};
