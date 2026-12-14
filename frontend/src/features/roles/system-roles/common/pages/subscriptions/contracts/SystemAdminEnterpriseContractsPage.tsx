import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { systemAdminContractsApi } from '../../../../system-admin/api/system-admin-contracts.api';
import { CreateContractPayload, EnterpriseContractItem } from '../../../../system-admin/types/system-admin-enterprise.types';
import { EnterpriseContractsPanel } from '../../../../system-admin/components/subscriptions/EnterpriseContractsPanel';
import { CreateContractModal } from '../../../../system-admin/components/subscriptions/CreateContractModal';
import { FileSignature } from 'lucide-react';

export interface SystemAdminEnterpriseContractsPageProps {
  activeRole?: string;
}

export const SystemAdminEnterpriseContractsPage: React.FC<SystemAdminEnterpriseContractsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [contracts, setContracts] = useState<EnterpriseContractItem[]>([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setContracts(await systemAdminContractsApi.listContracts(statusFilter));
    setLoading(false);
  }, [statusFilter]);

  useEffect(() => { load(); }, [load]);

  const handleCreate = async (payload: CreateContractPayload) => {
    const res = await systemAdminContractsApi.createContract(payload);
    setFeedback(res.success ? 'Enterprise contract draft created.' : (res.error || 'Failed to create contract.'));
    if (res.success) await load();
    return res.success;
  };

  const handleAction = async (id: number | string, action: 'submit' | 'approve' | 'publish' | 'suspend' | 'resume' | 'terminate') => {
    const res = await systemAdminContractsApi.runLifecycleAction(id, action);
    setFeedback(res.success ? `Contract ${action} completed.` : (res.error || `Contract ${action} failed.`));
    if (res.success) await load();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Enterprise Contracts">
      <main className={systemAdminStyles.main}>
        <div className="flex items-center gap-2.5">
          <FileSignature className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Enterprise Contracts &amp; Amendments</h1>
            <p className="text-xs text-slate-500 mt-0.5">Manage custom enterprise MSAs, approval workflows, publishing, and lifecycle states.</p>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading enterprise contracts…</div>
        ) : (
          <EnterpriseContractsPanel contracts={contracts} statusFilter={statusFilter} onFilterChange={setStatusFilter} onOpenCreate={() => setModalOpen(true)} onLifecycleAction={handleAction} />
        )}
        <CreateContractModal isOpen={modalOpen} onClose={() => setModalOpen(false)} onSubmit={handleCreate} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
