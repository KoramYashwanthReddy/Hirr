import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { systemAdminExceptionsApi } from '../../../../system-admin/api/system-admin-exceptions.api';
import { CreateExceptionPayload, SubscriptionExceptionItem } from '../../../../system-admin/types/system-admin-enterprise.types';
import { SubscriptionExceptionsPanel } from '../../../../system-admin/components/subscriptions/SubscriptionExceptionsPanel';
import { CreateExceptionModal } from '../../../../system-admin/components/subscriptions/CreateExceptionModal';
import { ShieldAlert } from 'lucide-react';

export interface SystemAdminSubscriptionExceptionsPageProps {
  activeRole?: string;
}

export const SystemAdminSubscriptionExceptionsPage: React.FC<SystemAdminSubscriptionExceptionsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [exceptions, setExceptions] = useState<SubscriptionExceptionItem[]>([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setExceptions(await systemAdminExceptionsApi.listExceptions(statusFilter));
    setLoading(false);
  }, [statusFilter]);

  useEffect(() => { load(); }, [load]);

  const handleCreate = async (payload: CreateExceptionPayload) => {
    const res = await systemAdminExceptionsApi.createException(payload);
    setFeedback(res.success ? 'Subscription exception submitted for review.' : (res.error || 'Failed to submit exception.'));
    if (res.success) await load();
    return res.success;
  };

  const handleReview = async (id: number | string, action: 'approve' | 'reject' | 'revoke') => {
    const res = await systemAdminExceptionsApi.reviewException(id, action);
    setFeedback(res.success ? `Exception ${action}d.` : (res.error || `Failed to ${action} exception.`));
    if (res.success) await load();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Subscription Exceptions">
      <main className={systemAdminStyles.main}>
        <div className="flex items-center gap-2.5">
          <ShieldAlert className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Subscription Exceptions &amp; Dual-Control Review</h1>
            <p className="text-xs text-slate-500 mt-0.5">Governed quota exemptions, grace extensions, and Segregation-of-Duties approvals.</p>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading subscription exceptions…</div>
        ) : (
          <SubscriptionExceptionsPanel exceptions={exceptions} statusFilter={statusFilter} onFilterChange={setStatusFilter} onOpenCreate={() => setModalOpen(true)} onReview={handleReview} />
        )}
        <CreateExceptionModal isOpen={modalOpen} onClose={() => setModalOpen(false)} onSubmit={handleCreate} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
