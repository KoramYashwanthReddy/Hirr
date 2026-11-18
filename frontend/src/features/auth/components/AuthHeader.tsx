import React from 'react';
import { Link } from 'react-router-dom';
import { ShieldCheck } from 'lucide-react';
import { AuthHeaderMode } from '../types/auth.types';

interface AuthHeaderProps {
  mode?: AuthHeaderMode;
}

export const AuthHeader: React.FC<AuthHeaderProps> = ({ mode }) => {
  return (
    <header className="w-full border-b border-slate-100 bg-white/90 backdrop-blur-xs sticky top-0 z-10">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-6 sm:px-8">
        <div className="flex items-center gap-3">
          <Link
            to="/"
            className="group inline-flex items-baseline font-display text-2xl font-extrabold tracking-[-0.03em] text-slate-900 no-underline transition-transform duration-200 hover:scale-[1.02]"
            aria-label="Hirr home"
          >
            <span>Hirr</span>
            <span className="text-blue-600 transition-transform duration-200 group-hover:scale-125">
              .
            </span>
          </Link>

          {mode === '2fa' && (
            <>
              <span className="text-slate-300 font-light text-base select-none" aria-hidden="true">
                /
              </span>
              <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200/60 uppercase tracking-wider">
                <ShieldCheck size={12} className="text-blue-600" />
                Two-Step Verification
              </span>
            </>
          )}
        </div>

        <div className="flex items-center gap-4 text-xs">
          {mode === '2fa' ? (
            <Link
              to="/login"
              className="text-slate-500 hover:text-slate-900 font-medium transition-colors"
            >
              Back to Sign In
            </Link>
          ) : (
            <Link
              to="/landing/help-center"
              className="text-slate-500 hover:text-slate-900 font-medium transition-colors"
            >
              Need help?
            </Link>
          )}
        </div>
      </div>
    </header>
  );
};
