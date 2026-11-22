import React from 'react';
import { CreditCard, CheckCircle2, RotateCw } from 'lucide-react';
import { GatewayConfiguration } from '../../../types/billing-admin.types';
import { billingAdminStyles } from '../../../styles/billing-admin.styles';

export interface PaymentGatewayHealthCardProps {
  gateways: GatewayConfiguration[];
  isExecuting: boolean;
  onSyncGateway: (id: string) => void;
}

export const PaymentGatewayHealthCard: React.FC<PaymentGatewayHealthCardProps> = ({
  gateways,
  isExecuting,
  onSyncGateway,
}) => {
  return (
    <div className={billingAdminStyles.card}>
      <div className={billingAdminStyles.cardHeader}>
        <div>
          <h2 className={billingAdminStyles.cardTitle}>
            <CreditCard className="w-4 h-4 text-emerald-600" />
            <span>Active Payment Gateway Integrations</span>
          </h2>
          <p className={billingAdminStyles.cardSubtitle}>
            Stripe &amp; Razorpay payment rails, webhook signature verification, and latency
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {gateways.map((gw) => (
          <div key={gw.id} className="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-3">
            <div className="flex items-center justify-between">
              <div>
                <span className="font-bold text-xs text-slate-900">{gw.gatewayName}</span>
                {gw.isPrimary && (
                  <span className="ml-2 px-2 py-0.5 rounded text-[10px] font-semibold bg-emerald-100 text-emerald-800">
                    Primary Rail
                  </span>
                )}
              </div>
              <span className={billingAdminStyles.badgeGreen}>
                <CheckCircle2 className="w-3 h-3" />
                <span>{gw.status}</span>
              </span>
            </div>

            <div className="grid grid-cols-2 gap-2 text-xs font-mono pt-1">
              <div className="p-2 rounded bg-white border border-slate-200">
                <span className="text-[10px] text-slate-500 block">Webhook Latency</span>
                <span className="font-bold text-slate-800">{gw.webhookLatencyMs}ms</span>
              </div>
              <div className="p-2 rounded bg-white border border-slate-200">
                <span className="text-[10px] text-slate-500 block">Charge Success Rate</span>
                <span className="font-bold text-emerald-700">{gw.successRatePct}%</span>
              </div>
            </div>

            <button
              type="button"
              onClick={() => onSyncGateway(gw.id)}
              disabled={isExecuting}
              className={billingAdminStyles.buttonSecondary}
            >
              <RotateCw className={`w-3.5 h-3.5 ${isExecuting ? 'animate-spin' : ''}`} />
              <span>Verify Webhook Signature</span>
            </button>
          </div>
        ))}
      </div>
    </div>
  );
};
