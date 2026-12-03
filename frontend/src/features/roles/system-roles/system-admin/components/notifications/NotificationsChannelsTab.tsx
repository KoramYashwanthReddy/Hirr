import React, { useState } from 'react';
import { Mail, Radio, Smartphone, Globe, ShieldCheck, Check } from 'lucide-react';

export const NotificationsChannelsTab: React.FC = () => {
  const [emailEnabled, setEmailEnabled] = useState(true);
  const [sseEnabled, setSseEnabled] = useState(true);
  const [smsEnabled, setSmsEnabled] = useState(true);
  const [webhookEnabled, setWebhookEnabled] = useState(true);

  return (
    <div className="space-y-6">
      <div className="p-6 bg-white rounded-3xl border border-slate-200/90 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold font-display text-slate-900">
            Platform Channel Routing & Delivery Policies
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Configure multi-channel transport protocols, fallback queues, and rate-limiting thresholds.
          </p>
        </div>
        <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-mono font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
          <ShieldCheck className="w-3.5 h-3.5" />
          4 Gateways Connected
        </span>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Email Gateway */}
        <div className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="p-2.5 rounded-2xl bg-blue-50 text-blue-600 border border-blue-200">
                <Mail className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-xs font-bold text-slate-900 font-display">
                  Transactional Email (SMTP / SES)
                </h3>
                <p className="text-[11px] text-slate-500">
                  Primary channel for verification, password resets, and bills.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setEmailEnabled(!emailEnabled)}
              className={`px-3 py-1 rounded-lg text-xs font-semibold cursor-pointer ${
                emailEnabled ? 'bg-emerald-600 text-white' : 'bg-slate-200 text-slate-700'
              }`}
            >
              {emailEnabled ? 'Enabled' : 'Disabled'}
            </button>
          </div>
          <div className="p-3 bg-slate-50 rounded-xl text-[11px] font-mono text-slate-500 space-y-1">
            <div className="flex justify-between"><span>Host:</span><span className="text-slate-800">smtp.hyrrapp.internal:587</span></div>
            <div className="flex justify-between"><span>Throughput:</span><span className="text-slate-800">500 msg/sec max</span></div>
          </div>
        </div>

        {/* In-App Real-time SSE */}
        <div className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="p-2.5 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-200">
                <Radio className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-xs font-bold text-slate-900 font-display">
                  In-App Realtime SSE Stream
                </h3>
                <p className="text-[11px] text-slate-500">
                  Server-Sent Events for browser notifications and alerts.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setSseEnabled(!sseEnabled)}
              className={`px-3 py-1 rounded-lg text-xs font-semibold cursor-pointer ${
                sseEnabled ? 'bg-emerald-600 text-white' : 'bg-slate-200 text-slate-700'
              }`}
            >
              {sseEnabled ? 'Enabled' : 'Disabled'}
            </button>
          </div>
          <div className="p-3 bg-slate-50 rounded-xl text-[11px] font-mono text-slate-500 space-y-1">
            <div className="flex justify-between"><span>Endpoint:</span><span className="text-slate-800">/api/notifications/stream</span></div>
            <div className="flex justify-between"><span>Active Sockets:</span><span className="text-slate-800">34 concurrent</span></div>
          </div>
        </div>

        {/* SMS Gateway */}
        <div className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="p-2.5 rounded-2xl bg-amber-50 text-amber-600 border border-amber-200">
                <Smartphone className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-xs font-bold text-slate-900 font-display">
                  SMS Critical Dispatch (Twilio)
                </h3>
                <p className="text-[11px] text-slate-500">
                  Two-factor OTP challenges and high-severity platform alerts.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setSmsEnabled(!smsEnabled)}
              className={`px-3 py-1 rounded-lg text-xs font-semibold cursor-pointer ${
                smsEnabled ? 'bg-emerald-600 text-white' : 'bg-slate-200 text-slate-700'
              }`}
            >
              {smsEnabled ? 'Enabled' : 'Disabled'}
            </button>
          </div>
          <div className="p-3 bg-slate-50 rounded-xl text-[11px] font-mono text-slate-500 space-y-1">
            <div className="flex justify-between"><span>Provider:</span><span className="text-slate-800">Twilio Global Carrier</span></div>
            <div className="flex justify-between"><span>Failover:</span><span className="text-slate-800">AWS SNS Backup</span></div>
          </div>
        </div>

        {/* Webhooks Relay */}
        <div className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="p-2.5 rounded-2xl bg-emerald-50 text-emerald-600 border border-emerald-200">
                <Globe className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-xs font-bold text-slate-900 font-display">
                  Tenant Webhook Event Relay
                </h3>
                <p className="text-[11px] text-slate-500">
                  Transactional events delivered to customer HTTP endpoints.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setWebhookEnabled(!webhookEnabled)}
              className={`px-3 py-1 rounded-lg text-xs font-semibold cursor-pointer ${
                webhookEnabled ? 'bg-emerald-600 text-white' : 'bg-slate-200 text-slate-700'
              }`}
            >
              {webhookEnabled ? 'Enabled' : 'Disabled'}
            </button>
          </div>
          <div className="p-3 bg-slate-50 rounded-xl text-[11px] font-mono text-slate-500 space-y-1">
            <div className="flex justify-between"><span>Security:</span><span className="text-slate-800">HMAC-SHA256 Signed</span></div>
            <div className="flex justify-between"><span>Circuit:</span><span className="text-slate-800">Exponential Backoff</span></div>
          </div>
        </div>
      </div>
    </div>
  );
};
