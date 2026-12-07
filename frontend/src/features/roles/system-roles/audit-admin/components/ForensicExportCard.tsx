import { useState } from 'react';
import { Download } from 'lucide-react';
import { AuditLogEntry } from '../types/audit-admin.types';
import { auditAdminStyles } from '../styles/audit-admin.styles';

interface Props { logs: AuditLogEntry[] }

const csvCell = (value: string): string => {
  const safe = /^[=+@\-]/.test(value) ? `'${value}` : value;
  return `"${safe.replaceAll('"', '""')}"`;
};

export const ForensicExportCard = ({ logs }: Props) => {
  const [format, setFormat] = useState<'JSON' | 'CSV'>('JSON');

  const exportPage = () => {
    if (!logs.length) return;
    const fields: (keyof AuditLogEntry)[] = ['id', 'timestamp', 'action', 'actorEmail',
      'actorRole', 'targetResource', 'status', 'tamperProofHash'];
    const content = format === 'JSON' ? JSON.stringify(logs, null, 2) : [
      fields.join(','), ...logs.map((log) => fields.map((field) => csvCell(log[field])).join(',')),
    ].join('\n');
    const blob = new Blob([content], { type: format === 'JSON' ? 'application/json' : 'text/csv' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `audit-page-${new Date().toISOString().slice(0, 10)}.${format.toLowerCase()}`;
    link.click();
    URL.revokeObjectURL(url);
  };

  return <section className={auditAdminStyles.card} aria-label="Audit page export">
    <h2 className={auditAdminStyles.cardTitle}><Download className="w-4 h-4" /> Export loaded page</h2>
    <p className={auditAdminStyles.cardSubtitle}>Downloads the currently displayed records. This file is unsigned.</p>
    <div className="mt-4 flex flex-wrap items-center gap-3">
      <label className="text-sm" htmlFor="audit-export-format">Format</label>
      <select id="audit-export-format" value={format} onChange={(event) => setFormat(event.target.value as 'JSON' | 'CSV')}
        className="rounded-lg border border-slate-300 p-2 text-sm">
        <option value="JSON">JSON</option><option value="CSV">CSV</option>
      </select>
      <button type="button" onClick={exportPage} disabled={!logs.length} className={auditAdminStyles.buttonPrimary}>
        <Download className="w-4 h-4" /> Download
      </button>
    </div>
  </section>;
};
