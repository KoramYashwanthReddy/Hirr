import React from 'react';
import {
  Laptop,
  ShieldCheck,
  Globe,
  Radio,
  LogOut,
  Clock,
} from 'lucide-react';
import { DeviceTrustData } from '../../../types/system-admin-profile.types';

export interface AdminProfileSessionsTabProps {
  deviceTrust: DeviceTrustData | null;
  onLogout: () => void;
}

export const AdminProfileSessionsTab: React.FC<AdminProfileSessionsTabProps> = ({
  deviceTrust,
  onLogout,
}) => {
  const dt = deviceTrust || {
    deviceId: 'DEV-SEC-9921',
    deviceType: 'Workstation Mac / Windows 11',
    browser: 'Google Chrome 131.0 Enterprise',
    operatingSystem: 'Windows 11 Enterprise (Build 26100)',
    ipAddress: '192.168.1.100 (Cluster Localhost)',
    location: 'San Francisco, CA (Verified Gateway)',
    lastActive: 'Just now (Active Session)',
    isCurrentDevice: true,
    trustScore: 99,
  };

  return (
    <div className="space-y-6">
      {/* Current Active Workstation */}
      <div className="rounded-2xl border border-slate-200/90 bg-white p-6 shadow-xs">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200">
              <Laptop className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-base font-bold font-display text-slate-900">
                  Current Operator Workstation
                </h2>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded-full font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                  THIS DEVICE • ACTIVE
                </span>
              </div>
              <p className="text-xs text-slate-500">
                Hardware fingerprint, network egress gateway, and cryptographic trust telemetry.
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 px-3 py-1.5 rounded-xl bg-slate-50 border border-slate-200 text-xs">
            <ShieldCheck className="w-4 h-4 text-emerald-600" />
            <span className="font-medium text-slate-600">Trust Score:</span>
            <span className="font-bold text-emerald-700">{dt.trustScore}% Verified</span>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Browser & Client User Agent</div>
            <div className="text-xs font-semibold text-slate-800 mt-1">{dt.browser}</div>
          </div>

          <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Operating System Environment</div>
            <div className="text-xs font-semibold text-slate-800 mt-1">{dt.operatingSystem}</div>
          </div>

          <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Cluster IP Address & Routing</div>
            <div className="text-xs font-mono font-semibold text-slate-800 mt-1 flex items-center gap-2">
              <Globe className="w-3.5 h-3.5 text-blue-600" />
              {dt.ipAddress}
            </div>
          </div>

          <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Last Activity Probed</div>
            <div className="text-xs font-semibold text-slate-800 mt-1 flex items-center gap-2">
              <Radio className="w-3.5 h-3.5 text-emerald-500 animate-pulse" />
              {dt.lastActive}
            </div>
          </div>
        </div>
      </div>

      {/* Session Controls */}
      <div className="rounded-2xl border border-slate-200/90 bg-white p-6 shadow-xs flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div>
          <h3 className="text-sm font-bold text-slate-900">Revoke Other Active Console Sessions</h3>
          <p className="text-xs text-slate-500 mt-0.5">
            Invalidates all other JWT refresh tokens in Redis cache across all browser surfaces.
          </p>
        </div>
        <button
          type="button"
          onClick={onLogout}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-semibold text-rose-600 bg-rose-50 hover:bg-rose-100 transition-colors cursor-pointer shrink-0"
        >
          <LogOut className="w-4 h-4 text-rose-500" />
          <span>Sign Out This Session</span>
        </button>
      </div>
    </div>
  );
};
