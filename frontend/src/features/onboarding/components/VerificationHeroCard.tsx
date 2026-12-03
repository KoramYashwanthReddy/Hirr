import React, { useEffect, useState } from 'react';
import { Building2, Award, Lock, Users, Briefcase, Star } from 'lucide-react';
import { VerificationCaseOverview, CompanyVerificationStatus } from '../types/onboarding.types';
import { CompanyLicense } from '../types/license.types';

interface HeroCardProps {
  statusData: CompanyVerificationStatus | null;
  overview: VerificationCaseOverview | null;
  onEnterWorkspace: () => void;
  onViewLicense?: () => void;
  licenseNumber?: string;
  license?: CompanyLicense | null;
}

export const VerificationHeroCard: React.FC<HeroCardProps> = ({
  statusData,
  overview,
  onEnterWorkspace,
  onViewLicense,
  licenseNumber,
  license,
}) => {
  const rawStatus = (overview?.status || statusData?.status || localStorage.getItem('hyrr_company_status') || 'SUBMITTED').toUpperCase();
  const isApproved = rawStatus === 'VERIFIED' || rawStatus === 'APPROVED' || (overview as any)?.isFullyApproved === true;
  const caseId = overview?.caseNumber || statusData?.caseNumber || statusData?.caseId || localStorage.getItem('hyrr_case_id') || 'CASE-VERIFICATION';
  const companyName = overview?.companyName || statusData?.companyName || localStorage.getItem('hyrr_company_name') || 'Enterprise Workspace';

  const totalStages = overview?.totalStagesCount ?? 6;
  const completedStages = overview?.completedStagesCount ?? (isApproved ? totalStages : 0);
  const currentStageNum = Math.min(completedStages + 1, totalStages);

  const stageProgress = (() => {
    try {
      const stored = localStorage.getItem(`hyrr_stages_${caseId}`);
      if (stored) {
        const parsed = JSON.parse(stored);
        if (Array.isArray(parsed) && parsed.length > 0) {
          const comp = parsed.filter((s: { status?: string }) => s.status === 'APPROVED' || s.status === 'PASSED').length;
          return Math.round((comp / parsed.length) * 100);
        }
      }
    } catch {}
    return null;
  })();

  const targetProgress = isApproved ? 100 : (stageProgress ?? overview?.progressPercentage ?? overview?.completionPercentage ?? (rawStatus === 'SUBMITTED' ? 14 : 0));

  const [animatedProgress, setAnimatedProgress] = useState(0);

  useEffect(() => {
    const timer = setTimeout(() => {
      setAnimatedProgress(targetProgress);
    }, 120);
    return () => clearTimeout(timer);
  }, [targetProgress]);

  // Circle SVG metrics: radius 32, circumference 201.06
  const radius = 32;
  const circumference = 2 * Math.PI * radius;
  const strokeDashoffset = circumference - (animatedProgress / 100) * circumference;
  const effectiveLicense = licenseNumber || (isApproved ? `HIRR-LIC-2026-${caseId.replace(/[^0-9]/g, '') || '001'}` : 'Pending Verification');

  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-7 shadow-xs space-y-6">
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
        {/* Left: Entity Credentials & Header */}
        <div className="space-y-3 max-w-2xl">
          <div className="flex items-center gap-2">
            <span className="text-[11px] font-mono text-zinc-700 font-bold px-2.5 py-0.5 rounded-md bg-zinc-100 border border-zinc-200">
              {caseId}
            </span>
            <span className="inline-flex items-center gap-1.5 text-xs text-zinc-500 font-medium">
              <span className={`w-2 h-2 rounded-full ${isApproved ? 'bg-emerald-500' : 'bg-emerald-500 animate-pulse'}`} />
              <span>{isApproved ? 'Enterprise Compliance Certified' : 'Live Compliance Assessment'}</span>
            </span>
          </div>

          <div className="flex items-start gap-3.5">
            <div className={`w-12 h-12 rounded-xl flex items-center justify-center shrink-0 border shadow-2xs ${
              isApproved ? 'bg-emerald-50 text-emerald-600 border-emerald-100' : 'bg-blue-50 text-blue-600 border-blue-100'
            }`}>
              <Building2 className="w-6 h-6" />
            </div>
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <h1 className="text-2xl sm:text-3xl font-extrabold font-display tracking-tight text-zinc-950">
                  {companyName}
                </h1>
                {isApproved && (
                  <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-800 border border-amber-200 uppercase font-mono">
                    <Award size={12} className="text-amber-600" />
                    <span>Licensed</span>
                  </span>
                )}
              </div>
              <p className="text-xs sm:text-sm text-zinc-600 leading-relaxed">
                Enterprise legal entity, corporate domain attestation, and statutory regulatory verification for platform-wide talent trust.
              </p>
            </div>
          </div>
        </div>

        {/* Right: Animated Circular Status & Progress Gauge */}
        <div className="flex items-center gap-4 p-3.5 sm:p-4 rounded-2xl bg-zinc-50/80 border border-zinc-200/80 shrink-0 self-start lg:self-center">
          <div className="relative w-[76px] h-[76px] shrink-0 flex items-center justify-center">
            <svg className="w-full h-full -rotate-90 transform" viewBox="0 0 76 76">
              <defs>
                <linearGradient id="heroCircleGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stopColor="#2563eb" />
                  <stop offset="100%" stopColor="#4f46e5" />
                </linearGradient>
                <linearGradient id="heroVerifiedGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stopColor="#059669" />
                  <stop offset="100%" stopColor="#10b981" />
                </linearGradient>
              </defs>

              <circle cx="38" cy="38" r={radius} className="stroke-zinc-200/70" strokeWidth="5.5" fill="none" />
              <circle
                cx="38"
                cy="38"
                r={radius}
                stroke={isApproved ? 'url(#heroVerifiedGrad)' : 'url(#heroCircleGrad)'}
                strokeWidth="5.5"
                strokeLinecap="round"
                fill="none"
                style={{
                  strokeDasharray: circumference,
                  strokeDashoffset,
                  transition: 'stroke-dashoffset 1.2s cubic-bezier(0.16, 1, 0.3, 1)',
                }}
              />
            </svg>

            <div className="absolute inset-0 flex flex-col items-center justify-center text-center select-none pointer-events-none">
              <span className="font-display font-extrabold text-sm sm:text-base tracking-tight text-zinc-950">
                {animatedProgress}%
              </span>
              <span className="text-[8px] font-bold text-zinc-400 uppercase tracking-wider font-mono">
                {isApproved ? 'LICENSED' : 'STATUS'}
              </span>
            </div>
          </div>

          <div className="space-y-1.5 min-w-[140px]">
            <div className="flex items-center gap-1.5">
              <span
                className={`inline-flex items-center gap-1.5 px-3 py-1 text-xs font-bold rounded-full uppercase tracking-wider ${
                  isApproved
                    ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                    : rawStatus === 'ACTION_REQUIRED'
                    ? 'bg-amber-50 text-amber-700 border border-amber-200'
                    : 'bg-blue-50 text-blue-700 border border-blue-200'
                }`}
              >
                <span className={`w-2 h-2 rounded-full ${isApproved ? 'bg-emerald-500' : 'bg-blue-600 animate-pulse'}`} />
                <span>{isApproved ? 'VERIFIED & LICENSED' : rawStatus.replace(/_/g, ' ')}</span>
              </span>
            </div>
            <p className="text-[11px] text-zinc-500 font-medium">
              {isApproved ? `All ${totalStages} Stages Completed` : `Workflow Stage ${currentStageNum} of ${totalStages}`}
            </p>
            <p className="text-[10px] text-zinc-400 font-mono">
              {isApproved ? 'Enterprise License Active' : 'SLA Turnaround < 48 Hours'}
            </p>
          </div>
        </div>
      </div>

      {/* Access Gate Status / Enterprise License Banner */}
      <div
        className={`p-4 sm:p-5 rounded-2xl border flex flex-col md:flex-row md:items-center justify-between gap-4 text-xs ${
          isApproved
            ? 'bg-gradient-to-r from-emerald-50/90 via-teal-50/50 to-amber-50/30 border-emerald-300/80 text-emerald-950 shadow-xs'
            : 'bg-zinc-50 border-zinc-200 text-zinc-700'
        }`}
      >
        <div className="flex items-start gap-3.5">
          <div className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 border ${
            isApproved ? 'bg-emerald-100 text-emerald-700 border-emerald-200' : 'bg-zinc-200 text-zinc-600 border-zinc-300'
          }`}>
            {isApproved ? <Award size={20} className="text-emerald-700" /> : <Lock size={17} />}
          </div>
          <div className="space-y-0.5">
            <strong className="block text-zinc-950 font-bold text-sm">
              {isApproved ? 'Hirr Enterprise Commercial License Active' : 'Workspace Restricted Under Active Review'}
            </strong>
            <span className="text-[11px] text-zinc-600 leading-relaxed block">
              {isApproved
                ? `License No: ${effectiveLicense} • Full recruitment pipeline, job requisition publishing, and recruiter seat invitations are permanently unlocked.`
                : 'Publishing job requisitions, inviting recruiters, and candidate telemetry remain restricted until HirrApp Super Admins verify submitted documents.'}
            </span>
            {/* Seat summary pills */}
            {isApproved && license?.seatAllocations && license.seatAllocations.length > 0 && (
              <div className="flex flex-wrap gap-1.5 mt-2">
                {license.seatAllocations.map((seat) => (
                  <span
                    key={seat.roleType}
                    className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-white/80 border border-emerald-200 text-[10px] font-semibold text-emerald-800"
                  >
                    {seat.roleType === 'RECRUITER' && <Briefcase className="w-2.5 h-2.5" />}
                    {seat.roleType === 'HR_MANAGER' && <Users className="w-2.5 h-2.5" />}
                    {!['RECRUITER', 'HR_MANAGER'].includes(seat.roleType) && <Star className="w-2.5 h-2.5" />}
                    {seat.seatsAllocated === -1 ? '∞' : seat.seatsAllocated} {seat.roleDisplayName}
                  </span>
                ))}
                {license?.planName && (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-blue-50 border border-blue-200 text-[10px] font-semibold text-blue-800">
                    {license.planName}
                  </span>
                )}
              </div>
            )}
          </div>
        </div>

        {(isApproved || animatedProgress === 100 || targetProgress === 100) && (
          <div className="flex items-center gap-2.5 shrink-0">
            {onViewLicense && (
              <button
                type="button"
                onClick={onViewLicense}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-bold text-emerald-900 bg-white hover:bg-emerald-50 border border-emerald-300 transition-all cursor-pointer shadow-2xs"
              >
                <Award size={13} className="text-amber-600" />
                <span>View License Certificate</span>
              </button>
            )}
            <button
              type="button"
              onClick={onEnterWorkspace}
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 shadow-sm transition-all cursor-pointer"
            >
              <span>Activate &amp; Enter Workspace &rarr;</span>
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
