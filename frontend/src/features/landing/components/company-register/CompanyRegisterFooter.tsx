import React from 'react';
import { Link } from 'react-router-dom';

export const CompanyRegisterFooter: React.FC = () => {
  return (
    <footer className="w-full border-t border-slate-100 py-6 px-4 sm:px-8 text-xs text-slate-500 bg-white/70 mt-auto">
      <div className="mx-auto max-w-7xl flex flex-col sm:flex-row items-center justify-between gap-3 font-medium">
        <span>&copy; {new Date().getFullYear()} Hirr Technologies, Inc. All rights reserved.</span>
        <div className="flex items-center gap-3">
          <Link
            to="/privacy"
            className="hover:text-slate-900 transition-colors no-underline text-slate-500"
          >
            Privacy Policy
          </Link>
          <span className="text-slate-300" aria-hidden="true">
            &bull;
          </span>
          <Link
            to="/terms"
            className="hover:text-slate-900 transition-colors no-underline text-slate-500"
          >
            Master Subscription Terms
          </Link>
          <span className="text-slate-300" aria-hidden="true">
            &bull;
          </span>
          <Link
            to="/trust-center"
            className="hover:text-slate-900 transition-colors no-underline text-slate-500"
          >
            Security &amp; SOC 2
          </Link>
        </div>
      </div>
    </footer>
  );
};
