import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { InvoiceMetrics, InvoiceItem } from '../types/system-admin-billing.types';
import { EMPTY_INVOICE_METRICS } from '../data/system-admin-billing.data';

export const systemAdminInvoicesApi = {
  async getInvoiceMetrics(): Promise<InvoiceMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/invoices/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          totalInvoices: Number(d.totalInvoices || 0),
          paidInvoices: Number(d.paidInvoices || 0),
          pendingInvoices: Number(d.pendingInvoices || 0),
          overdueInvoices: Number(d.overdueInvoices || 0),
          voidInvoices: Number(d.voidInvoices || 0),
          totalInvoicedAmount: Number(d.totalInvoicedAmount || 0),
          totalOutstandingAmount: Number(d.totalOutstandingAmount || 0),
          totalPaidAmount: Number(d.totalPaidAmount || 0),
          currency: d.currency || 'INR',
        };
      }
    } catch {
      // empty metrics
    }
    return EMPTY_INVOICE_METRICS;
  },

  async getInvoices(status?: string, paymentStatus?: string, search?: string): Promise<InvoiceItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (status && status !== 'ALL') params.append('status', status);
    if (paymentStatus && paymentStatus !== 'ALL') params.append('paymentStatus', paymentStatus);
    if (search?.trim()) params.append('search', search.trim());

    try {
      const res = await adminFetch(`/api/v1/system-roles/billing/invoices?${params.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        const arr = Array.isArray(list) ? list : list.content || [];
        return arr.map((i: any) => ({
          id: i.id,
          invoiceNumber: i.invoiceNumber || `INV-${i.id}`,
          customerName: i.customerName || i.companyName || 'Tenant Account',
          customerEmail: i.customerEmail || '',
          companyId: i.companyId,
          billingAccountId: i.billingAccountId,
          subtotal: Number(i.subtotal || i.amount || 0),
          taxAmount: Number(i.taxAmount || 0),
          totalAmount: Number(i.totalAmount || 0),
          amountPaid: Number(i.amountPaid || 0),
          amountDue: Number(i.amountDue || 0),
          status: i.status || 'ISSUED',
          paymentStatus: i.paymentStatus || 'UNPAID',
          currency: i.currency || 'INR',
          invoiceDate: i.invoiceDate || i.createdAt,
          dueDate: i.dueDate,
          createdAt: i.createdAt,
          pdfUrl: i.pdfUrl,
          lineItems: i.lineItems || [],
        }));
      }
    } catch {
      // empty array
    }
    return [];
  },

  async voidInvoice(invoiceId: number, reason: string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/invoices/${invoiceId}/void`, headers, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
    return res?.json();
  },

  async resendInvoice(invoiceId: number): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/invoices/${invoiceId}/resend`, headers, {
      method: 'POST',
    });
    return res?.json();
  },

  getInvoicePdfUrl(invoiceNo: string): string {
    return `/api/v1/system-roles/billing/invoices/${encodeURIComponent(invoiceNo)}/download`;
  },
};
