import React, { useState, useMemo, useEffect, useRef } from 'react';
import { useCompanyVerification } from '../hooks/useCompanyVerification';
import { CompanyVerificationHeader } from '../components/CompanyVerificationHeader';
import { VerificationHeroCard } from '../components/VerificationHeroCard';
import { VerificationBanners } from '../components/VerificationBanners';
import { VerificationNavTabs } from '../components/VerificationNavTabs';
import { VerificationTabContent } from '../components/VerificationTabContent';
import { VerificationApprovedBanner } from '../components/VerificationApprovedBanner';
import { VerificationGuideModal } from '../components/VerificationGuideModal';
import { EnterpriseLicenseModal } from '../components/EnterpriseLicenseModal';
import { PostVerificationActivationModal } from '../components/PostVerificationActivationModal';
import { VerificationWorkspaceSkeleton } from '../components/VerificationWorkspaceSkeleton';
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
        {isApproved && (
          <VerificationApprovedBanner
            planName={companyLicense?.planName}
            userRole={user?.role}
            onViewLicense={() => setIsLicenseModalOpen(true)}
            onConfigurePlan={() => setIsActivationModalOpen(true)}
            onEnterWorkspace={handleEnterWorkspace}
          />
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

          <VerificationTabContent
            activeTab={activeTab}
            setActiveTab={setActiveTab}
            companyId={companyId}
            workflow={workflow}
            profile={profile}
            user={user}
            overview={overview}
            corrections={corrections}
            statusData={statusData}
            evidence={evidence}
            analytics={analytics}
            isUploading={isUploading}
            isFormModalOpen={isFormModalOpen}
            formModalStageKey={formModalStageKey}
            onRefresh={refreshStatus}
            onUploadDocument={handleUploadDocument}
            onUpdateProfile={handleUpdateProfile}
            onOpenGuideModal={() => setIsGuideModalOpen(true)}
            onCloseFormModal={() => { setIsFormModalOpen(false); setFormModalStageKey(null); }}
            onActivateWorkspace={() => setIsActivationModalOpen(true)}
          />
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
