import React, { useState, useMemo } from 'react';
import { Loader2 } from 'lucide-react';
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
import { VerificationWorkspaceSkeleton } from '../components/VerificationWorkspaceSkeleton';
import { buildDynamicStagesData } from '../data/verificationStages.data';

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
  const [formModalStageKey, setFormModalStageKey] = useState<string | null>(null);
  const [isFormModalOpen, setIsFormModalOpen] = useState(false);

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

  const rawStatus = (overview?.status || statusData?.status || localStorage.getItem('hyrr_company_status') || 'SUBMITTED').toUpperCase();
  const isApproved = rawStatus === 'VERIFIED' || rawStatus === 'APPROVED';

  const companyLicense = (() => {
    try {
      const raw = localStorage.getItem('hyrr_company_license');
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  })();

  const handleEnterWorkspace = () => {
    if (!isApproved) return;
    localStorage.setItem('hyrr_company_status', 'APPROVED');
    window.location.href = '/app/company-owner/dashboard/dashboard.html';
  };

  const pendingCorrectionsCount = (Array.isArray(corrections) ? corrections : []).filter((c) => c && (c.status === 'PENDING' || c.status === 'UNDER_REVIEW')).length;
  const companyDisplayName = overview?.companyName || statusData?.companyName || profile?.legalName || localStorage.getItem('hyrr_company_name') || 'Enterprise Workspace';
  const caseDisplayId = overview?.caseNumber || statusData?.caseNumber || statusData?.caseId || localStorage.getItem('hyrr_case_id') || 'CASE-VERIFICATION';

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
        {/* Full-width Company Hero Card on Top */}
        <VerificationHeroCard
          statusData={statusData}
          overview={overview}
          onEnterWorkspace={handleEnterWorkspace}
          onViewLicense={() => setIsLicenseModalOpen(true)}
          licenseNumber={companyLicense?.licenseNumber}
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

      <footer className="py-6 border-t border-zinc-200 bg-white text-center text-xs text-zinc-400">
        &copy; {new Date().getFullYear()} Hirr Technologies, Inc. &bull; Enterprise Compliance &bull; SOC 2 Type II
      </footer>
    </div>
  );
};
