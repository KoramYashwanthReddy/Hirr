import React, { useState } from 'react';
import { useSystemAdminSubscriptions } from '../../../hooks/useSystemAdminSubscriptions';
import { SubscriptionMetricsSection } from '../../../components/subscriptions/SubscriptionMetricsSection';
import { SubscriptionFilterToolbar } from '../../../components/subscriptions/SubscriptionFilterToolbar';
import { SubscriptionsTable } from '../../../components/subscriptions/SubscriptionsTable';
import { SubscriptionCard } from '../../../components/subscriptions/SubscriptionCard';
import { SubscriptionActionModal } from '../../../components/subscriptions/SubscriptionActionModal';
import { SubscriptionItem } from '../../../types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../sections';
import { CheckCircle2 } from 'lucide-react';

export const SystemAdminSubscriptionsPage: React.FC = () => {
  const {
    metrics, subscriptions, totalElements, statusFilter, setStatusFilter,
    audienceFilter, setAudienceFilter, search, setSearch, loading, error,
    actionSuccess, clearActionSuccess, cancelSubscription, pauseSubscription,
    resumeSubscription, extendGrace, extendTrial, triggerSweep,
  } = useSystemAdminSubscriptions();
  const [selectedSub, setSelectedSub] = useState<SubscriptionItem | null>(null);
  const [modalMode, setModalMode] = useState<'EXTEND' | 'CANCEL' | 'PAUSE' | 'RESUME' | 'EXTEND_TRIAL' | null>(null);
  const [sweeping, setSweeping] = useState(false);
  const [viewMode, setViewMode] = useState<'GRID' | 'TABLE'>('TABLE');

  const onOpenAction = (sub: SubscriptionItem, mode: typeof modalMode) => { setSelectedSub(sub); setModalMode(mode); };
  const onSweep = async () => { setSweeping(true); try { await triggerSweep(); } finally { setSweeping(false); } };

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Tenant Subscriptions">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex justify-between">
            <span className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600" />{actionSuccess}</span>
            <button type="button" onClick={clearActionSuccess} className="font-bold underline">Dismiss</button>
          </div>
        )}
        <SubscriptionMetricsSection metrics={metrics} onSweep={onSweep} isSweeping={sweeping} />
        <SubscriptionFilterToolbar
          statusFilter={statusFilter} onStatusChange={setStatusFilter} audienceFilter={audienceFilter}
          onAudienceChange={setAudienceFilter} search={search} onSearchChange={setSearch}
          viewMode={viewMode} onViewModeChange={setViewMode} totalCount={totalElements}
        />
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading subscription lifecycles...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : viewMode === 'TABLE' ? (
          <SubscriptionsTable
            subscriptions={subscriptions} onSelect={setSelectedSub}
            onExtendGrace={(s) => onOpenAction(s, 'EXTEND')} onCancel={(s) => onOpenAction(s, 'CANCEL')}
            onPause={(s) => onOpenAction(s, 'PAUSE')} onResume={(s) => onOpenAction(s, 'RESUME')}
          />
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {subscriptions.map((s) => (
              <SubscriptionCard key={s.subscriptionId} sub={s} onSelect={setSelectedSub} onExtend={(x) => onOpenAction(x, 'EXTEND')} onCancel={(x) => onOpenAction(x, 'CANCEL')} />
            ))}
          </div>
        )}
        <SystemAdminFooterSection />
      </main>
      <SubscriptionActionModal
        sub={selectedSub} mode={modalMode} onClose={() => setModalMode(null)}
        onConfirmExtend={extendGrace} onConfirmCancel={cancelSubscription}
        onConfirmPause={pauseSubscription} onConfirmResume={resumeSubscription} onConfirmExtendTrial={extendTrial}
      />
    </AdminConsoleLayout>
  );
};
