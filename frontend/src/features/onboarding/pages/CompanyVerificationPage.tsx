import React, { useState, useMemo, useEffect, useRef } from 'react';
import { useCompanyVerification } from '../hooks/useCompanyVerification';
import { CompanyVerificationHeader } from '../components/CompanyVerificationHeader';
import { VerificationHeroCard } from '../components/VerificationHeroCard';
import { VerificationBanners } from '../components/VerificationBanners';
import { VerificationNavTabs } from '../components/VerificationNavTabs';
import { VerificationOverviewTab } from '../components/VerificationOverviewTab';
import { VerificationStagesTab } from '../components/VerificationStagesTab';
import { VerificationCompanyInfoTab } from '../components/VerificationCompanyInfoTab';
import { VerificationDocumentsTab } from '../components/VerificationDocumentsTab';
import { VerificationCorrectionsTab } from '../components/VerificationCorrectionsTab';
import { VerificationCommunicationTab } from '../components/VerificationCommunicationTab';
import { VerificationAnalyticsTab } from '../components/VerificationAnalyticsTab';
import { VerificationGuideTab } from '../components/VerificationGuideTab';
import { VerificationGuideModal } from '../components/VerificationGuideModal';
import { EnterpriseLicenseModal } from '../components/EnterpriseLicenseModal';
import { PostVerificationActivationModal } from '../components/PostVerificationActivationModal';
import { VerificationWorkspaceSkeleton } from '../components/VerificationWorkspaceSkeleton';
import { Sparkles } from 'lucide-react';
import { buildDynamicStagesData } from '../data/verificationStages.data';
import { fetchAndProvisionLicense } from '../api/license-provisioning.api';
import { CompanyLicense } from '../types/license.types';

export const CompanyVerificationPage: React.FC = () => {
  const {
    memberships,
    companyId,
    setCompanyId,
    statusData,
    overview,
    workflow,
    evidence,
    corrections,
    analytics,
    profile,
    activeTab,
    setActiveTab,
    isLoading,
    isUploading,
    isSyncing,
    handleUploadDocument,
    handleReconcileSync,
    handleUpdateProfile,
    handleLogout,
    user,
    refreshStatus,
  } = useCompanyVerification();

  const [isGuideModalOpen, setIsGuideModalOpen] = useState(false);
  const [isLicenseModalOpen, setIsLicenseModalOpen] = useState(false);
  const [isActivationModalOpen, setIsActivationModalOpen] = useState(false);
  const [formModalStageKey, setFormModalStageKey] = useState<string | null>(null);
  const [isFormModalOpen, setIsFormModalOpen] = useState(false);
  const [companyLicenseState, setCompanyLicenseState] = useState<CompanyLicense | null>(() => {
    try {
      const raw = localStorage.getItem('hyrr_company_license');
      return raw ? JSON.parse(raw) : null;
    } catch { return null; }
  });
  const licenseProvisionedRef = useRef(false);

  const companyDisplayName = overview?.companyName || statusData?.companyName || profile?.legalName || localStorage.getItem('hyrr_company_name') || 'Enterprise Workspace';
  const caseDisplayId = overview?.caseNumber || statusData?.caseNumber || statusData?.caseId || localStorage.getItem('hyrr_case_id') || 'CASE-VERIFICATION';
  const rawStatus = (overview?.status || statusData?.status || localStorage.getItem('hyrr_company_status') || 'SUBMITTED').toUpperCase();
  const isApproved = rawStatus === 'VERIFIED' || rawStatus === 'APPROVED' || (overview as any)?.isFullyApproved === true;

  const getWorkspaceUrl = () => {
    const role = (user?.role || '').toUpperCase();
    if (role === 'RECRUITER') return '/app/recruiter/';
    if (role === 'HR_MANAGER') return '/app/hr-manager/';
    if (role === 'HIRING_MANAGER') return '/app/hiring-manager/';
    if (role === 'INTERVIEWER') return '/app/interviewer/';
    return '/app/company-owner/dashboard/dashboard.html';
  };

  const handleEnterWorkspace = () => {
    localStorage.setItem('hyrr_company_status', 'APPROVED');
    localStorage.setItem('hyrr_company_verified', 'true');
    const isActivationDone = localStorage.getItem('hyrr_post_verification_completed') === 'true';
    if (!isActivationDone) {
      setIsActivationModalOpen(true);
      return;
    }
    window.location.href = getWorkspaceUrl();
  };

  // Auto-sync status and provision license when verification is approved
  useEffect(() => {
    if (!isApproved) return;
    localStorage.setItem('hyrr_company_status', 'APPROVED');
    localStorage.setItem('hyrr_company_verified', 'true');
    if (!companyId || licenseProvisionedRef.current) return;
    licenseProvisionedRef.current = true;
    const basePartial = companyLicenseState ?? {};
    fetchAndProvisionLicense(companyId, {
      ...basePartial,
      companyName: companyDisplayName,
      legalName: profile?.legalName || companyDisplayName,
    }).then((license) => {
      if (license) {
        setCompanyLicenseState(license);
        // Auto-open if not yet seen this session
        const seenKey = `hyrr_license_seen_${String(companyId)}`;
        if (!sessionStorage.getItem(seenKey)) {
          sessionStorage.setItem(seenKey, '1');
          setIsLicenseModalOpen(true);
        }
      }
    });
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isApproved, companyId]);

  const stagesData = useMemo(() => {
    return buildDynamicStagesData({
      rawStages: Array.isArray(workflow?.stages) && workflow.stages.length > 0 ? workflow.stages : (Array.isArray((overview as any)?.stages) ? (overview as any).stages : []),
      overview,
      evidence: Array.isArray(evidence) ? evidence : [],
      corrections: Array.isArray(corrections) ? corrections : [],
      profile,
      user,
    });
  }, [workflow, overview, evidence, corrections, profile, user]);

  if (isLoading) {
    return <VerificationWorkspaceSkeleton />;
  }

  const companyLicense = companyLicenseState;

  const pendingCorrectionsCount = (Array.isArray(corrections) ? corrections : []).filter((c) => c && (c.status === 'PENDING' || c.status === 'UNDER_REVIEW')).length;

  return (
    <div className="min-h-screen flex flex-col bg-[#FAFAFA] text-zinc-900 font-sans antialiased">
      <CompanyVerificationHeader
        memberships={memberships}
        selectedCompanyId={companyId}
        onSelectCompany={setCompanyId}
        onSync={handleReconcileSync}
        isSyncing={isSyncing}
        user={user}
        onLogout={handleLogout}
        companyName={companyDisplayName}
        caseId={caseDisplayId}
        onOpenGuideModal={() => setIsGuideModalOpen(true)}
      />

      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
        {/* Verification 100% Completion Enterprise Celebration Banner */}
        {isApproved && (
          <div className="p-4 sm:p-5 rounded-2xl bg-gradient-to-r from-emerald-600 via-teal-600 to-emerald-700 text-white shadow-lg flex flex-col md:flex-row md:items-center justify-between gap-4">
            <div className="flex items-center gap-3.5">
              <div className="w-11 h-11 rounded-xl bg-white/20 backdrop-blur-xs flex items-center justify-center shrink-0 border border-white/30">
                <span className="text-xl">🎉</span>
              </div>
              <div className="space-y-0.5">
                <div className="flex items-center gap-2">
                  <span className="text-[10px] font-mono font-bold uppercase tracking-widest text-emerald-200">
                    Enterprise Trust Authority
                  </span>
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-white text-emerald-800">
                    100% Certified
                  </span>
                </div>
                <h3 className="font-display font-bold text-base text-white">
                  Compliance Verification Complete — Workspace Unlocked!
                </h3>
                <p className="text-xs text-emerald-100 leading-relaxed">
                  Your enterprise platform license is active with role-based seat allocation ({companyLicense?.planName || 'Enterprise Tier'}).
                </p>
              </div>
            </div>
            <div className="flex items-center gap-2.5 shrink-0">
              <button
                type="button"
                onClick={() => setIsLicenseModalOpen(true)}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/30 transition-all cursor-pointer"
              >
                View License &amp; Seats
              </button>
              <button
                type="button"
                onClick={() => setIsActivationModalOpen(true)}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-white/20 hover:bg-white/30 text-white border border-white/40 transition-all cursor-pointer flex items-center gap-1.5"
              >
                <Sparkles size={13} className="text-amber-300" />
                <span>Configure Plan & Role</span>
              </button>
              <button
                type="button"
                onClick={handleEnterWorkspace}
                className="px-5 py-2 rounded-xl text-xs font-bold bg-white text-emerald-950 hover:bg-emerald-50 shadow-md transition-all cursor-pointer"
              >
                Enter {user?.role ? user.role.replace(/_/g, ' ') : 'Company'} Workspace &rarr;
              </button>
            </div>
          </div>
        )}

        {/* Full-width Company Hero Card on Top */}
        <VerificationHeroCard
          statusData={statusData}
          overview={overview}
          onEnterWorkspace={handleEnterWorkspace}
          onViewLicense={() => setIsLicenseModalOpen(true)}
          licenseNumber={companyLicense?.licenseNumber}
          license={companyLicense}
        />

        <VerificationBanners corrections={corrections} onNavigateTab={setActiveTab} />

        {/* Below: Navigation Sidebar on Left + Content Pages on Right */}
        <div className="flex flex-col lg:flex-row items-start gap-6 lg:gap-8">
          <aside className="w-full lg:w-72 shrink-0 lg:sticky lg:top-24 lg:self-start lg:max-h-[calc(100vh-7rem)] lg:overflow-y-auto">
            <VerificationNavTabs
              activeTab={activeTab}
              onTabChange={setActiveTab}
              pendingCorrectionsCount={pendingCorrectionsCount}
              onOpenGuideModal={() => setIsGuideModalOpen(true)}
              onOpenStageFormModal={(stKey) => {
                setFormModalStageKey(stKey);
                setIsFormModalOpen(true);
              }}
              stagesData={stagesData}
              progressPercentage={overview?.progressPercentage ?? overview?.completionPercentage}
              currentStageIndex={overview?.completedStagesCount !== undefined ? overview.completedStagesCount + 1 : undefined}
              totalStagesCount={overview?.totalStagesCount ?? (workflow?.stages?.length || 6)}
            />
          </aside>

          <div className="flex-1 min-w-0 w-full space-y-6">
            {(activeTab === 'overview' || activeTab === 'stages' || activeTab === 'timeline' || activeTab.startsWith('stage')) && (
              <VerificationStagesTab
                workflow={workflow}
                companyId={companyId}
                onRefresh={refreshStatus}
                onUploadEvidence={handleUploadDocument}
                isUploading={isUploading}
                onNavigateTab={setActiveTab}
                onOpenGuideModal={() => setIsGuideModalOpen(true)}
                profile={profile}
                user={user}
                overview={overview}
                corrections={corrections}
                statusData={statusData}
                evidence={evidence}
                activeStageKey={activeTab === 'stages' || activeTab === 'overview' ? 'overview' : activeTab}
                onSelectStage={(k) => setActiveTab(k as any)}
                isExternalModalOpen={isFormModalOpen}
                onCloseExternalModal={() => {
                  setIsFormModalOpen(false);
                  setFormModalStageKey(null);
                }}
                externalModalStageKey={formModalStageKey}
                onActivateWorkspace={() => setIsActivationModalOpen(true)}
              />
            )}

            {activeTab === 'company-info' && (
              <VerificationCompanyInfoTab
                profile={profile}
                onSave={handleUpdateProfile}
                onNavigateTab={setActiveTab}
                onOpenGuideModal={() => setIsGuideModalOpen(true)}
              />
            )}

            {activeTab === 'documents' && (
              <VerificationDocumentsTab
                evidence={evidence}
                onUpload={(dt, f) => handleUploadDocument(dt, f)}
                isUploading={isUploading}
                onNavigateTab={setActiveTab}
                onOpenGuideModal={() => setIsGuideModalOpen(true)}
              />
            )}

            {activeTab === 'corrections' && (
              <VerificationCorrectionsTab
                corrections={corrections}
                companyId={companyId}
                onRefresh={refreshStatus}
                onNavigateTab={setActiveTab}
                onOpenGuideModal={() => setIsGuideModalOpen(true)}
              />
            )}

            {activeTab === 'communication' && (
              <VerificationCommunicationTab
                companyId={companyId}
                evidence={evidence}
                onNavigateTab={setActiveTab}
                onOpenGuideModal={() => setIsGuideModalOpen(true)}
              />
            )}

            {activeTab === 'analytics' && (
              <VerificationAnalyticsTab
                analytics={analytics}
                companyId={companyId}
                onNavigateTab={setActiveTab}
                onOpenGuideModal={() => setIsGuideModalOpen(true)}
              />
            )}

            {activeTab === 'guide' && (
              <VerificationGuideTab onNavigateTab={setActiveTab} />
            )}
          </div>
        </div>
      </main>

      <VerificationGuideModal
        isOpen={isGuideModalOpen}
        onClose={() => setIsGuideModalOpen(false)}
        activeTab={activeTab}
        onNavigateTab={setActiveTab}
      />

      <EnterpriseLicenseModal
        isOpen={isLicenseModalOpen}
        onClose={() => setIsLicenseModalOpen(false)}
        license={companyLicense}
        companyName={companyDisplayName}
        legalName={profile?.legalName || companyDisplayName}
        caseId={caseDisplayId}
      />

      <PostVerificationActivationModal
        isOpen={isActivationModalOpen}
        onClose={() => setIsActivationModalOpen(false)}
        companyId={companyId || 'company-1'}
        companyName={companyDisplayName}
        caseId={caseDisplayId}
        userEmail={user?.email}
        userRole={user?.role}
        onCompleted={(targetUrl) => {
          window.location.href = targetUrl;
        }}
      />

      <footer className="py-6 border-t border-zinc-200 bg-white text-center text-xs text-zinc-400">
        &copy; {new Date().getFullYear()} Hirr Technologies, Inc. &bull; Enterprise Compliance &bull; SOC 2 Type II
      </footer>
    </div>
  );
};
