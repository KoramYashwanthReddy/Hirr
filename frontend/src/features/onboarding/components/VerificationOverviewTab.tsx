import React, { useMemo } from 'react';
import { CheckCircle2, Clock, ArrowRight, Compass, Award } from 'lucide-react';
import { VerificationCaseOverview, VerificationCompanyProfile, VerificationTabKey } from '../types/onboarding.types';
import { VerificationAdminProfileCard } from './VerificationAdminProfileCard';
import { VerificationEntityDossierCard } from './VerificationEntityDossierCard';
import { VerificationOverviewStagesCard } from './VerificationOverviewStagesCard';
import { VerificationOverviewGovernanceCard } from './VerificationOverviewGovernanceCard';
import { VerificationOverviewMilestonesCard } from './VerificationOverviewMilestonesCard';

interface OverviewTabProps {
  overview: VerificationCaseOverview | null;
  profile: VerificationCompanyProfile | null;
  user: { name?: string; email?: string; role?: string } | null;
  onNavigateTab: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
  onViewLicense?: () => void;
  isApproved?: boolean;
}

export const VerificationOverviewTab: React.FC<OverviewTabProps> = ({
  overview,
  profile,
  user,
  onNavigateTab,
  onOpenGuideModal,
  onViewLicense,
  isApproved,
}) => {
  const savedDossier = useMemo(() => {
    try {
      const raw = localStorage.getItem('hyrr_registration_dossier');
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }, []);

  const adminName = user?.name || (savedDossier?.firstName ? `${savedDossier.firstName} ${savedDossier.lastName}` : 'Koram Reddy');
  const adminEmail = user?.email || savedDossier?.workEmail || 'yashwanthkoram@gmail.com';
  const adminPhone = savedDossier?.phone || '+1 (555) 019-2831';

  const legalName = profile?.legalName || savedDossier?.legalName || localStorage.getItem('hyrr_company_name') || 'Sri Laksmi LMT';
  const brandName = profile?.displayName || savedDossier?.displayName || 'Sri Laksmi LMT';
  const website = profile?.websiteUrl || savedDossier?.website || 'https://www.brandforce.com/';
  const companyType = profile?.companyType || savedDossier?.companyType || 'Private Corporation';
  const industry = profile?.industry || savedDossier?.industry || 'Technology & Software';
  const companySize = profile?.companySize || savedDossier?.companySize || 'Other (201-1000)';
  const location = profile?.city || savedDossier?.location || 'Hyderabad, India';
  const taxId = profile?.taxId || savedDossier?.taxId || '123456789dfg';
  const regNum = profile?.businessRegistrationNumber || savedDossier?.registrationNumber || '123456789/525644sdfsdf';
  const description = profile?.description || savedDossier?.description || 'A premium Brand is your sustainable competitive advantage and your Force multiplier. Let us upgrade your Brand, build trust and scale infinitely!';
  const teamInvitesCount = savedDossier?.teamInvites?.length ?? 1;

  return (
    <div className="space-y-6">
      {/* Sleek, Unified Dossier Header Banner */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs flex flex-col md:flex-row items-start md:items-center justify-between gap-5">
        <div className="space-y-1.5 max-w-2xl">
          <div className="flex flex-wrap items-center gap-2">
            <span
              className={`text-[10px] font-bold tracking-widest px-2.5 py-0.5 rounded-full uppercase font-mono border ${
                isApproved ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-blue-50 text-blue-700 border-blue-200'
              }`}
            >
              {isApproved ? 'ENTERPRISE LICENSED' : 'APPLICATION DOSSIER'}
            </span>
            <span className="text-xs text-zinc-500 flex items-center gap-1.5 font-medium">
              {isApproved ? <CheckCircle2 size={13} className="text-emerald-600" /> : <Clock size={13} className="text-blue-600" />}
              <span>{isApproved ? 'Compliance Cleared • Commercial Platform License Active' : 'Awaiting Compliance Officer Clearance'}</span>
            </span>
            <span className="text-[10px] font-bold text-zinc-400 bg-zinc-100 px-2 py-0.5 rounded-full border border-zinc-200 font-mono">
              {isApproved ? 'Active 1-Year' : 'SLA < 48h'}
            </span>
          </div>
          <h2 className="text-xl font-bold font-display tracking-tight text-zinc-950">
            {isApproved ? 'Certified Enterprise Commercial Registration' : 'Submitted Corporate Registration Telemetry'}
          </h2>
          <p className="text-xs text-zinc-600 leading-relaxed">
            {isApproved
              ? 'Your company registration has been fully approved. An official commercial platform license has been granted by HirrApp platform governance.'
              : 'Review all entity details submitted during onboarding below. You can update company records, upload supplementary evidence, or view step-by-step guidance.'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 shrink-0">
          {isApproved && onViewLicense && (
            <button
              type="button"
              onClick={onViewLicense}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-bold text-emerald-900 bg-emerald-50 hover:bg-emerald-100 border border-emerald-300 transition-all cursor-pointer shadow-2xs"
            >
              <Award size={14} className="text-amber-600" />
              <span>Official License Certificate</span>
            </button>
          )}
          <button
            type="button"
            onClick={onOpenGuideModal || (() => onNavigateTab('guide'))}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-bold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 transition-all cursor-pointer shadow-2xs"
            title="Open step-by-step guidance"
          >
            <Compass size={14} className="text-blue-600" />
            <span>Step-by-Step Guide</span>
          </button>
          <button
            type="button"
            onClick={() => onNavigateTab('stages')}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 transition-all cursor-pointer shadow-xs"
          >
            <span>Live Stages</span>
            <ArrowRight size={13} />
          </button>
        </div>
      </div>

      {/* Interactive Workflow Stages Status Widget on Overview */}
      <VerificationOverviewStagesCard onNavigateTab={onNavigateTab} />

      {/* Grid: 2 Column MNC Balanced Dossier Cards */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5 items-stretch">
        <VerificationAdminProfileCard
          adminName={adminName}
          adminEmail={adminEmail}
          adminPhone={adminPhone}
        />

        <VerificationEntityDossierCard
          legalName={legalName}
          brandName={brandName}
          website={website}
          companyType={companyType}
          industry={industry}
          companySize={companySize}
          location={location}
          regNum={regNum}
          taxId={taxId}
          description={description}
          onNavigateTab={onNavigateTab}
        />

        <VerificationOverviewGovernanceCard teamInvitesCount={teamInvitesCount} />

        <VerificationOverviewMilestonesCard />
      </div>
    </div>
  );
};
