import React from 'react';
import { Hash, ShieldCheck, CheckCircle2, RefreshCw } from 'lucide-react';
import { TamperProofChainState, ChainVerificationResult } from '../types/audit-admin.types';
import { auditAdminStyles } from '../styles/audit-admin.styles';

interface Sha256AttestationCardProps {
  chainState: TamperProofChainState;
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
            <span>SHA-256 Tamper-Proof Cryptographic Hash Chain</span>
          </h2>
          <p className={auditAdminStyles.cardSubtitle}>
            Continuous backward-linked cryptographic hashes ensuring zero-tamper audit records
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
        <div className="mb-5 p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-800 flex items-start gap-2.5">
          <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
          <div>
            <div className="font-bold">{verificationResult.message}</div>
            <div className="text-[11px] text-emerald-700 font-mono mt-0.5">
              Verified {verificationResult.blockCount} blocks &bull; Signature: {verificationResult.proofSignature}
            </div>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80">
          <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider mb-1">
            Current Merkle Root Block Hash
          </div>
          <div className="font-mono text-xs text-slate-800 bg-white p-2.5 rounded-lg border border-slate-200 break-all select-all">
            {chainState.currentRootHash}
          </div>
          <div className="text-[11px] text-slate-400 mt-2">
            Attestation timestamp: {chainState.lastAttestationTimestamp}
          </div>
        </div>

        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80">
          <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider mb-1">
            Previous Linked Parent Block Hash
          </div>
          <div className="font-mono text-xs text-slate-800 bg-white p-2.5 rounded-lg border border-slate-200 break-all select-all">
            {chainState.previousBlockHash}
          </div>
          <div className="text-[11px] text-slate-400 mt-2">
            Cryptographic linkage: Immutable forward-hash sequence
          </div>
        </div>
      </div>
    </div>
  );
};
