import React from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, ArrowRight, ArrowLeft } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

export const InvalidResetToken: React.FC = () => {
  return (
    <div className="space-y-6 text-center animate-in fade-in duration-200">
      <div className="w-12 h-12 rounded-full bg-red-50 text-red-600 flex items-center justify-center mx-auto">
        <AlertTriangle className="w-6 h-6 stroke-2" aria-hidden="true" />
      </div>

      <div>
        <h1 className="text-xl sm:text-2xl font-bold font-display tracking-tight text-slate-900">
          Invalid Reset Link
        </h1>
        <p className="mt-2 text-xs sm:text-sm text-slate-500 max-w-xs mx-auto leading-relaxed">
          This password reset link is invalid, incomplete, or has expired. Please request a new one.
        </p>
      </div>

      <Link
        to="/forgot-password"
        className={authStyles.submitButton}
      >
        <span>Request New Link</span>
        <ArrowRight className="w-4 h-4" />
      </Link>

      <div className="pt-2">
        <Link
          to="/login"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800 transition-colors"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Sign In</span>
        </Link>
      </div>
    </div>
  );
};
