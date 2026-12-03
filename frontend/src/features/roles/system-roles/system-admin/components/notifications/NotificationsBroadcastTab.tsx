import React, { useState } from 'react';
import { Send, Radio, AlertTriangle, ShieldCheck, Loader2 } from 'lucide-react';
import {
  NotificationBroadcastPayload,
  NotificationSeverity,
  NotificationTargetAudience,
  NotificationChannel,
} from '../../types/system-admin-notifications.types';

export interface NotificationsBroadcastTabProps {
  isDispatching: boolean;
  onBroadcast: (payload: NotificationBroadcastPayload) => Promise<boolean>;
}

export const NotificationsBroadcastTab: React.FC<NotificationsBroadcastTabProps> = ({
  isDispatching,
  onBroadcast,
}) => {
  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [severity, setSeverity] = useState<NotificationSeverity>('INFO');
  const [targetAudience, setTargetAudience] = useState<NotificationTargetAudience>('ALL');
  const [channels, setChannels] = useState<NotificationChannel[]>(['IN_APP', 'EMAIL']);
  const [submitted, setSubmitted] = useState(false);

  const toggleChannel = (ch: NotificationChannel) => {
    setChannels((prev) =>
      prev.includes(ch) ? prev.filter((c) => c !== ch) : [...prev, ch]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !message.trim() || channels.length === 0) return;
    const ok = await onBroadcast({ title, message, severity, targetAudience, channels });
    if (ok) {
      setTitle('');
      setMessage('');
      setSubmitted(true);
      setTimeout(() => setSubmitted(false), 4000);
    }
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
      {/* Broadcast Form */}
      <form onSubmit={handleSubmit} className="lg:col-span-2 rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs space-y-5">
        <div className="flex items-center gap-3 pb-4 border-b border-slate-100">
          <div className="p-2.5 rounded-2xl bg-blue-50 text-blue-600 border border-blue-200/80">
            <Radio className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base font-bold font-display text-slate-900">
              System Admin Broadcast Studio
            </h2>
            <p className="text-xs text-slate-500">
              Dispatch high-priority announcements and maintenance alerts to connected tenants.
            </p>
          </div>
        </div>

        {submitted && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-800 flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-emerald-600" />
            <span>Broadcast dispatched successfully across target clusters!</span>
          </div>
        )}

        {/* Title */}
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">
            Announcement Title *
          </label>
          <input
            type="text"
            required
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="e.g. Scheduled Infrastructure Maintenance Window"
            className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
          />
        </div>

        {/* Target Audience & Severity */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Target Audience</label>
            <select
              value={targetAudience}
              onChange={(e) => setTargetAudience(e.target.value as NotificationTargetAudience)}
              className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
            >
              <option value="ALL">All Platform Users (Global)</option>
              <option value="TENANT_ADMINS">Tenant Administrators Only</option>
              <option value="RECRUITERS">Recruiters & Hiring Managers</option>
              <option value="CANDIDATES">Job Seekers & Candidates</option>
              <option value="OPERATORS">Platform Operators & Root</option>
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Alert Severity</label>
            <select
              value={severity}
              onChange={(e) => setSeverity(e.target.value as NotificationSeverity)}
              className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
            >
              <option value="INFO">Informational (Blue)</option>
              <option value="WARNING">Warning / Maintenance (Amber)</option>
              <option value="CRITICAL">Critical Incident (Rose)</option>
              <option value="SUCCESS">Operational Success (Emerald)</option>
            </select>
          </div>
        </div>

        {/* Channel Selection */}
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1.5">
            Delivery Channels *
          </label>
          <div className="flex flex-wrap items-center gap-2">
            {(['IN_APP', 'EMAIL', 'SMS', 'WEBHOOK', 'PUSH'] as const).map((ch) => {
              const active = channels.includes(ch);
              return (
                <button
                  key={ch}
                  type="button"
                  onClick={() => toggleChannel(ch)}
                  className={`px-3 py-1.5 rounded-xl text-xs font-semibold border transition-all cursor-pointer ${
                    active
                      ? 'bg-blue-600 text-white border-blue-600 shadow-2xs'
                      : 'bg-slate-50 text-slate-600 border-slate-200 hover:bg-slate-100'
                  }`}
                >
                  {ch}
                </button>
              );
            })}
          </div>
        </div>

        {/* Message Content */}
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">
            Broadcast Content / Body *
          </label>
          <textarea
            required
            rows={4}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            placeholder="Detailed broadcast notice content..."
            className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium resize-none"
          />
        </div>

        {/* Submit Button */}
        <div className="pt-2 flex items-center justify-end">
          <button
            type="submit"
            disabled={isDispatching || channels.length === 0}
            className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold shadow-xs shadow-blue-600/20 transition-colors cursor-pointer disabled:opacity-50"
          >
            {isDispatching ? (
              <>
                <Loader2 className="w-3.5 h-3.5 animate-spin" />
                <span>Broadcasting...</span>
              </>
            ) : (
              <>
                <Send className="w-3.5 h-3.5" />
                <span>Dispatch Broadcast</span>
              </>
            )}
          </button>
        </div>
      </form>

      {/* Live Preview Panel */}
      <div className="rounded-3xl border border-slate-200/90 bg-slate-50/70 p-6 shadow-xs space-y-4">
        <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400 font-mono">
          Live Client Preview
        </h3>
        <div className="p-4 bg-white rounded-2xl border border-slate-200 shadow-xs space-y-2">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-bold text-slate-900 font-display truncate">
              {title || 'Announcement Title'}
            </span>
            <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
              {severity}
            </span>
          </div>
          <p className="text-xs text-slate-600 leading-relaxed">
            {message || 'The broadcast description and body copy will render here in real-time across user devices.'}
          </p>
          <div className="pt-2 flex items-center justify-between text-[11px] font-mono text-slate-400 border-t border-slate-100">
            <span>Audience: {targetAudience}</span>
            <span>Channels: {channels.join(', ') || 'None'}</span>
          </div>
        </div>

        <div className="p-3.5 rounded-2xl bg-amber-50 border border-amber-200 text-[11px] text-amber-800 space-y-1">
          <div className="font-bold flex items-center gap-1.5">
            <AlertTriangle className="w-3.5 h-3.5" />
            <span>Enterprise Safety Constraint</span>
          </div>
          <p>
            System-wide broadcasts generate immutable SHA-256 audit log events and rate-limited dispatch batches to prevent queue congestion.
          </p>
        </div>
      </div>
    </div>
  );
};
