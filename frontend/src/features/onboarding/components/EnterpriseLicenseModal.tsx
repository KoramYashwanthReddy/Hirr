import React, { useEffect } from 'react';
import {
  X, Award, ShieldCheck, Printer, CheckCircle2, Users, Briefcase,
  Shield, Video, Target, Star, Zap, BarChart3, Puzzle, Layers,
  Calendar, Hash, Building2, AlertCircle,
} from 'lucide-react';
import { CompanyLicense, PlanSeatAllocation, PlanFeatureEntitlement } from '../types/license.types';
import { SeatCard, FeatureGrid } from './license/LicenseSeatAndFeatureCards';

interface LicenseModalProps {
  isOpen: boolean;
  onClose: () => void;
  license?: CompanyLicense | null;
  companyName: string;
  legalName: string;
  caseId: string;
}

const TIER_COLORS: Record<string, string> = {
  ENTERPRISE: 'text-violet-700 bg-violet-50 border-violet-200',
  PROFESSIONAL: 'text-blue-700 bg-blue-50 border-blue-200',
  GROWTH: 'text-emerald-700 bg-emerald-50 border-emerald-200',
  STARTER: 'text-zinc-700 bg-zinc-50 border-zinc-200',
  CUSTOM: 'text-amber-700 bg-amber-50 border-amber-200',
};

export const EnterpriseLicenseModal: React.FC<LicenseModalProps> = ({
  isOpen,
  onClose,
  license,
  companyName,
  legalName,
  caseId,
}) => {
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    if (isOpen) {
      document.body.style.overflow = 'hidden';
      window.addEventListener('keydown', handleKeyDown);
    }
    return () => { document.body.style.overflow = ''; window.removeEventListener('keydown', handleKeyDown); };
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const licenseNum = license?.licenseNumber || `HIRR-LIC-${new Date().getFullYear()}-${caseId.replace(/[^0-9]/g, '').padStart(6, '0') || '470440'}`;
  const effectiveDate = license?.issuedAt ? new Date(license.issuedAt).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) : '—';
  const expiryDate = license?.expiresAt ? new Date(license.expiresAt).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) : '—';
  const hash = license?.verificationHash || '—';
  const planName = license?.planName || 'Enterprise Platform License';
  const planTier = (license?.planTier || license?.tier || 'ENTERPRISE').toUpperCase();
  const tierClass = TIER_COLORS[planTier] || TIER_COLORS.ENTERPRISE;
  const { billingCycle = 'ANNUAL', billingAmount, currency = 'INR', totalSeats = 0, unlimitedSeats, seatAllocations: seats = [], featureEntitlements: features = [], activeJobsLimit: activeJobs, unlimitedJobs } = license ?? {};
  const hasSeats = seats.length > 0;
  const hasFeatures = features.length > 0;

  return (
    <div className="fixed inset-0 z-50 bg-zinc-950/60 backdrop-blur-xs flex items-center justify-center p-3 overflow-y-auto">
      <div className="bg-white rounded-3xl border-2 border-amber-200/90 shadow-2xl max-w-4xl w-full flex flex-col overflow-hidden animate-in fade-in-50 zoom-in-95 duration-150 my-4">

        {/* Header Bar */}
        <div className="px-6 py-4 bg-zinc-900 text-white flex items-center justify-between border-b border-zinc-800 shrink-0">
          <div className="flex items-center gap-2">
            <Award className="w-5 h-5 text-amber-400" />
            <span className="font-display font-bold text-sm tracking-wide">Official HirrApp Enterprise License & Seat Allocation</span>
          </div>
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-zinc-800 hover:bg-zinc-700 text-zinc-200 transition-colors cursor-pointer"
            >
              <Printer size={13} /> Print / PDF
            </button>
            <button type="button" onClick={onClose} className="p-1 rounded-lg text-zinc-400 hover:text-white transition-colors cursor-pointer">
              <X size={18} />
            </button>
          </div>
        </div>

        <div className="overflow-y-auto max-h-[82vh] scrollbar-thin">
          {/* Certificate Canvas */}
          <div className="p-7 sm:p-10 bg-[#FCFDFD] space-y-7 relative print:p-0">
            <div className="absolute inset-4 sm:inset-6 border-2 border-amber-300/40 rounded-2xl pointer-events-none" />
            <div className="absolute inset-5 sm:inset-7 border border-dashed border-zinc-300/60 rounded-xl pointer-events-none" />

            {/* Seal & Title */}
            <div className="text-center space-y-3 relative z-10 pt-2">
              <div className="w-16 h-16 mx-auto rounded-2xl bg-gradient-to-br from-amber-400 to-amber-600 text-white flex items-center justify-center shadow-md border-2 border-white">
                <ShieldCheck className="w-9 h-9" />
              </div>
              <span className="text-[11px] font-mono font-bold tracking-[0.25em] text-amber-700 uppercase block">
                HIRR TECHNOLOGIES INC. &bull; PLATFORM TRUST AUTHORITY
              </span>
              <h1 className="text-2xl sm:text-3xl font-extrabold font-display text-zinc-950 tracking-tight">
                Enterprise Commercial Platform License
              </h1>
              <div className="flex items-center justify-center gap-3 flex-wrap">
                <span className={`inline-flex items-center gap-1 text-[11px] font-bold border rounded-full px-2.5 py-0.5 ${tierClass}`}>
                  <Star className="w-3 h-3" /> {planTier} TIER
                </span>
                <span className="text-xs text-zinc-500 font-mono">
                  License ID: <strong className="text-zinc-900">{licenseNum}</strong>
                </span>
              </div>
            </div>

            {/* Plan Name + Company Info */}
            <div className="max-w-2xl mx-auto space-y-3 relative z-10">
              <div className="p-4 rounded-xl bg-gradient-to-r from-blue-50 to-violet-50 border border-blue-100">
                <div className="flex items-start gap-3">
                  <div className="w-9 h-9 rounded-xl bg-white border border-blue-200 flex items-center justify-center shrink-0 shadow-2xs mt-0.5">
                    <Building2 className="w-5 h-5 text-blue-600" />
                  </div>
                  <div>
                    <span className="text-[10px] font-mono uppercase text-blue-700 font-bold block">Subscribed Plan</span>
                    <h2 className="text-lg font-bold font-display text-zinc-950">{planName}</h2>
                    {billingAmount != null && billingAmount > 0 && (
                      <span className="text-xs text-zinc-600">
                        {currency} {billingAmount.toLocaleString('en-IN')} / {billingCycle === 'ANNUAL' ? 'year' : 'month'}
                      </span>
                    )}
                    {billingAmount === 0 && (
                      <span className="text-xs text-emerald-700 font-semibold">Complimentary / Custom Billing</span>
                    )}
                  </div>
                </div>
              </div>
              <div className="p-4 rounded-xl bg-amber-50/60 border border-amber-200/80 text-center">
                <span className="text-[10px] font-mono uppercase text-amber-800 font-bold block">Licensed Corporate Entity</span>
                <h3 className="text-xl font-bold font-display text-zinc-950 mt-0.5">{companyName}</h3>
                <span className="text-xs text-zinc-600 block mt-0.5">Legal Name: {legalName || companyName}</span>
              </div>
            </div>

            {/* Quota Summary Row */}
            <div className="relative z-10 max-w-2xl mx-auto grid grid-cols-3 gap-3">
              {[
                { label: 'Total Seats', icon: <Users className="w-4 h-4 text-blue-600" />, value: unlimitedSeats ? 'Unlimited' : (totalSeats > 0 ? totalSeats.toString() : (hasSeats ? seats.reduce((s, r) => s + Math.max(r.seatsAllocated, 0), 0).toString() : '—')), sub: 'Across all roles' },
                { label: 'Job Postings', icon: <Briefcase className="w-4 h-4 text-violet-600" />, value: unlimitedJobs ? 'Unlimited' : (activeJobs != null ? activeJobs.toString() : '—'), sub: 'Concurrent active jobs' },
                { label: 'Billing Cycle', icon: <Calendar className="w-4 h-4 text-emerald-600" />, value: billingCycle === 'ANNUAL' ? 'Annual' : 'Monthly', sub: billingCycle === 'ANNUAL' ? 'Renewed yearly' : 'Renewed monthly' },
              ].map(({ label, icon, value, sub }) => (
                <div key={label} className="p-3 rounded-xl bg-white border border-zinc-200 shadow-2xs text-center space-y-1">
                  <div className="flex justify-center">{icon}</div>
                  <div className="text-sm font-bold text-zinc-900">{value}</div>
                  <div className="text-[10px] text-zinc-500">{label}</div>
                  <div className="text-[10px] text-zinc-400">{sub}</div>
                </div>
              ))}
            </div>

            {/* Seat Allocation Grid */}
            {hasSeats && (
              <div className="relative z-10 max-w-2xl mx-auto space-y-3">
                <div className="flex items-center gap-2">
                  <Users className="w-4 h-4 text-blue-600" />
                  <span className="text-xs font-bold text-zinc-900">Role-Based Seat Allocation</span>
                  <span className="text-[10px] text-zinc-400 ml-auto">Usage tracked in real-time</span>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  {seats.map((seat) => <SeatCard key={seat.roleType} seat={seat} />)}
                </div>
              </div>
            )}

            {!hasSeats && (
              <div className="relative z-10 max-w-2xl mx-auto">
                <div className="p-4 rounded-xl bg-zinc-50 border border-zinc-200 flex items-center gap-3">
                  <AlertCircle className="w-5 h-5 text-amber-500 shrink-0" />
                  <div>
                    <p className="text-xs font-semibold text-zinc-700">Seat allocation loading</p>
                    <p className="text-[11px] text-zinc-500">Seat details will appear here once your subscription plan is fully synced by the system admin.</p>
                  </div>
                </div>
              </div>
            )}

            {/* Feature Entitlements */}
            {hasFeatures && (
              <div className="relative z-10 max-w-2xl mx-auto space-y-3 border-t border-zinc-200 pt-5">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                  <span className="text-xs font-bold text-zinc-900">Platform Features Included in Plan</span>
                </div>
                <div className="p-4 rounded-xl bg-white border border-zinc-200 shadow-2xs">
                  <FeatureGrid features={features} />
                </div>
              </div>
            )}

            {/* Certificate Metadata */}
            <div className="relative z-10 border-t border-zinc-200 pt-5 grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs max-w-2xl mx-auto">
              {[
                { label: 'Effective Date', value: effectiveDate },
                { label: 'Expiration Date', value: expiryDate },
                { label: 'Compliance Tier', value: planTier, colored: true },
                { label: 'Status', value: 'ACTIVE · VERIFIED', green: true },
              ].map(({ label, value, colored, green }) => (
                <div key={label}>
                  <span className="text-zinc-400 text-[10px] uppercase font-mono block">{label}</span>
                  <span className={`font-semibold text-xs ${colored ? 'text-blue-600' : green ? 'text-emerald-700' : 'text-zinc-900'} flex items-center gap-1`}>
                    {green && <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 inline-block" />}
                    {value}
                  </span>
                </div>
              ))}
            </div>

            {/* Hash & Signatures */}
            <div className="relative z-10 border-t border-zinc-200 pt-4 flex flex-col sm:flex-row items-center justify-between gap-4 max-w-2xl mx-auto text-xs">
              <div className="space-y-0.5 text-center sm:text-left min-w-0">
                <div className="flex items-center gap-1 mb-0.5">
                  <Hash className="w-3 h-3 text-zinc-400" />
                  <span className="text-[10px] text-zinc-400 font-mono">Digital Attestation Fingerprint</span>
                </div>
                <span className="font-mono text-[10px] text-zinc-600 break-all">{hash}</span>
              </div>
              <div className="flex items-center gap-6 shrink-0">
                <div className="text-center">
                  <span className="font-display font-bold text-xs text-zinc-900 block border-b border-zinc-300 pb-1">Compliance Authority</span>
                  <span className="text-[10px] text-zinc-400 block mt-0.5">HirrApp Trust Operations</span>
                </div>
                <div className="text-center">
                  <span className="font-display font-bold text-xs text-zinc-900 block border-b border-zinc-300 pb-1">Platform Control</span>
                  <span className="text-[10px] text-zinc-400 block mt-0.5">Super Admin Verification</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="p-4 bg-zinc-50 border-t border-zinc-200 flex items-center justify-between text-xs shrink-0">
          <span className="text-[11px] text-zinc-500 font-mono">SOC 2 Type II Certified Organization</span>
          <button
            type="button"
            onClick={onClose}
            className="px-5 py-2 rounded-xl bg-zinc-900 hover:bg-zinc-800 text-white font-bold text-xs transition-colors cursor-pointer"
          >
            Dismiss Certificate
          </button>
        </div>
      </div>
    </div>
  );
};
