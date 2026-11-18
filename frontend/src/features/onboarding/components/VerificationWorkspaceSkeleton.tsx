import React from 'react';
import { Shield } from 'lucide-react';

export const VerificationWorkspaceSkeleton: React.FC = () => {
  return (
    <div className="min-h-screen flex flex-col bg-[#FAFAFA] text-zinc-900 font-sans antialiased">
      {/* Top Indeterminate Progress Line */}
      <div className="h-0.5 w-full bg-zinc-200 overflow-hidden">
        <div className="h-full bg-gradient-to-r from-blue-600 via-indigo-500 to-blue-600 w-1/3 animate-pulse" />
      </div>

      {/* Top Header Skeleton */}
      <header className="bg-white border-b border-zinc-200 px-4 sm:px-6 py-3 shadow-2xs">
        <div className="max-w-7xl mx-auto flex items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <span className="font-bold text-lg font-display tracking-tight text-zinc-900">
              Hirr.
            </span>
            <span className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full bg-blue-50 text-[10px] font-bold text-blue-700 border border-blue-200 font-mono animate-pulse">
              <span className="w-1.5 h-1.5 rounded-full bg-blue-600 animate-ping" />
              <span>Attestation Engine</span>
            </span>
          </div>

          <div className="flex items-center gap-3">
            <div className="w-8 h-8 rounded-full bg-zinc-200 animate-pulse" />
            <div className="hidden sm:flex flex-col gap-1">
              <div className="w-24 h-3 bg-zinc-200 rounded animate-pulse" />
              <div className="w-32 h-2.5 bg-zinc-100 rounded animate-pulse" />
            </div>
          </div>
        </div>
      </header>

      {/* Main Workspace Skeleton */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
        {/* Full-width Company Hero Card Skeleton */}
        <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-5 animate-pulse">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-zinc-100 pb-4">
            <div className="flex items-start gap-3">
              <div className="w-11 h-11 rounded-xl bg-zinc-200 shrink-0" />
              <div className="space-y-2">
                <div className="flex items-center gap-2">
                  <div className="w-20 h-4 bg-zinc-200 rounded" />
                  <div className="w-2.5 h-2.5 rounded-full bg-emerald-400" />
                  <div className="w-36 h-3 bg-zinc-100 rounded" />
                </div>
                <div className="w-56 h-7 bg-zinc-200 rounded-lg" />
                <div className="w-80 max-w-full h-3 bg-zinc-100 rounded" />
              </div>
            </div>

            <div className="flex items-center gap-3 self-end sm:self-center">
              <div className="w-14 h-14 rounded-full border-4 border-zinc-200 shrink-0" />
              <div className="space-y-1.5 hidden sm:block">
                <div className="w-20 h-4 bg-zinc-200 rounded-full" />
                <div className="w-24 h-3 bg-zinc-100 rounded" />
              </div>
            </div>
          </div>

          <div className="h-11 rounded-xl bg-zinc-100/80 border border-zinc-200 flex items-center px-4 gap-2">
            <div className="w-4 h-4 bg-zinc-300 rounded" />
            <div className="w-72 max-w-full h-3 bg-zinc-200 rounded" />
          </div>
        </div>

        {/* Below: Navigation Sidebar on Left + Content Pages on Right */}
        <div className="flex flex-col lg:flex-row items-start gap-6 lg:gap-8">
          {/* Left Navigation Sidebar Skeleton */}
          <aside className="w-full lg:w-72 shrink-0">
            <div className="bg-white rounded-2xl border border-zinc-200 p-3 shadow-xs space-y-3 animate-pulse">
              <div className="px-2 pb-2 border-b border-zinc-100 flex items-center justify-between">
                <div className="w-24 h-3 bg-zinc-200 rounded" />
                <div className="w-16 h-3 bg-zinc-100 rounded-full" />
              </div>
              <div className="w-full h-9 rounded-xl bg-blue-50/80 border border-blue-200" />
              <div className="pt-2 border-t border-zinc-100 space-y-1.5">
                {[1, 2, 3, 4, 5, 6].map((num) => (
                  <div
                    key={num}
                    className="w-full h-9 rounded-xl bg-zinc-50 border border-zinc-100 flex items-center justify-between px-3"
                  >
                    <div className="flex items-center gap-2">
                      <div className="w-3.5 h-3.5 rounded bg-zinc-200" />
                      <div className="w-24 h-3 bg-zinc-200 rounded" />
                    </div>
                    <div className="w-12 h-3.5 rounded-full bg-zinc-200" />
                  </div>
                ))}
              </div>
            </div>
          </aside>

          {/* Right Main Content Area Skeleton */}
          <div className="flex-1 min-w-0 w-full space-y-6">
            {/* Overview / Stage Header Card Skeleton */}
            <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-5 animate-pulse">
              <div className="space-y-2">
                <div className="w-32 h-4 bg-blue-50 rounded" />
                <div className="w-72 h-6 bg-zinc-200 rounded" />
                <div className="w-96 max-w-full h-3 bg-zinc-100 rounded" />
              </div>

              {/* 4 Metric Cards Row Skeleton */}
              <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 pt-2 border-t border-zinc-100">
                {[1, 2, 3, 4].map((m) => (
                  <div key={m} className="p-3.5 rounded-xl bg-zinc-50 border border-zinc-200 space-y-2">
                    <div className="w-20 h-3 bg-zinc-200 rounded" />
                    <div className="w-14 h-5 bg-zinc-300 rounded" />
                  </div>
                ))}
              </div>
            </div>

            {/* Stage Cards Grid Skeleton */}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 animate-pulse">
              {[1, 2, 3, 4, 5, 6].map((c) => (
                <div key={c} className="bg-white rounded-2xl border border-zinc-200 p-4 space-y-3 shadow-xs">
                  <div className="flex items-center justify-between">
                    <div className="w-20 h-3 bg-zinc-200 rounded" />
                    <div className="w-14 h-3.5 bg-zinc-100 rounded-full" />
                  </div>
                  <div className="w-36 h-4 bg-zinc-300 rounded" />
                  <div className="w-full h-10 bg-zinc-50 rounded border border-zinc-100" />
                  <div className="w-full h-8 bg-zinc-900/10 rounded-xl" />
                </div>
              ))}
            </div>
          </div>
        </div>
      </main>

      {/* Footer Attestation Notice */}
      <footer className="py-4 border-t border-zinc-200 bg-white text-center text-xs text-zinc-400 flex items-center justify-center gap-1.5">
        <Shield size={12} className="text-emerald-600" />
        <span>Enterprise Compliance Attestation Engine &bull; SOC 2 Type II Encrypted Session</span>
      </footer>
    </div>
  );
};
