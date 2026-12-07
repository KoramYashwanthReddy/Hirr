import React, { useState } from 'react';
import { IamSecuritySummary, PrivilegedPolicy } from '../../../types/system-admin-security.types';
import { KeyRound, ShieldAlert, Check, Plus } from 'lucide-react';

interface Props {
  summary: IamSecuritySummary | null;
  policies: PrivilegedPolicy[];
  loading: boolean;
  onRequestElevation: (payload: { targetUserId: number; targetUserEmail: string; requestedRole: string; purpose: string }) => Promise<{ requestId: string }>;
  onApproveElevation: (requestId: string) => Promise<void>;
  onAssignApprovedRole: (payload: { approvedRequestId: string; targetUserId: number; targetUserEmail: string; newRole: string; credential: string; reason: string }) => Promise<void>;
}

export const SecurityIamPanel: React.FC<Props> = ({
  summary,
  policies,
  loading,
  onRequestElevation,
  onApproveElevation,
  onAssignApprovedRole,
}) => {
  const [targetUserId, setTargetUserId] = useState('');
  const [email, setEmail] = useState('');
  const [role, setRole] = useState('SYSTEM_ADMIN');
  const [justification, setJustification] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [approvedRequestId, setApprovedRequestId] = useState('');
  const [credential, setCredential] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!targetUserId || !email || !justification) return;
    setSubmitting(true);
    setError('');
    try {
      const request = await onRequestElevation({ targetUserId: Number(targetUserId), targetUserEmail: email, requestedRole: role, purpose: justification });
      setApprovedRequestId(request.requestId);
      setMessage(`Request ${request.requestId} submitted. A different authorized operator must approve it before assignment.`);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Role change request failed');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAssignment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!approvedRequestId || !targetUserId || !email || !credential || !justification) return;
    setSubmitting(true);
    setError('');
    try {
      await onAssignApprovedRole({ approvedRequestId, targetUserId: Number(targetUserId), targetUserEmail: email,
        newRole: role, credential, reason: justification });
      setMessage('Approved role change completed. The target user must sign in again.');
      setApprovedRequestId('');
      setCredential('');
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Role assignment failed');
      setCredential('');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      {message && <p role="status" className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-900">{message}</p>}
      {error && <p role="alert" className="rounded-xl bg-rose-50 p-3 text-sm text-rose-900">{error}</p>}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ACTIVE PRIVILEGED POLICIES</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{policies.length}</div>
          <p className="text-xs text-slate-500 mt-1">Role escalation boundaries enforced</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">PENDING ELEVATION REQUESTS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-amber-600">{summary?.pendingPrivilegedRequests ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Requires dual-control review</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">BLOCKED ESCALATIONS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-purple-600">{summary?.blockedEscalationAttempts ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Unsanctioned access attempts thwarted</p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2 mb-4">
            <KeyRound className="w-4 h-4 text-blue-600" />
            Privileged Operation Policies &amp; Access Grants
          </h3>
          <div className="divide-y divide-slate-100">
            {policies.map((p) => (
              <div key={p.policyId} className="py-3.5 flex items-center justify-between">
                <div>
                  <div className="text-xs font-bold text-slate-900">{p.roleName}</div>
                  <div className="text-[11px] text-slate-500">Max Session: {p.maxSessionHours}h • MFA: {p.mfaRequired ? 'Required' : 'Optional'}</div>
                </div>
                <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
                  {p.status}
                </span>
              </div>
            ))}
          </div>

          {summary?.pendingRequests && summary.pendingRequests.length > 0 && (
            <div className="mt-6 pt-5 border-t border-slate-100">
              <h4 className="text-xs font-bold text-slate-800 uppercase tracking-wider mb-3">Pending Authorization Queue</h4>
              <div className="space-y-2">
                {summary.pendingRequests.map((req) => (
                  <div key={req.requestId} className="p-3 rounded-xl bg-amber-50/50 border border-amber-200/60 flex items-center justify-between">
                    <div>
                      <div className="text-xs font-semibold text-slate-900">{req.targetUserEmail} → {req.requestedRole}</div>
                      <div className="text-[11px] text-slate-500">{req.purpose}</div>
                    </div>
                    <button
                      type="button"
                      onClick={() => { void onApproveElevation(req.requestId).then(() => setMessage(`Request ${req.requestId} approved.`)).catch(cause => setError(cause instanceof Error ? cause.message : 'Approval failed')); }}
                      className="px-3 py-1 text-xs font-semibold rounded-lg bg-blue-600 text-white hover:bg-blue-700 transition-colors inline-flex items-center gap-1 cursor-pointer"
                    >
                      <Check className="w-3 h-3" /> Approve
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2 mb-4">
            <Plus className="w-4 h-4 text-emerald-600" />
            Request Privileged Elevation
          </h3>
          <form onSubmit={handleSubmit} className="space-y-4 text-xs">
            <div>
              <label htmlFor="role-target-id" className="block font-semibold text-slate-700 mb-1">Target User ID</label>
              <input id="role-target-id" type="number" min="1" required value={targetUserId} onChange={e => setTargetUserId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50" />
            </div>
            <div>
              <label htmlFor="role-target-email" className="block font-semibold text-slate-700 mb-1">Target User Email</label>
              <input
                id="role-target-email"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="admin@hyrrapp.internal"
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              />
            </div>
            <div>
              <label htmlFor="role-target-role" className="block font-semibold text-slate-700 mb-1">Requested Role</label>
              <select
                id="role-target-role"
                value={role}
                onChange={(e) => setRole(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              >
                <option value="SYSTEM_ADMIN">SYSTEM_ADMIN</option>
                <option value="SECURITY_ADMIN">SECURITY_ADMIN</option>
                <option value="ADMIN">ADMIN</option>
                <option value="SUPER_ADMIN">SUPER_ADMIN</option>
                <option value="USER">USER (demotion)</option>
              </select>
            </div>
            <div>
              <label htmlFor="role-change-purpose" className="block font-semibold text-slate-700 mb-1">Operational Justification</label>
              <textarea
                id="role-change-purpose"
                required
                rows={3}
                value={justification}
                onChange={(e) => setJustification(e.target.value)}
                placeholder="Reason for this role change..."
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              />
            </div>
            <button
              type="submit"
              disabled={submitting}
              className="w-full py-2.5 rounded-xl font-bold bg-blue-600 hover:bg-blue-700 text-white transition-colors cursor-pointer"
            >
              {submitting ? 'Submitting...' : 'Submit Elevation Request'}
            </button>
          </form>
          <form onSubmit={handleAssignment} className="mt-6 space-y-3 border-t border-slate-200 pt-5 text-xs">
            <h4 className="font-bold text-slate-900">Execute approved request</h4>
            <p className="text-slate-600">After independent approval, enter the request ID and re-enter your password. The target, email, and role above must match the approval.</p>
            <label htmlFor="approved-role-request" className="block font-semibold text-slate-700">Approved request ID</label>
            <input id="approved-role-request" required value={approvedRequestId} onChange={e => setApprovedRequestId(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50" />
            <label htmlFor="role-step-up-password" className="block font-semibold text-slate-700">Your password for step-up verification</label>
            <input id="role-step-up-password" type="password" autoComplete="current-password" required value={credential}
              onChange={e => setCredential(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50" />
            <button type="submit" disabled={submitting} className="w-full rounded-xl bg-slate-900 px-3 py-2.5 font-bold text-white disabled:opacity-50">
              {submitting ? 'Processing…' : 'Verify and assign role'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};
