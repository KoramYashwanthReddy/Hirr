import React from 'react';
import { Hash, RefreshCw } from 'lucide-react';
import { TamperProofChainState, ChainVerificationResult } from '../types/audit-admin.types';
import { auditAdminStyles } from '../styles/audit-admin.styles';

interface Sha256AttestationCardProps {
  chainState: TamperProofChainState | null;
  isVerifying: boolean;
  verificationResult: ChainVerificationResult | null;
  onVerify: () => void;
}

export const Sha256AttestationCard: React.FC<Sha256AttestationCardProps> = ({
  chainState,
  isVerifying,
  verificationResult,
  onVerify,
}) => {
  return (
    <div className={auditAdminStyles.card}>
      <div className={auditAdminStyles.cardHeader}>
        <div>
          <h2 className={auditAdminStyles.cardTitle}>
            <Hash className="w-4 h-4 text-emerald-600" />
            <span>SHA-256 Audit Hash Chain</span>
          </h2>
          <p className={auditAdminStyles.cardSubtitle}>
            Verify the stored chain against its sequence and partition checkpoint.
          </p>
        </div>
        <button
          type="button"
          onClick={onVerify}
          disabled={isVerifying}
          className={auditAdminStyles.buttonPrimary}
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isVerifying ? 'animate-spin' : ''}`} />
          <span>{isVerifying ? 'Verifying Hashes...' : 'Verify Chain Integrity'}</span>
        </button>
      </div>

      {verificationResult && (
        <div role="status" className={`mb-5 p-3.5 rounded-xl border text-xs flex items-start gap-2.5 ${verificationResult.verified ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-red-50 border-red-200 text-red-800'}`}>
          <div>
            <div className="font-bold">{verificationResult.message}</div>
            <div className="text-[11px] font-mono mt-0.5">
              Checked {verificationResult.blockCount} records &bull; {verificationResult.verified ? 'Verified' : 'Integrity issue'} at {verificationResult.verifiedAt}
            </div>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80">
          <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider mb-1">
            Latest recorded hash
          </div>
          <div className="font-mono text-xs text-slate-800 bg-white p-2.5 rounded-lg border border-slate-200 break-all select-all">
            {chainState?.currentRootHash || 'Unavailable'}
          </div>
          <div className="text-[11px] text-slate-400 mt-2">
            This hash is stored state. Use Verify Chain Integrity for a fresh result.
          </div>
        </div>

        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80">
          <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider mb-1">
            Current chain sequence
          </div>
          <div className="font-mono text-xs text-slate-800 bg-white p-2.5 rounded-lg border border-slate-200 break-all select-all">
            {chainState?.currentSequence ?? 'Unavailable'}
          </div>
          <div className="text-[11px] text-slate-400 mt-2">
            The audit service checks event hashes and sequence continuity.
          </div>
        </div>
      </div>
    </div>
  );
};
