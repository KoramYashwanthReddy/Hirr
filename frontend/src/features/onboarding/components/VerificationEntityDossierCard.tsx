import React from 'react';
import { Building2, Globe, ExternalLink, ArrowRight } from 'lucide-react';
import { VerificationTabKey } from '../types/onboarding.types';

interface DossierCardProps {
  legalName: string;
  brandName: string;
  website: string;
  companyType: string;
  industry: string;
  companySize: string;
  location: string;
  regNum: string;
  taxId: string;
  description?: string;
  onNavigateTab: (tab: VerificationTabKey) => void;
}

export const VerificationEntityDossierCard: React.FC<DossierCardProps> = ({
  legalName,
  brandName,
  website,
  companyType,
  industry,
  companySize,
  location,
  regNum,
  taxId,
  description,
  onNavigateTab,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs h-full flex flex-col justify-between space-y-4">
      <div className="space-y-4">
        <div className="flex items-center justify-between border-b border-zinc-100 pb-3">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
              <Building2 size={16} />
            </div>
            <div>
              <h3 className="text-sm font-bold text-zinc-900 font-display">
                Registered Business Entity Dossier
              </h3>
              <p className="text-[11px] text-zinc-500">Statutory incorporation data</p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onNavigateTab('company-info')}
            className="inline-flex items-center gap-1 text-xs font-semibold text-blue-600 hover:text-blue-700 transition-colors cursor-pointer"
          >
            <span>Edit Profile</span>
            <ArrowRight size={12} />
          </button>
        </div>

        <dl className="grid grid-cols-1 sm:grid-cols-2 gap-y-3.5 gap-x-6 text-xs">
          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Legal Registered Name</dt>
            <dd className="font-bold text-zinc-950 text-sm mt-0.5">{legalName}</dd>
          </div>

          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Operating Brand Name</dt>
            <dd className="font-semibold text-zinc-800 text-xs mt-0.5">{brandName}</dd>
          </div>

          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Corporate Entity Type</dt>
            <dd className="font-semibold text-zinc-800 text-xs mt-0.5">{companyType}</dd>
          </div>

          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Industry &amp; Scale</dt>
            <dd className="font-semibold text-zinc-800 text-xs mt-0.5">{industry} &bull; {companySize}</dd>
          </div>

          <div className="min-w-0 sm:col-span-2">
            <dt className="text-zinc-500 text-[11px] font-medium">Official Website</dt>
            <dd className="font-semibold text-blue-600 text-xs mt-0.5 break-all flex items-center gap-1">
              <Globe size={12} className="text-blue-500 shrink-0" />
              <a href={website} target="_blank" rel="noopener noreferrer" className="hover:underline flex items-center gap-1">
                <span>{website}</span>
                <ExternalLink size={10} className="shrink-0" />
              </a>
            </dd>
          </div>

          <div className="min-w-0 sm:col-span-2">
            <dt className="text-zinc-500 text-[11px] font-medium">Headquarters Jurisdiction</dt>
            <dd className="font-semibold text-zinc-800 text-xs mt-0.5">{location}</dd>
          </div>

          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">CIN / Registration No.</dt>
            <dd className="font-mono text-zinc-900 text-xs font-semibold mt-0.5 break-all">{regNum}</dd>
          </div>

          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Tax Identifier (GSTIN / EIN)</dt>
            <dd className="font-mono text-zinc-900 text-xs font-semibold mt-0.5 break-all">{taxId}</dd>
          </div>
        </dl>
      </div>

      {description && (
        <div className="pt-2 border-t border-zinc-100">
          <div className="bg-zinc-50 p-2.5 rounded-xl border border-zinc-100 text-[11px] text-zinc-600 leading-relaxed italic">
            &ldquo;{description}&rdquo;
          </div>
        </div>
      )}
    </div>
  );
};
