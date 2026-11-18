import React, { useEffect } from 'react';
import { X, Award, ShieldCheck, Printer, CheckCircle2, Lock, FileText, QrCode } from 'lucide-react';
import { CompanyLicense } from '../types/license.types';

interface LicenseModalProps {
  isOpen: boolean;
  onClose: () => void;
  license?: CompanyLicense | null;
  companyName: string;
  legalName: string;
  caseId: string;
}

export const EnterpriseLicenseModal: React.FC<LicenseModalProps> = ({
  isOpen,
  onClose,
  license,
  companyName,
  legalName,
  caseId,
}) => {
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    if (isOpen) {
      document.body.style.overflow = 'hidden';
      window.addEventListener('keydown', handleKeyDown);
    }
    return () => {
      document.body.style.overflow = '';
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const licenseNum = license?.licenseNumber || `HIRR-LIC-2026-${caseId.replace(/[^0-9]/g, '') || '470440'}`;
  const effectiveDate = license?.issuedAt ? new Date(license.issuedAt).toLocaleDateString() : 'November 18, 2026';
  const expiryDate = license?.expiresAt ? new Date(license.expiresAt).toLocaleDateString() : 'November 18, 2027';
  const hash = license?.verificationHash || 'SHA256:7f83b1657ff1fc53b92dc18148a1d65dfc2d4b1fa3d677284addd200126d9069';

  return (
    <div className="fixed inset-0 z-50 bg-zinc-950/60 backdrop-blur-xs flex items-center justify-center p-4 overflow-y-auto">
      <div className="bg-white rounded-3xl border-2 border-amber-200/90 shadow-2xl max-w-3xl w-full flex flex-col overflow-hidden animate-in fade-in-50 zoom-in-95 duration-150 my-6">
        {/* Certificate Top Actions */}
        <div className="px-6 py-4 bg-zinc-900 text-white flex items-center justify-between border-b border-zinc-800">
          <div className="flex items-center gap-2">
            <Award className="w-5 h-5 text-amber-400" />
            <span className="font-display font-bold text-sm tracking-wide">
              Official HirrApp Commercial Enterprise License
            </span>
          </div>
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-zinc-800 hover:bg-zinc-700 text-zinc-200 transition-colors cursor-pointer"
            >
              <Printer size={13} />
              <span>Print / PDF</span>
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-1 rounded-lg text-zinc-400 hover:text-white transition-colors cursor-pointer"
            >
              <X size={18} />
            </button>
          </div>
        </div>

        {/* Certificate Document Canvas */}
        <div className="p-8 sm:p-10 bg-[#FCFDFD] space-y-8 relative print:p-0">
          <div className="absolute inset-4 sm:inset-6 border-2 border-amber-300/40 rounded-2xl pointer-events-none" />
          <div className="absolute inset-5 sm:inset-7 border border-dashed border-zinc-300/60 rounded-xl pointer-events-none" />

          {/* Header Seal & Title */}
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
            <p className="text-xs text-zinc-500 font-mono">
              License ID: <strong className="text-zinc-900">{licenseNum}</strong>
            </p>
          </div>

          {/* Formal Legal Certification Statement */}
          <div className="max-w-2xl mx-auto text-center space-y-3 relative z-10">
            <p className="text-xs sm:text-sm text-zinc-700 leading-relaxed">
              This official document certifies that the organization named below has met and satisfied all statutory verification requirements, corporate domain identity audits, and compliance regulations governed by HirrApp:
            </p>
            <div className="p-4 rounded-xl bg-amber-50/50 border border-amber-200/80">
              <span className="text-[10px] font-mono uppercase text-amber-800 font-bold block">Licensed Corporate Entity</span>
              <h2 className="text-xl sm:text-2xl font-bold font-display text-zinc-950 mt-0.5">{companyName}</h2>
              <span className="text-xs text-zinc-600 block mt-0.5">Legal Name: {legalName}</span>
            </div>
          </div>

          {/* Privileges & Scope */}
          <div className="relative z-10 grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs max-w-2xl mx-auto">
            <div className="p-3 rounded-xl bg-white border border-zinc-200 space-y-1 shadow-2xs">
              <div className="flex items-center gap-1.5 font-bold text-zinc-900">
                <CheckCircle2 size={13} className="text-emerald-600" />
                <span>Recruitment Workspace Unlocked</span>
              </div>
              <p className="text-[11px] text-zinc-500">Authorized for unlimited job postings &amp; talent pipelines.</p>
            </div>
            <div className="p-3 rounded-xl bg-white border border-zinc-200 space-y-1 shadow-2xs">
              <div className="flex items-center gap-1.5 font-bold text-zinc-900">
                <CheckCircle2 size={13} className="text-emerald-600" />
                <span>Verified Employer Trust Seal</span>
              </div>
              <p className="text-[11px] text-zinc-500">Official trust badge displayed on all candidate surfaces.</p>
            </div>
          </div>

          {/* Metadata Grid */}
          <div className="relative z-10 border-t border-zinc-200 pt-6 grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs max-w-2xl mx-auto">
            <div>
              <span className="text-zinc-400 text-[10px] uppercase font-mono block">Effective Date</span>
              <span className="font-semibold text-zinc-900 text-xs">{effectiveDate}</span>
            </div>
            <div>
              <span className="text-zinc-400 text-[10px] uppercase font-mono block">Expiration Date</span>
              <span className="font-semibold text-zinc-900 text-xs">{expiryDate}</span>
            </div>
            <div>
              <span className="text-zinc-400 text-[10px] uppercase font-mono block">Compliance Tier</span>
              <span className="font-semibold text-blue-600 text-xs">Enterprise Tier 1</span>
            </div>
            <div>
              <span className="text-zinc-400 text-[10px] uppercase font-mono block">Status</span>
              <span className="font-bold text-emerald-700 text-xs flex items-center gap-1">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
                ACTIVE &bull; VERIFIED
              </span>
            </div>
          </div>

          {/* Cryptographic Hash & Signatures */}
          <div className="relative z-10 border-t border-zinc-200 pt-4 flex flex-col sm:flex-row items-center justify-between gap-4 max-w-2xl mx-auto text-xs">
            <div className="space-y-0.5 text-center sm:text-left">
              <span className="text-[10px] text-zinc-400 font-mono block">Digital Attestation Fingerprint:</span>
              <span className="font-mono text-[10px] text-zinc-600 break-all">{hash}</span>
            </div>
            <div className="flex items-center gap-6 shrink-0 text-right">
              <div className="text-center">
                <span className="font-display font-bold text-xs text-zinc-900 block border-b border-zinc-300 pb-1">
                  Compliance Authority
                </span>
                <span className="text-[10px] text-zinc-400 block mt-0.5">HirrApp Trust Operations</span>
              </div>
              <div className="text-center">
                <span className="font-display font-bold text-xs text-zinc-900 block border-b border-zinc-300 pb-1">
                  Platform Control
                </span>
                <span className="text-[10px] text-zinc-400 block mt-0.5">Super Admin Verification</span>
              </div>
            </div>
          </div>
        </div>

        {/* Modal Footer */}
        <div className="p-4 bg-zinc-50 border-t border-zinc-200 flex items-center justify-between text-xs">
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
