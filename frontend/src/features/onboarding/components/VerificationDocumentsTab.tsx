import React, { useState } from 'react';
import { FileUp, FileCheck, Download, Loader2 } from 'lucide-react';
import { VerificationDocument, VerificationTabKey } from '../types/onboarding.types';
import { VerificationContextGuide } from './VerificationContextGuide';

interface DocsTabProps {
  evidence: VerificationDocument[];
  onUpload: (docType: string, file: File) => Promise<void>;
  isUploading: boolean;
  onNavigateTab?: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
}

const CATEGORIES = [
  { value: 'CERTIFICATE_OF_INCORPORATION', label: 'Certificate of Incorporation' },
  { value: 'TAX_REGISTRATION', label: 'Tax Registration (GSTIN / EIN / W-9)' },
  { value: 'GST_DOCUMENT', label: 'GST Registration Certificate' },
  { value: 'PAN_CARD', label: 'Permanent Account Number (PAN Card)' },
  { value: 'BUSINESS_LICENSE', label: 'Business License / Trade License' },
  { value: 'PROOF_OF_BUSINESS_ADDRESS', label: 'Proof of Business Address' },
  { value: 'UTILITY_BILL', label: 'Utility Bill / Lease Contract' },
  { value: 'AUTHORIZATION_LETTER', label: 'Authorized Signatory Appointment' },
  { value: 'OTHER', label: 'Other Regulatory Evidence' },
];

export const VerificationDocumentsTab: React.FC<DocsTabProps> = ({
  evidence,
  onUpload,
  isUploading,
  onNavigateTab,
  onOpenGuideModal,
}) => {
  const [docType, setDocType] = useState('CERTIFICATE_OF_INCORPORATION');
  const [file, setFile] = useState<File | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (file) {
      await onUpload(docType, file);
      setFile(null);
    }
  };

  return (
    <div className="space-y-6">
      <VerificationContextGuide
        pageTitle="Encrypted Evidence Vault"
        purpose="Secure repository for uploading statutory incorporation evidence, tax certificates, and signatory authorizations."
        actionRequired="Select a document category, choose a PDF, PNG, or JPG file (up to 10 MB), and submit. Files are encrypted with SHA-256 checksums."
        tip="Uploading your Certificate of Incorporation and GSTIN certificate early reduces SLA review time by up to 50%."
        onOpenFullGuide={onOpenGuideModal || (onNavigateTab ? () => onNavigateTab('guide') : undefined)}
      />

      {/* Upload Form */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-4">
        <h3 className="text-sm font-bold text-zinc-900 font-display flex items-center gap-2">
          <FileUp size={16} className="text-blue-600" />
          <span>Upload Verification Document</span>
        </h3>
        <p className="text-xs text-zinc-500">
          Upload PDF, PNG, or JPG files (up to 10 MB). Documents are encrypted and evaluated by Hirr compliance officers.
        </p>

        <form onSubmit={handleSubmit} className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
          <div>
            <label className="block text-xs font-semibold text-zinc-700 mb-1">Document Category</label>
            <select
              value={docType}
              onChange={(e) => setDocType(e.target.value)}
              className="w-full text-xs p-2.5 rounded-lg border border-zinc-200 bg-white text-zinc-800"
            >
              {CATEGORIES.map((c) => (
                <option key={c.value} value={c.value}>
                  {c.label}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold text-zinc-700 mb-1">Select File</label>
            <input
              type="file"
              required
              accept=".pdf,.png,.jpg,.jpeg"
              onChange={(e) => setFile(e.target.files?.[0] || null)}
              className="w-full text-xs text-zinc-500 file:mr-2 file:py-1.5 file:px-3 file:rounded file:border-0 file:text-xs file:bg-zinc-100 cursor-pointer"
            />
          </div>

          <button
            type="submit"
            disabled={isUploading || !file}
            className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 disabled:opacity-50 transition-all cursor-pointer h-[38px]"
          >
            {isUploading ? <Loader2 size={14} className="animate-spin" /> : <FileUp size={14} />}
            <span>{isUploading ? 'Uploading...' : 'Submit Document'}</span>
          </button>
        </form>
      </div>

      {/* Uploaded Documents List */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-4">
        <h3 className="text-sm font-bold text-zinc-900 font-display flex items-center gap-2">
          <FileCheck size={16} className="text-emerald-600" />
          <span>Uploaded Evidence Vault ({evidence.length})</span>
        </h3>

        {evidence.length === 0 ? (
          <div className="text-center py-8 text-xs text-zinc-400">
            No verification documents uploaded yet. Upload required documents above to accelerate compliance review.
          </div>
        ) : (
          <div className="divide-y divide-zinc-100">
            {evidence.map((doc) => (
              <div key={doc.id} className="py-3 flex flex-wrap items-center justify-between gap-3 text-xs">
                <div className="flex items-center gap-3">
                  <div className="w-8 h-8 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
                    <FileCheck size={16} />
                  </div>
                  <div>
                    <strong className="block text-zinc-800 font-semibold">{doc.fileName || doc.documentType}</strong>
                    <span className="text-[11px] text-zinc-400 capitalize">
                      {doc.documentType?.replace(/_/g, ' ')} &bull; {doc.uploadedAt ? new Date(doc.uploadedAt).toLocaleDateString() : 'Recent'}
                    </span>
                  </div>
                </div>

                <div className="flex items-center gap-2">
                  <span
                    className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider ${
                      doc.status === 'VERIFIED'
                        ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                        : doc.status === 'REJECTED'
                        ? 'bg-red-50 text-red-700 border border-red-200'
                        : 'bg-blue-50 text-blue-700 border border-blue-200'
                    }`}
                  >
                    {doc.status || 'PENDING_REVIEW'}
                  </span>
                  <a
                    href={`/api/company-verification/documents/${doc.id}/download`}
                    className="p-1.5 text-zinc-400 hover:text-zinc-700 rounded-md hover:bg-zinc-100 transition-colors"
                    title="Download document"
                  >
                    <Download size={14} />
                  </a>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
