import React from 'react';
import { UserCheck, Key, ShieldAlert } from 'lucide-react';
import { PrivilegedPolicyItem } from '../types/security-admin.types';
import { securityAdminStyles } from '../styles/security-admin.styles';

interface IamPrivilegedPoliciesTableProps {
  policies: PrivilegedPolicyItem[];
}

export const IamPrivilegedPoliciesTable: React.FC<IamPrivilegedPoliciesTableProps> = ({ policies }) => {
  return (
    <div className={securityAdminStyles.card}>
      <div className={securityAdminStyles.cardHeader}>
        <div>
          <h2 className={securityAdminStyles.cardTitle}>
            <Key className="w-4 h-4 text-rose-600" />
            <span>IAM Privileged Roles &amp; Step-Up Enforcement</span>
          </h2>
          <p className={securityAdminStyles.cardSubtitle}>
            Mandatory WebAuthn 2FA, session timeout limits, and zero-trust IP restrictions
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={securityAdminStyles.tableHeader}>Privileged Role</th>
              <th className={securityAdminStyles.tableHeader}>MFA Required</th>
              <th className={securityAdminStyles.tableHeader}>Max Session TTL</th>
              <th className={securityAdminStyles.tableHeader}>IP Restriction</th>
              <th className={securityAdminStyles.tableHeader}>Active Sessions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {policies.map((pol) => (
              <tr key={pol.roleName} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${securityAdminStyles.tableCell} font-mono font-bold text-slate-900`}>
                  {pol.roleName}
                </td>
                <td className={securityAdminStyles.tableCell}>
                  {pol.mfaRequired ? (
                    <span className={securityAdminStyles.badgeGreen}>Enforced (TOTP/FIDO2)</span>
                  ) : (
                    <span className={securityAdminStyles.badgeAmber}>Optional</span>
                  )}
                </td>
                <td className={`${securityAdminStyles.tableCell} font-mono text-slate-700`}>
                  {pol.maxSessionHours} hours
                </td>
                <td className={securityAdminStyles.tableCell}>
                  {pol.ipRestrictionEnabled ? (
                    <span className={securityAdminStyles.badgeGreen}>Enabled</span>
                  ) : (
                    <span className={securityAdminStyles.badgeNeutral}>Standard</span>
                  )}
                </td>
                <td className={securityAdminStyles.tableCell}>
                  <span className="font-mono font-semibold text-slate-800 bg-slate-100 px-2 py-0.5 rounded">
                    {pol.activeSessionsCount}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
