import React from 'react';
import { Building2, Globe, Mail, Phone, Calendar, UserCheck, AlertTriangle } from 'lucide-react';
import { CompanyVerificationItem } from '../../../types/system-admin.types';

export interface VerificationProfileTabProps {
  verification: CompanyVerificationItem;
}

export const VerificationProfileTab: React.FC<VerificationProfileTabProps> = ({ verification }) => {
  return (
    <div className="space-y-6">
      {/* 1. Legal Entity & Organization Details */}
      <div>
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-3 flex items-center gap-1.5">
          <Building2 className="w-3.5 h-3.5 text-blue-600" />
          <span>Organization &amp; Legal Entity Information</span>
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 text-xs">
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Company Name</div>
            <div className="font-bold text-slate-900 mt-0.5">{verification.companyName}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Legal Registered Name</div>
            <div className="font-bold text-slate-800 mt-0.5">{verification.legalName || verification.companyName}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Domain Name</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5">{verification.domain || 'Not specified'}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Public Website</div>
            <div className="font-mono text-blue-600 mt-0.5 truncate">
              {verification.website ? (
                <a href={verification.website} target="_blank" rel="noreferrer" className="hover:underline flex items-center gap-1">
                  <Globe className="w-3 h-3 shrink-0" />
                  <span className="truncate">{verification.website}</span>
                </a>
              ) : 'Not specified'}
            </div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Tenant Company ID</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5">#{verification.companyId}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Submission Timestamp</div>
            <div className="font-mono text-slate-700 mt-0.5">{verification.createdAt ? new Date(verification.createdAt).toLocaleString() : 'N/A'}</div>
          </div>
        </div>
      </div>

      {/* 2. Primary Owner & Corporate Liaison */}
      <div>
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-3 flex items-center gap-1.5">
          <UserCheck className="w-3.5 h-3.5 text-blue-600" />
          <span>Primary Executive Liaison</span>
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Executive Name</div>
            <div className="font-bold text-slate-800 text-sm mt-0.5">{verification.ownerName || 'Not specified'}</div>
          </div>
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Official Email</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5 flex items-center gap-1.5 truncate">
              <Mail className="w-3.5 h-3.5 text-slate-400 shrink-0" />
              <span className="truncate">{verification.ownerEmail || 'Not specified'}</span>
            </div>
          </div>
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Phone Contact</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5 flex items-center gap-1.5">
              <Phone className="w-3.5 h-3.5 text-slate-400 shrink-0" />
              <span>{verification.ownerPhone || 'Not specified'}</span>
            </div>
          </div>
        </div>
      </div>

      {/* 3. Review Record (if previously reviewed) */}
      {(verification.reviewedByEmail || verification.rejectionReason || verification.additionalInfoRequested) && (
        <div className="p-4 rounded-2xl border border-slate-200 bg-slate-50 space-y-2 text-xs">
          <h4 className="font-bold text-slate-800">Compliance Audit History</h4>
          {verification.reviewedByEmail && (
            <div className="text-slate-600">
              Reviewed by: <strong className="text-slate-800">{verification.reviewedByEmail}</strong>
              {verification.reviewedAt && ` on ${new Date(verification.reviewedAt).toLocaleString()}`}
            </div>
          )}
          {verification.rejectionReason && (
            <div className="text-rose-700 bg-rose-50 p-2.5 rounded-xl border border-rose-200">
              Rejection Notice: {verification.rejectionReason}
            </div>
          )}
          {verification.additionalInfoRequested && (
            <div className="text-amber-800 bg-amber-50 p-2.5 rounded-xl border border-amber-200">
              Requested Information: {verification.additionalInfoRequested}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
