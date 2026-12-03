import React, { useState } from 'react';
import { SecretHealthStatus, EncryptionKeyMetadata, ServiceIdentity } from '../../../types/system-admin-security.types';
import { Lock, RefreshCw, Key, ShieldCheck } from 'lucide-react';

interface Props {
  health: SecretHealthStatus | null;
  keys: EncryptionKeyMetadata[];
  services: ServiceIdentity[];
  loading: boolean;
  onRotateKey: (reason: string) => Promise<void>;
  onRotateServiceKey: (code: string) => Promise<void>;
  onRevokeService: (code: string, reason?: string) => Promise<void>;
}

export const SecurityProtectionPanel: React.FC<Props> = ({
  health,
  keys,
  services,
  loading,
  onRotateKey,
  onRotateServiceKey,
  onRevokeService,
}) => {
  const [rotating, setRotating] = useState(false);

  const handleRotateMasterKey = async () => {
    setRotating(true);
    try {
      await onRotateKey('Admin triggered master AES key rotation');
    } finally {
      setRotating(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ENVELOPE ENCRYPTION</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-emerald-600">
            {health?.encryptionActive ? 'AES-256' : 'Inactive'}
          </div>
          <p className="text-xs text-slate-500 mt-1">GCM payload confidentiality</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ACTIVE JWT KID</span>
          <div className="mt-2 text-sm font-mono font-bold text-slate-800 truncate">{health?.activeJwtKid || 'default-kid'}</div>
          <p className="text-xs text-slate-500 mt-1">Signature key integrity</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">SERVICE IDENTITIES</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{services.length}</div>
          <p className="text-xs text-slate-500 mt-1">Machine-to-machine tokens</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">PRODUCTION SANITY CHECK</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-purple-600">
            {health?.mandatoryProductionCheckPassed ? 'PASSED' : 'CHECK'}
          </div>
          <p className="text-xs text-slate-500 mt-1">Zero-default entropy verified</p>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 pb-4 border-b border-slate-100">
          <div>
            <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
              <Key className="w-4 h-4 text-blue-600" />
              Master Encryption Keys &amp; Key Lifecycle
            </h3>
            <p className="text-xs text-slate-500 mt-0.5">Automated key rotation with multi-version decryption compatibility</p>
          </div>
          <button
            type="button"
            onClick={handleRotateMasterKey}
            disabled={rotating}
            className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-blue-600 text-white hover:bg-blue-700 transition-colors inline-flex items-center gap-1.5 cursor-pointer shadow-xs"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${rotating ? 'animate-spin' : ''}`} />
            Rotate Master Key
          </button>
        </div>

        <div className="mt-4 divide-y divide-slate-100">
          {keys.map((k) => (
            <div key={k.keyId} className="py-3 flex items-center justify-between">
              <div>
                <div className="text-xs font-bold text-slate-900 font-mono">{k.keyId}</div>
                <div className="text-[11px] text-slate-500">Algorithm: {k.algorithm} • Rotation: {k.rotationIntervalDays} days</div>
              </div>
              <span className={`text-[10px] font-semibold px-2 py-0.5 rounded-full border ${k.keyStatus === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-slate-50 text-slate-700 border-slate-200'}`}>
                {k.keyStatus}
              </span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
