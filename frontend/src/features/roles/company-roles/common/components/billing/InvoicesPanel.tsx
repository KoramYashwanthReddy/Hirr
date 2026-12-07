import React, { useMemo, useState } from 'react';
import { Download, Eye, Mail, Search } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { InvoiceDetailModal } from './InvoiceDetailModal';
import { InvoiceDetail } from '../../types/company-billing.types';

export interface InvoicesPanelProps {
  invoices: InvoiceDetail[];
  onDownloadPdf: (id: number, invoiceNumber?: string) => Promise<void>;
  onResendEmail: (id: number) => Promise<void>;
}

export const InvoicesPanel: React.FC<InvoicesPanelProps> = ({ invoices, onDownloadPdf, onResendEmail }) => {
  const [selected, setSelected] = useState<InvoiceDetail | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return invoices.filter((inv) => {
      if (statusFilter !== 'ALL' && (inv.status || '').toUpperCase() !== statusFilter) return false;
      if (!q) return true;
      return (inv.invoiceNumber || String(inv.id)).toLowerCase().includes(q)
        || (inv.customerName || '').toLowerCase().includes(q);
    });
  }, [invoices, search, statusFilter]);

  const run = async (id: number, fn: () => Promise<void>, msg?: string) => {
    setBusyId(id);
    setNotice(null);
    setError(null);
    try {
      await fn();
      if (msg) setNotice(msg);
    } catch (err) {
      setError((err as { message?: string })?.message || 'Invoice action failed.');
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="relative flex-1 max-w-sm">
          <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search invoice # or customer..."
            className={`${companyRoleStyles.input} pl-9`}
            aria-label="Search invoices"
          />
        </div>
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className={`${companyRoleStyles.input} w-44`} aria-label="Filter invoices by status">
          <option value="ALL">All Statuses</option>
          <option value="PAID">Paid</option>
          <option value="ISSUED">Issued</option>
          <option value="OVERDUE">Overdue</option>
          <option value="VOID">Void</option>
        </select>
      </div>

      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{notice}</div>}
      {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}

      <CompanyDataTable<InvoiceDetail>
        rows={filtered}
        getRowKey={(r) => r.id}
        emptyTitle="No invoices issued"
        emptyMessage="Company subscription invoices and tax receipts will appear here."
        columns={[
          { key: 'num', header: 'Invoice #', render: (r) => <span className="font-mono text-xs">{r.invoiceNumber || r.id}</span> },
          { key: 'total', header: 'Total', render: (r) => r.formattedTotal || `${r.currency || ''} ${r.totalAmount ?? 0}`.trim() },
          { key: 'tax', header: 'Tax', render: (r) => <span className="text-xs text-[#71717A]">{r.taxAmount !== undefined ? `${r.currency || ''} ${r.taxAmount}` : '—'}</span> },
          { key: 'due', header: 'Due', render: (r) => <span className="font-mono text-xs">{r.formattedDue || `${r.currency || ''} ${r.amountDue ?? 0}`.trim()}</span> },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'ISSUED'}</span> },
          { key: 'date', header: 'Date', render: (r) => <span className="text-xs text-[#71717A]">{r.invoiceDate ? new Date(r.invoiceDate).toLocaleDateString() : (r.createdAt ? new Date(r.createdAt).toLocaleDateString() : '—')}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) => (
              <div className="flex items-center gap-2">
                <button type="button" onClick={() => setSelected(r)} className={companyRoleStyles.secondaryBtn} title="Inspect invoice">
                  <Eye className="w-3.5 h-3.5" /> View
                </button>
                <button type="button" disabled={busyId === r.id} onClick={() => void run(r.id, () => onDownloadPdf(r.id, r.invoiceNumber))} className={companyRoleStyles.secondaryBtn} title="Download PDF">
                  <Download className="w-3.5 h-3.5" /> PDF
                </button>
                <button type="button" disabled={busyId === r.id} onClick={() => void run(r.id, () => onResendEmail(r.id), `Invoice ${r.invoiceNumber || r.id} queued for email delivery.`)} className={companyRoleStyles.secondaryBtn} title="Resend email">
                  <Mail className="w-3.5 h-3.5" />
                </button>
              </div>
            ),
          },
        ]}
      />

      <InvoiceDetailModal
        invoice={selected}
        busy={selected !== null && busyId === selected.id}
        onClose={() => setSelected(null)}
        onDownloadPdf={(id, num) => run(id, () => onDownloadPdf(id, num))}
        onResendEmail={(id) => run(id, () => onResendEmail(id), `Invoice ${selected?.invoiceNumber || id} queued for email delivery.`)}
      />
    </div>
  );
};
