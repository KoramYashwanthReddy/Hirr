import React, { useState } from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { logoutBrowserSession } from '../../../system-admin/../../../../core/auth/session';
import { useSystemAdminProfile } from '../../../system-admin/hooks/useSystemAdminProfile';
import {
  AdminProfileHeader,
  AdminProfileNavTabs,
  AdminProfileOverviewTab,
  AdminProfileSecurityTab,
  AdminProfileSessionsTab,
  AdminProfileAuditTab,
  AdminProfileEditModal,
  AdminChangePasswordModal,
} from '../../../system-admin/components/profile';

export interface SystemAdminProfilePageProps {
  activeRole?: string;
}

export const SystemAdminProfilePage: React.FC<SystemAdminProfilePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [isEditModalOpen, setIsEditModalOpen] = useState(false);
  const [isPasswordModalOpen, setIsPasswordModalOpen] = useState(false);
  const {
    activeTab, setActiveTab, profile, twoFactor, deviceTrust, activityLogs,
    isLoading, isSaving, feedback, handleUpdateProfile, handleChangePassword,
    handleStart2FAEnrollment, handleConfirm2FAEnrollment, handleDisable2FA, refreshData,
  } = useSystemAdminProfile();

  const handleLogout = () => {
    void logoutBrowserSession().finally(() => window.location.replace('/auth/login'));
  };

  const confirmEnrollmentAndEndOldSessions = async (code: string) => {
    const succeeded = await handleConfirm2FAEnrollment(code);
    if (succeeded) window.setTimeout(handleLogout, 1200);
    return succeeded;
  };

  const disable2FAAndEndOldSessions = async (password: string) => {
    const succeeded = await handleDisable2FA(password);
    if (succeeded) window.setTimeout(handleLogout, 1200);
    return succeeded;
  };

  const changePasswordAndEndOldSessions = async (payload: Parameters<typeof handleChangePassword>[0]) => {
    const succeeded = await handleChangePassword(payload);
    if (succeeded) window.setTimeout(handleLogout, 1200);
    return succeeded;
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Administrator Profile">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-8 animate-in fade-in duration-150">
        {feedback && (
          <div className={`mb-6 p-4 rounded-2xl border text-xs font-semibold flex items-center justify-between ${
            feedback.type === 'success' ? 'bg-emerald-50 text-emerald-800 border-emerald-200' : 'bg-rose-50 text-rose-800 border-rose-200'
          }`}>
            <span>{feedback.message}</span>
          </div>
        )}
        <AdminProfileHeader profile={profile} isLoading={isLoading} onRefresh={refreshData} onOpenEditModal={() => setIsEditModalOpen(true)} />
        <AdminProfileNavTabs activeTab={activeTab} onTabChange={setActiveTab} />
        {activeTab === 'overview' && <AdminProfileOverviewTab profile={profile} onOpenEditModal={() => setIsEditModalOpen(true)} />}
        {activeTab === 'security' && (
          <AdminProfileSecurityTab
            twoFactor={twoFactor}
            onOpenPasswordModal={() => setIsPasswordModalOpen(true)}
            onStart2FAEnrollment={handleStart2FAEnrollment}
            onConfirm2FAEnrollment={confirmEnrollmentAndEndOldSessions}
            onDisable2FA={disable2FAAndEndOldSessions}
          />
        )}
        {activeTab === 'sessions' && <AdminProfileSessionsTab deviceTrust={deviceTrust} onLogout={handleLogout} />}
        {activeTab === 'audit' && <AdminProfileAuditTab activityLogs={activityLogs} />}

        <AdminProfileEditModal
          isOpen={isEditModalOpen}
          onClose={() => setIsEditModalOpen(false)}
          profile={profile}
          isSaving={isSaving}
          onSave={handleUpdateProfile}
        />
        <AdminChangePasswordModal
          isOpen={isPasswordModalOpen}
          onClose={() => setIsPasswordModalOpen(false)}
          isSaving={isSaving}
          onChangePassword={changePasswordAndEndOldSessions}
        />
      </div>
    </AdminConsoleLayout>
  );
};

export default SystemAdminProfilePage;

export const SystemProfilePage = SystemAdminProfilePage;
