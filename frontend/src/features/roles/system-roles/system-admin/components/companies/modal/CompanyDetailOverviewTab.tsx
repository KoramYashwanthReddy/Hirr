import React from 'react';
import {
  Building2, Globe, Mail, Phone, MapPin, Calendar, FileText,
  ShieldCheck, Users, Briefcase, Award, ExternalLink,
} from 'lucide-react';
import { CompanyDetailData } from '../../../types/system-admin.types';

export interface CompanyDetailOverviewTabProps {
  company: CompanyDetailData;
}

export const CompanyDetailOverviewTab: React.FC<CompanyDetailOverviewTabProps> = ({ company }) => {
  return (
    <div className="space-y-6">
      {/* 1. Quick Stats Matrix Bar */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-3 rounded-2xl bg-slate-50 border border-slate-100">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Team Size</div>
          <div className="mt-1 flex items-center gap-1.5 font-display font-bold text-lg text-slate-900">
            <Users className="w-4 h-4 text-blue-600" />
            <span>{company.membersCount ?? 0}</span>
          </div>
          <div className="text-[10px] text-slate-500 font-medium">registered members</div>
        </div>
        <div className="p-3 rounded-2xl bg-slate-50 border border-slate-100">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Active Jobs</div>
          <div className="mt-1 flex items-center gap-1.5 font-display font-bold text-lg text-slate-900">
            <Briefcase className="w-4 h-4 text-emerald-600" />
            <span>{company.jobsCount ?? 0}</span>
          </div>
          <div className="text-[10px] text-slate-500 font-medium">open requisitions</div>
        </div>
        <div className="p-3 rounded-2xl bg-slate-50 border border-slate-100">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Applications</div>
          <div className="mt-1 flex items-center gap-1.5 font-display font-bold text-lg text-slate-900">
            <FileText className="w-4 h-4 text-purple-600" />
            <span>{company.totalApplicationsCount ?? 0}</span>
          </div>
          <div className="text-[10px] text-slate-500 font-medium">candidates received</div>
        </div>
        <div className="p-3 rounded-2xl bg-slate-50 border border-slate-100">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Total Hires</div>
          <div className="mt-1 flex items-center gap-1.5 font-display font-bold text-lg text-slate-900">
            <Award className="w-4 h-4 text-amber-600" />
            <span>{company.hiresCount ?? 0}</span>
          </div>
          <div className="text-[10px] text-slate-500 font-medium">interviews: {company.interviewsCount ?? 0}</div>
        </div>
      </div>

      {/* 2. Legal Entity & Registration Metadata */}
      <div>
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-3 flex items-center gap-1.5">
          <Building2 className="w-3.5 h-3.5 text-blue-600" />
          <span>Legal Entity & Corporate Registration</span>
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 text-xs">
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Legal Name</div>
            <div className="font-bold text-slate-800 mt-0.5 truncate">{company.legalRegisteredName || company.name}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Tax ID / EIN</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5">{company.taxIdEin || 'Not specified'}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Business Reg. No.</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5">{company.businessRegistrationNo || 'Not specified'}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Industry</div>
            <div className="font-bold text-slate-800 mt-0.5">{company.industry || 'Technology'}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Company Size</div>
            <div className="font-bold text-slate-800 mt-0.5">{company.companySize || '1-50 employees'}</div>
          </div>
          <div className="p-3 rounded-xl border border-slate-100 bg-white shadow-2xs">
            <div className="text-[10px] text-slate-400 uppercase font-mono">Founded Year</div>
            <div className="font-mono font-bold text-slate-800 mt-0.5">{company.foundedYear || 'Not specified'}</div>
          </div>
        </div>
      </div>

      {/* 3. Corporate Contact & Headquarters */}
      <div>
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-3 flex items-center gap-1.5">
          <MapPin className="w-3.5 h-3.5 text-blue-600" />
          <span>Primary Contact & Headquarters Location</span>
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs space-y-2">
            <div className="text-[10px] text-slate-400 uppercase font-mono font-bold">Contact Person</div>
            <div className="font-bold text-slate-800 text-sm">{company.contactPersonName || 'Not specified'}</div>
            {company.contactJobTitle && (
              <div className="text-[11px] text-slate-500">{company.contactJobTitle}</div>
            )}
            <div className="pt-1 flex flex-col gap-1 text-slate-600 font-mono text-[11px]">
              {company.contactEmail && (
                <div className="flex items-center gap-1.5 truncate">
                  <Mail className="w-3 h-3 text-slate-400 shrink-0" />
                  <span className="truncate">{company.contactEmail}</span>
                </div>
              )}
              {company.contactPhone && (
                <div className="flex items-center gap-1.5">
                  <Phone className="w-3 h-3 text-slate-400 shrink-0" />
                  <span>{company.contactPhone}</span>
                </div>
              )}
            </div>
          </div>

          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs space-y-2">
            <div className="text-[10px] text-slate-400 uppercase font-mono font-bold">Registered Address</div>
            <div className="font-semibold text-slate-800">
              {company.address || 'Address not registered'}
            </div>
            <div className="text-[11px] text-slate-500">
              {[company.city, company.state, company.country].filter(Boolean).join(', ') || 'Global Headquarters'}
            </div>
            <div className="pt-1 flex items-center gap-3 font-mono text-[11px] text-slate-600">
              {company.website && (
                <a
                  href={company.website.startsWith('http') ? company.website : `https://${company.website}`}
                  target="_blank"
                  rel="noreferrer"
                  className="flex items-center gap-1 text-blue-600 hover:underline"
                >
                  <Globe className="w-3 h-3 shrink-0" />
                  <span className="truncate">{company.website}</span>
                  <ExternalLink className="w-2.5 h-2.5" />
                </a>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* 4. Company Description */}
      {company.description && (
        <div>
          <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-2">Company Overview</h4>
          <div className="p-3.5 rounded-xl border border-slate-100 bg-slate-50/70 text-xs text-slate-700 leading-relaxed">
            {company.description}
          </div>
        </div>
      )}
    </div>
  );
};
