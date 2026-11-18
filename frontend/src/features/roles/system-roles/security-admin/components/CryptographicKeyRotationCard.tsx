import React from 'react';
import { KeyRound, RefreshCw, CheckCircle2 } from 'lucide-react';
import { CryptographicKeyInfo } from '../types/security-admin.types';
import { securityAdminStyles } from '../styles/security-admin.styles';

interface CryptographicKeyRotationCardProps {
  keys: CryptographicKeyInfo[];
  isExecuting: boolean;
  onRotateKey: (keyId: string) => void;
}

export const CryptographicKeyRotationCard: React.FC<CryptographicKeyRotationCardProps> = ({
  keys,
  isExecuting,
  onRotateKey,
}) => {
  return (
    <div className={securityAdminStyles.card}>
      <div className={securityAdminStyles.cardHeader}>
        <div>
          <h2 className={securityAdminStyles.cardTitle}>
            <KeyRound className="w-4 h-4 text-indigo-600" />
            <span>Cryptographic Key Management &amp; Hardware Vault</span>
          </h2>
          <p className={securityAdminStyles.cardSubtitle}>
            Zero-downtime JWT HMAC rotation, AES-256 field encryption keys, and audit seals
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {keys.map((k) => (
          <div key={k.keyId} className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between mb-2">
                <span className="text-xs font-mono font-bold text-slate-800">{k.algorithm}</span>
                <span className={securityAdminStyles.badgeGreen}>{k.status}</span>
              </div>
              <div className="text-xs font-mono font-semibold text-slate-900 truncate" title={k.keyId}>
                {k.keyId}
              </div>
              <p className="text-xs text-slate-500 mt-1 leading-relaxed">{k.purpose}</p>
            </div>

            <div className="mt-4 pt-3 border-t border-slate-100 flex items-center justify-between">
              <span className="text-[11px] text-slate-400">Expires in {k.daysUntilExpiry} days</span>
              <button
                type="button"
                onClick={() => onRotateKey(k.keyId)}
                disabled={isExecuting}
                className={securityAdminStyles.buttonSecondary}
              >
                <RefreshCw className={`w-3 h-3 text-indigo-600 ${isExecuting ? 'animate-spin' : ''}`} />
                <span>Rotate</span>
              </button>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
