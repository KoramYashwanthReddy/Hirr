import React from 'react';
import { ListFilter, CheckCircle2, ShieldAlert } from 'lucide-react';
import { AuditLogEntry } from '../types/audit-admin.types';
import { auditAdminStyles } from '../styles/audit-admin.styles';

interface AuditJournalTableProps {
  logs: AuditLogEntry[];
}

export const AuditJournalTable: React.FC<AuditJournalTableProps> = ({ logs }) => {
  return (
    <div className={auditAdminStyles.card}>
      <div className={auditAdminStyles.cardHeader}>
        <div>
          <h2 className={auditAdminStyles.cardTitle}>
            <ListFilter className="w-4 h-4 text-emerald-600" />
            <span>Immutable Platform Audit Ledger</span>
          </h2>
          <p className={auditAdminStyles.cardSubtitle}>
            Administrative actions, role elevations, and statutory approvals with SHA-256 seal
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={auditAdminStyles.tableHeader}>Audit ID &amp; Time</th>
              <th className={auditAdminStyles.tableHeader}>Action</th>
              <th className={auditAdminStyles.tableHeader}>Actor / Role</th>
              <th className={auditAdminStyles.tableHeader}>Target Resource</th>
              <th className={auditAdminStyles.tableHeader}>Status</th>
              <th className={auditAdminStyles.tableHeader}>Hash Seal</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {logs.map((log) => (
              <tr key={log.id} className="hover:bg-slate-50/60 transition-colors">
                <td className={auditAdminStyles.tableCell}>
                  <div className="font-mono font-bold text-slate-800">{log.id}</div>
                  <div className="text-[11px] text-slate-400">{log.timestamp}</div>
                </td>
                <td className={`${auditAdminStyles.tableCell} font-mono font-semibold text-slate-900`}>
                  {log.action}
                </td>
                <td className={auditAdminStyles.tableCell}>
                  <div className="text-slate-800">{log.actorEmail}</div>
                  <span className={auditAdminStyles.badgeNeutral}>{log.actorRole}</span>
                </td>
                <td className={`${auditAdminStyles.tableCell} font-mono text-slate-700`}>
                  {log.targetResource}
                </td>
                <td className={auditAdminStyles.tableCell}>
                  <span className={auditAdminStyles.badgeGreen}>
                    <CheckCircle2 className="w-3 h-3" />
                    <span>{log.status}</span>
                  </span>
                </td>
                <td className={`${auditAdminStyles.tableCell} font-mono text-xs text-emerald-700 font-semibold`}>
                  {log.tamperProofHash}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
