import React, { useState } from 'react';
import { useSystemAdminGateways } from '../../../hooks/useSystemAdminGateways';
import { GatewaysHeaderSection } from '../../../components/gateways/GatewaysHeaderSection';
import { GatewayCard } from '../../../components/gateways/GatewayCard';
import { WebhookHealthCard } from '../../../components/gateways/WebhookHealthCard';
import { PaymentModesCard } from '../../../components/gateways/PaymentModesCard';
import { TestConnectionModal } from '../../../components/gateways/TestConnectionModal';
import { PaymentProviderConfig } from '../../../types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../sections';
import { CheckCircle2 } from 'lucide-react';

export const SystemAdminGatewaysPage: React.FC = () => {
  const {
    providers, paymentModes, webhookStats, loading, error, actionSuccess,
    clearActionSuccess, reload, setDefaultProvider, testConnection, togglePaymentMode,
  } = useSystemAdminGateways();
  const [testTarget, setTestTarget] = useState<PaymentProviderConfig | null>(null);

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Payment Gateways">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>{actionSuccess}</span>
            </div>
            <button type="button" onClick={clearActionSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">
              Dismiss
            </button>
          </div>
        )}
        <GatewaysHeaderSection />
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading gateway configurations...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
              {providers.map((p: PaymentProviderConfig) => (
                <GatewayCard key={p.provider} provider={p} onSetDefault={setDefaultProvider} onTestConnection={setTestTarget} />
              ))}
            </div>
            <PaymentModesCard modes={paymentModes} onToggleMode={togglePaymentMode} />
            <WebhookHealthCard stats={webhookStats} onRefresh={reload} />
          </>
        )}
        <SystemAdminFooterSection />
      </main>
      <TestConnectionModal provider={testTarget} onClose={() => setTestTarget(null)} onConfirmTest={testConnection} />
    </AdminConsoleLayout>
  );
};
